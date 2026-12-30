package com.ningshingche.app.ui.reader

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ningshingche.app.ui.editorial.EditorialSpace
import com.ningshingche.app.ui.components.SpotlightTutorialOverlay
import com.ningshingche.app.ui.components.SpotlightTutorialStep
import com.ningshingche.app.data.remote.UserNotificationRecord
import com.ningshingche.app.data.remote.shortDateTime
import com.ningshingche.app.notifications.liveNotificationText
import com.ningshingche.app.ui.components.spotlightAnchor
import com.ningshingche.app.ui.screens.ContributorList
import com.ningshingche.app.ui.screens.HomeForumBlock
import com.ningshingche.app.ui.screens.monthNameOf
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.LocalAppFont
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import com.ningshingche.app.data.portal.ArticleSummary
import com.ningshingche.app.data.portal.AuthorRef
import com.ningshingche.app.data.portal.CategoryRef
import com.ningshingche.app.data.portal.Contributor
import com.ningshingche.app.data.portal.ForumDiscussion
import com.ningshingche.app.data.portal.PdfBook
import com.ningshingche.app.data.portal.VideoItem
import com.ningshingche.app.ui.components.LocalMusicController
import com.ningshingche.app.ui.components.AccountHeaderButton
import com.ningshingche.app.ui.components.HomeSkeletonLayout
import com.ningshingche.app.ui.editorial.ArticleRail
import com.ningshingche.app.ui.editorial.ArticleRow
import com.ningshingche.app.ui.editorial.AuthorRail
import com.ningshingche.app.ui.editorial.CategoryRail
import com.ningshingche.app.ui.editorial.EmptyState
import com.ningshingche.app.ui.editorial.ErrorState
import com.ningshingche.app.ui.editorial.GalleryGrid
import com.ningshingche.app.ui.editorial.GalleryModalDialog
import com.ningshingche.app.ui.editorial.VideoPlayerDialog
import com.ningshingche.app.ui.editorial.Hairline
import com.ningshingche.app.ui.editorial.HeroArticleCard
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.NumberedArticleCard
import com.ningshingche.app.ui.editorial.PdfRail
import com.ningshingche.app.ui.editorial.SectionHeader
import com.ningshingche.app.ui.editorial.MusicRail
import com.ningshingche.app.ui.editorial.VideoRail
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

