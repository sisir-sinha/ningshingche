package com.ningshingche.app.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ningshingche.app.data.remote.FollowerRecord
import com.ningshingche.app.data.remote.SupabaseClient
import com.ningshingche.app.data.remote.AdminMessageRecord
import com.ningshingche.app.data.remote.CommentRecord
import com.ningshingche.app.data.remote.ImgBbUploader
import com.ningshingche.app.data.remote.SubmittedBlogRecord
import com.ningshingche.app.data.remote.SubmittedMusicRecord
import com.ningshingche.app.data.remote.UserNotificationRecord
import com.ningshingche.app.notifications.liveNotificationText
import com.ningshingche.app.data.portal.MusicTrack
import com.ningshingche.app.data.portal.ContributionStats
import com.ningshingche.app.data.portal.ContributorScore
import com.ningshingche.app.data.portal.ForumActivity
import com.ningshingche.app.data.portal.ViewDay
import com.ningshingche.app.data.remote.UserProfile
import com.ningshingche.app.data.remote.messageAttachmentUrls
import com.ningshingche.app.ui.components.AppToasts
import com.ningshingche.app.ui.editorial.cardBorder
import com.ningshingche.app.ui.editorial.formatBengaliDate
import com.ningshingche.app.ui.editorial.formatBengaliDateTime
import com.ningshingche.app.ui.editorial.Hairline
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.components.LocalMusicController
import com.ningshingche.app.ui.components.SpotlightTutorialOverlay
import com.ningshingche.app.ui.components.SpotlightTutorialStep
import com.ningshingche.app.ui.components.spotlightAnchor
import com.ningshingche.app.ui.reader.RichHtmlArticleBody
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import androidx.compose.material3.CircularProgressIndicator
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.viewmodel.ReaderMetrics
import com.ningshingche.app.ui.viewmodel.ReaderWorkspaceViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

