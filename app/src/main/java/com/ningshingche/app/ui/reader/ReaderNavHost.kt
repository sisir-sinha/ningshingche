package com.ningshingche.app.ui.reader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.ningshingche.app.NinghsingCheApp
import com.ningshingche.app.data.model.ReaderPreferences
import com.ningshingche.app.ui.components.TERMS_VERSION
import com.ningshingche.app.data.model.AppThemeMode
import com.ningshingche.app.data.portal.IssueTags
import com.ningshingche.app.data.remote.StartupAnnouncement
import com.ningshingche.app.data.remote.SubmittedBlogRecord
import com.ningshingche.app.data.remote.UserFollowRecord
import com.ningshingche.app.data.remote.UserNotificationRecord
import androidx.compose.ui.Alignment
import com.ningshingche.app.ui.components.LiveNotificationCenter
import com.ningshingche.app.ui.components.FollowController
import com.ningshingche.app.ui.components.GatePromptHost
import com.ningshingche.app.ui.components.GatePrompts
import com.ningshingche.app.notifications.AppNotificationManager
import com.ningshingche.app.notifications.LiveSeenStore
import com.ningshingche.app.notifications.PushRegistrar
import com.ningshingche.app.ui.components.LiveNotificationHost
import com.ningshingche.app.ui.navigation.ExploreTab
import com.ningshingche.app.ui.components.PortalDrawerContent
import com.ningshingche.app.ui.components.PortalDrawerWidth
import com.ningshingche.app.ui.components.StartupAnnouncementModal
import com.ningshingche.app.ui.screens.AboutScreen
import com.ningshingche.app.ui.screens.AuthorsDirectoryScreen
import com.ningshingche.app.ui.screens.BookmarksScreen
import com.ningshingche.app.ui.screens.ExploreScreen
import com.ningshingche.app.ui.screens.FeaturedScreen
import com.ningshingche.app.ui.screens.LoginScreen
import com.ningshingche.app.ui.screens.NewArticleScreen
import com.ningshingche.app.ui.screens.NewMusicScreen
import com.ningshingche.app.ui.screens.NewBookScreen
import com.ningshingche.app.data.music.MusicShelfKind
import com.ningshingche.app.ui.screens.PdfArchiveScreen
import com.ningshingche.app.ui.screens.ContributorScreen
import com.ningshingche.app.ui.screens.ChessGameScreen
import com.ningshingche.app.ui.screens.GameLoginGate
import com.ningshingche.app.ui.screens.GamesScreen
import com.ningshingche.app.ui.screens.PuzzleGameScreen
import com.ningshingche.app.ui.screens.MemoryGameScreen
import com.ningshingche.app.ui.screens.NumberGameScreen
import com.ningshingche.app.ui.screens.QuizGameScreen
import com.ningshingche.app.ui.screens.WordGameScreen
import com.ningshingche.app.ui.screens.PublicProfileScreen
import com.ningshingche.app.ui.screens.PdfViewerScreen
import com.ningshingche.app.ui.screens.SettingsScreen
import com.ningshingche.app.ui.screens.ForumCategoryScreen
import com.ningshingche.app.ui.screens.ForumHomeScreen
import com.ningshingche.app.ui.screens.ForumThreadScreen
import com.ningshingche.app.ui.screens.NewDiscussionScreen
import com.ningshingche.app.ui.screens.SplashScreen
import com.ningshingche.app.ui.screens.UserDashboardScreen

import com.ningshingche.app.ui.screens.UserProfileScreen
import com.ningshingche.app.ui.screens.FirstRunFlow
import com.ningshingche.app.ui.viewmodel.BookmarksViewModel
import com.ningshingche.app.ui.viewmodel.SavedArticlesViewModel
import com.ningshingche.app.ui.components.BookmarkController
import com.ningshingche.app.ui.components.LocalBookmarkController
import com.ningshingche.app.ui.components.AppToastHost
import com.ningshingche.app.ui.components.AppToasts
import com.ningshingche.app.ui.components.LocalMusicController
import com.ningshingche.app.ui.components.MusicFullPlayerOverlay
import com.ningshingche.app.ui.components.MusicMiniPlayerBar
import com.ningshingche.app.ui.components.NetStatus
import com.ningshingche.app.ui.components.connectivityStatus
import com.ningshingche.app.ui.viewmodel.PdfArchiveViewModel
import com.ningshingche.app.ui.viewmodel.PdfViewerViewModel
import com.ningshingche.app.ui.viewmodel.ReaderWorkspaceViewModel
import com.ningshingche.app.ui.viewmodel.SettingsViewModel
import com.ningshingche.app.ui.viewmodel.ViewModelFactory
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.net.URLEncoder
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.ningshingche.app.ui.i18n.LocalTranslations
import com.ningshingche.app.ui.i18n.tNow
import com.ningshingche.app.ui.i18n.t
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Navigation routes for NingshingChe Portal.
 */
object ReaderRoute {
    const val Splash = "splash"
    const val Home = "home"
    const val Search = "search"
    const val Article = "article/{articleId}"
    const val Category = "category/{categorySlug}"
    const val Tag = "tag/{tag}"
    const val Author = "author/{authorId}"
    const val Settings = "settings"
    const val BlockedUsers = "blocked_users"
    const val Login = "login"
    const val FirstRun = "first_run"
    // A registered reader's public page: their songs and published articles.
    const val PublicProfile = "user/{userId}"
    const val UserDashboard = "user_dashboard"

    /** The dashboard tab a successful submission forwards to (see the `tabKey` map). */
    const val DASHBOARD_CONTENT = "content"
    const val UserDashboardPattern = "user_dashboard?tab={tab}&focus={focus}"
    const val UserProfile = "user_profile"
    const val NewArticle = "new_article"
    const val NewMusic = "new_music"
    const val NewBook = "new_book"
    const val Bookmarks = "bookmarks"
    const val PdfArchive = "pdf_archive"
    const val PdfViewer = "pdf_viewer/{pdfId}"
    const val Explore = "explore"
    const val ExplorePattern = "explore?tab={tab}"
    const val Issue = "issue/{year}"
    const val Featured = "featured"
    const val Videos = "videos"
    const val Music = "music"
    const val MusicGenre = "music_genre/{name}"
    const val MusicArtist = "music_artist/{name}"
    const val MusicAlbum = "music_album/{name}"
    const val About = "about"
    const val AuthorsDirectory = "authors_directory"
    // ফোরাম — rooms, threads and replies (migration 029). Readable by anyone;
    // writing needs a session, which the database enforces.
    const val Forum = "forum"
    const val ForumRoom = "forum_room/{slug}"
    const val ForumThread = "forum_thread/{discussionId}"
    const val ForumThreadPattern = "forum_thread/{discussionId}?subject={subject}"
    const val ForumNew = "forum_new"
    const val ForumNewPattern = "forum_new?room={room}"
    // সেরা অবদানকারী — the monthly board, for signed-in readers.
    const val Contributors = "contributors"
    // খেলা — offline Canvas games (hub, sliding puzzle, chess).
    const val Games = "games"
    const val PuzzleGame = "games/puzzle"
    const val ChessGame = "games/chess"
    const val WordGame = "games/word"
    const val MemoryGame = "games/memory"
    const val NumberGame = "games/numbers"
    const val QuizGame = "games/quiz"

    /**
     * A user id is already URL-safe, so it goes in unescaped: a percent-encoded
     * argument arrives at the route as opaque text and would have to be decoded
     * back on the other side.
     */
    fun publicProfile(userId: String): String = "user/${userId.trim()}"

    fun forumRoom(slug: String) = "forum_room/${encode(slug.trim())}"

    /** A discussion id is a uuid, so it goes in unescaped like a user id. */
    fun forumThread(discussionId: String, subject: String = ""): String {
        val base = "forum_thread/${discussionId.trim()}"
        return if (subject.isBlank()) base else "$base?subject=${encode(subject.trim())}"
    }

    /** A new thread, optionally already in a room (the room page's button). */
    fun newDiscussion(roomSlug: String = ""): String =
        if (roomSlug.isBlank()) ForumNew else "forum_new?room=${encode(roomSlug.trim())}"

    fun article(idOrSlug: String, focus: String = "") : String {
        val base = "article/${encode(idOrSlug)}"
        return if (focus.isBlank()) base else "$base?focus=${encode(focus)}"
    }

    fun dashboard(tab: String = "notices", focus: String = ""): String {
        val safeTab = tab.ifBlank { "notices" }
        return "user_dashboard?tab=$safeTab&focus=${encode(focus)}"
    }
    fun category(slug: String) = "category/${encode(slug)}"
    fun tagResults(value: String) = "tag/${encode(value)}"
    fun author(id: String) = "author/${encode(id)}"
    fun pdfViewer(pdfId: String) = "pdf_viewer/${encode(pdfId)}"
    fun explore(tab: ExploreTab) = "explore?tab=${tab.key}"
    fun issue(year: Int) = "issue/$year"
    /**
     * Not a destination: the announcement-push tap signal (076), consumed
     * by the launch-route effect below and never navigated to. The id is
     * a uuid, so it rides unescaped like a user id.
     */
    const val AnnouncementPopupPrefix = "announcement_popup/"
    fun announcementPopup(id: String) = "$AnnouncementPopupPrefix${id.trim()}"

