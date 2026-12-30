package com.ningshingche.app.data.portal

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Public reader repository with moderated, anonymous comment submission.
 *
 * Design rules
 * ------------
 * 1. **The reader never authenticates.** Public RLS policies already restrict
 *    `blogs` and `comments` to `status = 'Publish'`, so the anonymous
 *    publishable key is both sufficient and correct. If you later front the API
 *    with a proxy that needs a token, add it in [PortalConfig.okHttpClient] —
 *    no call site has to change.
 * 2. **Every call returns a `Result`.** `PortalError` already carries a
 *    Bengali, user-presentable message.
 * 3. **Last-good-wins caching.** Reference data (categories, authors, PDFs,
 *    videos, settings) is cached in memory with a TTL; if the network fails the
 *    cached value is returned so the UI degrades instead of blanking out.
 * 4. **Paging is explicit.** Callers receive a [Page] with the exact total from
 *    `Content-Range`, which is what drives "load more" and the result counter in
 *    search.
 */
/**
 * PostgREST reads a JSON `""` as the empty string and casts it to whatever the
 * function expects. For a `uuid` parameter that cast fails, and the reader who
 * was answering a thread — with no answer above them, so no parent — was shown
 * `invalid input syntax for type uuid: ""` instead of their reply going up. A
 * parameter with nothing in it is a parameter the call does not need: the
 * defaults in the migrations are what an omitted argument becomes.
 */
private fun Map<String, String>.withoutBlanks(): Map<String, String> =
    filterValues { it.isNotBlank() }

const val MUSIC_PAGE_SIZE = 10

data class MusicPage(
    val tracks: List<MusicTrack>, val rawCount: Int,
    val ranked: Boolean = false, val rankingSnapshot: String? = null
)