private const val PAGE_SIZE = 5
private const val MESSAGE_WINDOW = 10
private const val TAB_HOME = 0
private const val TAB_NOTICES = 1
private const val TAB_MESSAGES = 2
private const val TAB_CONTENT = 3
private const val TAB_COMMENTS = 4
private val TickGreen = Color(0xFF25D366)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDashboardScreen(
    viewModel: ReaderWorkspaceViewModel,
    onBackClick: () -> Unit,
    onCompleteProfile: () -> Unit,
    onNewArticle: () -> Unit,
    onNewMusic: () -> Unit = {},
    onNewBook: () -> Unit = {},
    // Suspends until the article route knows whether it has somewhere to go:
    // `false` means the submission has nothing published behind it, and the
    // dashboard shows its own preview instead.
    onOpenArticle: suspend (SubmittedBlogRecord) -> Boolean = { false },
    onOpenComment: (CommentRecord) -> Unit = {},
    // A forum notice opens its thread; the forum itself is one tap away too.
    // The second argument is the subject (060+): the answer/reply to light,
    // blank for the older rolling kinds.
    onOpenForumThread: (String, String) -> Unit = { _, _ -> },
    /** An article-comment notice opens the article at that comment (060+). */
    onOpenArticleComment: (String, String) -> Unit = { _, _ -> },
    /** A followed-article notice opens the article itself (063). */
    onOpenArticleById: (String) -> Unit = {},
    /** A new-follower notice (077), or a row of the follower list, opens that reader's page. */
    onOpenUserProfile: (String) -> Unit = {},
    onOpenForum: () -> Unit = {},
    initialTab: Int = 0,
    focusMessageId: String = "",
    focusContentId: String = "",
    focusCommentId: String = "",
    /** First-time guide gate: true once finished or skipped (see NavHost). */
    dashboardTutorialComplete: Boolean = true,
    onDashboardTutorialFinished: () -> Unit = {}
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    var followerCount by remember(user?.id) { mutableStateOf<Int?>(null) }
    // The follower list behind the "{n} অনুসারী" text (077): null until the
    // modal first opens, then the RPC's answer (fail-open empty).
    var showFollowers by remember(user?.id) { mutableStateOf(false) }
    var followersList by remember(user?.id) { mutableStateOf<List<FollowerRecord>?>(null) }
    LaunchedEffect(showFollowers) {
        if (showFollowers && followersList == null) {
            followersList = viewModel.myFollowersList()
        }
    }
    if (showFollowers) {
        FollowerListDialog(
            followers = followersList,
            onDismiss = { showFollowers = false },
            onOpenFollower = { id ->
                showFollowers = false
                onOpenUserProfile(id)
            }
        )
    }
    LaunchedEffect(user?.id) {
        followerCount = user?.id?.let { viewModel.followerCount("user", it) }
    }
    val articles by viewModel.articles.collectAsStateWithLifecycle()
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val comments by viewModel.comments.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val messages by viewModel.adminMessages.collectAsStateWithLifecycle()
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val viewSeries by viewModel.viewSeries.collectAsStateWithLifecycle()
    val contributorScore by viewModel.contributorScore.collectAsStateWithLifecycle()
    val forumActivity by viewModel.forumActivity.collectAsStateWithLifecycle()
    val forumHasMore by viewModel.forumHasMore.collectAsStateWithLifecycle()
    val forumLoadingMore by viewModel.forumLoadingMore.collectAsStateWithLifecycle()
    val submission by viewModel.submission.collectAsStateWithLifecycle()

    // Where this visit lands. A submission that has just gone through decides
    // it — the owner asked for the content tab, with the new row in front of the
    // reader — and it is captured once, when the screen composes, so clearing the
    // note afterwards cannot move the reader a second time.
    val landing = remember { submission?.takeIf { it.isFresh() } }
    val loading by viewModel.isLoading.collectAsStateWithLifecycle()
    val saving by viewModel.isSaving.collectAsStateWithLifecycle()
    val status by viewModel.message.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialTab.coerceIn(0, TAB_COMMENTS),
        pageCount = { 5 }
    )
    // Focus targets for the action tabs. Seeded from the navigation
    // arguments when the dashboard is opened from another screen and
    // updated by [openNotice] when a notice is tapped inside the
    // dashboard itself.
    var messageFocus by remember { mutableStateOf(focusMessageId) }
    var contentFocus by remember { mutableStateOf(focusContentId) }
    var commentFocus by remember { mutableStateOf(focusCommentId) }
    var fabOpen by remember { mutableStateOf(false) }
    val noticeUnread = notifications.count { !it.isRead }
    val onNoticesTab = pagerState.currentPage == TAB_NOTICES
    val onMessagesTab = pagerState.currentPage == TAB_MESSAGES
    val onContentTab = pagerState.currentPage == TAB_CONTENT
    var bookSummaries by remember(user?.id) { mutableStateOf<List<SupabaseClient.ReaderBookSummary>?>(null) }
    var bookLoadError by remember(user?.id) { mutableStateOf(false) }
    // Loaded with the rest of the dashboard now, not only on the content tab:
    // the home summary counts the books too, and it is on screen first.
    LaunchedEffect(user?.id, loading) {
        if (user != null && !loading) {
            val result = viewModel.myReaderBooks()
            bookSummaries = result.getOrNull()
            bookLoadError = result.isFailure
        }
    }

    // First-time dashboard guide: spotlight steps over the real controls, shown
    // only on this page — and only once its home tab is showing, so every anchor
    // it names is on screen — and only until finished or skipped.
    val dashboardTargets = remember { mutableStateMapOf<String, Rect>() }
    var dashboardSteps by remember { mutableStateOf<List<SpotlightTutorialStep>>(emptyList()) }
    var dashboardStep by remember { mutableIntStateOf(-1) }
    LaunchedEffect(loading, pagerState.currentPage) {
        if (!dashboardTutorialComplete && !loading && user != null &&
            pagerState.currentPage == TAB_HOME && dashboardStep < 0 && dashboardSteps.isEmpty()
        ) {
            dashboardSteps = dashboardTutorialSteps()
            dashboardStep = 0
        }
    }
    val finishDashboardTutorial = {
        dashboardStep = -1
        onDashboardTutorialFinished()
    }

    LaunchedEffect(user?.id) {
        if (user != null) viewModel.refresh()
    }
    // Seeing the list is what clears the counter — the badge used to stay lit
    // until every card had been tapped one by one. Keyed on the unread count,
    // not just the tab, so a background inbox refresh that re-lights the badge
    // is cleared again while the page is still on screen.
    //
    // Waiting for the swipe to settle is what makes this safe with the tabs
    // swipeable: a page the pager is still travelling over is not a page the
    // reader has arrived at, so a hand that keeps moving past Notices no longer
    // clears the whole inbox on the way.
    val restingOnNotices = onNoticesTab && !pagerState.isScrollInProgress
    val messageUnread = messages.count { it.isFromAdmin && !it.isRead }
    LaunchedEffect(restingOnNotices, noticeUnread) {
        if (restingOnNotices && noticeUnread > 0) viewModel.markAllNotificationsRead()
    }
    LaunchedEffect(onMessagesTab, messageUnread) {
        if (onMessagesTab && messageUnread > 0) viewModel.markAdminMessagesRead()
    }
    // A tapped notice slides the pager to its own tab (like a manual
    // swipe) and focuses + highlights the matching card there instead of
    // pushing a second dashboard screen on top.
    val openNotice: (UserNotificationRecord) -> Unit = { notice ->
        viewModel.markNotificationRead(notice.id)
        // A forum notice is not a card in a tab — it is a thread to open.
        if ((notice.isForum || notice.isForumLive) && notice.liveTargetId.isNotBlank()) {
            onOpenForumThread(notice.liveTargetId, notice.liveSubjectId)
        } else if (notice.isArticleLive && notice.liveTargetId.isNotBlank()) {
            onOpenArticleComment(notice.liveTargetId, notice.liveSubjectId)
        } else if (notice.isFollowedArticle && notice.liveTargetId.isNotBlank()) {
            onOpenArticleById(notice.liveTargetId)
        } else if (notice.isNewFollower && notice.liveTargetId.isNotBlank()) {
            // A new follower (077): the notice points at the follower.
            onOpenUserProfile(notice.liveTargetId)
        } else {
        val targetTab = when {
            notice.isAdminMessage || notice.kind == "staff_notice" -> TAB_MESSAGES
            notice.isComment -> TAB_COMMENTS
            else -> TAB_CONTENT
        }
        when (targetTab) {
            TAB_MESSAGES -> messageFocus = notice.relatedId
            TAB_COMMENTS -> commentFocus = notice.relatedId
            else -> contentFocus = notice.relatedId
        }
        scope.launch { pagerState.animateScrollToPage(targetTab) }
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    // One landing, in one hop: a submission takes the reader to the content tab
    // and points the pane at the row that was just written, and the ordinary
    // case goes to whatever tab the route asked for. `scrollToPage` and not
    // `animateScrollToPage` — the screen is appearing, not travelling, and an
    // animation here is a flash of the wrong tab first.
    LaunchedEffect(initialTab, landing) {
        val note = landing
        if (note != null) {
            if (note.id.isNotBlank()) contentFocus = note.id
            pagerState.scrollToPage(TAB_CONTENT)
            // Cleared before the snackbar, which suspends: a note is spent the
            // moment it has moved the reader, not four seconds later.
            viewModel.clearSubmission()
            if (note.confirmation.isNotBlank()) {
                snackbarHostState.showSnackbar(note.confirmation)
            }
        } else {
            pagerState.scrollToPage(initialTab.coerceIn(0, TAB_COMMENTS))
        }
    }
    LaunchedEffect(onContentTab) {
        if (!onContentTab) fabOpen = false
    }
    // Close the expanded actions when moving between the two allowed tabs too.
    LaunchedEffect(pagerState.currentPage) { fabOpen = false }
    BackHandler(enabled = onNoticesTab) {
        scope.launch { pagerState.animateScrollToPage(TAB_HOME) }
    }

    LaunchedEffect(status) {
        val text = status ?: return@LaunchedEffect
        if (text.isBlank()) return@LaunchedEffect
        snackbarHostState.showSnackbar(text)
        viewModel.clearMessage()
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Dashboard, contentDescription = null)
                        Text(
                            tNow("আমার ড্যাশবোর্ড"),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp, end = 4.dp)
                        )
                        IconButton(
                            onClick = {
                                scope.launch {
                                    if (pagerState.currentPage == TAB_NOTICES) {
                                        pagerState.animateScrollToPage(TAB_HOME)
                                    } else {
                                        pagerState.animateScrollToPage(TAB_NOTICES)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("user_dashboard_notices")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (noticeUnread > 0) {
                                        Badge {
                                            Text(
                                                if (noticeUnread > 99) "99+" else noticeUnread.toString(),
                                                fontSize = textSize(10),
                                                lineHeight = leading(10)
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Notifications,
                                    contentDescription = tNow("বিজ্ঞপ্তি"),
                                    // The bell is the notifications page itself, so while that
                                    // page is on screen it switches to the accent colour to
                                    // show the current tab instead of looking idle.
                                    tint = if (onNoticesTab) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick, modifier = Modifier.testTag("user_dashboard_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tNow("ফিরুন"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            if (pagerState.currentPage == TAB_HOME || onContentTab) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedVisibility(visible = fabOpen, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpeedDialItem(tNow("প্রবন্ধ যোগ"), Icons.AutoMirrored.Filled.Article) {
                                fabOpen = false
                                if (user?.isProfileComplete == true) onNewArticle() else onCompleteProfile()
                            }
                            SpeedDialItem(tNow("গান যোগ"), Icons.Default.LibraryMusic) {
                                fabOpen = false
                                if (user?.isProfileComplete == true) onNewMusic() else onCompleteProfile()
                            }
                            SpeedDialItem(tNow("বই যোগ"), Icons.Default.MenuBook) {
                                fabOpen = false
                                if (user?.isProfileComplete == true) onNewBook() else onCompleteProfile()
                            }
                        }
                    }
                    FloatingActionButton(
                        onClick = { fabOpen = !fabOpen },
                        modifier = Modifier.testTag("user_dashboard_new_article")
                            .spotlightAnchor("add", dashboardTargets, pagerState.currentPage == TAB_HOME)
                    ) {
                        Icon(
                            if (fabOpen) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = tNow("যোগ করুন")
                        )
                    }
                }
            }
        },
        bottomBar = {
            DashboardBottomBar(
                selected = pagerState.currentPage,
                onSelect = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
                guideTargets = dashboardTargets
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = loading,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            // Tabs swipe again, the way they do everywhere else in the app.
            // The reason swiping was switched off — a hand travelling past the
            // notices list marked the whole inbox read — is handled by the
            // settling check above instead of by taking the gesture away.
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = true,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    TAB_HOME -> HomePane(
                        user = user,
                        followerCount = followerCount,
                        onFollowersClick = { showFollowers = true },
                        metrics = metrics,
                        loading = loading,
                        contributorScore = contributorScore,
                        viewSeries = viewSeries,
                        viewSeriesDays = viewModel.viewSeriesDays,
                        articles = articles,
                        tracks = tracks,
                        comments = comments,
                        forumActivity = forumActivity,
                        forumHasMore = forumHasMore,
                        forumLoadingMore = forumLoadingMore,
                        onLoadMoreForum = { viewModel.loadMoreForumActivity() },
                        onOpenForum = onOpenForum,
                        onOpenForumThread = onOpenForumThread,
                        onEditProfile = onCompleteProfile,
                        booksCount = if (bookLoadError) null else bookSummaries?.size,
                        guideTargets = dashboardTargets,
                        guideActive = pagerState.currentPage == TAB_HOME
                    )
                    TAB_NOTICES -> NoticePane(notifications, openNotice)
                    TAB_MESSAGES -> MessagePane(
                        messages = messages,
                        saving = saving,
                        focusMessageId = messageFocus,
                        onSend = { body -> viewModel.sendAdminMessage(body) },
                        onReload = { viewModel.refreshInbox(markSeen = false) }
                    )
                    TAB_CONTENT -> ContentPane(
                        articles = articles,
                        tracks = tracks,
                        books = bookSummaries,
                        bookLoadError = bookLoadError,
                        focusId = contentFocus,
                        onOpenArticle = onOpenArticle,
                    )
                    else -> CommentPane(
                        comments = comments,
                        focusId = commentFocus,
                        onOpen = onOpenComment
                    )
                }
            }
        }
    }

    if (dashboardStep >= 0 && dashboardSteps.isNotEmpty()) {
        SpotlightTutorialOverlay(
            step = dashboardSteps[dashboardStep.coerceIn(0, dashboardSteps.lastIndex)],
            stepIndex = dashboardStep,
            stepCount = dashboardSteps.size,
            targets = dashboardTargets,
            testTag = "dashboard_tutorial",
            onNext = {
                if (dashboardStep >= dashboardSteps.lastIndex) finishDashboardTutorial()
                else dashboardStep += 1
            },
            onSkip = finishDashboardTutorial
        )
    }
    }
}

