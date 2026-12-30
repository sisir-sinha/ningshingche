package com.ningshingche.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.ningshingche.app.data.portal.ForumActivityAnswer
import com.ningshingche.app.data.portal.ForumActivityThread
import com.ningshingche.app.data.portal.MusicTrack
import com.ningshingche.app.data.portal.Paged
import com.ningshingche.app.data.portal.ProfileItem
import com.ningshingche.app.data.portal.ProfileTotals
import com.ningshingche.app.data.portal.forumBodyText
import com.ningshingche.app.data.portal.PortalError
import com.ningshingche.app.data.portal.PublicArticle
import com.ningshingche.app.data.portal.PublicProfile
import com.ningshingche.app.ui.components.ContentReportDialog
import com.ningshingche.app.ui.components.FollowButton
import androidx.compose.material3.OutlinedButton
import com.ningshingche.app.ui.components.LocalMusicController
import com.ningshingche.app.ui.components.PortalAsyncImage
import com.ningshingche.app.ui.editorial.EditorialImage
import com.ningshingche.app.ui.editorial.EditorialShape
import com.ningshingche.app.ui.editorial.EditorialSpace
import com.ningshingche.app.ui.editorial.EmptyState
import com.ningshingche.app.ui.editorial.ErrorState
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.formatBengaliDate
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