/**
 * Home — the magazine's front page.
 *
 * Structure, top to bottom:
 * masthead (Fixed top bar with animated hamburger & logo) →
 * hero carousel (auto sliding, is_slider filter) →
 * category rail (first article thumb backdrop, app font) →
 * featured rail (is_featured filter, All Featured navigation) →
 * numbered specials →
 * gallery strip (in-app modal dialog) →
 * PDF shelf (in-app PDF reader) →
 * video rail →
 * running latest list.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onArticleClick: (String) -> Unit,
    onCategoryClick: (CategoryRef) -> Unit,
    onAuthorClick: (AuthorRef) -> Unit,
    onPdfClick: (PdfBook) -> Unit,
    onSeeAllPdf: (() -> Unit)? = null,
    onSeeAllLatest: () -> Unit,
    onSeeAllFeatured: () -> Unit = {},
    onSeeAllCategories: (() -> Unit)? = null,
    onSeeAllSpecial: (() -> Unit)? = null,
    onSeeAllVideos: () -> Unit = {},
    onSeeAllMusic: () -> Unit = {},
    onSeeAllContributors: () -> Unit = {},
    onSeeAllAuthors: (() -> Unit)? = null,
    onContributorClick: (String) -> Unit = {},
    /** সাম্প্রতিক আলোচনা: the five newest threads, for a signed-in reader. */
    onForumDiscussionClick: (String) -> Unit = {},
    onSeeAllForum: () -> Unit = {},
    onLoginClick: () -> Unit = {},
    onDashboardClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    /** Unseen live notices, for the bell's list and badge (060+). */
    liveNotifications: List<UserNotificationRecord> = emptyList(),
    /** A bell row tapped: jump straight to what it announces. */
    onLiveNotificationOpen: (UserNotificationRecord) -> Unit = {},
    /** Writers this reader follows (063), for the rail's follow buttons. */
    followingAuthorIds: Set<String> = emptySet(),
    onToggleAuthorFollow: ((String) -> Unit)? = null,
    /** Batch follower totals for the writers rail (063): one read for all cards. */
    loadAuthorFollowerCounts: suspend (List<String>) -> Map<String, Int> = { emptyMap() },
    followingUserIds: Set<String> = emptySet(),
    onToggleUserFollow: ((String) -> Unit)? = null,
    // The contributors board sits in the account menu, next to the profile.
    onContributorsClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    isSignedIn: Boolean = false,
    currentUserId: String? = null,
    avatarUrl: String = "",
    onNavigate: (String) -> Unit = {},
    onOpenLink: (String) -> Unit = {},
    /** First-time home guide, shown only here on the home page itself. */
    homeTutorialComplete: Boolean = true,
    onHomeTutorialFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()
    val contributors by viewModel.contributors.collectAsState()
    val contributorsError by viewModel.contributorsError.collectAsState()
    val contributorsRefused by viewModel.contributorsRefused.collectAsState()
    val contributorsMonth by viewModel.contributorsMonth.collectAsState()
    val forumLatest by viewModel.forumLatest.collectAsState()
    val forumLatestError by viewModel.forumLatestError.collectAsState()
    val forumLatestLoading by viewModel.forumLatestLoading.collectAsState()
    // Both sections are for registered readers, and both requests are gated in the
    // view model: a guest never asks for either.
    LaunchedEffect(isSignedIn) {
        viewModel.loadContributors(isSignedIn)
        viewModel.loadForumLatest(isSignedIn)
    }
    val offlineNotice by viewModel.offlineNotice.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Follower totals for the writers rail (063): one batch read paints a
    // counter on every card, and a tap on a card's follow icon moves its own
    // counter at once. The wrapper lives here, where the counts state is.
    var authorFollowerCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(state) {
        val ready = state as? HomeUiState.Ready ?: return@LaunchedEffect
        val ids = ready.feed.authors.map { it.id }
        if (ids.isNotEmpty()) {
            authorFollowerCounts =
                runCatching { loadAuthorFollowerCounts(ids) }.getOrDefault(emptyMap())
        }
    }
    val toggleAuthorFollowNow: ((String) -> Unit)? = onToggleAuthorFollow?.let { toggle ->
        { id ->
            val wasFollowing = id in followingAuthorIds
            toggle(id)
            val base = authorFollowerCounts[id] ?: 0
            authorFollowerCounts = authorFollowerCounts +
                (id to (base + if (wasFollowing) -1 else 1).coerceAtLeast(0))
        }
    }

    // First-time home guide: spotlight steps over the real controls, shown
    // only on this page and only until finished or skipped. It starts once
    // the feed has loaded, so every anchor it names is on screen.
    val homeTutorialTargets = remember { mutableStateMapOf<String, Rect>() }
    var homeSteps by remember { mutableStateOf<List<SpotlightTutorialStep>>(emptyList()) }
    var homeStep by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state) {
        val ready = state as? HomeUiState.Ready ?: return@LaunchedEffect
        if (!homeTutorialComplete && homeStep < 0 && homeSteps.isEmpty()) {
            homeSteps = homeTutorialSteps(
                isSignedIn = isSignedIn,
                hasHero = ready.feed.settings.heroSliderEnabled && ready.feed.hero.isNotEmpty(),
                hasCategories = ready.feed.categories.isNotEmpty(),
                hasLatest = ready.feed.latest.isNotEmpty()
            )
            homeStep = 0
        }
    }
    val finishHomeTutorial = {
        homeStep = -1
        onHomeTutorialFinished()
    }
    // Android Back while scrolled down first returns to the top of Home.
    RegisterScrollToTop {
        if (listState.canScrollBackward) {
            coroutineScope.launch { listState.animateScrollToItem(0) }
            true
        } else {
            false
        }
    }
    val isRefreshing = (state as? HomeUiState.Ready)?.isRefreshing == true
    val pullToRefreshState = rememberPullToRefreshState()

    LaunchedEffect(offlineNotice) {
        offlineNotice?.let { snackbarHostState.showSnackbar(it) }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    // No text "Ningshing Che" as per design mandate
                },
                navigationIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        // Brand wordmark (text, not the logo image). Tapping it
                        // scrolls the feed back to the top.
                        Text(
                            text = tNow("নিংশিং চে"),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(21),
                            lineHeight = textSize(24),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(0)
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("brand_wordmark_home_button")
                        )
                    }
                },
                actions = {
                    Box(Modifier.spotlightAnchor("account", homeTutorialTargets)) {
                        AccountHeaderButton(
                        isSignedIn = isSignedIn,
                        avatarUrl = avatarUrl,
                        onLoginClick = onLoginClick,
                        onDashboardClick = onDashboardClick,
                        onProfileClick = onProfileClick,
                        onContributorsClick = onContributorsClick,
                            onLogoutClick = onLogoutClick
                        )
                    }
                    Box {
                        var bellOpen by remember { mutableStateOf(false) }
                        IconButton(
                            onClick = { bellOpen = true },
                            modifier = Modifier
                                .testTag("home_notifications_button")
                                .spotlightAnchor("notifications", homeTutorialTargets)
                        ) {
                            BadgedBox(
                                badge = {
                                    if (liveNotifications.isNotEmpty()) {
                                        Badge {
                                            Text(
                                                text = liveNotifications.size.coerceAtMost(99).toString(),
                                                fontFamily = LocalAppFont.current,
                                                fontSize = textSize(10),
                                                lineHeight = leading(10)
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = tNow("বিজ্ঞপ্তি"))
                            }
                        }
                        DropdownMenu(
                            expanded = bellOpen,
                            onDismissRequest = { bellOpen = false },
                            modifier = Modifier
                                .widthIn(max = 320.dp)
                                .testTag("home_notifications_menu")
                        ) {
                            if (liveNotifications.isEmpty()) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = tNow("কোনো নতুন বিজ্ঞপ্তি নেই"),
                                            fontFamily = LocalAppFont.current
                                        )
                                    },
                                    onClick = { bellOpen = false },
                                    enabled = false
                                )
                            } else {
                                liveNotifications.take(6).forEach { record ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = liveNotificationText(record),
                                                    fontFamily = LocalAppFont.current,
                                                    fontSize = textSize(13),
                                                    lineHeight = leading(13),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val stamp = shortDateTime(record.createdAt)
                                                if (stamp.isNotBlank()) {
                                                    Text(
                                                        text = stamp,
                                                        fontFamily = LocalAppFont.current,
                                                        fontSize = textSize(10.5),
                                                        lineHeight = leading(10.5),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            bellOpen = false
                                            onLiveNotificationOpen(record)
                                        }
                                    )
                                }
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = tNow("সব দেখুন"),
                                        fontFamily = LocalAppFont.current,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    bellOpen = false
                                    onNotificationsClick()
                                },
                                modifier = Modifier.testTag("home_notifications_see_all")
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.load(force = true) },
            state = pullToRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val current = state) {
                HomeUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HomeSkeletonLayout()
                    }
                }

                is HomeUiState.Error -> ErrorState(
                    message = current.message,
                    onRetry = { viewModel.load(force = true) },
                    modifier = Modifier.fillMaxSize()
                )

                is HomeUiState.Ready -> HomeContent(
                    feed = current.feed,
                    listState = listState,
                    contributors = contributors,
                    contributorsError = contributorsError,
                    contributorsRefused = contributorsRefused,
                    contributorsMonth = contributorsMonth,
                    forumLatest = forumLatest,
                    forumLatestLoading = forumLatestLoading,
                    forumLatestError = forumLatestError,
                    isSignedIn = isSignedIn,
                    onSeeAllContributors = onSeeAllContributors,
                    onSeeAllAuthors = onSeeAllAuthors,
                    onContributorClick = onContributorClick,
                    onRetryContributors = { viewModel.loadContributors(isSignedIn, force = true) },
                    onForumDiscussionClick = onForumDiscussionClick,
                    onSeeAllForum = onSeeAllForum,
                    onRetryForum = { viewModel.loadForumLatest(isSignedIn, force = true) },
                    onSignInClick = onLoginClick,
                    onArticleClick = onArticleClick,
                    onCategoryClick = onCategoryClick,
                    onAuthorClick = onAuthorClick,
                    onPdfClick = onPdfClick,
                    onSeeAllPdf = onSeeAllPdf,
                    onSeeAllLatest = onSeeAllLatest,
                    onSeeAllFeatured = onSeeAllFeatured,
                    onSeeAllCategories = onSeeAllCategories,
                    onSeeAllSpecial = onSeeAllSpecial,
                    onSeeAllVideos = onSeeAllVideos,
                    onSeeAllMusic = onSeeAllMusic,
                    followingAuthorIds = followingAuthorIds,
                    onToggleAuthorFollow = toggleAuthorFollowNow,
                    authorFollowerCounts = authorFollowerCounts,
                    followingUserIds = followingUserIds,
                    onToggleUserFollow = onToggleUserFollow,
                    currentUserId = currentUserId,
                    onNavigate = onNavigate,
                    onOpenLink = onOpenLink,
                    tutorialTargets = homeTutorialTargets
                )
            }
        }
    }

    if (homeStep >= 0) {
        SpotlightTutorialOverlay(
            step = homeSteps[homeStep.coerceIn(0, homeSteps.lastIndex)],
            stepIndex = homeStep,
            stepCount = homeSteps.size,
            targets = homeTutorialTargets,
            testTag = "home_tutorial",
            onNext = {
                if (homeStep >= homeSteps.lastIndex) finishHomeTutorial()
                else homeStep += 1
            },
            onSkip = finishHomeTutorial
        )
    }
    }
}