    fun musicGenre(name: String) = "music_genre/${encode(name)}"
    fun musicArtist(name: String) = "music_artist/${encode(name)}"
    fun musicAlbum(name: String) = "music_album/${encode(name)}"

    /**
     * Where a tapped tag should go: annual-issue tags (`নিংশিং চে - ২০২৩`, any
     * spelling) open the issue list, a bare year too; other tags open their
     * own article list rather than being mistaken for categories.
     */
    fun forTag(tag: String): String {
        IssueTags.parseYear(tag)?.let { return issue(it) }
        return tagResults(tag)
    }

    private fun encode(value: String) =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

/**
 * Standard slide + fade route transitions applied to every destination so
 * pushes (bell → dashboard, dashboard → article, …) and pops animate
 * smoothly instead of switching instantly. Timing matches the old reader
 * feel: 280 ms in, 240 ms out, both directions.
 */
private val navEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(280, easing = FastOutSlowInEasing)) +
        fadeIn(tween(280))
}
private val navExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(240, easing = FastOutSlowInEasing)) +
        fadeOut(tween(240))
}
private val navPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(240, easing = FastOutSlowInEasing)) +
        fadeIn(tween(240))
}
private val navPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(280, easing = FastOutSlowInEasing)) +
        fadeOut(tween(280))
}