/**
 * A registered reader's public page.
 *
 * Everything published by one user — the songs they uploaded and the articles
 * their submissions were turned into — with the totals the database keeps, led
 * by who they are: name, then what they do, then where they are. Those three
 * lines come from `profiles` and are simply absent when the reader has not
 * filled them in; nothing here invents a designation or an address.
 *
 * The two lists are tabs rather than one long column, each ordered most-read
 * first, and every row carries its published date. Reached by tapping a name on
 * a song, a contributor card or an author byline, and readable by anyone — a
 * guest included — because the data comes from the `public_profile` RPC
 * (migration 024, extended by 028), which never returns contact details.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicProfileScreen(
    userId: String,
    loadProfile: suspend (String) -> Result<PublicProfile>,
    // The lists are their own calls now, and they are paged: five rows to a page,
    // and a page only when the reader asks for one. The identity card and the
    // statistics above them come from `public_profile`; a list that fails is only
    // ever "this tab could not be read".
    loadTotals: suspend (String) -> Result<ProfileTotals> = { Result.failure(PortalError.NotFound) },
    loadPage: suspend (String, String, Int) -> Result<Paged<ProfileItem>> = { _, _, _ ->
        Result.failure(PortalError.NotFound)
    },
    onBackClick: () -> Unit,
    onArticleClick: (String) -> Unit,
    onDiscussionClick: (String) -> Unit = {},
    reportUser: (suspend (String, String, String) -> Result<Boolean>)? = null,
    blockUser: (suspend (String) -> Result<Boolean>)? = null,
    /** This reader is followed by the viewer (063); null toggle hides it. */
    following: Boolean = false,
    onToggleFollow: (() -> Unit)? = null,
    loadFollowerCount: suspend (String) -> Result<Int> = { Result.failure(PortalError.NotFound) }
) {
    var showReport by remember(userId) { mutableStateOf(false) }
    var profile by remember(userId) { mutableStateOf<PublicProfile?>(null) }
    var error by remember(userId) { mutableStateOf<String?>(null) }
    var loading by remember(userId) { mutableStateOf(true) }
    // Bumped by Retry so the effects below run again for the same user id.
    var reloadToken by remember(userId) { mutableIntStateOf(0) }
    var selectedTab by remember(userId) { mutableIntStateOf(0) }
    // The আলোচনা tab's own filter: this reader's আলোচনা, or their উত্তর.
    var forumTab by remember(userId) { mutableIntStateOf(0) }
    val player = LocalMusicController.current

    var totals by remember(userId) { mutableStateOf(ProfileTotals()) }
    var followerCount by remember(userId) { mutableStateOf<Int?>(null) }
    // The counter answers the tap at once, ahead of the database echo:
    // following adds one, unfollowing takes one away, never below zero.
    val toggleFollowNow: (() -> Unit)? = onToggleFollow?.let { toggle ->
        {
            val wasFollowing = following
            toggle()
            followerCount = followerCount?.let {
                (it + if (wasFollowing) -1 else 1).coerceAtLeast(0)
            }
        }
    }
    // One page per kind, kept apart so switching tabs does not throw away a page
    // the reader has already paid for.
    var pages by remember(userId) { mutableStateOf(mapOf<String, Paged<ProfileItem>>()) }
    var listError by remember(userId) { mutableStateOf<String?>(null) }
    var listLoading by remember(userId) { mutableStateOf(false) }
    var loadingMore by remember(userId) { mutableStateOf(false) }

    LaunchedEffect(userId, reloadToken) {
        loading = true
        error = null
        loadProfile(userId)
            .onSuccess { profile = it }
            .onFailure { error = it.message ?: tNow("প্রোফাইল লোড হয়নি।") }
        loadFollowerCount(userId).onSuccess { followerCount = it }
        loading = false
    }

    LaunchedEffect(userId, reloadToken) {
        totals = loadTotals(userId).getOrElse { ProfileTotals() }
    }

    // The four totals the tabs are labelled with, in the database's words. An
    // old database without the paging function falls back to what the profile
    // itself carried, so a tab still shows a number.
    val loaded = profile
    val shownTotals = if (totals.articles + totals.songs + totals.threads + totals.answers > 0) {
        totals
    } else {
        ProfileTotals(
            articles = loaded?.articles.orEmpty().size,
            songs = loaded?.songs.orEmpty().size,
            threads = totals.threads,
            answers = totals.answers
        )
    }

    val kind = when (selectedTab) {
        0 -> ProfileTotals.ARTICLES
        1 -> ProfileTotals.SONGS
        else -> if (forumTab == 0) ProfileTotals.THREADS else ProfileTotals.ANSWERS
    }
    val page = pages[kind] ?: Paged(emptyList(), 0)

    // Five rows, once per kind: the page a tab shows first. The guard keeps a
    // kind that already has rows from asking again on every redraw.
    LaunchedEffect(userId, kind, reloadToken) {
        val already = pages[kind]?.items.orEmpty()
        if (already.isNotEmpty() && reloadToken == 0) return@LaunchedEffect
        listLoading = true
        listError = null
        loadPage(userId, kind, 0)
            .onSuccess { loadedPage -> pages = pages + (kind to loadedPage) }
            .onFailure { listError = profileListMessage(it) }
        listLoading = false
    }

    // The next five. The offset is how many rows the screen already holds, so the
    // database sends rows the reader has not read — never the same page twice.
    val scope = rememberCoroutineScope()
    val loadMore: () -> Unit = {
        val current = pages[kind] ?: Paged(emptyList(), 0)
        if (!loadingMore && current.hasMore) {
            loadingMore = true
            listError = null
            scope.launch {
                loadPage(userId, kind, current.loaded)
                    .onSuccess { next ->
                        val held = pages[kind] ?: current
                        pages = pages + (kind to held.copy(
                            items = held.items + next.items,
                            total = next.total,
                            offset = held.offset
                        ))
                    }
                    .onFailure { listError = profileListMessage(it) }
                loadingMore = false
            }
        }
    }

    if (showReport && reportUser != null) {
        ContentReportDialog(
            title = t("ব্যবহারকারী রিপোর্ট করুন"),
            onReport = { reason -> reportUser(userId, reason, "") },
            onReportWithNote = { reason, note -> reportUser(userId, reason, note) },
            onBlock = if (blockUser != null) { { blockUser(userId) } } else null,
            onDismiss = { showReport = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = profile?.name ?: tNow("ব্যবহারকারীর পাতা"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(17),
                        lineHeight = leading(17),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick, modifier = Modifier.testTag("public_profile_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tNow("পেছনে"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                loading && profile == null -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                profile == null -> ErrorState(
                    message = error ?: tNow("এই ব্যবহারকারীর পাতা পাওয়া যায়নি।"),
                    onRetry = {
                        error = null
                        loading = true
                        reloadToken += 1
                    }
                )

                else -> {
                    val person = profile ?: return@Box
                    // Three tabs, each with the database's own count. An empty tab
                    // is still a tab: hiding it would leave the reader wondering
                    // whether the list exists at all.
                    val tabs = listOf(
                        tNow("প্রবন্ধ") to shownTotals.articles,
                        tNow("গান") to shownTotals.songs,
                        tNow("আলোচনা") to (shownTotals.threads + shownTotals.answers)
                    )
                    val activeTab = selectedTab.coerceIn(0, tabs.lastIndex)
                    val listState = rememberLazyListState()

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            // Swipe sideways to move between tabs, the way a
                            // pager would — but the one column (header, stats,
                            // rows) stays a single scroll surface, so a swipe
                            // only turns the tab and returns to its top.
                            .pointerInput(userId, activeTab, tabs.size, listState) {
                                var dragTotal = 0f
                                val threshold = 88.dp.toPx()
                                detectHorizontalDragGestures(
                                    onDragStart = { dragTotal = 0f },
                                    onDragCancel = { dragTotal = 0f },
                                    onDragEnd = {
                                        val target = when {
                                            dragTotal <= -threshold -> activeTab + 1
                                            dragTotal >= threshold -> activeTab - 1
                                            else -> activeTab
                                        }.coerceIn(0, tabs.lastIndex)
                                        dragTotal = 0f
                                        if (target != activeTab) {
                                            selectedTab = target
                                            scope.launch { listState.animateScrollToItem(0) }
                                        }
                                    },
                                    onHorizontalDrag = { _, dragAmount ->
                                        dragTotal += dragAmount
                                    }
                                )
                            }
                            .testTag("public_profile_${person.id}"),
                        // The top inset keeps the identity card clear of the app
                        // bar, whose back arrow stays put while this scrolls.
                        contentPadding = PaddingValues(top = EditorialSpace.sm, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(EditorialSpace.sm)
                    ) {
                        item {
                            ProfileHeader(
                                person,
                                following = following,
                                onToggleFollow = toggleFollowNow,
                                onReport = if (reportUser != null) ({ showReport = true }) else null,
                                followerCount = followerCount
                            )
                        }

                        item { ProfileStatistics(person) }

                        item {
                            TabRow(
                                selectedTabIndex = activeTab,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("public_profile_tabs")
                            ) {
                                tabs.forEachIndexed { index, (label, count) ->
                                    Tab(
                                        selected = index == activeTab,
                                        onClick = { selectedTab = index },
                                        text = {
                                            Text(
                                                text = "$label (${toBengaliNumeral(count)})",
                                                fontFamily = LocalAppFont.current,
                                                fontWeight = if (index == activeTab) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                                fontSize = textSize(14),
                                                lineHeight = leading(14),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("public_profile_tab_$index")
                                    )
                                }
                            }
                        }

                        // Inside আলোচনা: this reader's discussions, and the answers
                        // they wrote. Two filters, and the one that is picked is
                        // the list below — not a second copy of the same numbers.
                        if (activeTab == 2) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = EditorialSpace.gutter),
                                    horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
                                ) {
                                    ProfileForumChip(
                                        label = tNow("আলোচনা"),
                                        count = shownTotals.threads,
                                        selected = forumTab == 0,
                                        onClick = { forumTab = 0 },
                                        testTag = "public_profile_forum_threads"
                                    )
                                    ProfileForumChip(
                                        label = tNow("উত্তর"),
                                        count = shownTotals.answers,
                                        selected = forumTab == 1,
                                        onClick = { forumTab = 1 },
                                        testTag = "public_profile_forum_answers"
                                    )
                                }
                            }
                        }

                        val rows = page.items
                        when {
                            listError != null && rows.isEmpty() -> item {
                                ErrorState(
                                    message = listError.orEmpty(),
                                    onRetry = {
                                        pages = pages - kind
                                        reloadToken += 1
                                    },
                                    modifier = Modifier.testTag("public_profile_list_error")
                                )
                            }

                            listLoading && rows.isEmpty() -> item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(EditorialSpace.lg),
                                    contentAlignment = Alignment.Center
                                ) { CircularProgressIndicator(modifier = Modifier.size(22.dp)) }
                            }

                            rows.isEmpty() -> item {
                                EmptyState(
                                    message = when (kind) {
                                        ProfileTotals.ARTICLES -> tNow("এই ব্যবহারকারীর এখনো কোনো প্রকাশিত প্রবন্ধ নেই।")
                                        ProfileTotals.SONGS -> tNow("এই ব্যবহারকারীর এখনো কোনো গান প্রকাশিত হয়নি।")
                                        ProfileTotals.THREADS -> tNow("এই ব্যবহারকারী এখনো কোনো আলোচনা শুরু করেননি।")
                                        else -> tNow("এই ব্যবহারকারী এখনো কোনো উত্তর লেখেননি।")
                                    },
                                    modifier = Modifier
                                        .padding(EditorialSpace.lg)
                                        .testTag("public_profile_list_empty")
                                )
                            }
                        }

                        items(rows, key = { it.key }) { row ->
                            when (row) {
                                is ProfileItem.Article -> PublicArticleCard(row.article) {
                                    onArticleClick(row.article.id)
                                }

                                is ProfileItem.Song -> PublicSongCard(row.song) {
                                    // The whole list becomes the queue, in the order
                                    // the reader is looking at.
                                    player.play(
                                        row.song,
                                        rows.filterIsInstance<ProfileItem.Song>().map { it.song },
                                        expand = true
                                    )
                                }

                                is ProfileItem.Thread -> ProfileThreadRow(row.thread) {
                                    onDiscussionClick(row.thread.id)
                                }

                                is ProfileItem.Answer -> ProfileAnswerRow(row.answer) {
                                    onDiscussionClick(row.answer.discussionId)
                                }
                            }
                        }

                        // Five at a time, and the rest behind this button: the
                        // owner's rule. It is never a page of its own — the rows
                        // already on screen stay, and the next five are added.
                        if (page.hasMore) {
                            item {
                                TextButton(
                                    onClick = loadMore,
                                    enabled = !loadingMore,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("public_profile_more")
                                ) {
                                    if (loadingMore) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            text = tNow("আরও দেখুন ({1})", toBengaliNumeral(page.total - page.loaded)),
                                            fontFamily = LocalAppFont.current,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = textSize(13),
                                            lineHeight = leading(13),
                                            color = LocalEditorialTokens.current.accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// The forum rows
//
// A reader's আলোচনা and উত্তর on their public page. Both are a card with the
// subject at the top, the words under it, and a footer: the reactions as icons
// with their counts, and the date **at the right-hand edge** — the owner's rule
// for this page, and the same one the forum's own cards follow.
// ---------------------------------------------------------------------------

@Composable
private fun ProfileThreadRow(thread: ForumActivityThread, onClick: () -> Unit) {
    val tokens = LocalEditorialTokens.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(EditorialShape.card),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .clickable(onClick = onClick)
            .testTag("public_profile_thread_${thread.id}")
    ) {
        Column(
            modifier = Modifier.padding(EditorialSpace.md),
            verticalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = thread.categoryTitle,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(11),
                    lineHeight = leading(11),
                    color = tokens.accent,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatBengaliDate(thread.createdAt),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(11),
                    lineHeight = leading(11),
                    color = tokens.inkMuted,
                    maxLines = 1,
                    modifier = Modifier.testTag("public_profile_thread_date_${thread.id}")
                )
            }
            Text(
                text = thread.title,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(15.5),
                lineHeight = leading(15.5),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // The excerpt folds on the same hundred characters a forum card does,
            // so a profile is not the one place that shows a wall of text.
            val words = profileExcerpt(thread.excerpt)
            if (words.isNotBlank()) {
                Text(
                    text = words,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12.5),
                    lineHeight = textSize(17),
                    color = tokens.inkMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ProfileForumCounters(views = thread.views, replies = thread.replies, answered = thread.replies > 0)
        }
    }
}

@Composable
private fun ProfileAnswerRow(answer: ForumActivityAnswer, onClick: () -> Unit) {
    val tokens = LocalEditorialTokens.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(EditorialShape.card),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .clickable(onClick = onClick)
            .testTag("public_profile_answer_${answer.id}")
    ) {
        Column(
            modifier = Modifier.padding(EditorialSpace.md),
            verticalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = answer.discussionTitle,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    color = tokens.accent,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatBengaliDate(answer.createdAt),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(11),
                    lineHeight = leading(11),
                    color = tokens.inkMuted,
                    maxLines = 1,
                    modifier = Modifier.testTag("public_profile_answer_date_${answer.id}")
                )
            }
            val words = profileExcerpt(answer.excerpt)
            Text(
                text = words,
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12.5),
                lineHeight = textSize(17),
                color = tokens.inkMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            // The reactions as icons, never as a row of words with numbers after
            // them: the owner has already made the forum's own row icons, and a
            // profile that spelled them out was the last place that did.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
            ) {
                ProfileReactionCount(Icons.Default.ThumbUp, t("লাইক"), answer.likes, "public_profile_answer_likes_${answer.id}")
                ProfileReactionCount(Icons.Default.CheckCircle, t("একমত"), answer.agrees, "public_profile_answer_agrees_${answer.id}")
                ProfileReactionCount(Icons.Default.ThumbDown, t("অপছন্দ"), answer.dislikes, "public_profile_answer_dislikes_${answer.id}")
            }
        }
    }
}

/** One reaction: an icon and its count. No words, no button — a profile is a read. */
@Composable
private fun ProfileReactionCount(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    testTag: String
) {
    val tokens = LocalEditorialTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tokens.inkMuted,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = toBengaliNumeral(count),
            fontFamily = LocalAppFont.current,
            fontSize = textSize(11.5),
            lineHeight = leading(11.5),
            color = tokens.inkMuted
        )
    }
}