/**
 * The first-time home guide, in reading order. Steps for sections this feed
 * cannot offer (no hero, no categories, nothing latest yet) are left out,
 * and the account step follows whatever the avatar button does for this
 * reader. Shown only on the home page itself — never at app start.
 */
private fun homeTutorialSteps(
    isSignedIn: Boolean,
    hasHero: Boolean,
    hasCategories: Boolean,
    hasLatest: Boolean
): List<SpotlightTutorialStep> {
    val steps = mutableListOf(
        SpotlightTutorialStep(
            null,
            tNow("হোম গাইডে স্বাগতম"),
            tNow("কয়েক ধাপে হোম পাতার সব অংশ চিনে নিন — যেকোনো ধাপে এড়িয়ে যেতে পারেন।")
        ),
        SpotlightTutorialStep(
            "account",
            tNow("আপনার অ্যাকাউন্ট"),
            if (isSignedIn) {
                tNow("অবতার বোতামে ট্যাপ করলে ড্যাশবোর্ড, প্রোফাইল আর সেরা অবদানকারীর মেনু খুলবে।")
            } else {
                tNow("অবতার বোতামে ট্যাপ করলে সাইন ইন করা যাবে। সাইন ইন করলে মন্তব্য করা যাবে আর আলোচনায় অংশ নেওয়া যাবে।")
            }
        ),
        SpotlightTutorialStep(
            "notifications",
            tNow("বিজ্ঞপ্তি"),
            tNow("ঘণ্টা বোতামে ট্যাপ করলে নতুন বিজ্ঞপ্তির তালিকা খুলবে — একটি উত্তর, জবাব, প্রতিক্রিয়া বা মন্তব্যে ট্যাপ করলেই সরাসরি সেই জায়গায় পৌঁছে যাবেন।")
        )
    )
    if (hasHero) {
        steps += SpotlightTutorialStep(
            "hero",
            tNow("প্রচ্ছদের গল্প"),
            tNow("ঝলমলে গল্পগুলো এখানে নিজে নিজে স্লাইড হয়। যেকোনো ছবিতে ট্যাপ করলে পুরো প্রবন্ধ খুলবে।")
        )
    }
    if (hasCategories) {
        steps += SpotlightTutorialStep(
            "categories",
            tNow("বিভাগসমূহ"),
            tNow("বিষয় অনুযায়ী কার্ডগুলো এখানে আছে। একটি কার্ডে ট্যাপ করলে ওই বিভাগের সব প্রবন্ধ খুলবে।")
        )
    }
    if (hasLatest) {
        steps += SpotlightTutorialStep(
            "latest",
            tNow("সাম্প্রতিক প্রবন্ধ"),
            tNow("নিচে নামলেই নতুন প্রকাশিত প্রবন্ধগুলো পরপর আসবে — শিরোনামে ট্যাপ করলে পুরো প্রবন্ধ খুলবে।")
        )
    }
    steps += SpotlightTutorialStep(
        null,
        tNow("সব তৈরি!"),
        tNow("গাইড শেষ। চাইলে সেটিংস থেকে যেকোনো সময় আবার দেখতে পারেন।")
    )
    return steps
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeContent(
    feed: com.ningshingche.app.data.portal.HomeFeed,
    listState: LazyListState,
    contributors: List<Contributor>,
    contributorsError: String?,
    contributorsRefused: Boolean,
    contributorsMonth: String,
    forumLatest: List<ForumDiscussion>,
    forumLatestLoading: Boolean,
    forumLatestError: String?,
    isSignedIn: Boolean,
    onSeeAllContributors: () -> Unit,
    onSeeAllAuthors: (() -> Unit)? = null,
    onContributorClick: (String) -> Unit,
    onRetryContributors: () -> Unit,
    onForumDiscussionClick: (String) -> Unit,
    onSeeAllForum: () -> Unit,
    onRetryForum: () -> Unit,
    onSignInClick: () -> Unit,
    onArticleClick: (String) -> Unit,
    onCategoryClick: (CategoryRef) -> Unit,
    onAuthorClick: (AuthorRef) -> Unit,
    onPdfClick: (PdfBook) -> Unit,
    onSeeAllPdf: (() -> Unit)? = null,
    onSeeAllLatest: () -> Unit,
    onSeeAllFeatured: () -> Unit,
    onSeeAllCategories: (() -> Unit)? = null,
    onSeeAllSpecial: (() -> Unit)? = null,
    onSeeAllVideos: () -> Unit,
    onSeeAllMusic: () -> Unit,
    followingAuthorIds: Set<String> = emptySet(),
    onToggleAuthorFollow: ((String) -> Unit)? = null,
    authorFollowerCounts: Map<String, Int> = emptyMap(),
    followingUserIds: Set<String> = emptySet(),
    onToggleUserFollow: ((String) -> Unit)? = null,
    currentUserId: String? = null,
    onNavigate: (String) -> Unit = {},
    onOpenLink: (String) -> Unit = {},
    tutorialTargets: MutableMap<String, Rect>
) {
    val context = LocalContext.current
    val musicController = LocalMusicController.current
    LaunchedEffect(feed.music) {
        if (feed.music.isNotEmpty()) musicController.prefetchCatalog(feed.music)
    }
    // Index (not the item) so the viewer can page through the whole gallery.
    var selectedGalleryIndex by remember { mutableStateOf<Int?>(null) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }

    // Aggregate all articles for category thumb lookup
    val allArticles = remember(feed) {
        (feed.hero + feed.featured + feed.special + feed.latest).distinctBy { it.id }
    }

    // Filter hero slider articles: prioritize isSlider == true
    val heroArticles = remember(feed.hero) {
        val sliderOnly = feed.hero.filter { it.isSlider }
        if (sliderOnly.isNotEmpty()) sliderOnly else feed.hero
    }

    // Filter featured articles: prioritize isFeature == true
    val featuredArticles = remember(feed.featured, feed.latest) {
        val featOnly = feed.featured.filter { it.isFeature }
        if (featOnly.isNotEmpty()) featOnly else feed.featured
    }

    // Interactive in-app gallery viewer - swipe left/right for the next/previous photo.
    selectedGalleryIndex?.let { index ->
        GalleryModalDialog(
            items = feed.gallery,
            initialIndex = index,
            onDismiss = { selectedGalleryIndex = null },
            onShare = { item ->
                val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "${item.title}\n${item.description}\n${item.imageUrl}\n\nনিংশিং চে"
                    )
                    type = "text/plain"
                }
                context.startActivity(Intent.createChooser(sendIntent, tNow("ছবি শেয়ার করুন")))
            }
        )
    }

    // In-app video player (YouTube iframe / Facebook video plugin in a WebView).
    selectedVideo?.let { video ->
        VideoPlayerDialog(
            video = video,
            onDismiss = { selectedVideo = null },
            onOpenExternal = { url ->
                if (url.isNotBlank()) {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }
            }
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        // The scaffold already keeps the list clear of the system navigation
        // bar, and the mini player takes its own row at the bottom rather than
        // floating over the list, so a big trailing pad would only show as an
        // empty band under the footer.
        contentPadding = PaddingValues(bottom = EditorialSpace.xs)
    ) {
        // 1. Hero Section Carousel (Auto Sliding)
        if (feed.settings.heroSliderEnabled && heroArticles.isNotEmpty()) {
            item {
                Box(Modifier.spotlightAnchor("hero", tutorialTargets)) {
                    HeroCarousel(hero = heroArticles, onArticleClick = onArticleClick)
                }
            }
        }

        // 1b. সাম্প্রতিক আলোচনা — the forum's five newest threads, right under
        // the header. Registered readers only: the owner asked for that, and the
        // request is gated in the view model so a guest does not even make it.
        if (isSignedIn) {
            item {
                HomeForumBlock(
                    discussions = forumLatest,
                    loading = forumLatestLoading,
                    error = forumLatestError,
                    onDiscussionClick = onForumDiscussionClick,
                    onSeeAll = onSeeAllForum,
                    onRetry = onRetryForum,
                    modifier = Modifier.padding(
                        top = EditorialSpace.xs,
                        bottom = EditorialSpace.xs
                    )
                )
            }
        }

        // 3. Category Section (Visual Cards with first article thumbnail)
        if (feed.categories.isNotEmpty()) {
            item {
                Spacer(Modifier.height(EditorialSpace.xs))
                Box(Modifier.spotlightAnchor("categories", tutorialTargets)) {
                    CategoryRail(
                        categories = feed.categories,
                        articles = allArticles,
                        selectedSlug = null,
                        onSelect = onCategoryClick,
                        onSeeAll = onSeeAllCategories
                    )
                }
                Spacer(Modifier.height(EditorialSpace.sm))
                Hairline()
            }
        }

        // 4. Featured Section (Articles with is_featured == true)
        if (feed.settings.featuredEnabled && featuredArticles.isNotEmpty()) {
            item {
                ArticleRail(
                    title = tNow("ফিচার্ড"),
                    articles = featuredArticles,
                    onArticleClick = { onArticleClick(it.id) },
                    onSeeAll = onSeeAllFeatured
                )
            }
        }

        // 5. Latest articles — sits above বিশেষ নির্বাচন. "সব" opens the Featured page.
        if (feed.latest.isNotEmpty()) {
            item {
                Box(Modifier.spotlightAnchor("latest", tutorialTargets)) {
                    SectionHeader(
                        title = tNow("সাম্প্রতিক"),
                        actionLabel = tNow("সব"),
                        onAction = onSeeAllLatest
                    )
                }
            }
            items(feed.latest.take(5), key = { it.id }) { article ->
                ArticleRow(article = article, onClick = { onArticleClick(article.id) })
                Hairline(modifier = Modifier.padding(horizontal = EditorialSpace.gutter))
            }
        } else {
            item {
                EmptyState(message = tNow("এখনো কোনো প্রবন্ধ প্রকাশিত হয়নি।"))
            }
        }

        // 6. Special Curated Section
        if (feed.special.isNotEmpty() && feed.settings.specialEnabled) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(
                        title = tNow("বিশেষ নির্বাচন"),
                        actionLabel = if (onSeeAllSpecial != null) tNow("সব") else null,
                        onAction = onSeeAllSpecial
                    )
                    feed.special.forEachIndexed { index, article ->
                        NumberedArticleCard(
                            index = index + 1,
                            article = article,
                            onClick = { onArticleClick(article.id) }
                        )
                        if (index < feed.special.lastIndex) {
                            Hairline(
                                modifier = Modifier.padding(
                                    horizontal = EditorialSpace.gutter,
                                    vertical = EditorialSpace.xxs
                                )
                            )
                        }
                    }
                }
            }
        }

        // 7. Photo Gallery (ছবি ঘর - In-App Modal Box)
        if (feed.gallery.isNotEmpty()) {
            item {
                GalleryGrid(
                    items = feed.gallery,
                    onItemClick = { item ->
                        selectedGalleryIndex = feed.gallery.indexOf(item)
                    }
                )
            }
        }

        // 7. Books & Periodicals (বই ও সাময়িকী - In-App PDF Reader)
        if (feed.pdfBooks.isNotEmpty()) {
            item {
                PdfRail(
                    books = feed.pdfBooks,
                    onBookClick = onPdfClick,
                    onSeeAll = onSeeAllPdf
                )
            }
        }

        // 9. Video Rail
        if (feed.videos.isNotEmpty()) {
            item {
                VideoRail(
                    videos = feed.videos,
                    onVideoClick = { selectedVideo = it },
                    onSeeAll = onSeeAllVideos
                )
            }
        }

        if (feed.music.isNotEmpty()) {
            item {
                MusicRail(
                    tracks = feed.music,
                    onTrackClick = { musicController.play(it, feed.music, expand = true) },
                    onSeeAll = onSeeAllMusic
                )
            }
        }

        // Contributor board. Only for a signed-in reader: the owner asked for it
        // to be that way, and the request itself is gated in the view model, so
        // a guest does not even ask.
        //
        // The section is given room of its own after the song rail, which is the
        // last thing above it: the two are different kinds of thing and used to
        // run into each other.
        if (isSignedIn && (contributors.isNotEmpty() || contributorsError != null)) {
            item { Spacer(Modifier.height(EditorialSpace.lg)) }
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialSpace.gutter)
                ) {
                    Column(Modifier.padding(vertical = EditorialSpace.sm)) {
                        SectionHeader(
                            title = tNow("সেরা অবদানকারী"),
                            subtitle = tNow("{1} মাস", monthNameOf(contributorsMonth)),
                            actionLabel = tNow("সব দেখুন"),
                            onAction = onSeeAllContributors,
                            modifier = Modifier.padding(horizontal = 0.dp)
                        )
                        if (contributors.isNotEmpty()) {
                            ContributorList(
                                contributors = contributors,
                                onContributorClick = onContributorClick,
                                followingUserIds = followingUserIds,
                                onToggleUserFollow = onToggleUserFollow,
                                currentUserId = currentUserId
                            )
                        } else {
                            // An empty board and a failed request look identical
                            // otherwise, and the reader is left wondering whether
                            // nobody has points or the app simply gave up.
                            ContributorBoardNotice(
                                message = contributorsError.orEmpty(),
                                refused = contributorsRefused,
                                onRetry = onRetryContributors,
                                onSignIn = onSignInClick
                            )
                        }
                    }
                }
            }
        }

        // 10. Authors Rail
        if (feed.authors.isNotEmpty()) {
            item {
                AuthorRail(
                    authors = feed.authors,
                    onAuthorClick = onAuthorClick,
                    onSeeAll = onSeeAllAuthors,
                    followingAuthorIds = followingAuthorIds,
                    onToggleAuthorFollow = onToggleAuthorFollow,
                    followerCounts = authorFollowerCounts
                )
            }
        }

        item { Spacer(Modifier.height(EditorialSpace.xl)) }
    }
}