@Composable
fun EditorialReaderApp(
    app: NinghsingCheApp,
    isDark: Boolean,
    themeMode: AppThemeMode,
    onCycleTheme: () -> Unit,
    pendingRoute: StateFlow<String?>? = null,
    onPendingRouteConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()

    // The table the app is rendering in. Reading it here is what makes a language
    // swap visible: the graph below is keyed on it, so changing the language (or
    // the language file arriving) rebuilds every destination in the new words —
    // including the places that looked their text up with `tNow()` from a click
    // handler or a view model. The controller is remembered above the key, so the
    // reader's place in the app is not thrown away.
    val translations = LocalTranslations.current

    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    val portalFactory = ReaderViewModelFactory(
        app.portalRepository,
        app.commenterPreferencesRepository,
        app.googleAuthRepository
    )
    val mainFactory = ViewModelFactory(
        repository = app.articleRepository,
        preferencesRepository = app.preferencesRepository,
        googleAuthRepository = app.googleAuthRepository,
        context = context,
        supabaseClient = app.supabaseClient,
        portalRepository = app.portalRepository
    )
    val workspaceViewModel: ReaderWorkspaceViewModel = viewModel(factory = mainFactory)
    val savedArticlesViewModel: SavedArticlesViewModel = viewModel(factory = mainFactory)
    val savedIds by savedArticlesViewModel.savedIds.collectAsState()
    val bookmarkController = remember(savedIds) {
        BookmarkController(savedIds = savedIds, onToggle = savedArticlesViewModel::toggle)
    }
    val currentUser by app.googleAuthRepository.currentUser.collectAsState()
    val isSignedIn = currentUser != null
    val consentOwner = currentUser?.id
    // A different account starts with false while its own preference is loaded.
    val localTermsAccepted = key(consentOwner) {
        val acceptance = remember(consentOwner) {
            app.preferencesRepository.termsAcceptedFor(consentOwner, TERMS_VERSION)
        }
        acceptance.collectAsState(initial = false).value
    }
    val unreadCount by workspaceViewModel.unreadCount.collectAsState()
    LaunchedEffect(isSignedIn, currentUser?.id) {
        if (isSignedIn) workspaceViewModel.refreshInbox()
    }

    // The live channel (060+): one reader's notices, toasted as they land
    // and listed behind the home bell. A different account (or signing
    // out) resets it, so nobody else's notices are ever lit.
    val liveSeenStore = remember { LiveSeenStore(app) }
    val notificationCenter = remember {
        LiveNotificationCenter(
            fetchUnread = { app.supabaseClient.getUnreadNotifications().getOrDefault(emptyList()) },
            markRead = { id -> app.supabaseClient.markNotificationRead(id) },
            scope = coroutineScope,
            seenStore = liveSeenStore,
            // An arrival becomes an Android tray notice at once, in front or
            // away; the periodic worker backstops a dead process.
            announceTray = { records ->
                coroutineScope.launch {
                    runCatching { app.contentUpdateNotifier.announceLive(records) }
                }
            }
        )
    }
    val openNotification: (UserNotificationRecord) -> Unit = { record ->
        // Opened is seen — from a toast, a bell row or the tray alike, the
        // notice is declared seen on this device (and read on the server)
        // before the jump, so it never badges again.
        record.id.takeIf { it.isNotBlank() }?.let { notificationCenter.declareSeen(it) }
        when {
            record.isForumLive || record.isForum ->
                navController.navigate(ReaderRoute.forumThread(record.liveTargetId, record.liveSubjectId))
            // The reader's own discussion went public (072): open the thread.
            record.isForumPublished ->
                navController.navigate(ReaderRoute.forumThread(record.liveTargetId, ""))
            record.isArticleLive ->
                navController.navigate(ReaderRoute.article(record.liveTargetId, "comment:${record.liveSubjectId}"))
            record.isFollowedArticle ->
                navController.navigate(ReaderRoute.article(record.liveTargetId))
            // A new follower (077): the notice points at the follower, so
            // it opens their public page.
            record.isNewFollower ->
                navController.navigate(ReaderRoute.publicProfile(record.liveTargetId))
            // The reader's own song went public, or the music nudge (072):
            // both land on the music page, where the song now plays.
            record.isMusicPublished || record.isReengageMusic ->
                navController.navigate(ReaderRoute.Music)
            record.isReengageForum ->
                navController.navigate(ReaderRoute.Forum)
            record.isArticle ->
                navController.navigate(ReaderRoute.article(record.liveTargetId))
            else -> navController.navigate(ReaderRoute.dashboard("notices"))
        }
    }
    // Whom this reader follows (063): one holder for every surface, reset
    // with the account like the notification center above.
    val followController = remember {
        FollowController(
            fetchMine = { app.supabaseClient.getMyFollows().getOrDefault(emptyList()) },
            follow = { type, id -> app.supabaseClient.followTarget(type, id).getOrDefault(false) },
            unfollow = { type, id -> app.supabaseClient.unfollowTarget(type, id).getOrDefault(false) },
            scope = coroutineScope
        )
    }
    val toggleUserFollow: (String) -> Unit = { id ->
        if (!isSignedIn) GatePrompts.guest()
        else followController.toggleUser(id)
    }
    val toggleAuthorFollow: (String) -> Unit = { id ->
        if (!isSignedIn) GatePrompts.guest()
        else followController.toggleAuthor(id)
    }
    var lastAccountId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(currentUser?.id) {
        val uid = currentUser?.id
        if (uid != lastAccountId) {
            // The same account returning after a restart keeps this
            // device's seen memory; a different account (or signing out)
            // starts clean. Without this, every cold start would wipe
            // the local seen store and re-baseline the bell away.
            val returning = !uid.isNullOrBlank() && uid == liveSeenStore.accountId()
            if (!returning) notificationCenter.reset()
            liveSeenStore.setAccountId(uid)
            followController.setAccount(uid)
            // Saves ride with the account too (073): signing in pulls the
            // account's saved articles down (and pushes this device's guest
            // saves up), signing out lets go of them again.
            savedArticlesViewModel.setAccount(uid)
            // Push follows the account: signing in registers this device
            // for FCM, signing out removes the device's row again.
            if (!uid.isNullOrBlank()) {
                runCatching { PushRegistrar.registerCurrent(app, app.supabaseClient) }
            } else {
                runCatching { PushRegistrar.unregisterStored(app, app.supabaseClient) }
            }
            lastAccountId = uid
        }
    }
    val readerPreferences by app.preferencesRepository.readerPreferences.collectAsState(
        initial = com.ningshingche.app.data.model.ReaderPreferences()
    )

    val openExternal: (String) -> Unit = { url ->
        if (url.isNotBlank()) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    // Opening a published submission from the dashboard.
    //
    // Approval converts a submission into a blog and records the blog it made,
    // so the id to open is known rather than guessed at from the title. Older
    // rows that predate that column — and any that point at a blog which is
    // still a draft — fall back to the title search, and anything that resolves
    // to nothing returns false: the dashboard shows the submission's own
    // preview in that case instead of an error screen.
    val openSubmittedArticle: suspend (SubmittedBlogRecord) -> Boolean = { article ->
        val candidate = article.convertedBlogId.ifBlank { article.id }
        val direct = if (candidate.isNotBlank()) app.portalRepository.article(candidate) else null
        val resolved = when {
            direct?.isSuccess == true -> candidate
            else -> app.portalRepository.searchArticles(article.title, limit = 1)
                .getOrNull()?.items?.firstOrNull()?.id
        }
        if (resolved.isNullOrBlank()) {
            false
        } else {
            navController.navigate(ReaderRoute.article(resolved))
            true
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ReaderRoute.Home

    // Dashboard-controlled startup announcement (migration 055): a festival
    // greeting or notice shown once a day when the app opens. Checked once
    // per launch, only after the splash/first-run flow is out of the way.
    // The shown key (today's date + announcement id + its updated_at) makes
    // the same announcement appear once per day, while an edited or replaced
    // one shows again the same day. No announcement (or no network, or the
    // table not deployed yet) simply shows nothing.
    var startupAnnouncement by remember { mutableStateOf<StartupAnnouncement?>(null) }
    var startupAnnouncementChecked by remember { mutableStateOf(false) }
    LaunchedEffect(currentRoute) {
        if (startupAnnouncementChecked) return@LaunchedEffect
        if (currentRoute == ReaderRoute.Splash || currentRoute == ReaderRoute.FirstRun) {
            return@LaunchedEffect
        }
        startupAnnouncementChecked = true
        val announcement = app.supabaseClient.getStartupAnnouncement().getOrNull()
            ?: return@LaunchedEffect
        val shownKey = "${java.time.LocalDate.now()}|${announcement.id}|${announcement.updatedAt}"
        val prefs = context.getSharedPreferences("startup_announcements", Context.MODE_PRIVATE)
        if (prefs.getString("shown_key", null) != shownKey) {
            prefs.edit().putString("shown_key", shownKey).apply()
            startupAnnouncement = announcement
        }
    }
    val pendingHolder = remember { kotlinx.coroutines.flow.MutableStateFlow<String?>(null) }
    val launchRoute by (pendingRoute ?: pendingHolder).collectAsState()
    // Only the two facts this screen needs, not the whole player state: the state
    // carries the position, which changes every 400 ms while a song plays, and
    // collecting it here re-drew the entire reader — every visible row of every
    // screen — two and a half times a second, for a bottom padding.
    val showMiniBar by remember(app.musicController) {
        app.musicController.state
            .map { it.visible && !it.expanded }
            .distinctUntilChanged()
    }.collectAsState(initial = false)

    LaunchedEffect(launchRoute, currentRoute) {
        val route = launchRoute ?: return@LaunchedEffect
        val blocked = currentRoute == ReaderRoute.Splash ||
            currentRoute == ReaderRoute.FirstRun
        if (blocked) return@LaunchedEffect
        if (route.startsWith(ReaderRoute.AnnouncementPopupPrefix)) {
            // Announcement push tap (076): fetch that row and pop it up
            // over wherever the reader is, auto-popup switch aside. The
            // shown-key write keeps the cold-start check from repeating it.
            onPendingRouteConsumed()
            val announcementId = route.removePrefix(ReaderRoute.AnnouncementPopupPrefix)
            app.supabaseClient.getLiveAnnouncement(announcementId).getOrNull()?.let { announcement ->
                val shownKey = "${java.time.LocalDate.now()}|${announcement.id}|${announcement.updatedAt}"
                context.getSharedPreferences("startup_announcements", Context.MODE_PRIVATE)
                    .edit().putString("shown_key", shownKey).apply()
                startupAnnouncement = announcement
            }
            return@LaunchedEffect
        }
        navController.navigate(route)
        onPendingRouteConsumed()
    }

    LaunchedEffect(Unit) {
        var last: NetStatus? = null
        connectivityStatus(context).collect { status ->
            val previous = last
            last = status
            if (previous == null && status == NetStatus.Online) return@collect
            when (status) {
                NetStatus.Offline -> AppToasts.openSettings("You are in Offline")
                NetStatus.Weak -> if (previous != NetStatus.Weak) {
                    AppToasts.show("Your internet connection is weak")
                }
                NetStatus.Online -> Unit
            }
        }
    }

    // Top-level destinations reached from the drawer: single instance each,
    // state saved/restored so switching back keeps scroll positions.
    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(ReaderRoute.Home) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Tab requested from the drawer ("বার্ষিক সংখ্যা" / "বিভাগসমূহ"). Carried as
    // explicit state (with a nonce) in addition to the route argument so the
    // Explore screen switches tabs even when it is already on top of the stack.
    var exploreTabRequest by remember { mutableStateOf<Pair<Int, ExploreTab>?>(null) }

    // Explore is one destination; the `tab` argument selects the page.
    // launchSingleTop + a changed argument (and the request nonce above)
    // delivers the new tab even when Explore is already on top.
    fun openExploreTab(tab: ExploreTab) {
        exploreTabRequest = ((exploreTabRequest?.first ?: 0) + 1) to tab
        navController.navigate(ReaderRoute.explore(tab)) {
            popUpTo(ReaderRoute.Home) { saveState = true }
            launchSingleTop = true
        }
    }

    // Game screens run full-height without the fixed bottom menu bar.
    val gameRoutes = setOf(
        ReaderRoute.Games, ReaderRoute.PuzzleGame, ReaderRoute.ChessGame,
        ReaderRoute.WordGame, ReaderRoute.MemoryGame, ReaderRoute.NumberGame,
        ReaderRoute.QuizGame
    )
    // The dashboard provides its own bottom tabs; avoid stacking two menus.
    val dashboardHasBottomNavigation = isDashboardRoute(currentRoute)
    // A keyboard needs the space, and onboarding must finish before top-level navigation.
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val showBottomNavigation = navBackStackEntry != null &&
        currentRoute != ReaderRoute.Splash && currentRoute != ReaderRoute.FirstRun &&
        gameRoutes.none { it == currentRoute } &&
        !dashboardHasBottomNavigation && !keyboardVisible
    // Keep existing edge-swipe behavior on the home/explore screens without
    // stealing horizontal gestures from forum threads, players or editors.
    val drawerGesturesEnabled = showBottomNavigation && (drawerState.isOpen ||
        currentRoute == ReaderRoute.Home || currentRoute == ReaderRoute.ExplorePattern ||
        currentRoute == ReaderRoute.Explore)

    // Do not silently discard work if a bottom/drawer destination is chosen from an editor.
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val scrollTopRegistry = remember { ScrollToTopRegistry() }
    var lastBackExitMillis by remember { mutableLongStateOf(0L) }
    var pendingNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun requestNavigation(action: () -> Unit) {
        keyboardController?.hide()
        if (currentRoute in setOf(ReaderRoute.NewArticle, ReaderRoute.NewMusic, ReaderRoute.NewBook,
                ReaderRoute.ForumNew, ReaderRoute.ForumNewPattern, ReaderRoute.UserProfile)) {
            pendingNavigation = action
        } else {
            action()
        }
    }
    fun requestTopLevel(route: String) {
        if (currentRoute != route) requestNavigation { navigateTopLevel(route) }
    }
    // Unlike the drawer, the bottom tabs must always open a section's root,
    // including when its detail route is selected or a saved stack exists.
    fun requestBottomRoot(route: String) {
        requestNavigation { navController.navigateToBottomRoot(route) }
    }

    // Material3 measures the drawer sheet to learn where "closed" sits, and draws
    // it at offset 0 until that first measurement is in — which shows the panel for
    // a frame or two (~50 ms) on a cold start, over the splash. The sheet's contents
    // stay out of the tree until the splash has handed over: by then the measurement
    // is long done, and no screen before that can open the drawer anyway. The
    // placeholder measures the same width, so the anchor does not move when the real
    // sheet arrives.
    val drawerPanelReady = navBackStackEntry != null && currentRoute != ReaderRoute.Splash

    // Every page this reader lands on joins the device's short memory
    // (VisitHistory, at most three), so Back can walk page by page through
    // where they have actually been instead of only unwinding the stack.
    LaunchedEffect(navBackStackEntry) {
        navBackStackEntry?.let { VisitHistory.record(context, it) }
    }

    // System Back, app-wide: the keyboard first, then a scrolled screen
    // scrolls to its top, then Back walks the remembered pages (VisitHistory)
    // newest-first, then falls Home, and only on Home does the second press
    // within the window exit (occasionally asking for a Play Store review on
    // the way out). Screens with their own handlers — the full player,
    // editors, sign-in — compose later and win over this.
    BackHandler(enabled = currentRoute != ReaderRoute.Splash && currentRoute != ReaderRoute.FirstRun) {
        // With the keyboard up, Back's first job is to put it away.
        if (imeVisible) {
            keyboardController?.hide()
            return@BackHandler
        }
        val scrolledToTop = scrollTopRegistry.action?.invoke() == true
        if (scrolledToTop) {
            lastBackExitMillis = 0L
        } else if (currentRoute == ReaderRoute.Home) {
            val now = System.currentTimeMillis()
            if (now - lastBackExitMillis < DOUBLE_BACK_EXIT_WINDOW_MS) {
                ExitReviewPrompt.maybeOpenPlayStore(context)
                (context as? Activity)?.finishAffinity()
            } else {
                lastBackExitMillis = now
                AppToasts.show(tNow("বের হতে আবার চাপুন"))
            }
        } else {
            val currentFilled = navBackStackEntry?.let { VisitHistory.filledRoute(it) }
            val previous = VisitHistory.popPrevious(context, currentFilled)
            if (previous != null) {
                // Reopen the remembered page: pop back to it when the very
                // same page is still on the stack, else navigate to it.
                val onStack = navController.currentBackStack.value.firstOrNull {
                    VisitHistory.filledRoute(it) == previous
                }
                val pattern = onStack?.destination?.route
                if (pattern == null || !navController.popBackStack(pattern, false)) {
                    runCatching {
                        navController.navigate(previous) { launchSingleTop = true }
                    }.onFailure {
                        navController.navigate(ReaderRoute.Home) {
                            popUpTo(ReaderRoute.Home) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
            } else {
                navController.navigate(ReaderRoute.Home) {
                    popUpTo(ReaderRoute.Home) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalScrollToTopRegistry provides scrollTopRegistry,
        LocalBookmarkController provides bookmarkController,
        LocalMusicController provides app.musicController
    ) {
    Box(
        Modifier
            .fillMaxSize()
            // Any press landing anywhere — a button, a tab, a swipe starting
            // on the pager — puts the keyboard away. A tap into a text field
            // takes focus right after and raises the keyboard again, so
            // fields are unaffected. Observed (never consumed), initial pass.
            // The one exception is the forum reply box: while it is open the
            // keyboard is the writer's, and only its Cancel or Back — never a
            // stray tap on the thread — may put it away (see KeyboardHold).
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.changedToDown() } && !KeyboardHold.active) {
                            keyboardController?.hide()
                        }
                    }
                }
            }
    ) {
    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        gesturesEnabled = drawerGesturesEnabled,
        drawerContent = {
            if (!drawerPanelReady) {
                Box(modifier = Modifier.fillMaxHeight().width(PortalDrawerWidth))
                return@ModalNavigationDrawer
            }
            PortalDrawerContent(
                currentRoute = currentRoute,
                isDark = isDark,
                themeMode = themeMode,
                onNavigate = { route ->
                    coroutineScope.launch {
                        drawerState.close()
                        requestTopLevel(route)
                    }
                },
                onExploreTab = { tab ->
                    coroutineScope.launch {
                        drawerState.close()
                        requestNavigation { openExploreTab(tab) }
                    }
                },
                onCycleTheme = onCycleTheme,
                onCloseDrawer = {
                    coroutineScope.launch { drawerState.close() }
                },
                isSignedIn = isSignedIn,
                dashboardUnreadCount = unreadCount,
                savedCount = savedIds.size
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        key(translations) {
        NavHost(
            navController = navController,
            startDestination = ReaderRoute.Splash,
            modifier = Modifier.weight(1f).then(
                if (showBottomNavigation || showMiniBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                else Modifier
            )
        ) {
            // Splash Screen
            composable(ReaderRoute.Splash, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                SplashScreen(
                    onSplashComplete = {
                        // A first install goes through the three steps (language,
                        // sign-in, notifications) as one flow; afterwards the
                        // splash opens the reader straight away.
                        val dest = if (readerPreferences.onboardingComplete) {
                            ReaderRoute.Home
                        } else {
                            ReaderRoute.FirstRun
                        }
                        navController.navigate(dest) {
                            popUpTo(ReaderRoute.Splash) { inclusive = true }
                        }
                    }
                )
            }

            // Home Front Page
            composable(ReaderRoute.Home, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val homeViewModel: HomeViewModel = viewModel(factory = portalFactory)
                HomeScreen(
                    viewModel = homeViewModel,
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) },
                    onCategoryClick = { navController.navigate(ReaderRoute.category(it.slug)) },
                    onAuthorClick = { navController.navigate(ReaderRoute.author(it.id)) },
                    onPdfClick = { book -> navController.navigate(ReaderRoute.pdfViewer(book.id)) },
                    onSeeAllPdf = { navController.navigate(ReaderRoute.PdfArchive) },
                    onSeeAllLatest = { navController.navigate(ReaderRoute.Featured) },
                    onSeeAllFeatured = { navController.navigate(ReaderRoute.Featured) },
                    onSeeAllCategories = { openExploreTab(ExploreTab.Categories) },
                    onSeeAllSpecial = { openExploreTab(ExploreTab.Popular) },
                    onSeeAllVideos = { navController.navigate(ReaderRoute.Videos) },
                    onSeeAllMusic = { navController.navigate(ReaderRoute.Music) },
                    onSeeAllContributors = { navController.navigate(ReaderRoute.Contributors) },
                    onSeeAllAuthors = { navController.navigate(ReaderRoute.AuthorsDirectory) },
                    onContributorClick = { navController.navigate(ReaderRoute.publicProfile(it)) },
                    onForumDiscussionClick = { id -> navController.navigate(ReaderRoute.forumThread(id)) },
                    onSeeAllForum = { navController.navigate(ReaderRoute.Forum) },
                    onLoginClick = { navController.navigate(ReaderRoute.Login) },
                    onDashboardClick = { navController.navigate(ReaderRoute.UserDashboard) },
                    onProfileClick = { navController.navigate(ReaderRoute.UserProfile) },
                    onNotificationsClick = { navController.navigate(ReaderRoute.dashboard("notices")) },
                    liveNotifications = notificationCenter.unseen,
                    onLiveNotificationOpen = openNotification,
                    followingAuthorIds = followController.followingAuthors,
                    onToggleAuthorFollow = toggleAuthorFollow,
                    loadAuthorFollowerCounts = { ids ->
                        app.supabaseClient
                            .getFollowerCounts(UserFollowRecord.TYPE_AUTHOR, ids)
                            .getOrDefault(emptyMap())
                    },
                    followingUserIds = followController.followingUsers,
                    onToggleUserFollow = toggleUserFollow,
                    currentUserId = currentUser?.id,
                    onContributorsClick = { navController.navigate(ReaderRoute.Contributors) },
                    onLogoutClick = { workspaceViewModel.signOut() },
                    isSignedIn = isSignedIn,
                    avatarUrl = currentUser?.avatarUrl.orEmpty(),
                    onNavigate = { route -> navController.navigate(route) },
                    onOpenLink = openExternal,
                    // First-time guide, shown only here on the home page itself.
                    homeTutorialComplete = readerPreferences.homeTutorialComplete,
                    onHomeTutorialFinished = {
                        coroutineScope.launch { app.preferencesRepository.markHomeTutorialComplete() }
                    }
                )
            }

            // Search Screen
            composable(ReaderRoute.Search, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val searchViewModel: SearchViewModel = viewModel(factory = portalFactory)
                SearchScreen(
                    viewModel = searchViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) },
                    onCategoryClick = { navController.navigate(ReaderRoute.category(it.slug)) },
                    onMusicArtistClick = { navController.navigate(ReaderRoute.musicArtist(it)) },
                    onMusicAlbumClick = { navController.navigate(ReaderRoute.musicAlbum(it)) },
                    onMusicGenreClick = { navController.navigate(ReaderRoute.musicGenre(it)) },
                    onUploaderClick = { navController.navigate(ReaderRoute.publicProfile(it)) }
                )
            }

            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = "article/{articleId}?focus={focus}",
                arguments = listOf(
                    navArgument("articleId") { type = NavType.StringType },
                    navArgument("focus") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val articleId = entry.arguments?.getString("articleId").orEmpty()
                val focusArg = entry.arguments?.getString("focus").orEmpty()
                val focusComment = if (focusArg.startsWith("comment:")) focusArg.removePrefix("comment:") else ""
                val articleViewModel: ArticleViewModel = viewModel(factory = portalFactory)
                LaunchedEffect(articleId) { articleViewModel.load(articleId) }
                ArticleScreen(
                    viewModel = articleViewModel,
                    onBackClick = { navController.popBackStack() },
                    onRelatedClick = { navController.navigate(ReaderRoute.article(it)) },
                    isSignedIn = isSignedIn,
                    onSignInClick = { GatePrompts.guest() },
                    scrollToComments = focusArg == "comments" || focusComment.isNotBlank(),
                    highlightCommentId = focusComment,
                    // A comment is UGC too: the same acceptance the forum asks for.
                    termsAccepted = localTermsAccepted,
                    consentKey = currentUser?.id.orEmpty(),
                    onAcceptTerms = {
                        if (isSignedIn) workspaceViewModel.acceptCurrentTerms()
                        else { app.preferencesRepository.acceptTerms(TERMS_VERSION); true }
                    },
                    reportArticle = if (isSignedIn) { { id, reason, note ->
                        app.portalRepository.reportContent("article", id, reason, note)
                    } } else null,
                    onCategoryClick = { categorySlug ->
                        if (categorySlug.isNotBlank()) navController.navigate(ReaderRoute.category(categorySlug))
                    },
                    onAuthorClick = { authorId ->
                        if (authorId.isNotBlank()) navController.navigate(ReaderRoute.author(authorId))
                    },
                    onTagClick = { tag ->
                        if (tag.isNotBlank()) navController.navigate(ReaderRoute.forTag(tag))
                    }
                )
            }

            // Article Detail Screen
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.Article,
                arguments = listOf(navArgument("articleId") { type = NavType.StringType }),
                deepLinks = listOf(
                    navDeepLink { uriPattern = "https://ningshingche.com/article/{articleId}" },
                    navDeepLink { uriPattern = "http://ningshingche.com/article/{articleId}" },
                    navDeepLink { uriPattern = "https://ningshingche.com/{articleId}" },
                    navDeepLink { uriPattern = "http://ningshingche.com/{articleId}" }
                )
            ) { entry ->
                val articleId = entry.arguments?.getString("articleId").orEmpty()
                val articleViewModel: ArticleViewModel = viewModel(factory = portalFactory)
                LaunchedEffect(articleId) { articleViewModel.load(articleId) }
                ArticleScreen(
                    viewModel = articleViewModel,
                    onBackClick = { navController.popBackStack() },
                    onRelatedClick = { navController.navigate(ReaderRoute.article(it)) },
                    isSignedIn = isSignedIn,
                    onSignInClick = { GatePrompts.guest() },
                    scrollToComments = entry.arguments?.getString("focus") == "comments",
                    // A comment is UGC too: the same acceptance the forum asks for.
                    termsAccepted = localTermsAccepted,
                    consentKey = currentUser?.id.orEmpty(),
                    onAcceptTerms = {
                        if (isSignedIn) workspaceViewModel.acceptCurrentTerms()
                        else { app.preferencesRepository.acceptTerms(TERMS_VERSION); true }
                    },
                    reportArticle = if (isSignedIn) { { id, reason, note ->
                        app.portalRepository.reportContent("article", id, reason, note)
                    } } else null,
                    onCategoryClick = { categorySlug ->
                        if (categorySlug.isNotBlank()) {
                            navController.navigate(ReaderRoute.category(categorySlug))
                        }
                    },
                    onAuthorClick = { authorId ->
                        if (authorId.isNotBlank()) {
                            navController.navigate(ReaderRoute.author(authorId))
                        }
                    },
                    onTagClick = { tag ->
                        if (tag.isNotBlank()) {
                            navController.navigate(ReaderRoute.forTag(tag))
                        }
                    }
                )
            }

            // Category Articles Screen
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.Category,
                arguments = listOf(navArgument("categorySlug") { type = NavType.StringType })
            ) { entry ->
                val slug = entry.arguments?.getString("categorySlug").orEmpty()
                val categoryViewModel: CategoryViewModel = viewModel(
                    factory = CategoryViewModelFactory(app.portalRepository, slug)
                )
                CategoryScreen(
                    viewModel = categoryViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) }
                )
            }

            // Topic-tag articles (a tag is not necessarily a category).
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.Tag,
                arguments = listOf(navArgument("tag") { type = NavType.StringType })
            ) { entry ->
                val tag = entry.arguments?.getString("tag").orEmpty()
                val tagViewModel: TagViewModel = viewModel(
                    factory = TagViewModelFactory(app.portalRepository, tag)
                )
                TagScreen(
                    viewModel = tagViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) }
                )
            }

            // Annual issue (নিংশিং চে - YYYY) articles
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.Issue,
                arguments = listOf(navArgument("year") { type = NavType.IntType })
            ) { entry ->
                val year = entry.arguments?.getInt("year") ?: 0
                val issueViewModel: IssueViewModel = viewModel(
                    factory = IssueViewModelFactory(app.portalRepository, year),
                    key = "issue-$year"
                )
                IssueScreen(
                    viewModel = issueViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) }
                )
            }

            // Author Profile Screen
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.Author,
                arguments = listOf(navArgument("authorId") { type = NavType.StringType })
            ) { entry ->
                val authorId = entry.arguments?.getString("authorId").orEmpty()
                val authorViewModel: AuthorViewModel = viewModel(
                    factory = AuthorViewModelFactory(app.portalRepository, authorId)
                )
                AuthorScreen(
                    viewModel = authorViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) },
                    following = authorId in followController.followingAuthors,
                    onToggleFollow = { toggleAuthorFollow(authorId) },
                    loadFollowerCount = { id -> app.supabaseClient.getFollowerCount("author", id) }
                )
            }

            composable(ReaderRoute.BlockedUsers) {
                com.ningshingche.app.ui.screens.BlockedUsersScreen(
                    repository = app.portalRepository,
                    onBack = { navController.popBackStack() }
                )
            }

            // Settings Screen
            composable(ReaderRoute.Settings, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val settingsViewModel: SettingsViewModel = viewModel(factory = mainFactory)
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onBackClick = { navController.popBackStack() },
                    onBlockedUsers = { navController.navigate(ReaderRoute.BlockedUsers) },
                    onReplayOnboarding = { navController.navigate(ReaderRoute.FirstRun) },
                    onReplayMusicTutorial = {
                        settingsViewModel.replayMusicTutorial()
                        app.musicController.expand()
                    },
                    onReplayForumTutorial = {
                        settingsViewModel.resetForumTutorial()
                        navController.navigate(ReaderRoute.Forum)
                    },
                    onReplayDashboardTutorial = {
                        settingsViewModel.replayDashboardTutorial()
                        navController.navigate(ReaderRoute.dashboard("home"))
                    },
                    onReplayHomeTutorial = {
                        settingsViewModel.replayHomeTutorial()
                        navController.navigate(ReaderRoute.Home) {
                            popUpTo(ReaderRoute.Home) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(ReaderRoute.Login, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val settingsViewModel: SettingsViewModel = viewModel(factory = mainFactory)
                LoginScreen(
                    viewModel = settingsViewModel,
                    onBackClick = { navController.popBackStack() },
                    onSignedIn = { navController.popBackStack() }
                )
            }

            // First install: language, sign-in and notifications as three steps
            // of one flow (see FirstRunFlow). Finish marks onboarding complete in
            // the same call, so this route is never reached twice.
            composable(ReaderRoute.FirstRun, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val settingsViewModel: SettingsViewModel = viewModel(factory = mainFactory)
                FirstRunFlow(
                    selected = readerPreferences.contentLanguage,
                    onSelectLanguage = { language ->
                        coroutineScope.launch {
                            // Downloads that language's file immediately, so the
                            // steps after this one are already translated.
                            app.preferencesRepository.updateContentLanguage(language)
                            app.translations.refresh(language)
                        }
                    },
                    viewModel = settingsViewModel,
                    onFinished = {
                        navController.navigate(ReaderRoute.Home) {
                            popUpTo(ReaderRoute.FirstRun) { inclusive = true }
                        }
                    },
                    onOpenLogin = { navController.navigate(ReaderRoute.Login) }
                )
            }

            composable(ReaderRoute.UserDashboard, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                UserDashboardScreen(
                    viewModel = workspaceViewModel,
                    onBackClick = { navController.popBackStack() },
                    onCompleteProfile = { navController.navigate(ReaderRoute.UserProfile) },
                    onNewArticle = { navController.navigate(ReaderRoute.NewArticle) },
                    onNewMusic = { navController.navigate(ReaderRoute.NewMusic) },
                    onNewBook = { navController.navigate(ReaderRoute.NewBook) },
                    onOpenArticle = openSubmittedArticle,
                    onOpenComment = { comment ->
                        if (comment.blogId.isNotBlank()) {
                            navController.navigate(ReaderRoute.article(comment.blogId, "comments"))
                        }
                    },
                    onOpenForumThread = { id, subject -> navController.navigate(ReaderRoute.forumThread(id, subject)) },
                    onOpenArticleComment = { id, commentId ->
                        navController.navigate(ReaderRoute.article(id, "comment:$commentId"))
                    },
                    onOpenArticleById = { id -> navController.navigate(ReaderRoute.article(id)) },
                    onOpenUserProfile = { id -> navController.navigate(ReaderRoute.publicProfile(id)) },
                    onOpenForum = { navController.navigate(ReaderRoute.Forum) },
                    // First-time guide, shown only here on the dashboard itself.
                    dashboardTutorialComplete = readerPreferences.dashboardTutorialComplete,
                    onDashboardTutorialFinished = {
                        coroutineScope.launch { app.preferencesRepository.markDashboardTutorialComplete() }
                    }
                )
            }

            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.PublicProfile,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { entry ->
                PublicProfileScreen(
                    userId = entry.arguments?.getString("userId").orEmpty(),
                    loadProfile = { userId -> app.portalRepository.publicProfile(userId) },
                    // Two doors for the lists: the four totals the tabs are
                    // labelled with, and one page of five rows at a time.
                    loadTotals = { userId -> app.portalRepository.profileTotals(userId) },
                    loadPage = { userId, kind, offset ->
                        app.portalRepository.profilePage(userId, kind, offset = offset)
                    },
                    loadFollowerCount = { userId -> app.supabaseClient.getFollowerCount("user", userId) },
                    onBackClick = { navController.popBackStack() },
                    onArticleClick = { articleId -> navController.navigate(ReaderRoute.article(articleId)) },
                    following = entry.arguments?.getString("userId").orEmpty() in followController.followingUsers,
                    onToggleFollow = if (currentUser?.id == entry.arguments?.getString("userId")) {
                        null
                    } else {
                        { toggleUserFollow(entry.arguments?.getString("userId").orEmpty()) }
                    },
                    onDiscussionClick = { id -> navController.navigate(ReaderRoute.forumThread(id)) },
                    reportUser = if (isSignedIn && currentUser?.id != entry.arguments?.getString("userId")) {
                        { id, reason, note -> app.portalRepository.reportContent("profile", id, reason, note) }
                    } else null,
                    blockUser = if (isSignedIn && currentUser?.id != entry.arguments?.getString("userId")) {
                        { id -> app.portalRepository.blockUser(id) }
                    } else null
                )
            }

            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.UserDashboardPattern,
                arguments = listOf(
                    navArgument("tab") { type = NavType.StringType; defaultValue = "home" },
                    navArgument("focus") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val tabKey = entry.arguments?.getString("tab").orEmpty()
                val tab = when (tabKey) {
                    "notices" -> 1
                    "messages" -> 2
                    "content" -> 3
                    "comments" -> 4
                    else -> 0
                }
                // The focus id only belongs to the tab it was created for
                // (messages / content / comments); other tabs stay unfocused.
                val focus = entry.arguments?.getString("focus").orEmpty()
                UserDashboardScreen(
                    viewModel = workspaceViewModel,
                    onBackClick = { navController.popBackStack() },
                    onCompleteProfile = { navController.navigate(ReaderRoute.UserProfile) },
                    onNewArticle = { navController.navigate(ReaderRoute.NewArticle) },
                    onNewMusic = { navController.navigate(ReaderRoute.NewMusic) },
                    onNewBook = { navController.navigate(ReaderRoute.NewBook) },
                    onOpenArticle = openSubmittedArticle,
                    onOpenComment = { comment ->
                        if (comment.blogId.isNotBlank()) {
                            navController.navigate(ReaderRoute.article(comment.blogId, "comments"))
                        }
                    },
                    onOpenForumThread = { id, subject -> navController.navigate(ReaderRoute.forumThread(id, subject)) },
                    onOpenArticleComment = { id, commentId ->
                        navController.navigate(ReaderRoute.article(id, "comment:$commentId"))
                    },
                    onOpenArticleById = { id -> navController.navigate(ReaderRoute.article(id)) },
                    onOpenUserProfile = { id -> navController.navigate(ReaderRoute.publicProfile(id)) },
                    onOpenForum = { navController.navigate(ReaderRoute.Forum) },
                    // First-time guide, shown only here on the dashboard itself.
                    dashboardTutorialComplete = readerPreferences.dashboardTutorialComplete,
                    onDashboardTutorialFinished = {
                        coroutineScope.launch { app.preferencesRepository.markDashboardTutorialComplete() }
                    },
                    initialTab = tab,
                    focusMessageId = if (tabKey == "messages") focus else "",
                    focusContentId = if (tabKey == "content") focus else "",
                    focusCommentId = if (tabKey == "comments") focus else ""
                )
            }

            composable(ReaderRoute.UserProfile, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                UserProfileScreen(
                    viewModel = workspaceViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            // Where a successful submit goes: the dashboard, opened on its
            // content tab, so the row the reader has just written is in front of
            // them. The dashboard's own entry is thrown away first when it is
            // already underneath this screen, otherwise the pattern route underneath
            // would be re-shown with the tab it was created with (a pop restores
            // the arguments of the entry, it cannot change them) and there would
            // be two dashboards in the stack. A fresh entry is honest: content
            // tab, focus row, and Back still returns to whatever was under the
            // dashboard. Returns false when nothing had to be thrown away.
            fun androidx.navigation.NavHostController.forwardToSubmittedContent(): Boolean {
                val dashboard = currentBackStack.value.lastOrNull { entry ->
                    val route = entry.destination.route.orEmpty()
                    route == ReaderRoute.UserDashboard ||
                        route.startsWith("${ReaderRoute.UserDashboard}?")
                }
                if (dashboard == null) {
                    // New Article is reachable from the home screen too: the
                    // composer is the only thing to close.
                    popBackStack()
                    return false
                }
                // By destination id, not by the entry's own id: the String
                // overload of popBackStack matches *routes*, and the entry id is
                // a UUID that no route will ever equal.
                return popBackStack(dashboard.destination.id, inclusive = true)
            }

            /** The one trip both composers take when the send has succeeded. */
            fun androidx.navigation.NavHostController.openSubmittedContent() {
                forwardToSubmittedContent()
                navigate(ReaderRoute.dashboard(tab = ReaderRoute.DASHBOARD_CONTENT))
            }

            composable(ReaderRoute.NewArticle, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                NewArticleScreen(
                    viewModel = workspaceViewModel,
                    onBackClick = { navController.popBackStack() },
                    onCompleteProfile = { navController.navigate(ReaderRoute.UserProfile) },
                    onSubmitted = { navController.openSubmittedContent() }
                )
            }

            composable(ReaderRoute.NewMusic, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                NewMusicScreen(
                    viewModel = workspaceViewModel,
                    onBackClick = { navController.popBackStack() },
                    onCompleteProfile = { navController.navigate(ReaderRoute.UserProfile) },
                    onSubmitted = { navController.openSubmittedContent() }
                )
            }

            composable(ReaderRoute.NewBook, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                NewBookScreen(viewModel = workspaceViewModel, onBackClick = { navController.popBackStack() },
                    onCompleteProfile = { navController.navigate(ReaderRoute.UserProfile) },
                    onSubmitted = { navController.openSubmittedContent() })
            }

            // Bookmarks / Saved Screen
            composable(ReaderRoute.Bookmarks, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val bookmarksViewModel: BookmarksViewModel = viewModel(factory = mainFactory)
                // Unsaves on this page go through the shared saved state, so
                // the account copy (073) is removed along with the local one.
                bookmarksViewModel.savedArticlesViewModel = savedArticlesViewModel
                BookmarksScreen(
                    viewModel = bookmarksViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) }
                )
            }

            // PDF Archive Screen
            composable(ReaderRoute.PdfArchive, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val pdfViewModel: PdfArchiveViewModel = viewModel(factory = mainFactory)
                PdfArchiveScreen(
                    viewModel = pdfViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenPdf = { pdfId ->
                        navController.navigate(ReaderRoute.pdfViewer(pdfId))
                    }
                )
            }

            // PDF Viewer Screen
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.PdfViewer,
                arguments = listOf(navArgument("pdfId") { type = NavType.StringType })
            ) { entry ->
                val pdfId = entry.arguments?.getString("pdfId").orEmpty()
                val pdfViewerViewModel: PdfViewerViewModel = viewModel(factory = mainFactory)
                PdfViewerScreen(
                    pdfId = pdfId,
                    viewModel = pdfViewerViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            // Explore: categories, authors, annual issues, popular
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.ExplorePattern,
                arguments = listOf(
                    navArgument("tab") {
                        type = NavType.StringType
                        defaultValue = ExploreTab.Categories.key
                    }
                )
            ) { entry ->
                val tab = ExploreTab.fromKey(entry.arguments?.getString("tab"))
                val exploreViewModel: ExploreViewModel = viewModel(factory = portalFactory)
                ExploreScreen(
                    viewModel = exploreViewModel,
                    initialTab = tab,
                    tabRequest = exploreTabRequest,
                    onSearchClick = { navController.navigate(ReaderRoute.Search) },
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) },
                    onCategoryClick = { navController.navigate(ReaderRoute.category(it)) },
                    onAuthorClick = { navController.navigate(ReaderRoute.author(it)) },
                    onIssueClick = { navController.navigate(ReaderRoute.issue(it)) }
                )
            }

            composable(ReaderRoute.Videos, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val homeViewModel: HomeViewModel = viewModel(factory = portalFactory)
                VideosScreen(
                    viewModel = homeViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(ReaderRoute.Music, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val homeViewModel: HomeViewModel = viewModel(factory = portalFactory)
                MusicScreen(
                    viewModel = homeViewModel,
                    onBackClick = { navController.popBackStack() },
                    onGenreClick = { navController.navigate(ReaderRoute.musicGenre(it)) },
                    onArtistClick = { navController.navigate(ReaderRoute.musicArtist(it)) },
                    onAlbumClick = { navController.navigate(ReaderRoute.musicAlbum(it)) },
                    onUploaderClick = { navController.navigate(ReaderRoute.publicProfile(it)) }
                )
            }

            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.MusicGenre,
                arguments = listOf(navArgument("name") { type = NavType.StringType })
            ) { entry ->
                val homeViewModel: HomeViewModel = viewModel(factory = portalFactory)
                MusicEntityScreen(
                    kind = MusicShelfKind.Genre,
                    name = entry.arguments?.getString("name").orEmpty(),
                    viewModel = homeViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArtistClick = { navController.navigate(ReaderRoute.musicArtist(it)) },
                    onAlbumClick = { navController.navigate(ReaderRoute.musicAlbum(it)) },
                    onGenreClick = { navController.navigate(ReaderRoute.musicGenre(it)) },
                    onUploaderClick = { navController.navigate(ReaderRoute.publicProfile(it)) }
                )
            }

            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.MusicArtist,
                arguments = listOf(navArgument("name") { type = NavType.StringType })
            ) { entry ->
                val homeViewModel: HomeViewModel = viewModel(factory = portalFactory)
                MusicEntityScreen(
                    kind = MusicShelfKind.Artist,
                    name = entry.arguments?.getString("name").orEmpty(),
                    viewModel = homeViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArtistClick = { navController.navigate(ReaderRoute.musicArtist(it)) },
                    onAlbumClick = { navController.navigate(ReaderRoute.musicAlbum(it)) },
                    onGenreClick = { navController.navigate(ReaderRoute.musicGenre(it)) },
                    onUploaderClick = { navController.navigate(ReaderRoute.publicProfile(it)) }
                )
            }

            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.MusicAlbum,
                arguments = listOf(navArgument("name") { type = NavType.StringType })
            ) { entry ->
                val homeViewModel: HomeViewModel = viewModel(factory = portalFactory)
                MusicEntityScreen(
                    kind = MusicShelfKind.Album,
                    name = entry.arguments?.getString("name").orEmpty(),
                    viewModel = homeViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArtistClick = { navController.navigate(ReaderRoute.musicArtist(it)) },
                    onAlbumClick = { navController.navigate(ReaderRoute.musicAlbum(it)) },
                    onGenreClick = { navController.navigate(ReaderRoute.musicGenre(it)) },
                    onUploaderClick = { navController.navigate(ReaderRoute.publicProfile(it)) }
                )
            }

            // Featured Articles Screen
            composable(ReaderRoute.Featured, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val homeViewModel: com.ningshingche.app.ui.viewmodel.HomeViewModel = viewModel(factory = mainFactory)
                FeaturedScreen(
                    viewModel = homeViewModel,
                    onBackClick = { navController.popBackStack() },
                    onArticleClick = { navController.navigate(ReaderRoute.article(it)) }
                )
            }

            // Contributor board (signed-in readers)
            composable(ReaderRoute.Contributors, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                ContributorScreen(
                    isSignedIn = isSignedIn,
                    currentUserId = currentUser?.id,
                    loadBoard = { app.portalRepository.contributorBoard() },
                    loadOwnScore = {
                        currentUser?.id?.let { id ->
                            app.portalRepository.contributorPoints(id).getOrNull()?.month
                        }
                    },
                    onBackClick = { navController.popBackStack() },
                    onSignInClick = { GatePrompts.guest() },
                    onContributorClick = { navController.navigate(ReaderRoute.publicProfile(it)) },
                    followingUserIds = followController.followingUsers,
                    onToggleUserFollow = toggleUserFollow
                )
            }

            // খেলা — offline Canvas games. The hub cards open the sliding
            // puzzle and chess; back returns to the hub, then the drawer.
            composable(ReaderRoute.Games, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                if (isSignedIn) {
                    GamesScreen(
                        userName = currentUser?.fullName ?: tNow("পাঠক"),
                        onBackClick = { navController.popBackStack() },
                        onOpenWord = { navController.navigate(ReaderRoute.WordGame) },
                        onOpenPuzzle = { navController.navigate(ReaderRoute.PuzzleGame) },
                        onOpenChess = { navController.navigate(ReaderRoute.ChessGame) },
                        onOpenMemory = { navController.navigate(ReaderRoute.MemoryGame) },
                        onOpenNumbers = { navController.navigate(ReaderRoute.NumberGame) },
                        onOpenQuiz = { navController.navigate(ReaderRoute.QuizGame) }
                    )
                } else {
                    GameLoginGate(onLoginClick = { navController.navigate(ReaderRoute.Login) })
                }
            }

            composable(ReaderRoute.PuzzleGame, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                if (isSignedIn) {
                    PuzzleGameScreen(
                        userName = currentUser?.fullName ?: tNow("পাঠক"),
                        userId = currentUser?.id ?: "guest",
                        onBackClick = { navController.popBackStack() }
                    )
                } else {
                    GameLoginGate(onLoginClick = { navController.navigate(ReaderRoute.Login) })
                }
            }

            composable(ReaderRoute.ChessGame, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                if (isSignedIn) {
                    ChessGameScreen(
                        userName = currentUser?.fullName ?: tNow("পাঠক"),
                        userId = currentUser?.id ?: "guest",
                        onBackClick = { navController.popBackStack() }
                    )
                } else {
                    GameLoginGate(onLoginClick = { navController.navigate(ReaderRoute.Login) })
                }
            }

            composable(ReaderRoute.WordGame, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                if (isSignedIn) {
                    WordGameScreen(
                        userName = currentUser?.fullName ?: tNow("পাঠক"),
                        userId = currentUser?.id ?: "guest",
                        onBackClick = { navController.popBackStack() }
                    )
                } else {
                    GameLoginGate(onLoginClick = { navController.navigate(ReaderRoute.Login) })
                }
            }

            composable(ReaderRoute.MemoryGame, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                if (isSignedIn) {
                    MemoryGameScreen(
                        userName = currentUser?.fullName ?: tNow("পাঠক"),
                        userId = currentUser?.id ?: "guest",
                        onBackClick = { navController.popBackStack() }
                    )
                } else {
                    GameLoginGate(onLoginClick = { navController.navigate(ReaderRoute.Login) })
                }
            }

            composable(ReaderRoute.NumberGame, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                if (isSignedIn) {
                    NumberGameScreen(
                        userName = currentUser?.fullName ?: tNow("পাঠক"),
                        userId = currentUser?.id ?: "guest",
                        onBackClick = { navController.popBackStack() }
                    )
                } else {
                    GameLoginGate(onLoginClick = { navController.navigate(ReaderRoute.Login) })
                }
            }

            composable(ReaderRoute.QuizGame, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                if (isSignedIn) {
                    QuizGameScreen(
                        userName = currentUser?.fullName ?: tNow("পাঠক"),
                        userId = currentUser?.id ?: "guest",
                        onBackClick = { navController.popBackStack() }
                    )
                } else {
                    GameLoginGate(onLoginClick = { navController.navigate(ReaderRoute.Login) })
                }
            }

            // About Screen
            composable(ReaderRoute.About, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                AboutScreen(onBackClick = { navController.popBackStack() })
            }

            // Authors Directory Screen
            composable(ReaderRoute.AuthorsDirectory, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                val exploreViewModel: ExploreViewModel = viewModel(factory = portalFactory)
                AuthorsDirectoryScreen(
                    viewModel = exploreViewModel,
                    onBackClick = { navController.popBackStack() },
                    onAuthorClick = { navController.navigate(ReaderRoute.author(it)) }
                )
            }

            // Forum: the rooms and the latest activity.
            composable(ReaderRoute.Forum, enterTransition = navEnter, exitTransition = navExit, popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
                ForumHomeScreen(
                    isSignedIn = isSignedIn,
                    // The filter the reader picked travels to the database, which
                    // decides what "popular" and "official" mean.
                    loadOverview = { order -> app.portalRepository.forumOverview(order = order) },
                    search = { term -> app.portalRepository.forumSearch(term) },
                    onCategoryClick = { slug -> navController.navigate(ReaderRoute.forumRoom(slug)) },
                    onDiscussionClick = { id -> navController.navigate(ReaderRoute.forumThread(id)) },
                    onAuthorClick = { id -> navController.navigate(ReaderRoute.publicProfile(id)) },
                    onNewDiscussion = { navController.navigate(ReaderRoute.newDiscussion()) },
                    onSignInClick = { GatePrompts.guest() },
                    // The forum's own bar carries a back arrow and a refresh; the
                    // bell it used to hold was taken away by the owner, who wanted
                    // the forum to look like a page and not a dashboard.
                    onBackClick = { navController.popBackStack() },
                    // First-time guide, shown only here on the forum page itself.
                    forumTutorialComplete = readerPreferences.forumTutorialComplete,
                    onForumTutorialFinished = {
                        coroutineScope.launch { app.preferencesRepository.markForumTutorialComplete() }
                    }
                )
            }

            // One room.
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.ForumRoom,
                arguments = listOf(navArgument("slug") { type = NavType.StringType })
            ) { entry ->
                val slug = entry.arguments?.getString("slug").orEmpty()
                ForumCategoryScreen(
                    slug = slug,
                    isSignedIn = isSignedIn,
                    loadCategory = { room -> app.portalRepository.forumCategory(room) },
                    refreshCategory = { room -> app.portalRepository.forumCategory(room, forceRefresh = true) },
                    onBackClick = { navController.popBackStack() },
                    onDiscussionClick = { id -> navController.navigate(ReaderRoute.forumThread(id)) },
                    onAuthorClick = { id -> navController.navigate(ReaderRoute.publicProfile(id)) },
                    onNewDiscussion = { room -> navController.navigate(ReaderRoute.newDiscussion(room)) },
                    onSignInClick = { GatePrompts.guest() }
                )
            }

            // One discussion, with its answers.
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.ForumThreadPattern,
                arguments = listOf(
                    navArgument("discussionId") { type = NavType.StringType },
                    // Arriving from a notice (060+): the answer/reply to light.
                    navArgument("subject") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                ForumThreadScreen(
                    discussionId = entry.arguments?.getString("discussionId").orEmpty(),
                    highlightReplyId = entry.arguments?.getString("subject").orEmpty(),
                    isSignedIn = isSignedIn,
                    loadThread = { id, countView -> app.portalRepository.forumDiscussion(id, countView) },
                    postReply = { id, body, parentId ->
                        app.portalRepository.forumReply(id, body, parentId)
                    },
                    react = { replyId, kind -> app.portalRepository.reactToForumReply(replyId, kind) },
                    // A reader's own answer: the database refuses anything that is
                    // not theirs, so the screen only ever sends an id and a body.
                    editReply = { replyId, body ->
                        app.portalRepository.editForumReply(replyId, body)
                    },
                    deleteReply = { replyId -> app.portalRepository.deleteForumReply(replyId) },
                    // Play's UGC policy, the two controls it asks for: report the
                    // thing, block the person. Both are one RPC; the author id is
                    // only ever the one the row already carries.
                    reportContent = { type, id, authorId, reason ->
                        app.portalRepository.reportContent(
                            contentType = type,
                            contentId = id,
                            reason = reason,
                            reportedUserId = authorId
                        )
                    },
                    blockAuthor = { authorId -> app.portalRepository.blockUser(authorId) },
                    // Play's UGC policy: the terms are accepted before the first
                    // post, and the acceptance is stored with the version read so a
                    // rewritten terms page can ask again.
                    // Shared local acceptance is scoped to this account and device.
                    termsAccepted = localTermsAccepted,
                    consentKey = currentUser?.id.orEmpty(),
                    onAcceptTerms = {
                        if (isSignedIn) workspaceViewModel.acceptCurrentTerms()
                        else { app.preferencesRepository.acceptTerms(TERMS_VERSION); true }
                    },
                    draftStore = app.forumDraftStore,
                    onBackClick = { navController.popBackStack() },
                    onSignInClick = { GatePrompts.guest() },
                    onAuthorClick = { id -> navController.navigate(ReaderRoute.publicProfile(id)) }
                )
            }

            // A new discussion. The room list comes from the same overview call
            // the forum home uses — one query, one shape, no second source.
            composable(
                enterTransition = navEnter,
                exitTransition = navExit,
                popEnterTransition = navPopEnter,
                popExitTransition = navPopExit,
                route = ReaderRoute.ForumNewPattern,
                arguments = listOf(navArgument("room") { type = NavType.StringType; defaultValue = "" })
            ) { entry ->
                NewDiscussionScreen(
                    preselectSlug = entry.arguments?.getString("room").orEmpty(),
                    termsAccepted = localTermsAccepted,
                    consentKey = currentUser?.id.orEmpty(),
                    onAcceptTerms = { workspaceViewModel.acceptCurrentTerms() },
                    // Asked for when the composer opens, not at app start.
                    loadCategories = { slug ->
                        app.portalRepository.forumOverview(limit = 1).map { it.categories }
                    },
                    draftStore = app.forumDraftStore,
                    isSignedIn = isSignedIn,
                    post = { slug, title, body, coverUrl, coverDeleteUrl ->
                        app.portalRepository.createForumDiscussion(
                            categorySlug = slug,
                            title = title,
                            body = body,
                            coverImageUrl = coverUrl,
                            coverDeleteUrl = coverDeleteUrl
                        )
                    },
                    onBackClick = { navController.popBackStack() },
                    onPosted = { created ->
                        // The thread replaces this screen: the writer sees what
                        // they wrote, and Back goes to the list they came from.
                        navController.navigate(ReaderRoute.forumThread(created.discussion.id)) {
                            popUpTo(ReaderRoute.ForumNewPattern) { inclusive = true }
                        }
                    },
                    onSignInClick = { GatePrompts.guest() }
                )
            }

        }
        MusicMiniPlayerBar(controller = app.musicController, aboveBottomNavigation = showBottomNavigation)
        if (showBottomNavigation) {
            ReaderBottomNavigation(
                currentRoute = currentRoute,
                drawerOpen = drawerState.isOpen,
                onMenu = { keyboardController?.hide(); coroutineScope.launch { drawerState.open() } },
                onHome = { requestBottomRoot(ReaderRoute.Home) },
                onMusic = { requestBottomRoot(ReaderRoute.Music) },
                onForum = { requestBottomRoot(ReaderRoute.Forum) }
            )
        }
        }
        }
    }
    MusicFullPlayerOverlay(
        controller = app.musicController,
        onArtistClick = { navController.navigate(ReaderRoute.musicArtist(it)) },
        onAlbumClick = { navController.navigate(ReaderRoute.musicAlbum(it)) },
        onGenreClick = { navController.navigate(ReaderRoute.musicGenre(it)) },
        musicTutorialComplete = readerPreferences.musicTutorialComplete,
        onMusicTutorialFinished = {
            coroutineScope.launch { app.preferencesRepository.markMusicTutorialComplete() }
        }
    )
    LiveNotificationHost(
        center = notificationCenter,
        onOpen = openNotification,
        modifier = Modifier.align(Alignment.TopCenter)
    )
    // Once per cold start, a signed-in reader whose device notifications are
    // off gets the gate modal instead of silently missing their own
    // publication and reply notices. It waits for the route to settle and
    // for no other modal to be up, asks once, and never nags twice.
    var gateNotifAsked by remember { mutableStateOf(false) }
    LaunchedEffect(currentRoute, isSignedIn, startupAnnouncement) {
        if (gateNotifAsked || !isSignedIn) return@LaunchedEffect
        if (currentRoute == ReaderRoute.Splash || currentRoute == ReaderRoute.FirstRun) {
            return@LaunchedEffect
        }
        if (startupAnnouncement != null) return@LaunchedEffect
        kotlinx.coroutines.delay(2000)
        if (gateNotifAsked || !isSignedIn || startupAnnouncement != null) return@LaunchedEffect
        val enabled = runCatching {
            AppNotificationManager(context).areNotificationsEnabled()
        }.getOrDefault(true)
        if (!enabled) {
            gateNotifAsked = true
            GatePrompts.notifications()
        }
    }
    GatePromptHost(onLoginClick = { navController.navigate(ReaderRoute.Login) })
    AppToastHost(
        modifier = Modifier.padding(
            // The host itself handles the system inset. Clear both fixed bars.
            bottom = (if (showBottomNavigation || dashboardHasBottomNavigation) 80.dp else 0.dp) +
                (if (showMiniBar) 56.dp else 0.dp)
        )
    )
    startupAnnouncement?.let { announcement ->
        StartupAnnouncementModal(
            announcement = announcement,
            onAction = { url ->
                startupAnnouncement = null
                openExternal(url)
            },
            onDismiss = { startupAnnouncement = null }
        )
    }
    pendingNavigation?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingNavigation = null },
            title = { Text(t("এই পৃষ্ঠা ছাড়বেন?")) },
            text = { Text(t("সংরক্ষণ না করা পরিবর্তন হারিয়ে যেতে পারে।")) },
            confirmButton = {
                TextButton(onClick = { pendingNavigation = null; action() }) { Text(t("পৃষ্ঠা ছাড়ুন")) }
            },
            dismissButton = { TextButton(onClick = { pendingNavigation = null }) { Text(t("বাতিল")) } }
        )
    }
    }
    }
}