/** Views, then answers — the same two counters a forum card carries. */
@Composable
private fun ProfileForumCounters(views: Long, replies: Int, answered: Boolean) {
    val tokens = LocalEditorialTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Visibility,
                contentDescription = t("ভিউ"),
                tint = tokens.inkMuted,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = toBengaliNumeral(views),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(11.5),
                lineHeight = leading(11.5),
                color = tokens.inkMuted
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.ChatBubbleOutline,
                contentDescription = t("উত্তর"),
                tint = if (answered) tokens.accent else tokens.inkMuted,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = toBengaliNumeral(replies),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(11.5),
                lineHeight = leading(11.5),
                color = if (answered) tokens.accent else tokens.inkMuted
            )
        }
    }
}

/** আলোচনা / উত্তর — the two filters inside the আলোচনা tab. */
@Composable
private fun ProfileForumChip(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = "$label (${toBengaliNumeral(count)})",
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.SemiBold
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}

/**
 * Why a list would not load, in words a reader can act on.
 *
 * The lists come from `profile_items` — migration 033 — and PostgREST answers a
 * database without it with a 404. The owner is the one who runs the SQL, so the
 * message names the file rather than saying "server error": this is the only place
 * in the app that can tell a missing migration from a flat network.
 */
private fun profileListMessage(error: Throwable): String =
    if (error is PortalError.SchemaMissing) {
        tNow("তালিকা পড়তে ডেটাবেস আপডেট দরকার — 033_profile_paging.sql চালান।")
    } else {
        error.message ?: tNow("তালিকাটি লোড হয়নি।")
    }