class PortalRepository(
    private val api: PortalApi
) {

    /**
     * The stable id this install reports when it counts a view while signed
     * out, so a guest is one viewer instead of an anonymous crowd. Set by the
     * application at startup; empty means guests all count as one.
     */
    var guestViewerId: String = ""

    // ------------------------------------------------------------------ cache

    private class CacheEntry<T>(val value: T, val storedAtMillis: Long) {
        fun isFresh(ttlMillis: Long) = System.currentTimeMillis() - storedAtMillis < ttlMillis
    }

    private val cacheMutex = Mutex()
    private val categoriesCache = mutableMapOf<String, CacheEntry<List<CategoryRef>>>()
    private val authorsCache = mutableMapOf<String, CacheEntry<List<AuthorRef>>>()
    private val pdfCache = mutableMapOf<String, CacheEntry<List<PdfBook>>>()
    private val videoCache = mutableMapOf<String, CacheEntry<List<VideoItem>>>()
    private val musicCache = mutableMapOf<String, CacheEntry<List<MusicTrack>>>()
    private val settingsCache = mutableMapOf<String, CacheEntry<SiteSettings>>()
    private val facetsCache = mutableMapOf<String, CacheEntry<List<BlogFacet>>>()
    private val issuesCache = mutableMapOf<String, CacheEntry<List<IssueSummary>>>()
    private val tagCountsCache = mutableMapOf<String, CacheEntry<List<TagCount>>>()
    private val tagSpellingsCache = mutableMapOf<String, CacheEntry<List<String>>>()
    /**
     * One entry per forum room, keyed by slug. A thread's own counts come from
     * the thread call, so only the room list is cached — and it is dropped when
     * the reader posts into that room.
     */
    private val forumCategoryCache = mutableMapOf<String, Result<ForumCategoryPage>>()

    /**
     * Tri-state memo of whether the migration 013 endpoints exist on this
     * database: `null` = not probed yet, `true` = available, `false` = missing
     * (fall back to scanning `blogs.tags` client-side).
     */
    @Volatile private var tagEndpointsAvailable: Boolean? = null

    private companion object {
        /**
         * How many items a profile tab shows before it offers "আরও দেখুন", and
         * the size of every page after it. Five is the owner's number: a tab is a
         * glance, and the button under it is the reader's decision.
         */
        const val PROFILE_PAGE_SIZE = 5

        val TTL_REFERENCE = TimeUnit.MINUTES.toMillis(10)
        val TTL_SETTINGS = TimeUnit.HOURS.toMillis(1)

        /** The three reactions the popup offers, checked before a request is made. */
        val REACTIONS = setOf(
            ForumReply.REACTION_LIKE,
            ForumReply.REACTION_DISLIKE,
            ForumReply.REACTION_AGREE
        )
    }

    /** Clear only the reference-data memory layer after a public disk refresh. */
    suspend fun invalidatePublicMemoryCache() = cacheMutex.withLock {
        categoriesCache.clear(); authorsCache.clear(); pdfCache.clear(); videoCache.clear()
        musicCache.clear(); settingsCache.clear(); facetsCache.clear(); issuesCache.clear()
        tagCountsCache.clear(); tagSpellingsCache.clear()
    }

    // ------------------------------------------------------------ home feed

    /**
     * One batched load for the home screen. Each section is fetched in parallel
     * and a failure in any single section degrades to an empty list rather than
     * failing the whole screen.
     */
    suspend fun homeFeed(): Result<HomeFeed> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                val hero = async { heroArticles().getOrNull().orEmpty() }
                val featured = async { featuredArticles().getOrNull().orEmpty() }
                val special = async { specialArticles().getOrNull().orEmpty() }
                val latest = async { latestArticles(limit = 5).getOrNull() }
                val categories = async { categories().getOrNull().orEmpty() }
                val authors = async { authors(limit = 16).getOrNull().orEmpty() }
                val gallery = async { galleries(limit = 12).getOrNull()?.items.orEmpty() }
                val pdfs = async { pdfBooks().getOrNull().orEmpty() }
                val videos = async { videos(limit = 8).getOrNull().orEmpty() }
                val music = async { musicTracks(limit = 8).getOrNull().orEmpty() }
                val settings = async { settings().getOrNull() ?: SiteSettings.DEFAULT }

                val latestPage = latest.await()
                if (latestPage == null && hero.await().isEmpty()) {
                    // Nothing at all came back — surface a real error instead of
                    // rendering an empty home screen.
                    throw PortalError.Unknown()
                }

                HomeFeed(
                    // With only 3 slider rows in the database the hero can look
                    // thin; top up from the newest articles so the carousel
                    // always has at least three panels.
                    hero = (hero.await().takeIf { it.size >= 3 } ?: (hero.await() + latestPage?.items.orEmpty()).distinctBy { it.id }.take(5)),
                    featured = featured.await().ifEmpty { latestPage?.items.orEmpty().take(6) },
                    special = special.await(),
                    latest = latestPage?.items.orEmpty(),
                    categories = categories.await(),
                    authors = authors.await(),
                    gallery = gallery.await(),
                    pdfBooks = pdfs.await(),
                    videos = videos.await(),
                    music = music.await(),
                    settings = settings.await()
                )
            }
        }.recoverCatching { throw it.toPortalError() }
    }

    // ----------------------------------------------------------------- blogs

    suspend fun heroArticles(): Result<List<ArticleSummary>> = withContext(Dispatchers.IO) {
        callList {
            api.blogs(
                status = "eq.Publish",
                isSlider = "eq.true",
                order = PortalApi.FEED_ORDER,
                limit = 6
            )
        }.map { list -> list.map { it.toSummary() } }
    }

    suspend fun featuredArticles(): Result<List<ArticleSummary>> = withContext(Dispatchers.IO) {
        callList {
            api.blogs(
                status = "eq.Publish",
                isFeature = "eq.true",
                order = PortalApi.FEED_ORDER,
                limit = 10
            )
        }.map { list -> list.map { it.toSummary() } }
    }

    suspend fun specialArticles(): Result<List<ArticleSummary>> = withContext(Dispatchers.IO) {
        callList {
            api.blogs(
                status = "eq.Publish",
                isSpecialArticle = "eq.true",
                order = PortalApi.FEED_ORDER,
                limit = 10
            )
        }.map { list -> list.map { it.toSummary() } }
    }

    suspend fun latestArticles(limit: Int = PortalConfig.PAGE_SIZE): Result<Page<ArticleSummary>> =
        withContext(Dispatchers.IO) {
            callPage {
                api.blogs(status = "eq.Publish", order = PortalApi.FEED_ORDER, limit = limit)
            }.map { page -> page.mapItems { it.toSummary() } }
        }

    /** Page through a category. `categoryId` is the UUID from [CategoryRef.id]. */
    suspend fun articlesByCategory(
        categoryId: String,
        limit: Int = PortalConfig.PAGE_SIZE,
        offset: Int = 0
    ): Result<Page<ArticleSummary>> = withContext(Dispatchers.IO) {
        callPage {
            api.blogs(
                status = "eq.Publish",
                categoryId = "eq.$categoryId",
                order = PortalApi.FEED_ORDER,
                limit = limit,
                offset = offset
            )
        }.map { page -> page.mapItems { it.toSummary() } }
    }

    suspend fun articlesByAuthor(
        authorId: String,
        limit: Int = PortalConfig.PAGE_SIZE,
        offset: Int = 0
    ): Result<Page<ArticleSummary>> = withContext(Dispatchers.IO) {
        callPage {
            api.blogs(
                status = "eq.Publish",
                authorId = "eq.$authorId",
                order = PortalApi.FEED_ORDER,
                limit = limit,
                offset = offset
            )
        }.map { page -> page.mapItems { it.toSummary() } }
    }

    // ------------------------------------------------------------ tags / issues

    /**
     * Per-article facets (category, author, tags) for every published article.
     * One ~5 KB request that lets Explore show real counts next to categories,
     * authors and annual issues instead of hard-coded numbers.
     */
    suspend fun facets(forceRefresh: Boolean = false): Result<List<BlogFacet>> =
        withContext(Dispatchers.IO) {
            cached("all", facetsCache, TTL_REFERENCE, forceRefresh) {
                callList { api.blogFacets() }.getOrThrow().map { it.toFacet() }
            }
        }

    /** Published articles carrying this tag, not articles in a category of the same name. */
    suspend fun articlesByTag(
        tag: String,
        limit: Int = PortalConfig.PAGE_SIZE,
        offset: Int = 0
    ): Result<Page<ArticleSummary>> = withContext(Dispatchers.IO) {
        val key = IssueTags.keyOf(tag)
        if (key.isBlank()) return@withContext Result.success(Page(emptyList(), total = 0))

        if (tagEndpointsAvailable != false) {
            val viaKeys = callPage {
                api.blogs(
                    status = "eq.Publish",
                    tagKeys = "cs." + encodeArrayLiteral(listOf(key)),
                    order = PortalApi.FEED_ORDER,
                    limit = limit,
                    offset = offset
                )
            }
            if (viaKeys.isSuccess) {
                tagEndpointsAvailable = true
                return@withContext viaKeys.map { page -> page.mapItems { it.toSummary() } }
            }
            if (viaKeys.exceptionOrNull() !is PortalError.SchemaMissing) {
                return@withContext viaKeys.map { page -> page.mapItems { it.toSummary() } }
            }
            tagEndpointsAvailable = false
        }

        // On older databases there is no normalised key column. Gather the raw
        // spellings from every page of public facets, then let PostgREST do the
        // exact filtering and paging. Preserve the tapped raw value as well.
        val spellings = cached(key, tagSpellingsCache, TTL_REFERENCE, false) {
            val matches = linkedSetOf<String>()
            var scanOffset = 0
            val scanSize = 200
            while (true) {
                val rows = callList {
                    api.blogFacets(select = "id,tags", limit = scanSize, offset = scanOffset, order = "id.asc")
                }.getOrThrow()
                rows.forEach { row -> row.tags.orEmpty().forEach { raw ->
                    if (IssueTags.keyOf(raw) == key) matches.add(raw)
                } }
                if (rows.size < scanSize) break
                scanOffset += rows.size
            }
            matches.toList()
        }
        if (spellings.isFailure) return@withContext Result.failure(spellings.exceptionOrNull()!!)
        val rawTags = (spellings.getOrThrow() + tag).distinct()
        callPage {
            api.blogs(
                status = "eq.Publish",
                tags = "ov." + encodeArrayLiteral(rawTags),
                order = PortalApi.FEED_ORDER,
                limit = limit,
                offset = offset
            )
        }.map { page -> page.mapItems { it.toSummary() } }
    }

    /**
     * Articles of one annual issue (`নিংশিং চে - YYYY` tag, any spelling).
     *
     * Fast path: `tag_keys=cs.{নিংশিংচে-YYYY}` on the generated column from
     * migration 013. Fallback: `tags=ov.{…every known spelling…}` plus a
     * client-side [IssueTags.matchesIssue] check, which also catches spellings
     * the variant list does not enumerate but the normaliser understands.
     */
    suspend fun articlesByIssue(
        year: Int,
        limit: Int = PortalConfig.PAGE_SIZE,
        offset: Int = 0
    ): Result<Page<ArticleSummary>> = withContext(Dispatchers.IO) {
        if (tagEndpointsAvailable != false) {
            val viaKeys = callPage {
                api.blogs(
                    status = "eq.Publish",
                    tagKeys = "cs." + encodeArrayLiteral(listOf(IssueTags.issueKey(year))),
                    order = PortalApi.FEED_ORDER,
                    limit = limit,
                    offset = offset
                )
            }
            if (viaKeys.isSuccess) {
                tagEndpointsAvailable = true
                return@withContext viaKeys.map { page -> page.mapItems { it.toSummary() } }
            }
            if (viaKeys.exceptionOrNull() !is PortalError.SchemaMissing) {
                return@withContext viaKeys.map { page -> page.mapItems { it.toSummary() } }
            }
            tagEndpointsAvailable = false
        }
        callPage {
            api.blogs(
                status = "eq.Publish",
                tags = "ov." + encodeArrayLiteral(IssueTags.issueVariants(year)),
                order = PortalApi.FEED_ORDER,
                limit = limit,
                offset = offset
            )
        }.map { page ->
            page.mapItems { it.toSummary() }.let { mapped ->
                mapped.copy(items = mapped.items.filter { IssueTags.matchesIssue(it.tags, year) })
            }
        }
    }


    /**
     * One row per annual issue that actually has published articles, newest
     * first. Uses the `blog_issue_years` RPC when migration 013 is installed
     * and otherwise derives the same list from a light `id,tags` scan.
     */
    suspend fun issues(forceRefresh: Boolean = false): Result<List<IssueSummary>> =
        withContext(Dispatchers.IO) {
            cached("all", issuesCache, TTL_REFERENCE, forceRefresh) {
                if (tagEndpointsAvailable != false) {
                    val viaRpc = callList { api.issueYears() }
                    if (viaRpc.isSuccess) {
                        tagEndpointsAvailable = true
                        val rows = viaRpc.getOrThrow()
                            .filter { (it.total ?: 0) > 0 }
                            .map { IssueSummary(year = it.issueYear, articleCount = it.total ?: 0) }
                            .sortedByDescending { it.year }
                        if (rows.isNotEmpty()) return@cached rows
                    } else if (viaRpc.exceptionOrNull() is PortalError.SchemaMissing) {
                        tagEndpointsAvailable = false
                    } else {
                        throw viaRpc.exceptionOrNull() ?: PortalError.Unknown()
                    }
                }
                val rows = facets(forceRefresh = forceRefresh).getOrThrow()
                rows.flatMap { row -> row.tags.mapNotNull { IssueTags.issueYear(it) }.distinct() }
                    .groupingBy { it }
                    .eachCount()
                    .map { (year, count) -> IssueSummary(year = year, articleCount = count) }
                    .sortedByDescending { it.year }
            }
        }

    /**
     * Distinct tags with published-article counts (issue tags first, then by
     * frequency), merging every spelling of a tag into one row.
     */
    suspend fun tagCounts(forceRefresh: Boolean = false): Result<List<TagCount>> =
        withContext(Dispatchers.IO) {
            cached("all", tagCountsCache, TTL_REFERENCE, forceRefresh) {
                if (tagEndpointsAvailable != false) {
                    val viaView = callList { api.tagCounts() }
                    if (viaView.isSuccess) {
                        tagEndpointsAvailable = true
                        return@cached viaView.getOrThrow()
                            .filter { (it.published ?: it.total ?: 0) > 0 }
                            .map { row ->
                                TagCount(
                                    key = row.tagKey,
                                    label = row.issueYear?.let { IssueTags.issueLabel(it) } ?: IssueTags.clean(row.tag),
                                    issueYear = row.issueYear,
                                    count = row.published ?: row.total ?: 0
                                )
                            }
                    } else if (viaView.exceptionOrNull() is PortalError.SchemaMissing) {
                        tagEndpointsAvailable = false
                    } else {
                        throw viaView.exceptionOrNull() ?: PortalError.Unknown()
                    }
                }
                val rows = facets(forceRefresh = forceRefresh).getOrThrow()
                val counts = linkedMapOf<String, TagCount>()
                rows.forEach { row ->
                    row.tags
                        .distinctBy { IssueTags.keyOf(it) }
                        .forEach { tag ->
                            val key = IssueTags.keyOf(tag)
                            val year = IssueTags.issueYear(tag)
                            val previous = counts[key]
                            counts[key] = TagCount(
                                key = key,
                                label = year?.let { IssueTags.issueLabel(it) } ?: (previous?.label ?: tag),
                                issueYear = year,
                                count = (previous?.count ?: 0) + 1
                            )
                        }
                }
                counts.values.sortedWith(
                    compareByDescending<TagCount> { it.issueYear ?: Int.MIN_VALUE }
                        .thenByDescending { it.count }
                        .thenBy { it.label }
                )
            }
        }

    /**
     * Server-side search across the article text: title, subtitle, slug, author,
     * tags and body. Several words are separate conditions, so a reader can type
     * what they remember in any order — see [SearchQuery], which owns the filter
     * syntax and is unit-tested against the live database's behaviour.
     */
    suspend fun searchArticles(
        query: String,
        limit: Int = PortalConfig.PAGE_SIZE,
        offset: Int = 0
    ): Result<Page<ArticleSummary>> = withContext(Dispatchers.IO) {
        val filter = SearchQuery.build(query)
            ?: return@withContext Result.success(Page(emptyList(), total = 0, offset = offset, limit = limit))

        val encoded = SearchQuery.encode(filter.value)
        callPage {
            api.blogs(
                status = "eq.Publish",
                or = encoded.takeIf { filter.parameter == "or" },
                and = encoded.takeIf { filter.parameter == "and" },
                order = PortalApi.FEED_ORDER,
                limit = limit,
                offset = offset
            )
        }.map { page -> page.mapItems { it.toSummary() } }
    }

    /** Fetch a single article by UUID or slug (deep links use the slug). */
    suspend fun article(idOrSlug: String): Result<ArticleDetail> = withContext(Dispatchers.IO) {
        val trimmed = idOrSlug.trim()
        if (trimmed.isBlank()) return@withContext Result.failure(PortalError.NotFound)

        val isUuid = runCatching { java.util.UUID.fromString(trimmed) }.isSuccess

        callList {
            if (isUuid) {
                api.blogs(
                    select = PortalApi.BLOG_DETAIL_COLUMNS,
                    status = "eq.Publish",
                    id = "eq.$trimmed",
                    limit = 1
                )
            } else {
                api.blogs(
                    select = PortalApi.BLOG_DETAIL_COLUMNS,
                    status = "eq.Publish",
                    slug = "eq.${escapeFilterValue(trimmed)}",
                    limit = 1
                )
            }
        }.mapCatching { list ->
            val first = list.firstOrNull()
            if (first != null) {
                first.toDetail()
            } else if (isUuid) {
                val fallback = api.blogs(
                    select = PortalApi.BLOG_DETAIL_COLUMNS,
                    status = "eq.Publish",
                    slug = "eq.${escapeFilterValue(trimmed)}",
                    limit = 1
                ).body()?.firstOrNull()
                fallback?.toDetail() ?: throw PortalError.NotFound
            } else {
                throw PortalError.NotFound
            }
        }
    }

    // --------------------------------------------------------- public profile

    /**
     * A registered reader's public page (migration 024 RPC). `profiles` and
     * `submitted_blogs` are select-own, so the page is assembled by the
     * database, which is also what keeps the writer's contact details off it.
     */
    suspend fun publicProfile(userId: String): Result<PublicProfile> =
        withContext(Dispatchers.IO) {
            val id = userId.trim()
            if (id.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne { api.publicProfile(mapOf("p_user_id" to id)) }
                .mapCatching { dto -> dto?.toModel() ?: throw PortalError.NotFound }
        }

    // ------------------------------------------------------------ profile paging

    /**
     * The four totals the public page labels its tabs with (migration 033 RPC).
     *
     * One call, no items: a profile used to arrive with both lists inside it, and
     * a tab could only say what had already been downloaded. The totals are the
     * database's own counts, so a tab is true before anything under it is read.
     */
    suspend fun profileTotals(userId: String): Result<ProfileTotals> =
        withContext(Dispatchers.IO) {
            val id = userId.trim()
            if (id.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne {
                api.profileItems(
                    mapOf(
                        "p_user_id" to id,
                        "p_kind" to ProfileTotals.COUNTS,
                        "p_limit" to "1",
                        "p_offset" to "0"
                    )
                )
            }.mapCatching { it.toTotals() }
        }

    /**
     * One page of one list: five items to start with, five more behind "আরও দেখুন".
     *
     * The four kinds answer with the same envelope and different rows, so this is
     * one call and four mappings. A page is asked for by [offset], never by
     * growing the limit — the same rows the reader has already read are not sent
     * twice, which is what makes a second page cheap on a phone connection.
     */
    suspend fun profilePage(
        userId: String,
        kind: String,
        profileName: String = "",
        offset: Int = 0,
        limit: Int = PROFILE_PAGE_SIZE
    ): Result<Paged<ProfileItem>> = withContext(Dispatchers.IO) {
        val id = userId.trim()
        if (id.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        val wanted = kind.trim().lowercase()
        callOne {
            api.profileItems(
                mapOf(
                    "p_user_id" to id,
                    "p_kind" to wanted,
                    "p_limit" to limit.coerceIn(1, 50).toString(),
                    "p_offset" to offset.coerceAtLeast(0).toString()
                )
            )
        }.mapCatching { dto ->
            val page = dto.toPage(offset)
            Paged(
                items = page.items.map { row ->
                    when (wanted) {
                        ProfileTotals.ARTICLES -> ProfileItem.Article(row.toArticle())
                        ProfileTotals.SONGS -> ProfileItem.Song(row.toSong(id, profileName))
                        ProfileTotals.THREADS -> ProfileItem.Thread(row.toActivityThread())
                        else -> ProfileItem.Answer(row.toActivityAnswer())
                    }
                },
                total = page.total,
                offset = offset
            )
        }
    }

    // ----------------------------------------------------------- contributors

    /**
     * The monthly contributor board (migration 026 RPC).
     *
     * Every profile stands on it (059): scorers first by points, then the
     * readers with no points this month at zero — nobody is left off for
     * having been quiet. Signed-in readers only — the function is granted
     * to `authenticated` alone, so a guest gets a 401/403 here rather than
     * an empty board, and the screen turns that into its sign-in gate.
     */
    suspend fun contributorBoard(limit: Int = 200): Result<ContributorBoard> =
        withContext(Dispatchers.IO) {
            callOne {
                api.contributorLeaderboard(mapOf("p_limit" to limit.coerceIn(1, 200).toString()))
            }.mapCatching { it.toModel() }
        }

    /** The reader's own points, this month and lifetime (migration 026 RPC). */
    suspend fun contributorPoints(userId: String): Result<ContributorScore> =
        withContext(Dispatchers.IO) {
            val id = userId.trim()
            if (id.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne { api.contributorPoints(mapOf("p_user_id" to id)) }
                .mapCatching { it.toModel() }
        }

    /**
     * Reports seconds spent in the app (migration 026 RPC) and returns the
     * reader's total for today, so the caller can tell a stored report from a
     * dropped one.
     */
    suspend fun recordAppTime(seconds: Int): Result<Int> = withContext(Dispatchers.IO) {
        val granted = seconds.coerceIn(0, 3600)
        if (granted == 0) return@withContext Result.success(0)
        callOne { api.recordAppTime(mapOf("p_seconds" to granted.toString())) }
    }

    // ------------------------------------------------------------------ views

    /** Records one visit of an article; the result is the item's new public total. */
    suspend fun recordArticleView(articleId: String): Result<Long> = recordView("blog", articleId)

    /**
     * Reports listening to a song: the seconds heard since the last report, of
     * which the database keeps the total and — once enough of the track has been
     * heard — counts the play.
     *
     * The seconds are what the player *actually played*, so a skip is not
     * listening and a play is not counted for a track nobody stayed on. The
     * threshold itself lives in the database (`music_valid_seconds`), which means
     * a bug here cannot mint a play.
     */
    suspend fun recordMusicListen(trackId: String, seconds: Int): Result<Long> =
        recordView("music", trackId, seconds)

    private suspend fun recordView(type: String, id: String, seconds: Int? = null): Result<Long> =
        withContext(Dispatchers.IO) {
            val target = id.trim()
            if (target.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne {
                api.contentViewRecord(
                    mapOf(
                        "p_type" to type,
                        "p_id" to target,
                        "p_device_id" to guestViewerId,
                        "p_seconds" to (seconds ?: 0).coerceAtLeast(0).toString()
                    )
                )
            }
        }

    /** The reader's own article/song view totals, straight from the database. */
    suspend fun viewTotals(userId: String): Result<ViewTotals> = withContext(Dispatchers.IO) {
        val id = userId.trim()
        if (id.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        callOne { api.viewTotals(mapOf("p_user_id" to id)) }
            .mapCatching { dto -> dto?.toModel() ?: ViewTotals(0L, 0L) }
    }

    /** One row per day for the reader's views-over-time chart. */
    suspend fun viewSeries(userId: String, days: Int = 30): Result<List<ViewDay>> =
        withContext(Dispatchers.IO) {
            val id = userId.trim()
            if (id.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callList {
                api.viewSeries(
                    mapOf("p_user_id" to id, "p_days" to days.coerceIn(1, 365).toString())
                )
            }.mapCatching { rows -> rows.map { it.toModel() } }
        }

    // ------------------------------------------------------------ reference

    suspend fun categories(forceRefresh: Boolean = false): Result<List<CategoryRef>> =
        withContext(Dispatchers.IO) {
            cached("all", categoriesCache, TTL_REFERENCE, forceRefresh) {
                callList { api.categories(limit = 100) }.getOrThrow().map { it.toRef() }
            }
        }

    suspend fun categoryBySlug(slug: String): Result<CategoryRef> = withContext(Dispatchers.IO) {
        val trimmed = slug.trim()
        if (trimmed.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        callList { api.categoryBySlug(slug = "eq.${escapeFilterValue(trimmed)}") }.mapCatching { list ->
            list.firstOrNull()?.toRef() ?: throw PortalError.NotFound
        }
    }

    suspend fun authors(
        limit: Int = 50,
        offset: Int = 0,
        forceRefresh: Boolean = false
    ): Result<List<AuthorRef>> = withContext(Dispatchers.IO) {
        cached("authors-$limit-$offset", authorsCache, TTL_REFERENCE, forceRefresh) {
            callList { api.authors(limit = limit, offset = offset) }.getOrThrow().map { it.toRef() }
        }
    }

    suspend fun author(id: String): Result<AuthorRef> = withContext(Dispatchers.IO) {
        val trimmed = id.trim()
        if (trimmed.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        callList { api.authorById(id = "eq.$trimmed") }.mapCatching { list ->
            list.firstOrNull()?.toRef() ?: throw PortalError.NotFound
        }
    }

    suspend fun galleries(
        category: String? = null,
        limit: Int = 24,
        offset: Int = 0
    ): Result<Page<GalleryItem>> = withContext(Dispatchers.IO) {
        val catFilter = category?.trim()?.takeIf { it.isNotBlank() }?.let { "eq.${escapeFilterValue(it)}" }
        callPage {
            api.galleries(category = catFilter, limit = limit, offset = offset)
        }.map { page -> page.mapItems { it.toItem() } }
    }

    suspend fun pdfBooks(forceRefresh: Boolean = false): Result<List<PdfBook>> =
        withContext(Dispatchers.IO) {
            cached("all", pdfCache, TTL_REFERENCE, forceRefresh) {
                callList { api.pdfBooks(limit = 100) }.getOrThrow().map { it.toModel() }
            }
        }

    suspend fun videos(limit: Int = 20, forceRefresh: Boolean = false): Result<List<VideoItem>> =
        withContext(Dispatchers.IO) {
            cached("videos-$limit", videoCache, TTL_REFERENCE, forceRefresh) {
                callList { api.videos(limit = limit, cacheControl = if (forceRefresh) "no-cache" else null) }.getOrThrow().map { it.toItem() }
            }
        }

    suspend fun musicTracks(limit: Int = 50, forceRefresh: Boolean = false): Result<List<MusicTrack>> =
        withContext(Dispatchers.IO) {
            cached("music-$limit", musicCache, TTL_REFERENCE, forceRefresh) {
                val selects = listOf(
                    PortalApi.MUSIC_COLUMNS_WITH_VIEWS,
                    PortalApi.MUSIC_COLUMNS_WITH_LOVE,
                    PortalApi.MUSIC_COLUMNS_WITH_META,
                    PortalApi.MUSIC_COLUMNS_WITH_VIDEO,
                    PortalApi.MUSIC_COLUMNS_WITH_LYRICS,
                    PortalApi.MUSIC_COLUMNS
                )
                var rows: List<MusicDto>? = null
                var lastError: Throwable? = null
                for (select in selects) {
                    val attempt = callList { api.musicTracks(select = select, limit = limit,
                        cacheControl = if (forceRefresh) "no-cache" else null) }
                    if (attempt.isSuccess) {
                        rows = attempt.getOrThrow()
                        break
                    }
                    lastError = attempt.exceptionOrNull()
                    if (lastError !is PortalError.SchemaMissing) break
                }
                (rows ?: throw lastError ?: PortalError.Unknown())
                    .map { it.toItem() }
                    .filter { it.hasPlayableSource() }
            }
        }

    /** One raw PostgREST page. Advance using raw rows, even when some tracks
     * have no playable URL and are filtered out of the visible list. */
    suspend fun musicTrackPage(
        offset: Int, forceNetwork: Boolean,
        seed: String? = null, snapshot: String? = null, query: String = ""
    ): Result<MusicPage> = withContext(Dispatchers.IO) {
        // New servers return one weighted, seeded order. Until migration 054 is
        // deployed, the old direct endpoint remains available and searchable.
        if (seed != null) {
            val body = mutableMapOf<String, Any>(
                "p_seed" to seed, "p_limit" to MUSIC_PAGE_SIZE,
                "p_offset" to offset.coerceAtLeast(0), "p_query" to query.trim()
            )
            if (snapshot != null) body["p_snapshot"] = snapshot
            val ranked = callList { api.musicDiscovery(body) }
            if (ranked.isSuccess) {
                val rows = ranked.getOrThrow()
                return@withContext Result.success(MusicPage(
                    rows.map { it.toItem() }.filter { it.hasPlayableSource() }, rows.size,
                    ranked = true, rankingSnapshot = rows.firstOrNull()?.rankingSnapshot
                ))
            }
            // Never silently switch order halfway through a ranked result set.
            if (ranked.exceptionOrNull() !is PortalError.SchemaMissing || offset > 0) {
                return@withContext Result.failure(ranked.exceptionOrNull() ?: PortalError.Unknown())
            }
        }
        val selects = listOf(
            PortalApi.MUSIC_COLUMNS_WITH_VIEWS, PortalApi.MUSIC_COLUMNS_WITH_LOVE,
            PortalApi.MUSIC_COLUMNS_WITH_META, PortalApi.MUSIC_COLUMNS_WITH_VIDEO,
            PortalApi.MUSIC_COLUMNS_WITH_LYRICS, PortalApi.MUSIC_COLUMNS
        )
        var failure: Throwable? = null
        for (select in selects) {
            val filter = SearchQuery.music(query, includeLyrics = select != PortalApi.MUSIC_COLUMNS)
            val encoded = filter?.value?.let(SearchQuery::encode)
            val result = callList {
                api.musicTracks(select = select, limit = MUSIC_PAGE_SIZE,
                    offset = offset.coerceAtLeast(0),
                    or = encoded.takeIf { filter?.parameter == "or" },
                    and = encoded.takeIf { filter?.parameter == "and" },
                    cacheControl = if (forceNetwork) "no-cache" else null)
            }
            if (result.isSuccess) {
                val rows = result.getOrThrow()
                return@withContext Result.success(MusicPage(
                    rows.map { it.toItem() }.filter { it.hasPlayableSource() }, rows.size
                ))
            }
            failure = result.exceptionOrNull()
            if (failure !is PortalError.SchemaMissing) break
        }
        Result.failure(failure ?: PortalError.Unknown())
    }

    suspend fun settings(forceRefresh: Boolean = false): Result<SiteSettings> =
        withContext(Dispatchers.IO) {
            cached("site_settings", settingsCache, TTL_SETTINGS, forceRefresh) {
                callList { api.settings() }.getOrThrow().firstOrNull()?.toModel()
                    ?: SiteSettings.DEFAULT
            }
        }

    // ------------------------------------------------------------- comments

    /** Published comments, plus the tombstones their writers left (057). */
    suspend fun comments(blogId: String): Result<List<CommentItem>> = withContext(Dispatchers.IO) {
        val withAvatar = callList {
            api.comments(
                select = PortalApi.COMMENT_COLUMNS,
                blogId = "eq.$blogId",
                status = "in.(Publish,Deleted)",
                limit = 100
            )
        }
        if (withAvatar.isSuccess) {
            return@withContext withAvatar.map { list -> list.map { it.toItem() } }
        }
        if (withAvatar.exceptionOrNull() is PortalError.SchemaMissing) {
            return@withContext callList {
                api.comments(
                    select = PortalApi.COMMENT_COLUMNS_WITHOUT_AVATAR,
                    blogId = "eq.$blogId",
                    status = "in.(Publish,Deleted)",
                    limit = 100
                )
            }.map { list -> list.map { it.toItem() } }
        }
        withAvatar.map { list -> list.map { it.toItem() } }
    }

    /**
     * Signed-in comment submission. Article comments are published immediately;
     * only books, songs, and new forum discussions wait for editorial review.
     */
    suspend fun postComment(
        blogId: String,
        blogTitle: String,
        name: String,
        email: String?,
        content: String,
        phone: String = "",
        address: String = "",
        avatarUrl: String = "",
        userId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext Result.failure(PortalError.SignedOut())
        try {
            val response = api.postComment(
                NewCommentDto(
                    blogId = blogId,
                    blogTitle = blogTitle,
                    name = name.trim(),
                    address = address.trim(),
                    email = email.orEmpty().trim(),
                    phone = phone.trim(),
                    content = content.trim(),
                    status = "Publish",
                    avatarUrl = avatarUrl.trim(),
                    userId = userId
                ),
                expectedUserId = userId
            )
            // The successful published insert has no response body (201/204).
            if (!response.isSuccessful) throw httpError(response.code(), response)
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error.toPortalError())
        }
    }

    /**
     * Remove one of the reader's own comments (migration 056). The server
     * checks the row is theirs again before it deletes; a blank answer is a
     * failure, not a silent success.
     */
    suspend fun deleteArticleComment(commentId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val clean = commentId.trim()
            if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne {
                api.deleteArticleComment(mapOf("p_id" to clean))
            }.mapCatching { dto ->
                dto?.id?.isNotBlank() == true
            }
        }

    // ----------------------------------------------------------------- forum

    /**
     * The forum home: the rooms, what moved most recently, and the two totals.
     *
     * Readable by anyone — a guest included — because the migration grants
     * these five reads to `anon` as well. Only the two writes need a session.
     */
    suspend fun forumOverview(
        limit: Int = 20,
        order: String = ForumOverview.ORDER_RECENT
    ): Result<ForumOverview> =
        withContext(Dispatchers.IO) {
            // The filter the reader picked travels as a word the database knows;
            // anything else is `recent`, which is also what it answers with when
            // it does not recognise the word.
            val wanted = order.trim().lowercase()
                .takeIf { it in ForumOverview.orders }
                ?: ForumOverview.ORDER_RECENT
            callOne {
                api.forumOverview(
                    mapOf(
                        "p_limit" to limit.coerceIn(1, 50).toString(),
                        "p_order" to wanted
                    )
                )
            }.mapCatching { it.toModel() }
        }

    /**
     * One room's threads. A slug the database does not know answers with null,
     * which is `PortalError.NotFound` here rather than an empty room.
     */
    suspend fun forumCategory(
        slug: String,
        limit: Int = 30,
        offset: Int = 0,
        forceRefresh: Boolean = false
    ): Result<ForumCategoryPage> = withContext(Dispatchers.IO) {
        val clean = slug.trim()
        if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        val safeLimit = limit.coerceIn(1, 100)
        val safeOffset = offset.coerceAtLeast(0)

        // Only the first page is cached: a "load more" is a fresh question by
        // definition, and remembering it would hide the next page behind the
        // first one.
        if (safeOffset == 0 && !forceRefresh) {
            cacheMutex.withLock { forumCategoryCache[clean] }?.let { return@withContext it }
        }

        val fetched = callOne {
            api.forumCategory(
                mapOf(
                    "p_slug" to clean,
                    "p_limit" to safeLimit.toString(),
                    "p_offset" to safeOffset.toString()
                )
            )
        }.mapCatching { dto ->
            dto?.toModel() ?: throw PortalError.NotFound
        }

        if (safeOffset == 0) cacheMutex.withLock { forumCategoryCache[clean] = fetched }
        fetched
    }

    /**
     * Search over the discussion titles and bodies.
     *
     * The term travels as a parameter, and the database uses `strpos`, so `%`
     * and `_` are ordinary characters here — no pattern escaping is involved,
     * unlike the `ilike` filters elsewhere in this class.
     */
    suspend fun forumSearch(query: String, limit: Int = 30): Result<ForumSearchResult> =
        withContext(Dispatchers.IO) {
            callOne {
                api.forumSearch(
                    mapOf(
                        "p_query" to query.trim(),
                        "p_limit" to limit.coerceIn(1, 100).toString()
                    )
                )
            }.mapCatching { it.toModel() }
        }

    /**
     * One discussion with its replies.
     *
     * `countView` is true when the screen is opening the thread and false when
     * it is only refreshing — the difference between "views" meaning what it
     * says and meaning "every pull-to-refresh".
     */
    suspend fun forumDiscussion(id: String, countView: Boolean = true): Result<ForumThread> =
        withContext(Dispatchers.IO) {
            val clean = id.trim()
            if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne {
                api.forumDiscussion(
                    mapOf(
                        "p_id" to clean,
                        "p_count_view" to countView.toString(),
                        // Only a guest's own reaction needs this, and a blank is
                        // fine: it simply means no answer comes back marked as
                        // theirs.
                        "p_device_id" to guestViewerId
                    ).withoutBlanks()
                )
            }.mapCatching { dto ->
                dto?.toModel() ?: throw PortalError.NotFound
            }
        }

    /**
     * Like, dislike or agree with one answer. Tapping the kind that is already
     * there takes it back, which is the database's rule and not the app's — the
     * counters come back from the same call that changed them.
     *
     * A guest may react too, keyed by their device, exactly as they may love a
     * song; the key is the transport's `p_device_id`, never a parameter here.
     */
    suspend fun reactToForumReply(
        replyId: String,
        kind: String
    ): Result<ForumReactionState> = withContext(Dispatchers.IO) {
        val clean = replyId.trim()
        val wanted = kind.trim().lowercase()
        if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        if (wanted !in REACTIONS) {
            return@withContext Result.failure(PortalError.Unknown())
        }
        callOne {
            api.forumReact(
                mapOf(
                    "p_reply_id" to clean,
                    "p_kind" to wanted,
                    "p_device_id" to guestViewerId
                ).withoutBlanks()
            )
        }.mapCatching { dto ->
            dto?.toModel() ?: throw PortalError.NotFound
        }
    }

    /** One reader's forum work, for their dashboard and their public page. */
    suspend fun forumActivity(userId: String, limit: Int = 20): Result<ForumActivity> =
        withContext(Dispatchers.IO) {
            val id = userId.trim()
            if (id.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne {
                api.forumActivity(
                    mapOf("p_user_id" to id, "p_limit" to limit.coerceIn(1, 50).toString())
                )
            }.mapCatching { dto ->
                dto?.toModel() ?: throw PortalError.NotFound
            }
        }

    /** Opens a discussion. Signed in only — a guest is refused by the database. */
    suspend fun createForumDiscussion(
        categorySlug: String,
        title: String,
        body: String,
        coverImageUrl: String = "",
        coverDeleteUrl: String = ""
    ): Result<ForumThread> = withContext(Dispatchers.IO) {
        val slug = categorySlug.trim()
        if (slug.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        callOne {
            api.forumCreateDiscussion(
                mapOf(
                    "p_category_slug" to slug,
                    "p_title" to title.trim(),
                    "p_body" to body.trim(),
                    // The cover is optional, and the delete url is only ever
                    // carried so the dashboard can clean up after a deleted
                    // thread; neither is required for the post to go up.
                    "p_cover_image_url" to coverImageUrl.trim(),
                    "p_cover_delete_url" to coverDeleteUrl.trim()
                ).withoutBlanks()
            )
        }.mapCatching { dto ->
            val created = dto?.toModel() ?: throw PortalError.NotFound
            // The home page's counter and the room's list both moved; the
            // cached rooms are dropped so the next look is the truth.
            forumCategoryCache.remove(slug)
            created
        }
    }

    /**
     * Answers a discussion, or answers an answer.
     *
     * `parentId` is a top-level answer's id or nothing; the database folds a
     * reply-to-a-reply back onto its own answer, so passing the id of a nested
     * reply is allowed here and lands where it belongs.
     */
    suspend fun forumReply(
        id: String,
        body: String,
        parentId: String = ""
    ): Result<ForumReply> =
        withContext(Dispatchers.IO) {
            val clean = id.trim()
            if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne {
                api.forumReply(
                    mapOf(
                        "p_id" to clean,
                        "p_body" to body.trim(),
                        // An answer to the thread itself has no parent, and an
                        // empty one must not be sent: `uuid = ''` is a cast error,
                        // not a missing parent.
                        "p_parent_id" to parentId.trim()
                    ).withoutBlanks()
                )
            }.mapCatching { dto ->
                dto?.toModel() ?: throw PortalError.NotFound
            }
        }


    /**
     * Change one of the reader's own answers.
     *
     * The database decides who the author is — this sends an id and a body and
     * nothing else — and it refuses anyone else's answer, an editorial answer
     * (`user_id` is null) and a body that is empty once its markup is read. The
     * answer comes back in the shape the card draws from, so the thread does not
     * have to be re-read to show the new words.
     */
    suspend fun editForumReply(
        replyId: String,
        body: String
    ): Result<ForumReply> =
        withContext(Dispatchers.IO) {
            val clean = replyId.trim()
            if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne {
                api.forumEditReply(
                    mapOf(
                        "p_id" to clean,
                        "p_body" to body.trim()
                    )
                )
            }.mapCatching { dto ->
                dto?.toModel() ?: throw PortalError.NotFound
            }
        }

    /**
     * Take one of the reader's own answers out of the thread.
     *
     * A removal rather than a `delete`: the answers written under it are folded
     * onto the answer it answered and stay in the thread, and the dashboard can
     * still see what was there. `true` means the database accepted it — a refusal
     * (someone else's answer, an editorial one, one already gone) arrives as a
     * failure with the reason in it.
     */
    // ------------------------------------------------------- content safety
    //
    // Reporting and blocking use the authenticated reader session; the server
    // does not trust a client-supplied device id or reported-user attribution.

    /** Content types the database accepts (migration 040). */
    private val REPORTABLE_TYPES = setOf(
        "discussion", "reply", "comment", "profile", "music", "ai_output", "article"
    )

    private val REPORT_REASONS = setOf(
        "harassment", "hate", "sexual", "violence", "spam",
        "copyright", "misinformation", "impersonation", "other"
    )

    /**
     * Files one report against a piece of content.
     *
     * The app never sends the reported person's name — only their id when it knows
     * it — so a report cannot be used to work out who wrote an anonymous comment.
     */
    suspend fun reportContent(
        contentType: String,
        contentId: String,
        reason: String,
        note: String = "",
        reportedUserId: String = ""
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val type = contentType.trim().lowercase()
        val id = contentId.trim()
        if (type !in REPORTABLE_TYPES) return@withContext Result.failure(PortalError.Unknown())
        if (id.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        val why = reason.trim().lowercase().takeIf { it in REPORT_REASONS } ?: "other"
        callOne {
            api.reportContent(
                mapOf(
                    "p_content_type" to type,
                    "p_content_id" to id,
                    "p_reason" to why,
                    "p_note" to note.trim(),
                    "p_reported_user" to reportedUserId.trim()
                ).withoutBlanks()
            )
        }
    }

    /** Hides one author's writing from this reader, everywhere the app filters. */
    suspend fun blockUser(userId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val clean = userId.trim()
        if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        callOne { api.blockUser(mapOf("p_user_id" to clean)) }
    }

    suspend fun unblockUser(userId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val clean = userId.trim()
        if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
        callOne { api.unblockUser(mapOf("p_user_id" to clean)) }
    }

    /** The ids this reader has blocked; empty for a guest or when none are. */
    suspend fun blockedUserIds(): Result<Set<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.myBlockedUsers()
            if (!response.isSuccessful) throw httpError(response.code(), response)
            response.body().orEmpty().map { it.trim() }.filter { it.isNotBlank() }.toSet()
        }.recoverCatching { throw it.toPortalError() }
    }

    suspend fun deleteForumReply(replyId: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            val clean = replyId.trim()
            if (clean.isBlank()) return@withContext Result.failure(PortalError.NotFound)
            callOne {
                api.forumDeleteReply(mapOf("p_id" to clean))
            }.mapCatching { dto ->
                dto?.id?.isNotBlank() == true
            }
        }


    // -------------------------------------------------------------- plumbing

    /** Unwraps a list response, mapping HTTP/transport failures to [PortalError]. */
    private suspend fun <T> callList(block: suspend () -> Response<List<T>>): Result<List<T>> =
        runCatching {
            val response = block()
            if (!response.isSuccessful) throw httpError(response.code(), response)
            response.body().orEmpty()
        }.recoverCatching { throw it.toPortalError() }

    /** Unwraps a single-object or scalar response, treating an empty body as missing. */
    private suspend fun <T : Any> callOne(block: suspend () -> Response<T?>): Result<T> =
        runCatching {
            val response = block()
            if (!response.isSuccessful) throw httpError(response.code(), response)
            response.body() ?: throw PortalError.NotFound
        }.recoverCatching { throw it.toPortalError() }

    /** Same as [callList] but also parses `Content-Range` into [Page.total]. */
    private suspend fun <T> callPage(block: suspend () -> Response<List<T>>): Result<Page<T>> =
        runCatching {
            val response = block()
            if (!response.isSuccessful) throw httpError(response.code(), response)
            val body = response.body().orEmpty()
            Page(
                items = body,
                total = parseContentRangeTotal(response.headers()["Content-Range"]),
                offset = 0,
                limit = body.size
            )
        }.recoverCatching { throw it.toPortalError() }

    private fun httpError(code: Int, response: Response<*>): PortalError {
        val raw = response.errorBody()?.string().orEmpty()
        val body = runCatching {
            PortalConfig.moshi.adapter(Map::class.java).fromJson(raw)
        }.getOrNull()
        val message = (body?.get("message") as? String)?.takeIf { it.isNotBlank() }
            ?: (body?.get("error_description") as? String)
        val bodyCode = body?.get("code") as? String
        return when {
            code == 404 || raw.contains("PGRST205") ->
                PortalError.SchemaMissing("ডেটাবেজ টেবিল পাওয়া যায়নি। অনুগ্রহ করে সার্ভার কনফিগারেশন যাচাই করুন।")
            raw.contains("PGRST204") || raw.contains("42703") ->
                PortalError.SchemaMissing("ডেটাবেজ আপডেট প্রয়োজন।")
            isSignInRefusal(code, bodyCode, message) -> PortalError.SignedOut()
            else -> PortalError.Http(code, message?.takeIf { it.isNotBlank() } ?: "সার্ভার ত্রুটি ($code)")
        }
    }

    /**
     * True when the database refused the call because it saw no session.
     *
     * The auth-gated RPCs raise `42501` (`insufficient_privilege`) — migration
     * 026 does, and PostgREST may render that as a 401 or a 403 depending on its
     * version — so the body's own code and wording are matched as well as the
     * status. That way a signed-in reader is told their session needs renewing
     * whichever shape the refusal arrives in, and never sees the English
     * sentence the function raised.
     */
    internal fun isSignInRefusal(code: Int, bodyCode: String?, message: String?): Boolean =
        bodyCode == "42501" ||
            code == 401 ||
            (code == 403 && message?.contains("signed-in readers", ignoreCase = true) == true)

    /** Example header "0-19/50" yields 50; "0-19/star" or malformed yields null. */
    internal fun parseContentRangeTotal(header: String?): Int? {
        if (header.isNullOrBlank()) return null
        val total = header.substringAfterLast('/', "").trim()
        return total.toIntOrNull()
    }

    /**
     * Percent-encode a value that is interpolated into a PostgREST filter.
     * Commas, parentheses and asterisks are structural in `or=`/`ilike`, so they
     * must never arrive unescaped from user input or a Bengali slug.
     */
    private fun escapeFilterValue(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    /**
     * PostgREST array literal for `cs.` / `ov.` filters, e.g. `{"a","b c"}`.
     * Braces, quotes and commas are structural and stay raw; the values are
     * percent-encoded because the query parameter is sent `encoded = true`.
     */
    private fun encodeArrayLiteral(values: Collection<String>): String =
        values.distinct().joinToString(",", prefix = "{", postfix = "}") { value ->
            "\"" + escapeFilterValue(value.replace("\\", "\\\\").replace("\"", "\\\"")) + "\""
        }

    private suspend fun <T> cached(
        key: String,
        store: MutableMap<String, CacheEntry<T>>,
        ttlMillis: Long,
        forceRefresh: Boolean,
        fetch: suspend () -> T
    ): Result<T> {
        if (!forceRefresh) {
            val hit = cacheMutex.withLock { store[key]?.takeIf { it.isFresh(ttlMillis) } }
            if (hit != null) return Result.success(hit.value)
        }
        return runCatching { fetch() }
            .onSuccess { value ->
                cacheMutex.withLock { store[key] = CacheEntry(value, System.currentTimeMillis()) }
            }
            .recoverCatching { error ->
                val stale = cacheMutex.withLock { store[key]?.value }
                if (stale != null) return@recoverCatching stale
                throw error.toPortalError()
            }
    }

    private inline fun <T, R> Page<T>.mapItems(transform: (T) -> R): Page<R> = Page(
        items = items.map(transform),
        total = total,
        offset = offset,
        limit = limit
    )
}
