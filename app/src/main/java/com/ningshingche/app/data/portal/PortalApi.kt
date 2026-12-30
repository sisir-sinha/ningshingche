package com.ningshingche.app.data.portal

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * PostgREST surface used by the public reader.
 *
 * Notes on the query parameters
 * -----------------------------
 * - `select` projects columns. The reader never pulls `content` into a list; it
 *   is requested only for the single-article call, which keeps feed responses at
 *   roughly 2 KB per row instead of 20 KB.
 * - Filters use PostgREST's `column=operator.value` syntax. `ilike` and `or`
 *   carry `*`, `(`, `)` and `,` characters, so those parameters are annotated
 *   `encoded = true` and are pre-encoded by [PortalRepository.filters] helpers
 *   where needed.
 * - `limit`/`offset` drive paging; the exact total comes back in the
 *   `Content-Range` response header when `Prefer: count=exact` is sent.
 * - `nullslast` keeps rows without a published date at the end rather than the
 *   top of a descending feed.
 */
interface PortalApi {

    companion object {
        /** Feed/list projection — deliberately excludes `content`. */
        const val BLOG_LIST_COLUMNS =
            "id,title,sub_title,slug,image,category_id,category_title,category_slug," +
                "author_id,author_name,author_image,tags,status,is_slider,is_feature," +
                "is_special_article,views_count,reading_time_minutes,published_date,created_at"

        /** Single-article projection — adds the body and related media. */
        const val BLOG_DETAIL_COLUMNS =
            "$BLOG_LIST_COLUMNS,content,seo_title,seo_description,video_link,pdf_book_link"

        const val CATEGORY_COLUMNS = "id,title,sub_title,slug,icon_name"
        const val TAG_COUNT_COLUMNS = "tag_key,tag,issue_year,is_issue,total,published,spellings"
        const val FACET_COLUMNS = "id,category_id,category_slug,author_id,tags,published_date,created_at,views_count"
        const val AUTHOR_COLUMNS = "id,title,image,designation,description,is_verified,location"
        const val GALLERY_COLUMNS = "id,title,description,image,category,created_at"
        const val PDF_COLUMNS =
            "id,title,image,book_published_date,link,file_provider,author_or_editor," +
                "edition,category,page_count,file_size_mb,description"
        const val VIDEO_COLUMNS = "id,title,video_link,platform,description,thumbnail_url,created_at"
        const val MUSIC_COLUMNS =
            "id,title,artist,album,genre,description,thumbnail_url,audio_url," +
                "file_provider,file_storage_path,duration_seconds,file_size_mb,sort_order,created_at"
        const val MUSIC_COLUMNS_WITH_LYRICS = "$MUSIC_COLUMNS,lyrics"
        const val MUSIC_COLUMNS_WITH_VIDEO = "$MUSIC_COLUMNS_WITH_LYRICS,video_link"
        const val MUSIC_COLUMNS_WITH_META =
            "$MUSIC_COLUMNS_WITH_VIDEO,artist_image,artist_description,album_image,album_description"
        const val MUSIC_COLUMNS_WITH_LOVE = "$MUSIC_COLUMNS_WITH_META,love_count"
        /** Love count plus the uploader and the public play count (migrations 024-025). */
        const val MUSIC_COLUMNS_WITH_VIEWS =
            "$MUSIC_COLUMNS_WITH_LOVE,user_id,uploader_name,views_count"
        const val COMMENT_COLUMNS = "id,blog_id,blog_title,name,address,content,status,created_at,avatar_url,user_id,updated_at"
        const val COMMENT_COLUMNS_WITHOUT_AVATAR = "id,blog_id,blog_title,name,address,content,status,created_at"
        const val SETTINGS_COLUMNS =
            "id,site_title,site_description,logo_url,contact_email,contact_phone," +
                "facebook_url,youtube_url,instagram_url,hero_slider_enabled," +
                "featured_articles_enabled,special_articles_enabled,allow_comments," +
                "allow_user_submissions"

        const val FEED_ORDER = "published_date.desc.nullslast,created_at.desc"
    }

    // ------------------------------------------------------------------ blogs