/**
 * Shown in the contributor section when the board could not be read — the reader
 * gets a reason and a way to try again, rather than a section that never appears.
 *
 * A refused session is not a retry: the fix is to sign in again, so that is the
 * action offered. The message for it is already the app's own sentence, never the
 * database's English wording for the refusal.
 */
@Composable
private fun ContributorBoardNotice(
    message: String,
    refused: Boolean,
    onRetry: () -> Unit,
    onSignIn: () -> Unit
) {
    val tokens = LocalEditorialTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.xs)
    ) {
        Text(
            text = message.ifBlank { tNow("তালিকা আনা যায়নি।") },
            fontFamily = LocalAppFont.current,
            fontSize = textSize(12.5),
            lineHeight = leading(12.5),
            color = tokens.inkMuted
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (refused) t("সাইন ইন করুন") else t("আবার চেষ্টা করুন"),
            fontFamily = LocalAppFont.current,
            fontWeight = FontWeight.Bold,
            fontSize = textSize(13),
            lineHeight = leading(13),
            color = tokens.accent,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { if (refused) onSignIn() else onRetry() }
                .padding(vertical = 4.dp)
                .testTag(if (refused) "contributors_sign_in" else "contributors_retry")
        )
    }
}

/**
 * Editorial Hero Section.
 * Clean, user-driven carousel with smooth swiping and indicators.
 */