@Composable
private fun SpeedDialItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 3.dp) {
            Text(
                label,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        SmallFloatingActionButton(onClick = onClick) {
            Icon(icon, contentDescription = label)
        }
    }
}

@Composable
private fun DashboardBottomBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    guideTargets: MutableMap<String, Rect>
) {
    NavigationBar {
        NavigationBarItem(
            selected = selected == TAB_HOME,
            onClick = { onSelect(TAB_HOME) },
            icon = { Icon(Icons.Default.Home, contentDescription = null) },
            label = { Text(t("ঘর"), fontFamily = LocalAppFont.current, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        )
        NavigationBarItem(
            selected = selected == TAB_MESSAGES,
            onClick = { onSelect(TAB_MESSAGES) },
            icon = { Icon(Icons.Default.Mail, contentDescription = null) },
            label = { Text(t("বার্তা"), fontFamily = LocalAppFont.current, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        )
        NavigationBarItem(
            selected = selected == TAB_CONTENT,
            onClick = { onSelect(TAB_CONTENT) },
            modifier = Modifier.spotlightAnchor("nav_content", guideTargets),
            icon = { Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null) },
            label = { Text(t("কন্টেন্ট"), fontFamily = LocalAppFont.current, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        )
        NavigationBarItem(
            selected = selected == TAB_COMMENTS,
            onClick = { onSelect(TAB_COMMENTS) },
            modifier = Modifier.spotlightAnchor("nav_comments", guideTargets),
            icon = { Icon(Icons.Default.Comment, contentDescription = null) },
            label = { Text(t("মন্তব্য"), fontFamily = LocalAppFont.current, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        )
    }
}

/** The five sections of the dashboard home, shown one at a time. */
private enum class HomeSection(val label: String) {
    Points(tNow("পয়েন্ট")),
    Forum(tNow("ফোরাম")),
    Views(tNow("ভিউ")),
    Activity(tNow("কার্যক্রম")),
    Analytics(tNow("বিশ্লেষণ"))
}

/**
 * The first-time dashboard guide, in reading order over the home tab and the
 * bottom bar. Shown only on the dashboard itself — never at app start.
 */
private fun dashboardTutorialSteps(): List<SpotlightTutorialStep> {
    val steps = mutableListOf(
        SpotlightTutorialStep(
        null,
        tNow("আপনার ড্যাশবোর্ডে স্বাগতম"),
        tNow("কয়েক ধাপে ড্যাশবোর্ডের সব অংশ চিনে নিন — যেকোনো ধাপে এড়িয়ে যেতে পারেন।")
    ),
    SpotlightTutorialStep(
        "profile",
        tNow("আপনার প্রোফাইল"),
        tNow("এখানে আপনার নাম ও পরিচয় দেখা যাবে। পেন্সিল বোতামে ট্যাপ করলে প্রোফাইল বদলাতে পারবেন — নতুন প্রবন্ধ, গান বা বই জমা দিতে আগে প্রোফাইল সম্পূর্ণ থাকতে হয়।")
    ),
    SpotlightTutorialStep(
        "metrics",
        tNow("আপনার পরিসংখ্যান"),
        tNow("প্রবন্ধ, গান ও বইয়ের সংখ্যা, অপেক্ষমাণ ও প্রকাশিত লেখা, মন্তব্য আর মোট ভিউ — আপনার সব হিসাব এক নজরে।")
    ),
    SpotlightTutorialStep(
        "sections",
        tNow("বিভাগ ট্যাবসমূহ"),
        tNow("এই ট্যাবগুলো বদলালে নিচের অংশ বদলে যাবে: পয়েন্টে আপনার অবদানের পয়েন্ট, ফোরামে আপনার আলোচনার খবর, ভিউতে দৈনিক ভিউয়ের গ্রাফ ও পাঠক-অতিথির হিসাব, কার্যক্রমে আপনার জমার ইতিহাস, আর বিশ্লেষণে প্রতিটি প্রবন্ধের অবস্থা।")
    ),
    SpotlightTutorialStep(
        "add",
        tNow("নতুন যোগ করুন"),
        tNow("এই বাটনে ট্যাপ করলে প্রবন্ধ, গান বা বই জমা দেওয়ার অপশন খুলবে।")
    ),
    SpotlightTutorialStep(
        "nav_content",
        tNow("কন্টেন্ট ট্যাব"),
        tNow("নিচের কন্টেন্ট ট্যাবে আপনার সব জমা একসাথে — প্রবন্ধ, গান আর বই। উপরের সব / প্রবন্ধ / গান / বই চিপ দিয়ে শুধু এক ধরনের লেখা দেখতে পারবেন।")
    ),
    SpotlightTutorialStep(
        "nav_comments",
        tNow("মন্তব্য ও বার্তা"),
        tNow("মন্তব্য ট্যাবে আপনার করা মন্তব্যগুলো, বার্তা ট্যাবে অ্যাডমিনের সঙ্গে কথা বলা যাবে। উপরের ঘণ্টা বোতামে বিজ্ঞপ্তিগুলো — লেখা প্রকাশিত হলে বা মন্তব্য এলে এখানেই জানা যাবে।")
    ),
    SpotlightTutorialStep(
        null,
        tNow("সব তৈরি!"),
        tNow("গাইড শেষ। এখান থেকে জমা দেওয়া, হিসাব দেখা আর সাড়া পাওয়া — সবই এক জায়গায়।")
    )
    )
    return steps
}

@Composable
private fun HomeSectionTabs(
    selected: HomeSection,
    onSelect: (HomeSection) -> Unit,
    guideTargets: MutableMap<String, Rect>,
    guideActive: Boolean
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_sections")
            .spotlightAnchor("sections", guideTargets, guideActive),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(HomeSection.entries.toList(), key = { it.name }) { entry ->
            FilterChip(
                selected = entry == selected,
                onClick = { onSelect(entry) },
                label = {
                    Text(entry.label, fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold)
                },
                modifier = Modifier.testTag("dashboard_section_${entry.name.lowercase()}")
            )
        }
    }
}

/**
 * The view counters split, so the total in the chart above it can be read.
 *
 * Two rows, because the numbers answer two different questions. The first says
 * what was viewed — the articles, the songs, the threads. The second says who was
 * reading: how many *people* rather than visits, how many of them were signed in,
 * and how many minutes of the songs were really listened to. A view is one visit
 * (the same reader inside half an hour is the same visit); a visitor is one person.
 */
@Composable
private fun ViewSplit(metrics: ReaderMetrics) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_view_split"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                t("প্রবন্ধ ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.articleViews) else "—",
                Icons.AutoMirrored.Filled.Article,
                Modifier.weight(1f)
            )
            MetricCard(
                t("গান ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.musicViews) else "—",
                Icons.Default.MusicNote,
                Modifier.weight(1f)
            )
            MetricCard(
                t("আলোচনা ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.forumViews) else "—",
                Icons.Default.Forum,
                Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                t("পাঠক"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.visitors) else "—",
                Icons.Default.Groups,
                Modifier.weight(1f)
            )
            MetricCard(
                t("নিবন্ধিত ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.registeredViews) else "—",
                Icons.Default.HowToReg,
                Modifier.weight(1f)
            )
            MetricCard(
                t("অতিথি ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.guestViews) else "—",
                Icons.Default.PersonOutline,
                Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                t("শোনা মিনিট"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.minutesListened) else "—",
                Icons.Default.Timer,
                Modifier.weight(1f)
            )
        }
        Text(t("আপনার গানে শ্রোতাদের মোট শোনার সময় (মিনিট)"),
            fontFamily = LocalAppFont.current, fontSize = textSize(11), lineHeight = leading(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * বিশ্লেষণ — the reader's articles, one row each, with what is known about them.
 *
 * Deliberately honest about what the data holds: a submission has a status, a
 * date, and the comments readers left on the article it became (the app matches
 * them by `convertedBlogId`). Per-article view counts are not in the submissions
 * table — the views live on the published blog — so this list does not invent
 * them, and the total the database does count is on the ভিউ section.
 *
 * Five rows at a time behind the same "আরও দেখুন" the other lists use.
 */
@Composable
private fun ArticleAnalyticsList(
    articles: List<SubmittedBlogRecord>,
    comments: List<CommentRecord>
) {
    var limit by rememberSaveable { mutableIntStateOf(PAGE_SIZE) }
    val tokens = LocalEditorialTokens.current
    // `compareByDescending` and not `sortedByDescending`: the latter asks for a
    // `Comparable` selector, the former takes any comparable value, and the date
    // is a String either way.
    val sorted = remember(articles) {
        articles.sortedWith(
            compareByDescending { it.createdAt.ifBlank { it.updatedAt } }
        )
    }
    val commentsByBlog = remember(comments) {
        comments.filter { it.blogId.isNotBlank() }.groupingBy { it.blogId }.eachCount()
    }

    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_analytics")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = t("প্রবন্ধ বিশ্লেষণ"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(15),
                lineHeight = leading(15)
            )
            if (sorted.isEmpty()) {
                EmptyHint(t("এখনো কোনো প্রবন্ধ জমা দেওয়া হয়নি।"))
                return@Column
            }
            sorted.take(limit).forEach { article ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = article.title,
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = textSize(13.5),
                            lineHeight = leading(13.5),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(formatBengaliDate(article.createdAt))
                                val replies = commentsByBlog[article.convertedBlogId] ?: 0
                                if (replies > 0) {
                                    append(" · ")
                                    append(toBengaliNumeral(replies))
                                    append(tNow(" মন্তব্য"))
                                }
                            },
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(10.5),
                            lineHeight = leading(10.5),
                            color = tokens.inkMuted
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    ContentStatusChip(status = article.status)
                }
            }
            if (limit < sorted.size) {
                OutlinedButton(
                    onClick = { limit = (limit + PAGE_SIZE).coerceAtMost(sorted.size) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_analytics_more")
                ) {
                    Text(t("আরও দেখুন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HomePane(
    user: UserProfile?,
    followerCount: Int? = null,
    onFollowersClick: () -> Unit,
    metrics: ReaderMetrics,
    loading: Boolean,
    contributorScore: ContributorScore?,
    viewSeries: List<ViewDay>,
    viewSeriesDays: Int,
    articles: List<SubmittedBlogRecord>,
    tracks: List<SubmittedMusicRecord>,
    comments: List<CommentRecord>,
    forumActivity: ForumActivity?,
    forumHasMore: Boolean,
    forumLoadingMore: Boolean,
    onLoadMoreForum: () -> Unit,
    onOpenForum: () -> Unit,
    onOpenForumThread: (String, String) -> Unit,
    onEditProfile: () -> Unit,
    booksCount: Int?,
    guideTargets: MutableMap<String, Rect>,
    guideActive: Boolean
) {
    var section by rememberSaveable { mutableStateOf(HomeSection.Points) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.spotlightAnchor("profile", guideTargets, guideActive)) {
            UserInfoCard(
                user = user,
                onEditProfile = onEditProfile,
                followerCount = followerCount,
                onFollowersClick = onFollowersClick
            )
        }
        if (user?.isProfileComplete != true) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        tNow("প্রোফাইল অসম্পূর্ণ। নতুন প্রবন্ধ বা গান জমা দিতে আগে প্রোফাইল পূরণ করুন।"),
                        fontFamily = LocalAppFont.current
                    )
                    Button(onClick = onEditProfile, modifier = Modifier.testTag("complete_profile_cta")) {
                        Text(tNow("প্রোফাইল সম্পাদনা"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        MetricsGrid(metrics = metrics, booksCount = booksCount, guideTargets = guideTargets, guideActive = guideActive)
        if (!loading && (!metrics.articlesAvailable || !metrics.commentsAvailable ||
                    !metrics.songsAvailable || !metrics.viewsAvailable)) {
            Text(t("কিছু তথ্য লোড হয়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।"),
                color = MaterialTheme.colorScheme.error, fontFamily = LocalAppFont.current,
                fontSize = textSize(12), lineHeight = leading(12))
        }

        // One section at a time, in tabs.
        //
        // The owner's words were "points, forum, view, কার্যক্রম, Article
        // analytics view in tab": these five used to be a single column of cards
        // that had to be scrolled through to find any one of them. The summary
        // above stays put — it is four numbers, not a section — and the sections
        // below it trade places.
        HomeSectionTabs(selected = section, onSelect = { section = it }, guideTargets = guideTargets, guideActive = guideActive)

        when (section) {
            HomeSection.Points -> if (contributorScore != null) {
                // Points, from the same place the contributor board gets them.
                ContributorPointsCard(score = contributorScore)
            } else {
                EmptyHint(tNow("পয়েন্টের হিসাব এখনো পাওয়া যায়নি।"))
            }

            HomeSection.Forum -> ForumCard(
                activity = forumActivity,
                onOpenForum = onOpenForum,
                onOpenThread = onOpenForumThread,
                onLoadMore = if (forumHasMore || forumLoadingMore) onLoadMoreForum else null,
                loadingMore = forumLoadingMore,
                modifier = Modifier.testTag("dashboard_forum")
            )

            HomeSection.Views -> {
                // The one graph that comes from the server: the views the
                // database has counted on the reader's articles and songs, day
                // by day.
                ViewsOverTimeChart(
                    series = viewSeries,
                    totalViews = if (metrics.viewsAvailable) metrics.totalViews else 0L,
                    days = viewSeriesDays
                )
                ViewSplit(metrics = metrics)
            }

            HomeSection.Activity -> ActivityChart(
                articles = articles,
                tracks = tracks,
                comments = comments
            )

            HomeSection.Analytics -> {
                ArticleStatusChart(articles = articles)
                ArticleAnalyticsList(articles = articles, comments = comments)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun NoticePane(
    notifications: List<UserNotificationRecord>,
    onOpen: (UserNotificationRecord) -> Unit
) {
    var limit by remember { mutableIntStateOf(PAGE_SIZE) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (notifications.isEmpty()) {
            item { EmptyHint(t("এখনো কোনো বিজ্ঞপ্তি নেই। প্রবন্ধ বা মন্তব্য প্রকাশিত হলে এখানে দেখাবে।")) }
        } else {
            items(notifications.take(limit), key = { "n-${it.id}" }) { notice ->
                NotificationCard(notice = notice, onOpen = { onOpen(notice) })
            }
            if (limit < notifications.size) {
                item {
                    OutlinedButton(
                        onClick = { limit = (limit + PAGE_SIZE).coerceAtMost(notifications.size) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(t("আরও দেখুন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

private enum class ContentFilter { All, Articles, Songs, Books }

@Composable
private fun ContentPane(
    articles: List<SubmittedBlogRecord>,
    tracks: List<SubmittedMusicRecord>,
    books: List<SupabaseClient.ReaderBookSummary>?,
    bookLoadError: Boolean,
    focusId: String = "",
    onOpenArticle: suspend (SubmittedBlogRecord) -> Boolean
) {
    var limit by remember { mutableIntStateOf(PAGE_SIZE) }
    var filter by remember { mutableStateOf(ContentFilter.All) }
    // The card whose preview is open, if any. A preview stands in for the
    // article screen until the piece is published, so it never pushes a route.
    var preview by remember { mutableStateOf<SubmittedBlogRecord?>(null) }
    val scope = rememberCoroutineScope()
    val player = LocalMusicController.current
    // Only published songs belong to the public player queue. Pending and
    // rejected uploads remain visible as private workspace records.
    val musicQueue = remember(tracks) {
        tracks.filter { it.status.equals("Published", ignoreCase = true) }.map { it.toMusicTrack() }
    }
    val rows = remember(articles, tracks, filter) {
        val articleRows = if (filter != ContentFilter.Songs && filter != ContentFilter.Books) {
            articles.map {
                ContentRow(it.id, false, it.title, it.writerName, it.status, it.thumbnail, it, null, it.createdAt)
            }
        } else emptyList()
        val musicRows = if (filter != ContentFilter.Articles && filter != ContentFilter.Books) {
            tracks.map {
                ContentRow(
                    id = it.id,
                    isMusic = true,
                    title = it.title,
                    subtitle = listOf(it.artist, it.album).filter { s -> s.isNotBlank() }.joinToString(" · ").ifBlank { tNow("গান") },
                    // Pending and rejected songs stay in this private workspace,
                    // but are not presented as live catalogue entries.
                    status = it.status,
                    thumbnail = it.thumbnailUrl,
                    article = null,
                    music = it,
                    createdAt = it.createdAt
                )
            }
        } else emptyList()
        (articleRows + musicRows).sortedByDescending { it.createdAt }
    }
    val listState = rememberLazyListState()
    // Highlight the focused card (opened from a notice) until it fades.
    var highlightOn by remember(focusId) { mutableStateOf(focusId.isNotBlank()) }

    // Widen the page window so the focused card is visible without
    // tapping "আরও দেখুন" first.
    LaunchedEffect(focusId, rows) {
        if (focusId.isBlank()) return@LaunchedEffect
        val idx = rows.indexOfFirst { it.id == focusId }
        if (idx >= 0 && idx >= limit) limit = (idx + 1).coerceAtMost(rows.size)
    }
    // Scroll once the focused card is inside the rendered window.
    LaunchedEffect(focusId, rows, limit) {
        if (focusId.isBlank()) return@LaunchedEffect
        val idx = rows.indexOfFirst { it.id == focusId }
        if (idx in 0 until minOf(rows.size, limit)) {
            listState.animateScrollToItem(idx)
        }
    }
    LaunchedEffect(focusId) {
        if (focusId.isBlank()) return@LaunchedEffect
        delay(3000)
        highlightOn = false
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == ContentFilter.All,
                    onClick = { filter = ContentFilter.All; limit = PAGE_SIZE },
                    label = { Text(t("সব"), fontFamily = LocalAppFont.current) }
                )
                FilterChip(
                    selected = filter == ContentFilter.Articles,
                    onClick = { filter = ContentFilter.Articles; limit = PAGE_SIZE },
                    label = { Text(t("প্রবন্ধ"), fontFamily = LocalAppFont.current) },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                FilterChip(
                    selected = filter == ContentFilter.Songs,
                    onClick = { filter = ContentFilter.Songs; limit = PAGE_SIZE },
                    label = { Text(t("গান"), fontFamily = LocalAppFont.current) },
                    leadingIcon = {
                        Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                FilterChip(
                    selected = filter == ContentFilter.Books,
                    onClick = { filter = ContentFilter.Books; limit = PAGE_SIZE },
                    label = { Text(t("বই"), fontFamily = LocalAppFont.current) },
                    leadingIcon = {
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
            }
        }
        if (filter == ContentFilter.All && bookLoadError) {
            item { Text(t("কিছু তথ্য লোড হয়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।"), color = MaterialTheme.colorScheme.error, fontFamily = LocalAppFont.current) }
        }
        if (filter == ContentFilter.Books && books.isNullOrEmpty()) {
            item {
                EmptyHint(
                    if (bookLoadError) t("কিছু তথ্য লোড হয়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।")
                    else t("এখনো কোনো বই জমা দেননি।")
                )
            }
        }
        if ((filter == ContentFilter.All || filter == ContentFilter.Books) && !books.isNullOrEmpty()) {
            if (filter == ContentFilter.All) {
                item { Text(t("বই"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold) }
            }
            items(books, key = { "book_" + it.id }) { book ->
                BookRowCard(book)
            }
        }
        if (rows.isEmpty() && filter != ContentFilter.Books && (filter != ContentFilter.All || books.isNullOrEmpty())) {
            item {
                EmptyHint(
                    when (filter) {
                        ContentFilter.Articles -> t("এখনো কোনো প্রবন্ধ জমা দেননি।")
                        ContentFilter.Songs -> t("এখনো কোনো গান জমা দেননি।")
                        ContentFilter.Books -> t("এখনো কোনো বই জমা দেননি।")
                        ContentFilter.All -> t("এখনো কোনো প্রবন্ধ, গান বা বই জমা দেননি।")
                    }
                )
            }
        } else if (rows.isNotEmpty()) {
            items(rows.take(limit), key = { it.id }) { row ->
                ContentCard(
                    row = row,
                    highlighted = highlightOn && row.id == focusId,
                    onOpen = {
                        val article = row.article
                        when {
                            article == null -> {
                                if (!isPublishedStatus(row.status)) {
                                    AppToasts.show(tNow("অ্যাডমিনের অনুমোদনের পর গানটি এখানে বাজবে।"))
                                    return@ContentCard
                                }
                                // A published song opens in the player, with only
                                // published dashboard songs in its queue.
                                val track = row.music?.toMusicTrack() ?: return@ContentCard
                                if (track.hasPlayableSource()) {
                                    player.play(track, musicQueue.ifEmpty { listOf(track) }, expand = true)
                                } else {
                                    AppToasts.show(tNow("এই গানের অডিও ফাইল নেই।"))
                                }
                            }
                            isPublishedStatus(article.status) -> scope.launch {
                                // Published: straight into the app. If the blog
                                // cannot be opened after all — the conversion can
                                // still be sitting as a draft — the preview is a
                                // better landing than an error screen.
                                if (!onOpenArticle(article)) preview = article
                            }
                            else -> preview = article
                        }
                    }
                )
            }
            if (limit < rows.size) {
                item {
                    OutlinedButton(
                        onClick = { limit = (limit + PAGE_SIZE).coerceAtMost(rows.size) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(t("আরও দেখুন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }

    preview?.let { article ->
        ArticlePreviewDialog(article = article, onDismiss = { preview = null })
    }
}

/** One submitted book in the content lists: its title, date and moderation status. */
@Composable
private fun BookRowCard(book: SupabaseClient.ReaderBookSummary) {
    Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(book.title, fontFamily = LocalAppFont.current)
                if (book.createdAt.length >= 10) {
                    Text(
                        book.createdAt.take(10),
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(11),
                        lineHeight = leading(11),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ContentStatusChip(status = book.status)
        }
    }
}

/**
 * How a submission will look once it is published.
 *
 * The card in the list carries a status, and a reader who taps a piece that is
 * still pending needs to see what they sent rather than an error, so the same
 * body renderer the article screen uses draws the submission here.
 */
@Composable
private fun ArticlePreviewDialog(article: SubmittedBlogRecord, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f)
                .testTag("content_preview_dialog")
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = t("এভাবে প্রকাশিত হবে"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(15),
                        lineHeight = leading(15),
                        modifier = Modifier.weight(1f)
                    )
                    ContentStatusChip(status = article.status)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = t("বন্ধ করুন"))
                    }
                }
                Hairline()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (article.thumbnail.isNotBlank()) {
                        AsyncImage(
                            model = article.thumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Text(
                        text = article.title.ifBlank { tNow("শিরোনামহীন") },
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(21),
                        lineHeight = leading(21)
                    )
                    if (article.contentTitle.isNotBlank()) {
                        Text(
                            text = article.contentTitle,
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(15),
                            lineHeight = leading(15),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = listOf(article.writerName, article.writerDesignation)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(13),
                        lineHeight = leading(13),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Hairline()
                    RichHtmlArticleBody(
                        html = article.content,
                        fontSizeSp = 16f,
                        lineSpacingMultiplier = 1.35f,
                        // Nothing to open inside a preview: the body is there
                        // to be read, and a link in a submission that is not
                        // live should not walk the reader out of the dashboard.
                        onOpenLink = { AppToasts.show(tNow("প্রকাশিত হলে লিংকটি কাজ করবে।")) }
                    )
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

private data class ContentRow(
    val id: String,
    val isMusic: Boolean,
    val title: String,
    val subtitle: String,
    /** Raw moderation status; the chip on the card is what translates it. */
    val status: String,
    val thumbnail: String,
    val article: SubmittedBlogRecord?,
    val music: SubmittedMusicRecord?,
    val createdAt: String
)

/** A song as the player wants it. The catalogue row is the only source here. */
private fun SubmittedMusicRecord.toMusicTrack(): MusicTrack = MusicTrack(
    id = id,
    title = title,
    artist = artist,
    album = album,
    genre = genre,
    description = "",
    thumbnailUrl = thumbnailUrl,
    audioUrl = audioUrl,
    durationSeconds = 0,
    fileSizeMb = 0.0
)

@Composable
private fun CommentPane(
    comments: List<CommentRecord>,
    focusId: String = "",
    onOpen: (CommentRecord) -> Unit
) {
    var limit by remember { mutableIntStateOf(PAGE_SIZE) }
    val listState = rememberLazyListState()
    // Notice related ids may be the comment's own id (DB trigger) or the
    // article's blog id (app-generated inbox sync) — accept both.
    val focusedComment = remember(focusId, comments) {
        if (focusId.isBlank()) null
        else comments.firstOrNull { it.id == focusId || it.blogId == focusId }
    }
    // Highlight the focused card (opened from a notice) until it fades.
    var highlightOn by remember(focusId) { mutableStateOf(focusId.isNotBlank()) }

    // Widen the page window so the focused card is visible without
    // tapping "আরও দেখুন" first.
    LaunchedEffect(focusId, focusedComment, comments) {
        if (focusedComment == null) return@LaunchedEffect
        val idx = comments.indexOf(focusedComment)
        if (idx >= 0 && idx >= limit) limit = (idx + 1).coerceAtMost(comments.size)
    }
    // Scroll once the focused card is inside the rendered window.
    LaunchedEffect(focusId, focusedComment, comments, limit) {
        if (focusedComment == null) return@LaunchedEffect
        val idx = comments.indexOf(focusedComment)
        if (idx in 0 until minOf(comments.size, limit)) {
            listState.animateScrollToItem(idx)
        }
    }
    LaunchedEffect(focusId) {
        if (focusId.isBlank()) return@LaunchedEffect
        delay(3000)
        highlightOn = false
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (comments.isEmpty()) {
            item { EmptyHint(t("আপনার কোনো মন্তব্য পাওয়া যায়নি।")) }
        } else {
            items(comments.take(limit), key = { "c-${it.id}" }) { comment ->
                CommentStatusCard(
                    comment = comment,
                    highlighted = highlightOn && focusedComment != null && comment.id == focusedComment.id,
                    onOpen = { onOpen(comment) }
                )
            }
            if (limit < comments.size) {
                item {
                    OutlinedButton(
                        onClick = { limit = (limit + PAGE_SIZE).coerceAtMost(comments.size) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(t("আরও দেখুন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
private fun MessagePane(
    messages: List<AdminMessageRecord>,
    saving: Boolean,
    focusMessageId: String,
    onSend: (String) -> Unit,
    onReload: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var body by remember { mutableStateOf("") }
    var attaching by remember { mutableStateOf(false) }
    var pendingUrls by remember { mutableStateOf(listOf<String>()) }
    var previewUrl by remember { mutableStateOf<String?>(null) }
    val ordered = remember(messages) { messages.sortedBy { it.createdAt } }
    var window by remember { mutableIntStateOf(MESSAGE_WINDOW) }
    val visible = remember(ordered, window) { ordered.takeLast(window.coerceAtMost(ordered.size.coerceAtLeast(0))) }
    val listState = rememberLazyListState()

    LaunchedEffect(ordered.lastOrNull()?.id) {
        if (visible.isNotEmpty()) listState.scrollToItem(visible.lastIndex)
    }
    LaunchedEffect(focusMessageId, visible) {
        if (focusMessageId.isBlank()) return@LaunchedEffect
        val idx = visible.indexOfFirst { it.id == focusMessageId }
        if (idx >= 0) listState.animateScrollToItem(idx)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            attaching = true
            val mime = context.contentResolver.getType(uri).orEmpty()
            val result = if (mime.contains("pdf", true) || uri.toString().endsWith(".pdf", true)) {
                val preview = renderPdfPreview(context, uri)
                if (preview != null) {
                    ImgBbUploader.uploadBitmap(preview, "pdf_${System.currentTimeMillis()}")
                } else {
                    Result.failure(IllegalArgumentException(tNow("পিডিএফ পড়া যায়নি।")))
                }
            } else {
                ImgBbUploader.uploadFromUri(context, uri, "msg_${System.currentTimeMillis()}")
            }
            result.onSuccess { image ->
                val url = image.displayUrl.ifBlank { image.url }
                pendingUrls = pendingUrls + url
                if (mime.contains("pdf", true)) {
                    body = if (body.isBlank()) tNow("📎 পিডিএফ সংযুক্ত") else body
                }
            }
            attaching = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (window < ordered.size) {
                    item(key = "older") {
                        TextButton(
                            onClick = { window = (window + MESSAGE_WINDOW).coerceAtMost(ordered.size) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t("আগের বার্তা লোড করুন"), fontFamily = LocalAppFont.current)
                        }
                    }
                }
                if (ordered.isEmpty()) {
                    item { EmptyHint(t("অ্যাডমিনকে প্রশ্ন বা অনুরোধ পাঠান। উত্তর এখানে দেখাবে।")) }
                }
                items(visible, key = { it.id }) { item ->
                    ChatBubble(item, onOpenImage = { previewUrl = it })
                }
            }
            IconButton(
                onClick = {
                    if (visible.isNotEmpty()) {
                        scope.launch { listState.animateScrollToItem(visible.lastIndex) }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .testTag("dashboard_scroll_latest")
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = t("নিচে যান"))
            }
        }

        if (pendingUrls.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pendingUrls.forEach { url ->
                    Box {
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 80.dp, max = 220.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { previewUrl = url }
                        )
                        IconButton(
                            onClick = { pendingUrls = pendingUrls.filterNot { it == url } },
                            modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = t("সরান"))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onReload, modifier = Modifier.testTag("dashboard_admin_message_reload")) {
                Icon(Icons.Default.Refresh, contentDescription = t("রিলোড"))
            }
            IconButton(
                onClick = { picker.launch("*/*") },
                enabled = !attaching,
                modifier = Modifier.testTag("dashboard_admin_message_attach")
            ) {
                Icon(Icons.Default.AttachFile, contentDescription = t("ছবি বা পিডিএফ"))
            }
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(t("বার্তা"), fontFamily = LocalAppFont.current) },
                minLines = 1,
                maxLines = 4,
                modifier = Modifier.weight(1f).testTag("dashboard_admin_message_body")
            )
            IconButton(
                onClick = {
                    val extra = pendingUrls.joinToString("\n") { it }
                    val payload = listOf(body.trim(), extra).filter { it.isNotBlank() }.joinToString("\n\n")
                    onSend(payload)
                    body = ""
                    pendingUrls = emptyList()
                },
                enabled = !saving && !attaching && (body.isNotBlank() || pendingUrls.isNotEmpty()),
                modifier = Modifier.testTag("dashboard_admin_message_send")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = t("পাঠান"))
            }
        }
    }

    val openPreview = previewUrl
    if (openPreview != null) {
        ImagePreviewDialog(url = openPreview, onDismiss = { previewUrl = null })
    }
}

@Composable
private fun ImagePreviewDialog(url: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
            contentAlignment = Alignment.Center
        ) {
            ZoomableChatImage(url = url)
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = t("বন্ধ"), tint = Color.White)
            }
        }
    }
}

@Composable
private fun ZoomableChatImage(url: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var lastTapAt by remember { mutableLongStateOf(0L) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val touchSlop = viewConfiguration.touchSlop
                    var zoom = 1f
                    var pan = Offset.Zero
                    var pastTouchSlop = false
                    var pinched = false
                    do {
                        val event = awaitPointerEvent()
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2) pinched = true
                        if (!pastTouchSlop) {
                            zoom *= zoomChange
                            pan += panChange
                            val minDim = kotlin.math.min(size.width, size.height).toFloat()
                            val zoomMotion = kotlin.math.abs(1f - zoom) * minDim
                            if (pinched || zoomMotion > touchSlop || pan.getDistance() > touchSlop) {
                                pastTouchSlop = true
                            }
                        }
                        if (pastTouchSlop) {
                            val next = (scale * zoomChange).coerceIn(1f, 6f)
                            scale = next
                            offset = if (next <= 1.01f) Offset.Zero else offset + panChange
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (!pastTouchSlop && !pinched) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapAt < 300L) {
                            lastTapAt = 0L
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.75f
                            }
                        } else {
                            lastTapAt = now
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = url,
            contentDescription = t("ছবি"),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

@Composable
private fun ChatBubble(item: AdminMessageRecord, onOpenImage: (String) -> Unit) {
    val fromAdmin = item.isFromAdmin
    val images = remember(item.body) { messageAttachmentUrls(item.body) }
    val text = images.fold(item.body) { acc, url -> acc.replace(url, "") }.trim()
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            border = cardBorder(),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (fromAdmin) 4.dp else 16.dp,
                bottomEnd = if (fromAdmin) 16.dp else 4.dp
            ),
            color = if (fromAdmin) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .align(if (fromAdmin) Alignment.CenterStart else Alignment.CenterEnd)
                .widthIn(max = 320.dp)
                .testTag("dashboard_message_${item.id}")
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (fromAdmin) t("অ্যাডমিন") else t("আপনি"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(11),
                    lineHeight = leading(11)
                )
                if (text.isNotBlank()) {
                    Text(text, fontFamily = LocalAppFont.current, fontSize = textSize(15), lineHeight = leading(15))
                }
                images.forEach { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = tNow("সংযুক্তি"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 360.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenImage(url) }
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.createdAt.isNotBlank()) {
                        Text(
                            formatBengaliDateTime(item.createdAt),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(10),
                            lineHeight = leading(10),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!fromAdmin) {
                        Icon(
                            imageVector = if (item.isRead) Icons.Default.DoneAll else Icons.Default.Done,
                            contentDescription = if (item.isRead) t("দেখা হয়েছে") else t("পাঠানো হয়েছে"),
                            tint = if (item.isRead) TickGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Everyone who follows the signed-in reader (077), opened from the
 * "{n} অনুসারী" text on the dashboard header. `followers` is null while
 * the first read is in flight; a row opens that reader's public page.
 */
@Composable
private fun FollowerListDialog(
    followers: List<FollowerRecord>?,
    onDismiss: () -> Unit,
    onOpenFollower: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .testTag("follower_list_modal")
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (followers == null) {
                            t("অনুসারীগণ")
                        } else {
                            tNow("{1} অনুসারী", toBengaliNumeral(followers.size))
                        },
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(18),
                        lineHeight = leading(18)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = t("বন্ধ করুন"))
                    }
                }
                when {
                    followers == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    followers.isEmpty() -> {
                        Text(
                            text = t("এখনো কোনো অনুসারী নেই"),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(14),
                            lineHeight = leading(14),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(followers, key = { it.followerId }) { follower ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenFollower(follower.followerId) }
                                        .padding(8.dp)
                                        .testTag("follower_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(shape = CircleShape, modifier = Modifier.size(44.dp)) {
                                        if (follower.avatarUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = follower.avatarUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                                            )
                                        } else {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(22.dp))
                                            }
                                        }
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = follower.fullName.ifBlank { tNow("পাঠক") },
                                            fontFamily = LocalAppFont.current,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = textSize(15),
                                            lineHeight = leading(15),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (follower.designation.isNotBlank()) {
                                            Text(
                                                text = follower.designation,
                                                fontFamily = LocalAppFont.current,
                                                fontSize = textSize(12),
                                                lineHeight = leading(12),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
}

@Composable
private fun UserInfoCard(
    user: UserProfile?,
    onEditProfile: () -> Unit,
    followerCount: Int? = null,
    onFollowersClick: () -> Unit
) {
    val name = user?.composedFullName().orEmpty().ifBlank { tNow("পাঠক") }
    val designation = user?.designation.orEmpty().ifBlank { "—" }
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_user_info")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, modifier = Modifier.size(64.dp).border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape)) {
                if (!user?.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = user?.avatarUrl,
                        contentDescription = t("প্রোফাইল ছবি"),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(36.dp))
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold, fontSize = textSize(20), lineHeight = leading(20))
                Text(
                    designation,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (followerCount != null) {
                    Text(
                        text = tNow("{1} অনুসারী", toBengaliNumeral(followerCount)),
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(12),
                        lineHeight = leading(12),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        // Tapping the count opens the follower list (077).
                        modifier = Modifier
                            .testTag("dashboard_followers")
                            .clickable { onFollowersClick() }
                    )
                }
            }
            IconButton(
                onClick = onEditProfile,
                modifier = Modifier.testTag("dashboard_edit_profile")
            ) {
                Icon(Icons.Default.Edit, contentDescription = t("প্রোফাইল সম্পাদনা"))
            }
        }
    }
}

@Composable
private fun MetricsGrid(
    metrics: ReaderMetrics,
    booksCount: Int?,
    guideTargets: MutableMap<String, Rect>,
    guideActive: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("dashboard_metrics").spotlightAnchor("metrics", guideTargets, guideActive)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(t("প্রবন্ধ"), if (metrics.articlesAvailable) metrics.totalArticles.toString() else "—", Icons.AutoMirrored.Filled.Article, Modifier.weight(1f))
            MetricCard(t("গান"), if (metrics.songsAvailable) metrics.songs.toString() else "—", Icons.Default.MusicNote, Modifier.weight(1f))
            MetricCard(t("বই"), booksCount?.toString() ?: "—", Icons.Default.MenuBook, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(t("অপেক্ষমাণ"), if (metrics.articlesAvailable) metrics.pendingArticles.toString() else "—", Icons.Default.HourglassTop, Modifier.weight(1f))
            MetricCard(t("প্রকাশিত"), if (metrics.articlesAvailable) metrics.publishedArticles.toString() else "—", Icons.Default.Publish, Modifier.weight(1f))
            MetricCard(t("মন্তব্য"), if (metrics.commentsAvailable) metrics.comments.toString() else "—", Icons.Default.Comment, Modifier.weight(1f))
        }
        // The total first, then the split below it, so the numbers can be read
        // top to bottom: parts, people, and the minutes actually heard.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                t("ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.totalViews) else "—",
                Icons.Default.Visibility,
                Modifier.weight(1f)
            )
            MetricCard(
                t("প্রবন্ধ ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.articleViews) else "—",
                Icons.AutoMirrored.Filled.Article,
                Modifier.weight(1f)
            )
            MetricCard(
                t("গান ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.musicViews) else "—",
                Icons.Default.MusicNote,
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                t("আলোচনা ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.forumViews) else "—",
                Icons.Default.Forum,
                Modifier.weight(1f)
            )
            MetricCard(
                t("পাঠক"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.visitors) else "—",
                Icons.Default.Groups,
                Modifier.weight(1f)
            )
            MetricCard(
                t("নিবন্ধিত ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.registeredViews) else "—",
                Icons.Default.HowToReg,
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                t("অতিথি ভিউ"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.guestViews) else "—",
                Icons.Default.PersonOutline,
                Modifier.weight(1f)
            )
            MetricCard(
                t("শোনা মিনিট"),
                if (metrics.viewsAvailable) toBengaliNumeral(metrics.minutesListened) else "—",
                Icons.Default.Timer,
                Modifier.weight(1f)
            )
        }
        Text(t("আপনার গানে শ্রোতাদের মোট শোনার সময় (মিনিট)"),
            fontFamily = LocalAppFont.current, fontSize = textSize(11), lineHeight = leading(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The reader's own points, on their dashboard.
 *
 * Lifetime is the headline; the month is beside it, because that is the figure
 * the board ranks. The parts are listed underneath so the number is never just a
 * number — the same weights the contributor page explains.
 */
@Composable
private fun ContributorPointsCard(score: ContributorScore, modifier: Modifier = Modifier) {
    val tokens = LocalEditorialTokens.current
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_points")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Stars,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = t("অবদান পয়েন্ট"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(15),
                    lineHeight = leading(15)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = t("{1} পয়েন্ট", toBengaliNumeral(score.lifetime.points)),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(18),
                    lineHeight = leading(18),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = t("{1} মাসে {2} পয়েন্ট", monthLabel(score.monthKey), toBengaliNumeral(score.month.points)),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12),
                lineHeight = leading(12),
                color = tokens.inkMuted
            )
            Hairline()
            PointsBreakdown(score.lifetime)
        }
    }
}

/** What the score is made of, in the reader's own numbers. */
@Composable
private fun PointsBreakdown(stats: ContributionStats) {
    val tokens = LocalEditorialTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        BreakdownItem(t("প্রবন্ধ"), stats.articles, Icons.AutoMirrored.Filled.Article, tokens.inkMuted)
        BreakdownItem(t("গান"), stats.songs, Icons.Default.MusicNote, tokens.inkMuted)
        BreakdownItem(t("মন্তব্য"), stats.comments, Icons.Default.Comment, tokens.inkMuted)
        BreakdownItem(t("ভিউ"), stats.views.toInt(), Icons.Default.Visibility, tokens.inkMuted)
        BreakdownItem(t("মিনিট"), stats.minutes, Icons.Default.Timer, tokens.inkMuted)
        BreakdownItem(t("আলোচনা"), stats.discussions, Icons.Default.Forum, tokens.inkMuted)
        BreakdownItem(t("উত্তর"), stats.replies, Icons.Default.Reply, tokens.inkMuted)
    }
}

@Composable
private fun BreakdownItem(
    label: String,
    value: Int,
    icon: ImageVector,
    tint: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text = toBengaliNumeral(value),
            fontFamily = LocalAppFont.current,
            fontWeight = FontWeight.Bold,
            fontSize = textSize(13),
            lineHeight = leading(13)
        )
        Text(text = label, fontFamily = LocalAppFont.current, fontSize = textSize(10), lineHeight = leading(10), color = tint)
    }
}

@Composable
private fun MetricCard(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Surface(
        border = cardBorder(),
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold, fontSize = textSize(20), lineHeight = leading(20))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    label,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12),
                    lineHeight = leading(12),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(text, fontFamily = LocalAppFont.current, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun NotificationCard(
    notice: UserNotificationRecord,
    onOpen: () -> Unit
) {
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(14.dp),
        color = if (notice.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("dashboard_notice_${notice.id}")
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                imageVector = when {
                    notice.isForum || notice.isForumLive -> Icons.Default.Forum
                    notice.isArticleLive || notice.isComment -> Icons.Default.Comment
                    notice.isAdminMessage || notice.kind == "staff_notice" -> Icons.Default.Mail
                    else -> Icons.AutoMirrored.Filled.Article
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = if (notice.isLiveKind) liveNotificationText(notice) else notice.title,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold
                )
                if (notice.body.isNotBlank()) {
                    Text(notice.body, fontFamily = LocalAppFont.current, fontSize = textSize(13), lineHeight = leading(13), maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    when {
                        notice.isForumLive -> t("ফোরাম")
                        notice.isArticleLive -> t("মন্তব্য")
                        notice.isFollowedArticle -> t("প্রবন্ধ")
                        notice.isNewFollower -> t("অনুসারী")
                        notice.isForumReply -> t("ফোরাম · উত্তর")
                        notice.isForumThread -> t("ফোরাম · আলোচনা")
                        notice.isComment -> t("মন্তব্য")
                        notice.isAdminMessage || notice.kind == "staff_notice" -> t("বার্তা")
                        notice.isArticle -> t("প্রবন্ধ")
                        else -> notice.kind
                    },
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(11),
                    lineHeight = leading(11),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            // Every row opens something, so it carries a chevron like any other
            // navigable list item.
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .size(18.dp)
            )
        }
    }
}

@Composable
private fun ContentCard(row: ContentRow, highlighted: Boolean = false, onOpen: () -> Unit) {
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
        tonalElevation = if (highlighted) 3.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("dashboard_content_${row.id}")
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (row.thumbnail.isNotBlank()) {
                    AsyncImage(
                        model = row.thumbnail,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        if (row.isMusic) Icons.Default.MusicNote else Icons.AutoMirrored.Filled.Article,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(row.title, fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (row.isMusic) t("গান · {1}", row.subtitle) else row.subtitle,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12),
                    lineHeight = leading(12),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Where the piece stands, on the right of the card where a reader
            // scans for it: pending, published, rejected, under review.
            ContentStatusChip(
                status = row.status,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .padding(start = 6.dp)
            )
        }
    }
}

/**
 * The state of one submission as a small chip.
 *
 * Tinted rather than coloured text so it stays readable on the light and the
 * dark surface the card is drawn on.
 */
@Composable
private fun ContentStatusChip(status: String, modifier: Modifier = Modifier) {
    val label = statusLabel(status)
    if (label.isBlank()) return
    val tint = when (status.lowercase()) {
        "published", "publish", "approved" -> Color(0xFF2E9E5B)
        "rejected" -> Color(0xFFE05252)
        "reviewed" -> Color(0xFF4A90D9)
        else -> Color(0xFFD98A1F)
    }
    Surface(
        color = tint.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            fontFamily = LocalAppFont.current,
            fontSize = textSize(11),
            lineHeight = leading(11),
            fontWeight = FontWeight.Bold,
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CommentStatusCard(comment: CommentRecord, highlighted: Boolean = false, onOpen: () -> Unit) {
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
        tonalElevation = if (highlighted) 3.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("dashboard_comment_${comment.id}")
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.Comment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                if (comment.blogTitle.isNotBlank()) {
                    Text(comment.blogTitle, fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold, fontSize = textSize(13), lineHeight = leading(13))
                }
                Text(comment.content, fontFamily = LocalAppFont.current, fontSize = textSize(14), lineHeight = leading(14), maxLines = 4, overflow = TextOverflow.Ellipsis)
                Text(
                    if (comment.isPublished) t("প্রকাশিত") else t("পর্যালোচনায়"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12),
                    lineHeight = leading(12),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun statusLabel(status: String): String {
    return when (status.lowercase()) {
        "pending" -> tNow("অপেক্ষমাণ")
        "published", "publish", "approved" -> tNow("প্রকাশিত")
        "rejected" -> tNow("প্রত্যাখ্যাত")
        "reviewed" -> tNow("পর্যালোচিত")
        else -> status
    }
}

/** Whether the piece is out in the app, and so has somewhere to open to. */
private fun isPublishedStatus(status: String): Boolean {
    val value = status.lowercase()
    return value == "published" || value == "approved" || value == "publish"
}

private fun renderPdfPreview(context: android.content.Context, uri: Uri): Bitmap? {
    return runCatching {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
        pfd.use { descriptor ->
            val renderer = PdfRenderer(descriptor)
            renderer.use { pdf ->
                if (pdf.pageCount <= 0) return null
                pdf.openPage(0).use { page ->
                    val bitmap = Bitmap.createBitmap(
                        page.width.coerceAtLeast(1),
                        page.height.coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888
                    )
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }
    }.getOrNull()
}