    @Headers("Prefer: count=exact")
    @GET("blogs")
    suspend fun blogs(
        @Query("select") select: String = BLOG_LIST_COLUMNS,
        @Query("id") id: String? = null,
        @Query("slug", encoded = true) slug: String? = null,
        @Query("status") status: String? = null,
        @Query("category_id") categoryId: String? = null,
        @Query("author_id") authorId: String? = null,
        @Query("is_slider") isSlider: String? = null,
        @Query("is_feature") isFeature: String? = null,
        @Query("is_special_article") isSpecialArticle: String? = null,
        @Query("title", encoded = true) title: String? = null,
        @Query("or", encoded = true) or: String? = null,
        /** Nested conditions for a multi-word search — see `SearchQuery`. */
        @Query("and", encoded = true) and: String? = null,
        /** `ov.{…}` / `cs.{…}` against the raw `tags` column (exact spellings). */
        @Query("tags", encoded = true) tags: String? = null,
        /** `cs.{…}` against the generated `tag_keys` column (migration 013). */
        @Query("tag_keys", encoded = true) tagKeys: String? = null,
        @Query("order") order: String? = FEED_ORDER,
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<BlogDto>>


    // ------------------------------------------------------------------- tags

    /**
     * Aggregated tag counts (migration 013 view). Returns 404 / PGRST205 on a
     * database that has not run the migration — callers must fall back to
     * scanning `blogs.tags` client-side.
     */
    @GET("blog_tag_counts")
    suspend fun tagCounts(
        @Query("select") select: String = TAG_COUNT_COLUMNS,
        @Query("order") order: String = "issue_year.desc.nullslast,total.desc",
        @Query("limit") limit: Int? = 200
    ): Response<List<TagCountDto>>

    // ------------------------------------------------------------- public page

    /**
     * Everything a public user page shows, in one request (migration 024 RPC).
     * `profiles` and `submitted_blogs` are both select-own, so the page cannot
     * be assembled from the tables themselves.
     */
    @POST("rpc/public_profile")
    suspend fun publicProfile(
        @Body body: Map<String, String>
    ): Response<PublicProfileDto?>

    /**
     * One page of one public-profile list (migration 033 RPC): five items at a
     * time, with the total for that kind. `kind = "counts"` asks for the four
     * totals alone, which is how the page labels its tabs before it has loaded
     * anything.
     */
    @POST("rpc/profile_items")
    suspend fun profileItems(
        @Body body: Map<String, String>
    ): Response<ProfileItemsDto?>

    // ------------------------------------------------------------------ views

    /**
     * Records one visit of an article, a song or a forum thread, and answers with
     * the item's new public total (migration 036 RPC, which is 025's `record_content_view`
     * with the visit rule and the listening time added).
     *
     * One view per viewer per visit: the same reader re-opening the item inside
     * thirty minutes adds nothing, and outside it counts once. Safe for guests —
     * the function identifies them by a device-derived pseudonym — and it records
     * whether the visitor was registered or anonymous either way.
     *
     * For a song, `p_seconds` is how much was *heard* since the last report, and
     * the database counts the play only once enough of the track has been
     * listened to. Everything else sends no seconds.
     */
    @POST("rpc/content_view_record")
    suspend fun contentViewRecord(
        @Body body: Map<String, String>
    ): Response<Long?>

    /** The reader's own article/song view totals (migration 025 RPC). */
    @POST("rpc/user_view_totals")
    suspend fun viewTotals(
        @Body body: Map<String, String>
    ): Response<ViewTotalsDto?>

    /** One row per day for the last `p_days` days, empty days included. */
    @POST("rpc/user_view_series")
    suspend fun viewSeries(
        @Body body: Map<String, String>
    ): Response<List<ViewDayDto>>

    // ---------------------------------------------------------- contributors

    /**
     * The monthly contributor board (migration 026 RPC). Signed-in readers only:
     * the function is granted to `authenticated` alone, so a guest gets 401/403
     * rather than an empty board.
     */
    @POST("rpc/contributor_leaderboard")
    suspend fun contributorLeaderboard(
        @Body body: Map<String, String>
    ): Response<ContributorBoardDto?>

    /** The reader's own points, this month and lifetime (migration 026 RPC). */
    @POST("rpc/contributor_points")
    suspend fun contributorPoints(
        @Body body: Map<String, String>
    ): Response<ContributorScoreDto?>

    /**
     * Reports seconds spent in the app (migration 026 RPC), answering with the
     * reader's total for today. Signed-in only; a guest is refused.
     */
    @POST("rpc/record_app_time")
    suspend fun recordAppTime(
        @Body body: Map<String, String>
    ): Response<Int?>

    // ---------------------------------------------------------------- forum
    //
    // Five reads are open to a guest; the two writes are granted to
    // `authenticated` alone and raise 42501 without a session, which the
    // transport already recognises as PortalError.SignedOut.

    /** The forum home: rooms, latest activity, totals (migration 029 RPC). */
    @POST("rpc/forum_overview")
    suspend fun forumOverview(
        @Body body: Map<String, String>
    ): Response<ForumOverviewDto?>

    /** One room's threads. Null when the slug is not a room. */
    @POST("rpc/forum_category")
    suspend fun forumCategory(
        @Body body: Map<String, String>
    ): Response<ForumCategoryPageDto?>

    /** Titles and bodies, newest activity first. A `%` here is a character. */
    @POST("rpc/forum_search")
    suspend fun forumSearch(
        @Body body: Map<String, String>
    ): Response<ForumSearchDto?>

    /**
     * One discussion with its answers (migration 030 rewrote it).
     *
     * `p_count_view` bumps the view count; `p_device_id` only matters for a
     * guest, and only so the answers can come back with the reaction *they*
     * already made.
     */
    @POST("rpc/forum_discussion")
    suspend fun forumDiscussion(
        @Body body: Map<String, String>
    ): Response<ForumThreadDto?>

    /** A new thread. Signed in only; answers with the thread it created. */
    @POST("rpc/forum_create_discussion")
    suspend fun forumCreateDiscussion(
        @Body body: Map<String, String>
    ): Response<ForumThreadDto?>

    /** A reply — or an answer to an answer. Signed in only. */
    @POST("rpc/forum_reply")
    suspend fun forumReply(
        @Body body: Map<String, String>
    ): Response<ForumReplyDto?>

    /**
     * Change one of the reader's own answers (migration 034). The database decides
     * who the author is; the app only ever sends the id and the new body.
     */
    @POST("rpc/forum_edit_reply")
    suspend fun forumEditReply(
        @Body body: Map<String, String>
    ): Response<ForumReplyDto?>

    /**
     * Take one of the reader's own answers out of the thread. The answer is
     * removed rather than deleted, and answers written under it are folded onto the
     * answer it answered, which is what the response says happened.
     */
    @POST("rpc/forum_delete_reply")
    suspend fun forumDeleteReply(
        @Body body: Map<String, String>
    ): Response<ForumReplyDeletionDto?>

    /** Like, dislike or agree with one answer; the same tap takes it back. */
    @POST("rpc/forum_react")
    suspend fun forumReact(
        @Body body: Map<String, String>
    ): Response<ForumReactionDto?>

    // ------------------------------------------------------- content safety
    //
    // Play's UGC policy: the app has to be able to report a piece of content and
    // block a person. Reporting is open to guests (a guest can read the forum), so
    // it carries a device id instead of a session; blocking is a signed-in action.

    /** Files one report (migration 040). Answers true even for a duplicate. */
    @POST("rpc/report_content")
    suspend fun reportContent(
        @Body body: Map<String, String>
    ): Response<Boolean?>

    /** Blocks one author, privately and one-directionally (migration 040). */
    @POST("rpc/block_user")
    suspend fun blockUser(
        @Body body: Map<String, String>
    ): Response<Boolean?>

    @POST("rpc/unblock_user")
    suspend fun unblockUser(
        @Body body: Map<String, String>
    ): Response<Boolean?>

    /** Every author this reader has blocked, for the app to hide their answers. */
    @POST("rpc/my_blocked_users")
    suspend fun myBlockedUsers(
        @Body body: Map<String, String> = emptyMap()
    ): Response<List<String>?>

    /** One reader's forum work — their dashboard card and their public page. */
    @POST("rpc/forum_activity")
    suspend fun forumActivity(
        @Body body: Map<String, String>
    ): Response<ForumActivityDto?>

    /** Published article count per annual issue (migration 013 RPC). */
    @POST("rpc/blog_issue_years")
    suspend fun issueYears(
        @Body body: Map<String, String> = emptyMap()
    ): Response<List<IssueYearDto>>

    /**
     * Lightweight facet projection (no titles, no bodies — ~100 bytes per row)
     * used to count published articles per category, author, tag and issue
     * client-side. Also the fallback for tag statistics when the migration 013
     * endpoints are unavailable.
     */
    @GET("blogs")
    suspend fun blogFacets(
        @Query("select") select: String = FACET_COLUMNS,
        @Query("status") status: String = "eq.Publish",
        @Query("limit") limit: Int = 1000,
        @Query("offset") offset: Int = 0,
        @Query("order") order: String? = null
    ): Response<List<BlogFacetDto>>

    // ------------------------------------------------------------- categories

    @GET("categories")
    suspend fun categories(
        @Query("select") select: String = CATEGORY_COLUMNS,
        @Query("order") order: String = "title.asc",
        @Query("limit") limit: Int? = null
    ): Response<List<CategoryDto>>

    @GET("categories")
    suspend fun categoryBySlug(
        @Query("select") select: String = CATEGORY_COLUMNS,
        @Query("slug", encoded = true) slug: String,
        @Query("limit") limit: Int = 1
    ): Response<List<CategoryDto>>

    // ---------------------------------------------------------------- authors

    @GET("authors")
    suspend fun authors(
        @Query("select") select: String = AUTHOR_COLUMNS,
        @Query("order") order: String = "title.asc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<AuthorDto>>

    @GET("authors")
    suspend fun authorById(
        @Query("select") select: String = AUTHOR_COLUMNS,
        @Query("id") id: String,
        @Query("limit") limit: Int = 1
    ): Response<List<AuthorDto>>

    // -------------------------------------------------------------- galleries

    @Headers("Prefer: count=exact")
    @GET("galleries")
    suspend fun galleries(
        @Query("select") select: String = GALLERY_COLUMNS,
        @Query("category", encoded = true) category: String? = null,
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<GalleryDto>>

    // -------------------------------------------------------------- pdf books

    @GET("pdf_books")
    suspend fun pdfBooks(
        @Query("select") select: String = PDF_COLUMNS,
        @Query("order") order: String = "book_published_date.desc.nullslast,created_at.desc",
        @Query("limit") limit: Int? = null
    ): Response<List<PdfBookDto>>

    // ----------------------------------------------------------------- videos

    @GET("videos")
    suspend fun videos(
        @Query("select") select: String = VIDEO_COLUMNS,
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int? = null,
        @Header("Cache-Control") cacheControl: String? = null
    ): Response<List<VideoDto>>

    // ------------------------------------------------------------------ music

    @GET("music_tracks")
    suspend fun musicTracks(
        @Query("select") select: String = MUSIC_COLUMNS,
        @Query("status") status: String = "eq.Published",
        @Query("order") order: String = "sort_order.asc,created_at.desc,id.asc",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null,
        @Query("or", encoded = true) or: String? = null,
        @Query("and", encoded = true) and: String? = null,
        @Header("Cache-Control") cacheControl: String? = null
    ): Response<List<MusicDto>>

    /** Ranked discovery (migration 054); the same seed and snapshot page one shuffle.
     * Retrofit rejects a JVM wildcard in a @Body type, so suppress Kotlin's
     * default Map value wildcard or the call fails before it reaches the server.
     */
    @POST("rpc/music_discovery")
    suspend fun musicDiscovery(@Body body: Map<String, @JvmSuppressWildcards Any>): Response<List<MusicDto>>

    // --------------------------------------------------------------- comments

    @GET("comments")
    suspend fun comments(
        @Query("select") select: String = COMMENT_COLUMNS,
        @Query("blog_id") blogId: String? = null,
        @Query("status") status: String? = null,
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int? = null
    ): Response<List<CommentDto>>

    /**
     * Signed-in comment submission. The reader must match user_id; migration
     * 070 publishes new article comments immediately and leaves old rows alone.
     */
    // Asking for a representation triggers the SELECT policy and rejects the insert.
    @Headers("Prefer: return=minimal")
    @POST("comments")
    suspend fun postComment(
        @Body comment: NewCommentDto,
        @Header(COMMENT_USER_HEADER) expectedUserId: String
    ): Response<Unit>

    /** Remove one of the signed-in reader's own comments (migration 056). */
    @POST("rpc/delete_my_article_comment")
    suspend fun deleteArticleComment(
        @Body body: Map<String, String>
    ): Response<ArticleCommentDeletionDto?>

    // --------------------------------------------------------------- settings

    @GET("settings")
    suspend fun settings(
        @Query("select") select: String = SETTINGS_COLUMNS,
        @Query("id") id: String = "eq.site_settings",
        @Query("limit") limit: Int = 1
    ): Response<List<SettingsDto>>
}