/** Hero slides are a touch taller than the 16:10 default used elsewhere. */
private const val HERO_ASPECT_RATIO = 4f / 3f

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroCarousel(
    hero: List<ArticleSummary>,
    onArticleClick: (String) -> Unit
) {
    if (hero.isEmpty()) return

    if (hero.size == 1) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EditorialSpace.gutter)
        ) {
            HeroArticleCard(
                article = hero[0],
                onClick = { onArticleClick(hero[0].id) },
                aspectRatio = HERO_ASPECT_RATIO
            )
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { hero.size })
    val coroutineScope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = EditorialSpace.gutter),
            pageSpacing = EditorialSpace.md,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            HeroArticleCard(
                article = hero[page],
                onClick = { onArticleClick(hero[page].id) },
                aspectRatio = HERO_ASPECT_RATIO
            )
        }

        // Sleek interactive indicator pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = EditorialSpace.sm, bottom = EditorialSpace.xs),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val tokens = LocalEditorialTokens.current
            repeat(hero.size) { index ->
                val selected = pagerState.currentPage == index
                val width by animateDpAsState(
                    targetValue = if (selected) 22.dp else 7.dp,
                    label = "hero_dot_width"
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(6.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(if (selected) tokens.accent else tokens.ruleStrong.copy(alpha = 0.5f))
                        .clickable {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(index)
                            }
                        }
                )
            }
        }
    }
}