/** How much of an excerpt a profile card shows before it ellipsises. */
private const val PROFILE_EXCERPT_CHARS = 100

/**
 * The hundred characters a profile row shows of a আলোচনা or an উত্তর, and then an
 * ellipsis — the same rule the forum's own cards follow, so a reader who taps a
 * name sees the same sentence cut in the same place twice.
 */
private fun profileExcerpt(text: String, limit: Int = PROFILE_EXCERPT_CHARS): String {
    val plain = forumBodyText(text).trim()
    if (plain.length <= limit) return plain
    return plain.take(limit).trimEnd() + "…"
}


// ---------------------------------------------------------------------------
// Identity
// ---------------------------------------------------------------------------

/** Name, then what they do, then where they are — in that order, and only real. */
@Composable
private fun ProfileHeader(
    profile: PublicProfile,
    following: Boolean = false,
    onToggleFollow: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    followerCount: Int? = null
) {
    val tokens = LocalEditorialTokens.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(EditorialShape.card),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = EditorialSpace.lg, vertical = EditorialSpace.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(tokens.surfaceSunken)
                    .border(1.5.dp, tokens.accent.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (profile.avatarUrl.isNotBlank()) {
                    PortalAsyncImage(
                        url = profile.avatarUrl,
                        contentDescription = profile.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = profile.name.trim().take(1).ifBlank { "ন" },
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(34),
                        lineHeight = leading(34),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(EditorialSpace.sm))
            Text(
                text = profile.name,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(20),
                lineHeight = leading(20),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("public_profile_name")
            )

            // Designation: what they call themselves, or the one thing that is
            // true of every account here. Never a made-up job title.
            Spacer(Modifier.height(2.dp))
            ProfileDetailLine(
                icon = Icons.Default.WorkOutline,
                text = profile.designation.ifBlank { tNow("পাঠক") },
                muted = profile.designation.isBlank(),
                testTag = "public_profile_designation"
            )

            // Address: the first line of it, and only if there is one.
            if (profile.shortAddress.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                ProfileDetailLine(
                    icon = Icons.Default.Place,
                    text = profile.shortAddress,
                    muted = false,
                    testTag = "public_profile_address"
                )
            }

            if (followerCount != null) {
                Spacer(Modifier.height(2.dp))
                ProfileDetailLine(
                    icon = Icons.Default.People,
                    text = tNow("{1} অনুসারী", toBengaliNumeral(followerCount)),
                    muted = false,
                    testTag = "public_profile_followers"
                )
            }

            // Follow and report, as labelled buttons (063): the lone flag in
            // the top bar said neither what it did nor what it cost to tap.
            if (onToggleFollow != null || onReport != null) {
                Spacer(Modifier.height(EditorialSpace.md))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(EditorialSpace.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onToggleFollow != null) {
                        FollowButton(
                            following = following,
                            onToggle = onToggleFollow,
                            modifier = Modifier.testTag("public_profile_follow")
                        )
                    }
                    if (onReport != null) {
                        OutlinedButton(
                            onClick = onReport,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("public_profile_report")
                        ) {
                            Icon(
                                Icons.Default.Flag,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tNow("রিপোর্ট"),
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(13),
                                lineHeight = leading(13)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    muted: Boolean,
    testTag: String
) {
    val tokens = LocalEditorialTokens.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (muted) tokens.inkMuted else tokens.accent,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            fontFamily = LocalAppFont.current,
            fontSize = textSize(13),
            lineHeight = leading(13),
            color = if (muted) tokens.inkMuted else tokens.inkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(testTag)
        )
    }
}

// ---------------------------------------------------------------------------
// Statistics
// ---------------------------------------------------------------------------

/** The three numbers the owner asked for: views, points, and this month's. */
@Composable
private fun ProfileStatistics(profile: PublicProfile) {
    val tokens = LocalEditorialTokens.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(EditorialShape.card),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .testTag("public_profile_statistics")
    ) {
        Column(modifier = Modifier.padding(top = EditorialSpace.md, bottom = EditorialSpace.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatisticTile(
                    icon = Icons.Default.Visibility,
                    value = profile.totalViews,
                    label = t("মোট ভিউ"),
                    tint = tokens.accent,
                    modifier = Modifier.weight(1f)
                )
                StatisticDivider()
                StatisticTile(
                    icon = Icons.Default.Stars,
                    value = profile.points.toLong(),
                    label = t("মোট পয়েন্ট"),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatisticDivider()
                StatisticTile(
                    icon = Icons.Default.EmojiEvents,
                    value = profile.monthPoints.toLong(),
                    label = t("এই মাসের পয়েন্ট"),
                    tint = tokens.accent,
                    modifier = Modifier.weight(1f)
                )
            }
            ProfileViewBreakdown(profile)
        }
    }
}

/**
 * Where the total under `মোট ভিউ` comes from: the three kinds of work, and the
 * people who read them.
 *
 * This line is the answer to "is that number real" — every figure in it is the
 * database's own count. `মোট ভিউ` is the three added up on the server (migration
 * 037), so the parts here are exactly what the headline is made of, and a thread
 * some thirty people read is visible instead of missing.
 *
 * `পাঠক` is different people rather than visits: one reader who comes back every
 * evening is a pile of views and one পাঠক. It is hidden on a database older than
 * the counting engine, because zero there would be a guess rather than a count.
 */
@Composable
private fun ProfileViewBreakdown(profile: PublicProfile) {
    val tokens = LocalEditorialTokens.current
    val minutes = profile.minutesListened
    val parts = buildList {
        add(tNow("প্রবন্ধ {1}", toBengaliNumeral(profile.articleViews)))
        add(tNow("গান {1}", toBengaliNumeral(profile.musicViews)))
        add(tNow("আলোচনা {1}", toBengaliNumeral(profile.forumViews)))
        if (profile.visitors > 0L) {
            add(tNow("পাঠক {1}", toBengaliNumeral(profile.visitors)))
        }
        if (minutes > 0L) {
            add(tNow("শোনা {1} মিনিট", toBengaliNumeral(minutes)))
        }
    }
    Text(
        text = parts.joinToString("  ·  "),
        fontFamily = LocalAppFont.current,
        fontSize = textSize(11.5),
        lineHeight = leading(11.5),
        color = tokens.inkMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 6.dp)
            .testTag("public_profile_view_breakdown")
    )
}

@Composable
private fun StatisticTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: Long,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = toBengaliNumeral(value),
            fontFamily = LocalAppFont.current,
            fontWeight = FontWeight.Bold,
            fontSize = textSize(18),
            lineHeight = leading(18),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            // "এই মাসের পয়েন্ট" is the longest label on the row: two lines are
            // allowed rather than letting it push the numbers apart.
            text = label,
            fontFamily = LocalAppFont.current,
            fontSize = textSize(11.5),
            lineHeight = leading(11.5),
            color = LocalEditorialTokens.current.inkMuted,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StatisticDivider() {
    Box(
        modifier = Modifier
            .height(38.dp)
            .width(1.dp)
            .background(LocalEditorialTokens.current.rule)
    )
}

// ---------------------------------------------------------------------------
// The two lists
// ---------------------------------------------------------------------------

/** One article, with what it was published in, when, and how often it was read. */
@Composable
private fun PublicArticleCard(article: PublicArticle, onOpen: () -> Unit) {
    val tokens = LocalEditorialTokens.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(EditorialShape.card),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .clickable(onClick = onOpen)
            .testTag("public_article_${article.id}")
    ) {
        Row(
            modifier = Modifier.padding(EditorialSpace.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(EditorialShape.thumb))
                    .background(tokens.surfaceSunken),
                contentAlignment = Alignment.Center
            ) {
                if (article.thumbnailUrl.isNotBlank()) {
                    PortalAsyncImage(
                        url = article.thumbnailUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Article,
                        contentDescription = null,
                        tint = tokens.inkMuted
                    )
                }
            }
            Spacer(Modifier.width(EditorialSpace.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = article.title,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(15),
                    lineHeight = leading(15),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                // The published date is the point of the row, so it is shown
                // even when the article has no category.
                ArticleFactRow(
                    category = article.categoryTitle,
                    date = formatBengaliDate(article.publishedAt),
                    views = article.viewsCount
                )
            }
        }
    }
}

/** One song, with the date it was uploaded and how often it was played. */
@Composable
private fun PublicSongCard(track: MusicTrack, onPlay: () -> Unit) {
    val tokens = LocalEditorialTokens.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(EditorialShape.card),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .clickable(onClick = onPlay)
            .testTag("public_song_${track.id}")
    ) {
        Row(
            modifier = Modifier.padding(EditorialSpace.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorialImage(
                url = track.thumbnailUrl,
                contentDescription = track.title,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.width(EditorialSpace.md))
            Column(Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(15),
                    lineHeight = leading(15),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                ArticleFactRow(
                    category = listOf(track.artist, track.album)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    date = formatBengaliDate(track.createdAt),
                    views = track.viewsCount,
                    viewsLabel = t("বার শোনা")
                )
            }
            Spacer(Modifier.width(EditorialSpace.xs))
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * The facts under a row: the date, the category or artist, and the view count.
 * Each is dropped when it is empty, so a row never shows a stray separator.
 */
@Composable
private fun ArticleFactRow(
    category: String,
    date: String,
    views: Long,
    viewsLabel: String = tNow("বার পঠিত")
) {
    val tokens = LocalEditorialTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val meta = listOf(category, date).filter { it.isNotBlank() }.joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12),
                lineHeight = leading(12),
                color = tokens.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Visibility,
                contentDescription = null,
                tint = tokens.accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${toBengaliNumeral(views)} $viewsLabel",
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12),
                lineHeight = leading(12),
                color = tokens.inkSoft
            )
        }
    }
}
