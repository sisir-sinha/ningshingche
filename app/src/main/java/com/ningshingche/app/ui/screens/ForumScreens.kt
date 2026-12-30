package com.ningshingche.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Rect
import com.ningshingche.app.ui.components.SpotlightTutorialOverlay
import com.ningshingche.app.ui.components.SpotlightTutorialStep
import com.ningshingche.app.ui.components.spotlightAnchor
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningshingche.app.data.local.ForumDraftStore
import com.ningshingche.app.data.portal.ForumActivity
import com.ningshingche.app.data.portal.ForumAttachment
import com.ningshingche.app.data.portal.forumBodyAttachments
import com.ningshingche.app.data.portal.forumBodyDocs
import com.ningshingche.app.data.portal.forumBodyImages
import com.ningshingche.app.data.portal.forumBodyMarkup
import com.ningshingche.app.data.portal.forumBodyText
import com.ningshingche.app.data.portal.forumHasText
import com.ningshingche.app.data.portal.forumPlainText
import com.ningshingche.app.data.portal.forumWithAttachments
import com.ningshingche.app.data.portal.ForumCategory
import com.ningshingche.app.data.portal.ForumCategoryPage
import com.ningshingche.app.data.portal.ForumDiscussion
import com.ningshingche.app.data.portal.ForumOverview
import com.ningshingche.app.data.portal.ForumReactionState
import com.ningshingche.app.data.portal.FORUM_FOLD_CHARS
import com.ningshingche.app.data.portal.ForumReply
import com.ningshingche.app.data.portal.ForumSearchResult
import com.ningshingche.app.data.portal.ForumText
import com.ningshingche.app.data.portal.ForumThread
import com.ningshingche.app.data.portal.PortalError
import com.ningshingche.app.data.remote.ForumAttachmentUploader
import com.ningshingche.app.data.remote.ImgBbUploader
import com.ningshingche.app.ui.components.AppToasts
import com.ningshingche.app.ui.components.GatePrompts
import com.ningshingche.app.ui.components.AttachmentViewer
import com.ningshingche.app.ui.components.ContentReportDialog
import com.ningshingche.app.ui.components.ContentSafetyRow
import com.ningshingche.app.ui.components.TermsConsentDialog
import com.ningshingche.app.ui.components.WaitingApprovalDialog
import com.ningshingche.app.ui.components.HtmlContentEditor
import com.ningshingche.app.ui.components.HtmlEditorController
import com.ningshingche.app.ui.components.PortalAsyncImage
import com.ningshingche.app.ui.editorial.cardBorder
import com.ningshingche.app.ui.editorial.EditorialShape
import com.ningshingche.app.ui.editorial.EditorialSpace
import com.ningshingche.app.ui.editorial.EmptyState
import com.ningshingche.app.ui.editorial.ErrorState
import com.ningshingche.app.ui.editorial.Hairline
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.formatBengaliDate
import com.ningshingche.app.ui.editorial.formatBengaliDateTime
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.reader.KeyboardHold
import com.ningshingche.app.ui.reader.RichHtmlArticleBody
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.LocalAppFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

/**
 * ফোরাম — a basic forum on the same rails as the rest of the reader.
 *
 * Four screens in one file, because they are four views of one subject and the
 * shared vocabulary between them (a card, a counter, an author block) is longer
 * than any of them on its own.
 *
 * The shape of the third pass, after the owner read the second one:
 *
 *   * the top of every screen has room to breathe, and the forum's own bar
 *     carries a back arrow — no bell: notices belong to the dashboard, and the
 *     bar was being asked to do too much;
 *   * বিভাগসমূহ is one line — `বিভাগসমূহ (৫)` and a chevron — that opens
 *     sideways-scrolling room cards, zipped on the first load and animated both
 *     ways. A room is wider than it was, and its two lines of text sit close
 *     together;
 *   * সাম্প্রতিক আলোচনা and উত্তরসমূহ are filters and nothing else: no line of
 *     explanation under them, and the number a filter stands for is on the chip;
 *   * a discussion's title is bigger, and an author is a picture with a name and
 *     a date beside it — never a name stacked over an empty gap;
 *   * reactions are icons. On a card they are icons with their counts; on a long
 *     press they are three icons in a row and nothing else — no words, no
 *     numbers, no "chепе ধরে প্রতিক্রিয়া দিন";
 *   * an answer and its answers are one card: the replies are indented well
 *     inside it, behind a line that runs down their left, so the whole argument
 *     reads as the answer it belongs to;
 *   * the reply box is not always there. The thread carries one button —
 *     উত্তর যোগ করুন, bottom right — and the box expands from the bottom of the
 *     screen when it is asked for and shrinks away when it is done with;
 *   * files are attached, never typed: a paperclip on the row under the box takes
 *     up to five pictures and PDFs, each drawn beside it with a cross to take it
 *     back, and all of them are appended to the post on its way out;
 *   * a picture in a post is a small preview and a PDF is its icon and its name —
 *     never a URL, and never the boxed "obj" the text renderer keeps for an image
 *     it cannot draw. A tap opens either one large, with a download beside it.
 *
 * Nothing here holds content of its own: rooms are rows, threads are rows, and a
 * number on a card is a number the database sent.
 */

private const val FORUM_SEARCH_DELAY_MS = 300L
private const val FORUM_LIVE_POLL_MS = 6_000L
private const val FORUM_LIVE_NOTICE_MS = 6_000L
private const val FORUM_HIGHLIGHT_MS = 1_000L
private const val FORUM_SEARCH_MIN_CHARS = 2

/**
 * How long a body may be before it folds. One number for the whole app — the
 * model's own [FORUM_FOLD_CHARS], which is 100 characters: the owner's rule is
 * that a hundred characters of Bengali is about two lines, and two lines is where
 * a card stops being something a reader takes in at a glance.
 */

/** A room card, wider than the first pass: two lines of Bengali need the room. */
private const val FORUM_ROOM_WIDTH = 240

/**
 * Every room is the same height, and that height is the *tallest* a room card can
 * be: a title, two lines of description, and the counters. The owner's words were
 * that the items "has different height for their subtitle text" — a rail of cards
 * that each end somewhere else reads as a mistake, so the short descriptions are
 * given the room the long ones need instead of the row being ragged.
 */
private val FORUM_ROOM_HEIGHT = 128.dp

/** Room above and below a section, so nothing starts against the app bar. */
private val FORUM_TOP_SPACE = EditorialSpace.lg

/** The cover, as a card shows it: the full height of the card, on the left. */
private val FORUM_CARD_COVER_WIDTH = 116.dp

/**
 * One height for every আলোচনা card.
 *
 * The owner's third correction to this list: the cards each ended somewhere else,
 * because a title may run to two lines and a summary to one, and a rail of cards
 * that stop at different heights reads as a mistake. The height is fixed and the
 * words fit themselves into it — the title ellipsises at two lines, the summary at
 * one when there is a cover, and the author block sits on the floor of the card.
 */
private val FORUM_CARD_HEIGHT = 152.dp

/**
 * How many lines of a folded body a reader sees.
 *
 * `FORUM_FOLD_CHARS` says *when* a body folds — over a hundred characters. This
 * says how much of it shows, and three lines of Bengali at the forum's new size
 * is about that hundred: with the ellipsis the text renderer puts on the last
 * line, the fold now happens where the owner said it should happen, rather than
 * six lines down, which was nearer three hundred.
 */
private const val FORUM_FOLD_LINES = 3

/** The cover, as the thread itself shows it: full width, and worth looking at. */
private val FORUM_THREAD_COVER_HEIGHT = 208.dp

/** The home page's forum thumbnails: a square, the size of a face and a little more. */
private val HOME_FORUM_THUMB = 58.dp

/**
 * The picture a discussion has, always.
 *
 * The owner's rule: **every** thread carries a cover. A reader who uploaded one
 * gets their photograph; a reader who did not gets the stand-in below, so no card
 * on the forum — and no thread — ever shows a hole where the picture should be.
 *
 * The stand-in is drawn rather than shipped: a data URI or a bundled image would
 * be a second thing to maintain, and this is four lines of painting.
 *
 * The fill is **random** — `Random.nextInt(360)` per thread, at one pitch and one
 * depth for the whole app so the page stays editorial rather than turning into a
 * colour chart — and each thread keeps the fill it drew for as long as the app is
 * running ([fills]). Random is what the owner asked for and it is what a rail of
 * cards wants: no two threads look alike. Redrawing it on every recomposition
 * would make a card change colour while a reader scrolls past it, which is why
 * the value is remembered per id and not thrown away — the picture is stable for
 * the session, and a fresh launch deals a fresh set.
 *
 * On the cover sits the first letter of the title — the largest thing on the
 * picture and the one a reader's eye lands on first — centred on it.
 */
private object ForumCover {

    /** Saturation and lightness of every stand-in, so they read as one family. */
    private const val PITCH = 0.34f
    private const val DEPTH = 0.33f

    /** The letter's ink. Warm white, for the depth above. */
    private val GLYPH_INK = Color(0xFFEDF0F7)

    /** Punctuation a title may open with, which is not a letter to show. */
    private const val OPENING_PUNCTUATION = "\"'«»“”‘’()[]{}<>-–—:;,.!?|/"

    /** The fills this run of the app has already dealt, one per thread id. */
    private val fills = java.util.concurrent.ConcurrentHashMap<String, Color>()

    /** Drawn from the clock, so two launches do not deal the same colours. */
    private val random = kotlin.random.Random(System.nanoTime())

    /**
     * The fill for one thread: a random hue, at the pitch and depth above, drawn
     * the first time this thread asks for one and kept from then on.
     */
    fun fillFor(id: String): Color = fills.getOrPut(id) {
        Color.hsl(random.nextInt(360).toFloat(), PITCH, DEPTH)
    }

    /** The letter a stand-in shows: the first character of the title that is one. */
    fun initial(title: String): String {
        val first = title.trim().firstOrNull { char ->
            !char.isWhitespace() && OPENING_PUNCTUATION.indexOf(char) == -1
        }
        return first?.toString() ?: "ন"
    }

    /**
     * The stand-in itself: [fillFor]'s colour, the title's first letter centred
     * on it.
     */
    @Composable
    fun Monogram(
        id: String,
        title: String,
        glyphSize: androidx.compose.ui.unit.TextUnit,
        modifier: Modifier = Modifier
    ) {
        Box(
            modifier = modifier.background(fillFor(id)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial(title),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = glyphSize,
                color = GLYPH_INK
            )
        }
    }

    /**
     * The thread's picture, wherever it is shown — the card's cover column, the
     * thread's own cover, the home page's thumbnail. One composable, so the three
     * cannot drift apart: the reader's photograph when there is one, the
     * stand-in when there is not.
     */
    @Composable
    fun Photo(
        id: String,
        coverUrl: String,
        title: String,
        glyphSize: androidx.compose.ui.unit.TextUnit,
        modifier: Modifier = Modifier
    ) {
        val url = coverUrl.trim()
        if (url.isNotEmpty()) {
            PortalAsyncImage(
                url = url,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        } else {
            Monogram(id = id, title = title, glyphSize = glyphSize, modifier = modifier)
        }
    }
}

/** How far a reply is indented inside its answer. */
private val FORUM_REPLY_INDENT = 22.dp

/** The reply box's first height, and the ceiling it grows to. */
private const val FORUM_COMPOSER_HEIGHT = 56
private const val FORUM_COMPOSER_MAX = 180

/** How long the box takes to arrive, before the keyboard is asked for. */
private const val FORUM_COMPOSER_APPEAR_MS = 260L

/** What a file attached to a draft is drawn as, on the row under the box. */
private val FORUM_ATTACHMENT_THUMB = 44.dp

/** What a file attached to a *post* is drawn as, under its words. */
private val FORUM_ATTACHMENT_PREVIEW = 96.dp

// ---------------------------------------------------------------------------
// ফোরাম — the home
// ---------------------------------------------------------------------------

/**
 * The first-time forum guide, in reading order. Steps for controls the loaded
 * forum cannot offer (no rooms, no discussions yet) are left out, and the
 * create/sign-in step follows whatever the floating button really does for
 * this reader. Shown only on the forum page itself — never at app start.
 */
private fun forumTutorialSteps(
    isSignedIn: Boolean,
    hasCategories: Boolean,
    hasDiscussions: Boolean
): List<SpotlightTutorialStep> {
    val steps = mutableListOf(
        SpotlightTutorialStep(
            null,
            tNow("ফোরাম গাইডে স্বাগতম"),
            tNow("কয়েক ধাপে ফোরামের সব অংশ চিনে নিন — যেকোনো ধাপে এড়িয়ে যেতে পারেন।")
        ),
        SpotlightTutorialStep(
            "search",
            tNow("খোঁজ করুন"),
            tNow("এই বাক্সে লিখলেই আলোচনা খোঁজা শুরু হবে। উপরের ম্যাগনিফায়ার বোতাম চাপলেই বাক্সটি খুলবে আর কার্সর চলে আসবে; আবার চাপলে বন্ধ হয়ে যাবে।")
        ),
        SpotlightTutorialStep(
            "create",
            if (isSignedIn) tNow("নতুন আলোচনা শুরু করুন") else tNow("আলোচনা করতে সাইন ইন করুন"),
            if (isSignedIn) {
                tNow("এই বাটনে চাপলে নতুন আলোচনা লেখার পাতা খুলবে।")
            } else {
                tNow("আলোচনায় লিখতে অ্যাকাউন্ট লাগবে — এই বাটন সাইন-ইন পাতায় নিয়ে যাবে। পড়তে কোনো অ্যাকাউন্ট লাগে না।")
            }
        )
    )
    if (hasCategories) {
        steps += SpotlightTutorialStep(
            "rooms",
            tNow("বিভাগসমূহ"),
            tNow("বিষয় অনুযায়ী ঘরগুলো এখানে আছে। শিরোনামে ট্যাপ করলে ঘরের তালিকা খুলবে।")
        )
    }
    steps += SpotlightTutorialStep(
        "order",
        tNow("সাজানোর ধরন"),
        tNow("সাম্প্রতিক, জনপ্রিয় বা প্রশাসকের আলোচনা — এই চিপগুলো দিয়ে তালিকা সাজাতে পারেন।")
    )
    if (hasDiscussions) {
        steps += SpotlightTutorialStep(
            "discussion",
            tNow("একটি আলোচনা খুলুন"),
            tNow("যেকোনো কার্ডে ট্যাপ করলে পুরো আলোচনা ও উত্তরগুলো খুলবে। লেখকের নামে ট্যাপ করলে তার প্রোফাইল দেখা যাবে।")
        )
    }
    steps += SpotlightTutorialStep(
        null,
        tNow("সব তৈরি!"),
        tNow("গাইড শেষ। ভালো আলোচনা করুন — মনে রাখবেন, অশালীন ভাষা ও হয়রানি নিষিদ্ধ।")
    )
    return steps
}

@Composable
fun ForumHomeScreen(
    isSignedIn: Boolean,
    loadOverview: suspend (String) -> Result<ForumOverview>,
    search: suspend (String) -> Result<ForumSearchResult>,
    onCategoryClick: (String) -> Unit,
    onDiscussionClick: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onNewDiscussion: () -> Unit,
    onSignInClick: () -> Unit,
    onBackClick: () -> Unit,
    /** First-time guide gate: true once finished or skipped (see NavHost). */
    forumTutorialComplete: Boolean = true,
    onForumTutorialFinished: () -> Unit = {}
) {
    val tokens = LocalEditorialTokens.current
    var overview by remember { mutableStateOf<ForumOverview?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reloadToken by remember { mutableIntStateOf(0) }
    var order by remember { mutableStateOf(ForumOverview.ORDER_RECENT) }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<ForumSearchResult?>(null) }
    var searching by remember { mutableStateOf(false) }
    // Like the music page: the field is not pinned under the bar. The bar's
    // search icon toggles it — opening takes focus (and raises the keyboard),
    // closing clears the query and puts the keyboard away.
    var searchVisible by remember { mutableStateOf(false) }
    var searchSignal by remember { mutableIntStateOf(0) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searchSignal) {
        if (searchSignal > 0) {
            searchFocus.requestFocus()
            keyboardController?.show()
        }
    }

    // First-time forum guide: spotlight steps over the real controls, shown
    // only on this page and only until finished or skipped. It starts once
    // the overview has loaded, so every anchor it names is on screen.
    val forumTutorialTargets = remember { mutableStateMapOf<String, Rect>() }
    var forumSteps by remember { mutableStateOf<List<SpotlightTutorialStep>>(emptyList()) }
    var forumStep by remember { mutableIntStateOf(-1) }
    LaunchedEffect(overview) {
        val loaded = overview ?: return@LaunchedEffect
        if (!forumTutorialComplete && forumStep < 0 && forumSteps.isEmpty()) {
            forumSteps = forumTutorialSteps(
                isSignedIn = isSignedIn,
                hasCategories = loaded.categories.isNotEmpty(),
                hasDiscussions = loaded.latest.isNotEmpty()
            )
            // The guide spotlights the search field, so open it for the tour.
            searchVisible = true
            forumStep = 0
        }
    }
    val finishForumTutorial = {
        forumStep = -1
        onForumTutorialFinished()
    }

    LaunchedEffect(reloadToken, order) {
        loading = true
        error = null
        loadOverview(order)
            .onSuccess { overview = it }
            .onFailure { error = it.message ?: tNow("ফোরাম লোড হয়নি।") }
        loading = false
    }

    // Nothing is asked of the database for a single character — two is where a
    // word has begun — and the pause after the last keystroke is what keeps
    // typing from firing one request per letter.
    LaunchedEffect(query, reloadToken) {
        val term = query.trim()
        if (term.length < FORUM_SEARCH_MIN_CHARS) {
            results = null
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(FORUM_SEARCH_DELAY_MS)
        search(term)
            .onSuccess { results = it }
            .onFailure { results = ForumSearchResult(term, emptyList(), 0) }
        searching = false
    }

    ForumScaffold(
        title = tNow("ফোরাম"),
        subtitle = overview?.let {
            tNow("আলোচনা {1} · উত্তর {2}", toBengaliNumeral(it.totalDiscussions), toBengaliNumeral(it.totalReplies))
        } ?: tNow("নিংশিং চে পাঠকদের আলোচনা"),
        onBackClick = onBackClick,
        refreshing = loading && overview != null,
        onRefreshClick = { reloadToken += 1 },
        onSearchClick = {
            searchVisible = !searchVisible
            if (searchVisible) {
                searchSignal += 1
            } else {
                query = ""
                results = null
                keyboardController?.hide()
            }
        },
        searchField = {
            AnimatedVisibility(
                visible = searchVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Box(Modifier.spotlightAnchor("search", forumTutorialTargets)) {
                    ForumSearchField(
                        value = query,
                        onValueChange = { query = it },
                        searching = searching,
                        focusRequester = searchFocus
                    )
                }
            }
        }
    ) { padding ->
        when {
            loading && overview == null -> ForumLoading(Modifier.padding(padding))
            error != null && overview == null -> ErrorState(
                message = error.orEmpty(),
                onRetry = { reloadToken += 1 },
                modifier = Modifier
                    .padding(padding)
                    .testTag("forum_home_error")
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .testTag("forum_home_screen"),
                contentPadding = PaddingValues(
                    top = FORUM_TOP_SPACE,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(EditorialSpace.sm)
            ) {
                val found = results
                if (found != null) {
                    item {
                        ForumSectionTitle(
                            title = tNow("অনুসন্ধানের ফল"),
                            count = found.total,
                            modifier = Modifier.padding(horizontal = EditorialSpace.gutter)
                        )
                    }
                    if (found.discussions.isEmpty()) {
                        item {
                            EmptyState(
                                message = tNow("«{1}» — এই শব্দে কোনো আলোচনা নেই।", found.query),
                                modifier = Modifier.testTag("forum_search_empty")
                            )
                        }
                    } else {
                        items(found.discussions, key = { "search-${it.id}" }) { discussion ->
                            ForumDiscussionCard(
                                discussion = discussion,
                                onClick = { onDiscussionClick(discussion.id) },
                                // A thread the dashboard wrote has no reader behind it, so there
                                // is no profile to open.
                                onAuthorClick = {
                                    if (discussion.authorId.isNotBlank()) {
                                        onAuthorClick(discussion.authorId)
                                    }
                                }
                            )
                        }
                    }
                    return@LazyColumn
                }

                val loaded = overview ?: return@LazyColumn

                // বিভাগসমূহ — one line, and the rooms behind a chevron. The owner
                // asked for it zipped on the first load: a reader arriving at the
                // forum wants the discussions, and the rooms are one tap away.
                item {
                    Box(Modifier.spotlightAnchor("rooms", forumTutorialTargets)) {
                        ForumRoomsSection(
                            categories = loaded.categories,
                            onCategoryClick = { slug -> onCategoryClick(slug) }
                        )
                    }
                }

                item {
                    Column(Modifier.padding(top = EditorialSpace.sm)) {
                        ForumSectionTitle(
                            title = tNow("সাম্প্রতিক আলোচনা"),
                            count = loaded.latest.size,
                            modifier = Modifier.padding(horizontal = EditorialSpace.gutter)
                        )
                        Box(Modifier.spotlightAnchor("order", forumTutorialTargets)) {
                            ForumOrderChips(
                                selected = order,
                                officialCount = loaded.officialCount,
                                onSelect = { order = it }
                            )
                        }
                    }
                }

                if (loaded.latest.isEmpty()) {
                    item {
                        EmptyState(
                            message = when (order) {
                                ForumOverview.ORDER_OFFICIAL -> tNow("এখনো প্রশাসকের কোনো আলোচনা নেই।")
                                ForumOverview.ORDER_POPULAR -> tNow("এখনো কোনো আলোচনায় উত্তর আসেনি।")
                                else -> tNow("এখনো কোনো আলোচনা হয়নি। প্রথম আলোচনাটি আপনিই শুরু করুন।")
                            },
                            modifier = Modifier.testTag("forum_latest_empty")
                        )
                    }
                } else {
                    itemsIndexed(loaded.latest, key = { _, discussion -> "latest-${discussion.id}" }) { index, discussion ->
                        ForumDiscussionCard(
                            discussion = discussion,
                            modifier = if (index == 0) {
                                Modifier.spotlightAnchor("discussion", forumTutorialTargets)
                            } else {
                                Modifier
                            },
                            onClick = { onDiscussionClick(discussion.id) },
                            // A thread the dashboard wrote has no reader behind it, so there
                                // is no profile to open.
                                onAuthorClick = {
                                    if (discussion.authorId.isNotBlank()) {
                                        onAuthorClick(discussion.authorId)
                                    }
                                }
                        )
                    }
                }

                item { Spacer(Modifier.height(EditorialSpace.md)) }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(EditorialSpace.lg),
        contentAlignment = Alignment.BottomEnd
    ) {
        if (isSignedIn) {
            ExtendedFloatingActionButton(
                onClick = onNewDiscussion,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(tNow("নতুন আলোচনা"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold) },
                containerColor = tokens.accent,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .testTag("forum_new_discussion")
                    .spotlightAnchor("create", forumTutorialTargets)
            )
        } else {
            ExtendedFloatingActionButton(
                onClick = onSignInClick,
                icon = { Icon(Icons.Default.Lock, contentDescription = null) },
                text = { Text(tNow("সাইন ইন করুন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold) },
                modifier = Modifier
                    .testTag("forum_sign_in")
                    .spotlightAnchor("create", forumTutorialTargets)
            )
        }
    }

    if (forumStep >= 0) {
        SpotlightTutorialOverlay(
            step = forumSteps[forumStep.coerceIn(0, forumSteps.lastIndex)],
            stepIndex = forumStep,
            stepCount = forumSteps.size,
            targets = forumTutorialTargets,
            testTag = "forum_tutorial",
            onNext = {
                if (forumStep >= forumSteps.lastIndex) finishForumTutorial()
                else forumStep += 1
            },
            onSkip = finishForumTutorial
        )
    }
}

/**
 * বিভাগসমূহ: a heading with the count, a chevron, and the rooms.
 *
 * `AnimatedVisibility` rather than a conditional: the owner asked for the
 * transition, and a section that appears by teleporting reads as a glitch on a
 * phone. Zipped to start — [expanded] begins false — and the chevron turns as it
 * opens, so the control says which way the section is going before it goes.
 */
@Composable
private fun ForumRoomsSection(
    categories: List<ForumCategory>,
    onCategoryClick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val arrow by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "forum-rooms-arrow"
    )

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                // More room above the heading than below it: the section starts
                // a little further down the page, which is what the owner asked
                // for — a zipped section against the app bar reads as crammed.
                .padding(
                    start = EditorialSpace.gutter,
                    end = EditorialSpace.gutter,
                    top = EditorialSpace.md,
                    bottom = EditorialSpace.xs
                )
                .testTag("forum_category_toggle"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = t("বিভাগসমূহ ({1})", toBengaliNumeral(categories.size)),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                // Scaled up, with every other heading on the page: the owner
                // asked the forum to grow a size rather than stay the one screen
                // that reads small on a large phone.
                fontSize = textSize(17),
                lineHeight = leading(17),
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) t("বিভাগ গুটিয়ে নিন") else t("বিভাগ দেখুন"),
                tint = LocalEditorialTokens.current.inkMuted,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer(rotationZ = arrow)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = tween(durationMillis = 220)) +
                fadeIn(animationSpec = tween(durationMillis = 200)),
            exit = shrinkVertically(animationSpec = tween(durationMillis = 200)) +
                fadeOut(animationSpec = tween(durationMillis = 140))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = EditorialSpace.gutter)
                    .testTag("forum_category_rail"),
                horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
            ) {
                categories.forEach { category ->
                    ForumRoomChip(
                        category = category,
                        onClick = { onCategoryClick(category.slug) }
                    )
                }
            }
        }
    }
}

/** সাম্প্রতিক / জনপ্রিয় / অনুমোদিত — what the discussion list is ordered by. */
@Composable
private fun ForumOrderChips(
    selected: String,
    officialCount: Int,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.xxs)
            .testTag("forum_order_chips"),
        horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
    ) {
        ForumOrderChip(
            label = t("সাম্প্রতিক"),
            icon = Icons.Default.Refresh,
            selected = selected == ForumOverview.ORDER_RECENT,
            onClick = { onSelect(ForumOverview.ORDER_RECENT) },
            modifier = Modifier.testTag("forum_order_recent")
        )
        ForumOrderChip(
            label = t("জনপ্রিয়"),
            icon = Icons.Default.TrendingUp,
            selected = selected == ForumOverview.ORDER_POPULAR,
            onClick = { onSelect(ForumOverview.ORDER_POPULAR) },
            modifier = Modifier.testTag("forum_order_popular")
        )
        ForumOrderChip(
            label = if (officialCount > 0) {
                t("অনুমোদিত ({1})", toBengaliNumeral(officialCount))
            } else {
                t("অনুমোদিত")
            },
            icon = Icons.Default.Verified,
            selected = selected == ForumOverview.ORDER_OFFICIAL,
            onClick = { onSelect(ForumOverview.ORDER_OFFICIAL) },
            modifier = Modifier.testTag("forum_order_official")
        )
    }
}

@Composable
private fun ForumOrderChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold) },
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        modifier = modifier
    )
}

/**
 * One room, inline. The count is the database's, and tapping it opens the room.
 *
 * Wider than the first pass and tighter inside it: the description sits directly
 * under the title — two lines of Bengali with a gap between them read as two
 * separate things.
 */
@Composable
private fun ForumRoomChip(category: ForumCategory, onClick: () -> Unit) {
    val tokens = LocalEditorialTokens.current
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(EditorialShape.card),
        color = tokens.surfaceSunken,
        modifier = Modifier
            .width(FORUM_ROOM_WIDTH.dp)
            .height(FORUM_ROOM_HEIGHT)
            .clip(RoundedCornerShape(EditorialShape.card))
            .clickable(onClick = onClick)
            .testTag("forum_category_${category.slug}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = EditorialSpace.sm, vertical = EditorialSpace.xs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = category.title,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(16),
                    lineHeight = leading(16),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (category.isLocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = t("বন্ধ বিভাগ"),
                        tint = tokens.inkMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            // Always two lines, always the same place: a room with a one-line
            // description keeps the height the two-line rooms need, so the rail
            // reads as a row of one size. `minLines` is what holds the space.
            Text(
                text = category.description,
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12.5),
                lineHeight = textSize(15),
                color = tokens.inkMuted,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.weight(1f))
            ForumCountsRow(
                discussions = category.discussions,
                replies = category.replies,
                locked = false
            )
        }
    }
}

// ---------------------------------------------------------------------------
// One room
// ---------------------------------------------------------------------------

@Composable
fun ForumCategoryScreen(
    slug: String,
    isSignedIn: Boolean,
    loadCategory: suspend (String) -> Result<ForumCategoryPage>,
    onDiscussionClick: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onNewDiscussion: (String) -> Unit,
    onSignInClick: () -> Unit,
    onBackClick: () -> Unit,
    refreshCategory: suspend (String) -> Result<ForumCategoryPage> = loadCategory
) {
    val tokens = LocalEditorialTokens.current
    var page by remember { mutableStateOf<ForumCategoryPage?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reloadToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(slug, reloadToken) {
        loading = true
        error = null
        (if (reloadToken == 0) loadCategory(slug) else refreshCategory(slug))
            .onSuccess { page = it }
            .onFailure { error = it.message ?: tNow("আলোচনা লোড হয়নি।") }
        loading = false
    }

    ForumScaffold(
        title = page?.category?.title ?: tNow("আলোচনা"),
        subtitle = page?.category?.description?.takeIf { it.isNotBlank() }
            ?: tNow("এই বিভাগের আলোচনাগুলো"),
        onBackClick = onBackClick,
        refreshing = loading && page != null,
        onRefreshClick = { reloadToken += 1 }
    ) { padding ->
        when {
            loading && page == null -> ForumLoading(Modifier.padding(padding))
            error != null && page == null -> ErrorState(
                message = error.orEmpty(),
                onRetry = { reloadToken += 1 },
                modifier = Modifier
                    .padding(padding)
                    .testTag("forum_category_error")
            )
            page == null -> EmptyState(
                message = tNow("এই বিভাগ পাওয়া যায়নি।"),
                modifier = Modifier
                    .padding(padding)
                    .testTag("forum_category_missing")
            )
            page?.discussions?.isEmpty() == true -> EmptyState(
                message = tNow("এই বিভাগে এখনো কোনো আলোচনা হয়নি।"),
                modifier = Modifier
                    .padding(padding)
                    .testTag("forum_category_empty")
            )
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .testTag("forum_category_screen"),
                contentPadding = PaddingValues(
                    top = FORUM_TOP_SPACE,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(EditorialSpace.sm)
            ) {
                item {
                    ForumSectionTitle(
                        title = tNow("আলোচনাসমূহ"),
                        count = page?.total ?: 0,
                        modifier = Modifier.padding(horizontal = EditorialSpace.gutter)
                    )
                }
                items(page?.discussions.orEmpty(), key = { it.id }) { discussion ->
                    ForumDiscussionCard(
                        discussion = discussion,
                        onClick = { onDiscussionClick(discussion.id) },
                        // A thread the dashboard wrote has no reader behind it, so there
                                // is no profile to open.
                                onAuthorClick = {
                                    if (discussion.authorId.isNotBlank()) {
                                        onAuthorClick(discussion.authorId)
                                    }
                                }
                    )
                }
            }
        }
    }

    val room = page?.category
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(EditorialSpace.lg),
        contentAlignment = Alignment.BottomEnd
    ) {
        ExtendedFloatingActionButton(
            onClick = {
                if (isSignedIn && room?.isLocked != true) onNewDiscussion(slug) else onSignInClick()
            },
            icon = {
                Icon(
                    imageVector = if (isSignedIn) Icons.Default.Add else Icons.Default.Lock,
                    contentDescription = null
                )
            },
            text = {
                Text(
                    text = when {
                        room?.isLocked == true -> tNow("বিভাগ বন্ধ")
                        isSignedIn -> tNow("নতুন আলোচনা")
                        else -> tNow("সাইন ইন করুন")
                    },
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold
                )
            },
            containerColor = if (isSignedIn) tokens.accent else MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.testTag("forum_new_category")
        )
    }
}

// ---------------------------------------------------------------------------
// One discussion, its answers, and their answers
// ---------------------------------------------------------------------------

/**
 * What the thread screen has already read.
 *
 * Scoped to the destination, so it survives leaving the screen and coming back —
 * to an author's page and back, or an activity being rebuilt — without either
 * blanking the thread or asking the database for it twice. It also holds the
 * answer to "has this reader's view been counted", which used to be worked out
 * from the screen's own lifetime: a rebuilt screen counted the same reader
 * again. A view is counted once per discussion per visit, which is what the
 * database meant by it in the first place.
 */
class ForumThreadHolder : ViewModel() {
    var thread: ForumThread? by mutableStateOf(null)

    /** Whether the one view this visit is worth has already been counted. */
    var counted: Boolean = false
        private set

    fun markCounted() {
        counted = true
    }
}

@Composable
fun ForumThreadScreen(
    discussionId: String,
    /** Arriving from a notice (060+): scroll to this answer/reply and light it. */
    highlightReplyId: String = "",
    isSignedIn: Boolean,
    loadThread: suspend (String, Boolean) -> Result<ForumThread>,
    postReply: suspend (String, String, String) -> Result<ForumReply>,
    react: suspend (String, String) -> Result<ForumReactionState>,
    /**
     * Change one of the reader's own answers (migration 034).
     *
     * No default: a lambda in a signature opens a brace before the body, and
     * everything that reads this screen's body — the tests, and anyone with
     * `grep` — would find that instead of the screen. The caller always has
     * something to pass.
     */
    editReply: suspend (String, String) -> Result<ForumReply>,
    /** Take one of the reader's own answers out of the thread (migration 034). */
    deleteReply: suspend (String) -> Result<Boolean>,
    /**
     * Play's UGC policy: report a piece of content (migration 040).
     *
     * `type` is `discussion` or `reply`, `id` the row, `reason` one of the codes the
     * database accepts, and `authorId` the person the app believes wrote it — blank
     * for an anonymous comment, which a thread never has.
     */
    reportContent: suspend (type: String, id: String, authorId: String, reason: String) -> Result<Boolean>,
    /** Play's UGC policy: block one author, privately (migration 040). */
    blockAuthor: suspend (String) -> Result<Boolean>,
    /**
     * Play's UGC policy again: terms accepted *before* anything is posted. The
     * screen asks the first time the composer is opened and remembers the answer
     * for the session; the app stores it (ReaderPreferences.termsAccepted).
     */
    termsAccepted: Boolean = false,
    // Nullable rather than a lambda default: an empty lambda in a parameter
    // list puts a brace before the body, and everything that reads this screen's
    // body would find that instead of the screen. The caller always supplies it.
    onAcceptTerms: (suspend () -> Boolean)? = null,
    consentKey: String = "",
    draftStore: ForumDraftStore,
    onSignInClick: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onBackClick: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val editor = remember { HtmlEditorController() }
    val density = LocalDensity.current

    // The thread lives in the destination's own view model: the screen can be
    // rebuilt (a return from a profile, a rebuilt activity) and the answers are
    // still here, so nothing flashes a spinner over content that never left.
    val holder: ForumThreadHolder = viewModel()
    val thread = holder.thread
    val threadListState = rememberLazyListState()
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(holder.thread == null) }
    var reloadToken by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }

    // Live arrivals: while this page is open the server thread is re-read
    // every few seconds — every write already lives on the server through
    // the same RPCs, so the page and the database never disagree for long.
    // A genuinely new answer or reply, or a reaction count that moved
    // without this reader's own tap, raises the notice at the top;
    // tapping it scrolls to the line and lights it for a few seconds.
    var liveNotice by remember { mutableStateOf<ForumLiveNotice?>(null) }
    var highlightId by remember { mutableStateOf("") }
    LaunchedEffect(discussionId) {
        while (true) {
            delay(FORUM_LIVE_POLL_MS)
            val current = holder.thread ?: continue
            val fresh = loadThread(discussionId, false).getOrNull() ?: continue
            val before = current.replies.associateBy { it.id }
            val arrived = fresh.replies
                .sortedBy { it.createdAt }
                .firstOrNull { reply ->
                    val old = before[reply.id]
                    if (reply.isDeleted) {
                        false
                    } else if (old == null) {
                        !reply.isMine
                    } else {
                        old.myReaction == reply.myReaction &&
                            (old.likes != reply.likes ||
                                old.dislikes != reply.dislikes ||
                                old.agrees != reply.agrees)
                    }
                }
            holder.thread = fresh
            if (arrived != null) {
                liveNotice = ForumLiveNotice(arrived, reaction = before.containsKey(arrived.id))
            }
        }
    }
    LaunchedEffect(liveNotice) {
        if (liveNotice != null) {
            delay(FORUM_LIVE_NOTICE_MS)
            liveNotice = null
        }
    }
    LaunchedEffect(highlightId) {
        if (highlightId.isNotBlank()) {
            delay(FORUM_HIGHLIGHT_MS)
            highlightId = ""
        }
    }

    var answerOrder by remember { mutableStateOf(ForumThread.ANSWER_RECENT) }
    var expandedBodies by remember { mutableStateOf(setOf<String>()) }
    var expandedThreads by remember { mutableStateOf(setOf<String>()) }

    // Scroll to one answer or nested reply and light it: walk to its
    // top-level ancestor, open the thread hiding it, scroll, then light
    // the row itself. The live notice and a tapped notice (060+) both
    // land here.
    val scrollToReply: (ForumReply) -> Unit = { target ->
        val loaded = holder.thread
        if (loaded != null) {
            var ancestor = target
            while (ancestor.parentId.isNotBlank()) {
                ancestor = loaded.replies.firstOrNull { it.id == ancestor.parentId } ?: break
            }
            if (ancestor.parentId.isBlank() && target.parentId.isNotBlank()) {
                expandedThreads = expandedThreads + ancestor.id
            }
            val index = loaded.answersIn(answerOrder).indexOfFirst { it.id == ancestor.id }
            scope.launch {
                if (index >= 0) threadListState.animateScrollToItem(index + 2)
                highlightId = target.id
            }
        }
    }
    val jumpToLiveNotice = {
        val notice = liveNotice
        if (notice != null) {
            scrollToReply(notice.reply)
            liveNotice = null
        }
    }
    var consumedHighlight by remember { mutableStateOf("") }
    LaunchedEffect(highlightReplyId, holder.thread) {
        val targetId = highlightReplyId
        if (targetId.isBlank() || targetId == consumedHighlight) return@LaunchedEffect
        val loaded = holder.thread ?: return@LaunchedEffect
        val reply = loaded.replies.firstOrNull { it.id == targetId } ?: return@LaunchedEffect
        consumedHighlight = targetId
        scrollToReply(reply)
    }

    var replyBody by remember { mutableStateOf("") }
    var attachments by remember { mutableStateOf(listOf<ForumAttachment>()) }
    var replyTarget by remember { mutableStateOf("") }
    var posting by remember { mutableStateOf(false) }
    var replyError by remember { mutableStateOf<String?>(null) }
    var attaching by remember { mutableStateOf(false) }
    // The box is not on the screen until it is asked for: a thread is read far
    // more often than it is answered, and a permanent editor at the bottom of
    // every reading is a screen that is two-thirds a thread.
    var composerOpen by remember { mutableStateOf(false) }

    // The author's own actions. A long press on your own answer opens two rows
    // inside that answer; the second is the delete's own confirmation, and the
    // first puts the answer into the composer above. Nothing opens a window.
    var actionsOpen by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<ForumReply?>(null) }
    var deleting by remember { mutableStateOf(false) }

    var viewerAttachment by remember { mutableStateOf<ForumAttachment?>(null) }

    // Report and block (migration 040). The target is whichever answer the reader
    // pressed and held; null means the sheet is closed. The thread itself is
    // reportable from its own header.
    var reportTarget by remember { mutableStateOf<ForumReply?>(null) }
    var reportThread by remember { mutableStateOf(false) }

    // Terms, once per install: a reader who never posts never sees the dialog, and
    // one who does is shown what is not allowed before the box opens.
    val currentConsentKey by rememberUpdatedState(consentKey)
    var termsOk by remember(termsAccepted, consentKey) { mutableStateOf(termsAccepted) }
    var termsPrompt by remember(consentKey) { mutableStateOf(false) }
    var termsBusy by remember(consentKey) { mutableStateOf(false) }
    var termsError by remember(consentKey) { mutableStateOf<String?>(null) }
    var pendingParent by remember(consentKey) { mutableStateOf("") }

    // Opening the box: the animation takes this long, and the keyboard is asked
    // for after it, so the two movements do not fight each other. Opening it fresh
    // always drops whatever edit was in it — unless the terms are still a question,
    // in which case the box waits and the answer carries on into it.
    val openComposer: (String) -> Unit = { parentId ->
        if (termsOk) {
            editing = null
            replyBody = ""
            attachments = emptyList()
            editor.clear()
            if (parentId.isNotBlank()) replyTarget = parentId
            composerOpen = true
        } else {
            // Held here rather than dropped: accepting the terms goes straight on
            // into the composer the reader asked for.
            pendingParent = parentId
            termsPrompt = true
        }
    }

    /**
     * সম্পাদনা: the reader's own answer, in the thread's own composer.
     *
     * The box already knows how to hold HTML — it is what a reply is written in —
     * so an edit is the same box with the answer already in it. The actions row
     * closes behind it, and the draft store is left alone while an edit is open:
     * a half-finished edit of an existing answer is not a draft, and restoring it
     * into a new reply would be a surprise.
     */
    val startEditing: (ForumReply) -> Unit = { reply ->
        actionsOpen = ""
        confirmDelete = ""
        editing = reply
        replyTarget = ""
        attachments = emptyList()
        replyError = null
        replyBody = reply.body
        composerOpen = true
    }

    /** Closing the box, whether the reader finished, cancelled or went Back. */
    val closeComposer: () -> Unit = {
        composerOpen = false
        editing = null
        replyTarget = ""
        editor.dismiss()
    }

    // While the box is open the keyboard is the writer's: the app-level tap
    // observer must not put it away for a press anywhere else on the thread,
    // and the activity's first-Back hiding must leave this screen's own
    // staged Back (below) to run. Re-asserted every recomposition and
    // cleared when the screen leaves, so it can never outlive the box.
    SideEffect { KeyboardHold.active = composerOpen }
    DisposableEffect(Unit) {
        onDispose { KeyboardHold.active = false }
    }

    // Back, in the order the reader expects: the keyboard first, then the box,
    // then the screen. The box's handler is disabled while the keyboard is up,
    // so the keyboard always wins the first press.
    // `WindowInsets.ime` is a composable getter, so it is read in composition;
    // what the derived state watches is the *plain* call on it, which reads the
    // snapshot state the insets live in.
    val ime = WindowInsets.ime
    val keyboardUp by remember {
        derivedStateOf { ime.getBottom(density) > 0 }
    }
    BackHandler(enabled = composerOpen && !keyboardUp) {
        composerOpen = false
        editing = null
        replyTarget = ""
        editor.dismiss()
    }
    BackHandler(enabled = keyboardUp) { editor.dismiss() }

    // The keyboard follows the box in, once the box has arrived.
    LaunchedEffect(composerOpen) {
        if (!composerOpen) return@LaunchedEffect
        delay(FORUM_COMPOSER_APPEAR_MS)
        editor.focus()
    }

    LaunchedEffect(discussionId, reloadToken) {
        // A refresh of a thread that is already on screen shows a thin line, not
        // a spinner: the reader is looking at the answers, not at a blank page.
        if (holder.thread == null) loading = true else refreshing = true
        error = null
        // The view is counted once per discussion per destination: a rebuild of
        // this screen is the same reader looking again, and so is a refresh.
        // A failed first request must be allowed to count on retry. The server
        // deduplicates a response-lost retry within its visit window.
        val countView = !holder.counted
        loadThread(discussionId, countView)
            .onSuccess { loaded ->
                if (countView) holder.markCounted()
                holder.thread = loaded
            }
            .onFailure { error = it.message ?: tNow("আলোচনা খোলা যায়নি।") }
        loading = false
        refreshing = false
    }

    // The draft comes back when the screen does, and is saved as it changes. A
    // draft with words in it opens the box: a half-written answer behind a button
    // is a half-written answer the reader has to remember they wrote.
    LaunchedEffect(discussionId) {
        val saved = draftStore.reply(discussionId)
        if (saved != null) {
            replyBody = saved.body
            replyTarget = saved.parentId
            attachments = saved.attachments
            if (forumHasText(saved.body) || saved.attachments.isNotEmpty()) composerOpen = true
        }
    }
    LaunchedEffect(replyBody, replyTarget, attachments, discussionId, isSignedIn, editing) {
        if (!isSignedIn) return@LaunchedEffect
        // An edit is not a draft: what is in the box is already in the database,
        // and a copy of it under the reply draft's key would come back as a new
        // answer the next time the reader opened the box.
        if (editing != null) return@LaunchedEffect
        delay(FORUM_SEARCH_DELAY_MS)
        draftStore.saveReply(
            discussionId,
            ForumDraftStore.ReplyDraft(replyBody, replyTarget, attachments)
        )
    }

    // Pictures and PDFs together, five at most. Each file is uploaded as it is
    // taken, so the row fills in front of the reader instead of after them.
    val attachmentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            attaching = true
            replyError = null
            val picked = uris.take(ForumAttachmentUploader.roomLeft(attachments.size))
            if (picked.size < uris.size) {
                replyError =
                    tNow("একটি উত্তরে সর্বোচ্চ {1}টি ফাইল যুক্ত করা যাবে।", toBengaliNumeral(ForumAttachmentUploader.MAX_FILES))
            }
            picked.forEachIndexed { index, uri ->
                ForumAttachmentUploader.upload(context, uri, index)
                    .onSuccess { file -> attachments = attachments + file }
                    .onFailure { failure ->
                        replyError = failure.message ?: tNow("ফাইল যুক্ত করা যায়নি।")
                    }
            }
            attaching = false
        }
    }

    val submit: () -> Unit = submit@{
        val body = replyBody.trim()
        if (!forumHasText(body)) return@submit
        // An edit goes through its own door and stops here: the answer already
        // exists, so nothing is folded in and no draft is cleared.
        editing?.let { target ->
            scope.launch {
                posting = true
                replyError = null
                editReply(target.id, forumWithAttachments(body, attachments))
                    .onSuccess { changed ->
                        holder.thread = holder.thread?.with(changed)
                        // Bottom toast with Undo: the previous words go back.
                        AppToasts.undo(tNow("সম্পাদনা সংরক্ষণ হয়েছে")) {
                            scope.launch {
                                editReply(target.id, target.body)
                                    .onSuccess { restored ->
                                        holder.thread = holder.thread?.with(restored)
                                    }
                            }
                        }
                        actionsOpen = ""
                        closeComposer()
                    }
                    .onFailure { failure ->
                        replyError = failure.message ?: tNow("সম্পাদনা সংরক্ষণ হয়নি।")
                    }
                posting = false
            }
            return@submit
        }
        scope.launch {
            posting = true
            replyError = null
            // The pictures are attached, never typed: they are appended to the
            // post here, on their way out, and never appear in the editor.
            postReply(discussionId, forumWithAttachments(body, attachments), replyTarget)
                .onSuccess { posted ->
                    // Folded in locally, then re-read with countView = false so
                    // the answer arrives with the counts the database kept.
                    holder.thread = holder.thread?.with(posted)
                    // Sent: the box closes and what was in it — words and files
                    // alike — is cleared here and in the draft. The editor is
                    // emptied through its own handle as well, because a WebView
                    // that still holds the caret will not take a value from the
                    // outside; a draft is for what has not been posted.
                    replyBody = ""
                    replyTarget = ""
                    attachments = emptyList()
                    composerOpen = false
                    editor.clear()
                    editor.dismiss()
                    draftStore.clearReply(discussionId)
                    holder.thread = loadThread(discussionId, false).getOrNull() ?: holder.thread
                    // Bottom toast with Undo: taking it back deletes the
                    // answer that was just posted.
                    AppToasts.undo(tNow("উত্তর প্রকাশিত হয়েছে")) {
                        scope.launch {
                            deleteReply(posted.id)
                                .onSuccess {
                                    holder.thread =
                                        holder.thread?.with(posted.copy(isDeleted = true))
                                    holder.thread =
                                        loadThread(discussionId, false).getOrNull() ?: holder.thread
                                }
                        }
                    }
                }
                .onFailure { failure ->
                    replyError = failure.message ?: tNow("উত্তর পাঠানো যায়নি।")
                }
            posting = false
        }
    }

    // One tap, one call. No popup, nothing to dismiss: the icons on the card are
    // the whole control, and the card underneath them keeps its counters.
    // An answer the dashboard wrote has no reader behind it (`user_id` is null,
    // which is why `is_mine` is false for it too), so tapping its name must not
    // try to open a profile that does not exist.
    val openAuthor: (String) -> Unit = { id -> if (id.isNotBlank()) onAuthorClick(id) }

    fun reactTo(reply: ForumReply, kind: String) {
        // A reaction is a database deed: a guest gets the gate modal
        // (sign-in door) instead of a refused call and an error toast.
        if (!isSignedIn) {
            GatePrompts.guest()
            return
        }
        scope.launch {
            react(reply.id, kind)
                .onSuccess { state ->
                    holder.thread = holder.thread?.with(
                        reply.copy(
                            likes = state.likes,
                            dislikes = state.dislikes,
                            agrees = state.agrees,
                            myReaction = state.mine
                        )
                    )
                    // One tap, one toast: Undo taps the same reaction again,
                    // which is exactly how a reaction comes off.
                    AppToasts.undo(
                        when (kind) {
                            ForumReply.REACTION_LIKE -> tNow("পছন্দ দেওয়া হয়েছে")
                            ForumReply.REACTION_AGREE -> tNow("একমত দেওয়া হয়েছে")
                            ForumReply.REACTION_DISLIKE -> tNow("অপছন্দ দেওয়া হয়েছে")
                            else -> tNow("প্রতিক্রিয়া দেওয়া হয়েছে")
                        }
                    ) { reactTo(reply, kind) }
                }
                .onFailure { failure ->
                    Toast.makeText(
                        context,
                        failure.message ?: tNow("প্রতিক্রিয়া দেওয়া যায়নি।"),
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }

    /**
     * মুছে ফেলুন. The answer becomes its tombstone first — the reader pressed a
     * button, so it should not sit there waiting for a round trip — and the thread
     * is read again behind it, because the database has folded any answers written
     * under it onto the answer it answered and only the database knows that shape.
     */
    val removeAnswer: (ForumReply) -> Unit = { reply ->
        if (!deleting) {
            deleting = true
            scope.launch {
                deleteReply(reply.id)
                    .onSuccess {
                        holder.thread = holder.thread?.with(reply.copy(isDeleted = true))
                        actionsOpen = ""
                        confirmDelete = ""
                        if (editing?.id == reply.id) closeComposer()
                        holder.thread = loadThread(discussionId, false).getOrNull()
                            ?: holder.thread
                        // Bottom toast with Undo: the same words go back up
                        // under the reply they hung from, then a fresh read.
                        AppToasts.undo(tNow("উত্তর সরানো হয়েছে")) {
                            scope.launch {
                                postReply(discussionId, reply.body, reply.parentId)
                                    .onSuccess {
                                        holder.thread =
                                            loadThread(discussionId, false).getOrNull() ?: holder.thread
                                    }
                            }
                        }
                    }
                    .onFailure { failure ->
                        Toast.makeText(
                            context,
                            failure.message ?: tNow("উত্তর মুছে ফেলা যায়নি।"),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                deleting = false
            }
        }
    }

    // What every answer card is handed: one holder, and the ids that are open.
    val replyActions = ForumReplyActions(
        openId = actionsOpen,
        confirmId = confirmDelete,
        onLongPress = { reply -> actionsOpen = if (actionsOpen == reply.id) "" else reply.id },
        onReport = { reply -> reportTarget = reply },
        onEdit = { reply -> startEditing(reply) },
        onDelete = { reply -> confirmDelete = reply.id },
        onConfirmDelete = { reply -> removeAnswer(reply) },
        onCancel = {
            actionsOpen = ""
            confirmDelete = ""
        }
    )

    ForumScaffold(
        title = thread?.discussion?.title ?: tNow("আলোচনা"),
        subtitle = thread?.discussion?.let {
            "${it.categoryTitle} · ${formatBengaliDate(it.createdAt)}"
        } ?: tNow("লোড হচ্ছে…"),
        refreshing = refreshing,
        onBackClick = onBackClick,
        // A successful visit stays counted; an earlier failed load is retried.
        onRefreshClick = { reloadToken += 1 },
        bottomBar = {
            if (isSignedIn) {
                // Only the composer lives in the bottom bar. The button that
                // opens it floats over the thread itself (see the content
                // below), so no full-width strip is ever reserved for a button.
                Box(contentAlignment = Alignment.BottomCenter) {
                    // The box grows out of the bottom of the screen while the
                    // button that asked for it shrinks away, and back on the way
                    // out.
                    AnimatedVisibility(
                        visible = composerOpen,
                        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
                    ) {
                        ForumReplyComposer(
                            body = replyBody,
                            onBodyChange = { replyBody = it },
                            attachments = attachments,
                            attaching = attaching,
                            onAttach = {
                                attachmentPicker.launch(ForumAttachmentUploader.PICKER_TYPES)
                            },
                            onRemoveAttachment = { file -> attachments = attachments - file },
                            targetName = thread?.replies
                                ?.firstOrNull { it.id == replyTarget }
                                ?.authorName,
                            editing = editing != null,
                            onClearTarget = {
                                replyTarget = ""
                                editing = null
                                replyBody = ""
                                attachments = emptyList()
                                editor.clear()
                            },
                            onCollapse = closeComposer,
                            posting = posting,
                            error = replyError,
                            onSubmit = submit,
                            controller = editor
                        )
                    }
                }
            } else {
                ForumSignInPrompt(onSignInClick)
            }
        }
    ) { padding ->
        when {
            loading && thread == null -> ForumLoading(Modifier.padding(padding))
            error != null && thread == null -> ErrorState(
                message = error.orEmpty(),
                onRetry = { reloadToken += 1 },
                modifier = Modifier
                    .padding(padding)
                    .testTag("forum_thread_error")
            )
            thread == null -> EmptyState(
                message = tNow("আলোচনা পাওয়া যায়নি।"),
                modifier = Modifier
                    .padding(padding)
                    .testTag("forum_thread_missing")
            )
            else -> {
                val loaded = thread ?: return@ForumScaffold
                Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = threadListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        // A tap on anything that is not a control puts the
                        // keyboard away. Controls consume their own taps, so this
                        // only ever sees the taps that had no other job.
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { editor.dismiss() })
                        }
                        .testTag("forum_thread_screen"),
                    contentPadding = PaddingValues(
                        top = FORUM_TOP_SPACE,
                        // Room for the floating reply button while it is up; the
                        // open composer reserves its own height through the
                        // scaffold padding instead.
                        bottom = EditorialSpace.lg + if (composerOpen) 0.dp else 76.dp
                    ),
                    // The gaps between one answer and the next come down a step:
                    // with the dividers, the faces and the reply rows all brought
                    // in, the page reads as a thread instead of a list of cards.
                    verticalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
                ) {
                    item {
                        ForumOpeningPost(
                            discussion = loaded.discussion,
                            expanded = expandedBodies.contains(loaded.discussion.id),
                            onToggleExpand = {
                                expandedBodies = expandedBodies.toggle(loaded.discussion.id)
                            },
                            onAuthorClick = { openAuthor(loaded.discussion.authorId) },
                            onCardClick = { editor.dismiss() },
                            // The cover, as large as the phone will show it: the
                            // same viewer an attached picture opens in, so there
                            // is one big-picture screen in the app, not two.
                            onCoverClick = {
                                loaded.discussion.coverImageUrl
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { url ->
                                        viewerAttachment = ForumAttachment.fromReference(
                                            url,
                                            loaded.discussion.title
                                        )
                                    }
                            },
                            onOpenAttachment = { file -> viewerAttachment = file }
                        )
                    }

                    item {
                        Column {
                            // The thread's own report control sits with its heading
                            // rather than in a menu: Play's UGC policy asks for the
                            // report to be reachable from the content, and the
                            // opening post is content.
                            ContentSafetyRow(
                                onReport = { reportThread = true },
                                modifier = Modifier.padding(horizontal = EditorialSpace.gutter)
                            )
                            ForumSectionTitle(
                                title = tNow("উত্তরসমূহ"),
                                count = loaded.answers.size,
                                modifier = Modifier.padding(horizontal = EditorialSpace.gutter)
                            )
                            ForumAnswerOrderChips(
                                selected = answerOrder,
                                onSelect = { answerOrder = it }
                            )
                        }
                    }

                    if (loaded.answers.isEmpty()) {
                        item {
                            EmptyState(
                                message = tNow("এখনো কেউ উত্তর দেয়নি। আপনিই প্রথম উত্তর দিন।"),
                                modifier = Modifier.testTag("forum_answers_empty")
                            )
                        }
                    }

                    items(loaded.answersIn(answerOrder), key = { it.id }) { answer ->
                        // The card's own expansion set: its body, and each of the
                        // replies inside it, fold on their own id.
                        ForumAnswerCard(
                            answer = answer,
                            replies = loaded.repliesUnder(answer.id),
                            showAll = expandedThreads.contains(answer.id),
                            expanded = expandedBodies.contains(answer.id),
                            onToggleExpand = { expandedBodies = expandedBodies.toggle(answer.id) },
                            onToggleAll = { expandedThreads = expandedThreads.toggle(answer.id) },
                            onAuthorClick = openAuthor,
                            onReply = { openComposer(answer.id) },
                            onReact = { target, kind -> reactTo(target, kind) },
                            onCardClick = { editor.dismiss() },
                            onOpenAttachment = { file -> viewerAttachment = file },
                            expandedIds = expandedBodies,
                            replyActions = replyActions,
                            highlightId = highlightId
                        )
                    }

                    item { Spacer(Modifier.height(EditorialSpace.sm)) }
                }

                liveNotice?.let { notice ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = EditorialSpace.sm)
                    ) {
                        ForumLiveNotice(
                            notice = notice,
                            onClick = jumpToLiveNotice,
                            onDismiss = { liveNotice = null }
                        )
                    }
                }

                    if (isSignedIn) {
                        AnimatedVisibility(
                            visible = !composerOpen,
                            enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
                            modifier = Modifier.align(Alignment.BottomEnd)
                        ) {
                            ForumReplyLauncher(onClick = { openComposer("") })
                        }
                    }
                }
            }
        }
    }

    // An attachment as large as the phone will show it.
    viewerAttachment?.let { file ->
        AttachmentViewer(
            attachment = file,
            onDismiss = { viewerAttachment = null }
        )
    }

    // Play's UGC policy: report the answer the reader pressed and held, and offer
    // to block whoever wrote it. The block row is left out on the reader's own
    // answer — blocking yourself is not a thing — and the sheet stays up to say
    // what happened rather than closing on tap.
    reportTarget?.let { target ->
        val signedIn = isSignedIn
        ContentReportDialog(
            title = t("এই উত্তরটি রিপোর্ট করুন"),
            onReport = { reason ->
                reportContent("reply", target.id, target.authorId, reason)
            },
            onBlock = if (signedIn && !target.isMine && target.authorId.isNotBlank()) {
                {
                    // The blocked answer stays on screen until the thread is
                    // loaded again: a card vanishing under the reader's finger
                    // while the sheet is open reads as a bug, not as a block.
                    blockAuthor(target.authorId)
                }
            } else {
                null
            },
            onDismiss = { reportTarget = null }
        )
    }

    // The terms gate, on the way into the composer.
    if (termsPrompt) {
        TermsConsentDialog(
            accepting = termsBusy,
            error = termsError,
            onAccept = {
                if (!termsBusy) {
                    termsBusy = true
                    termsError = null
                    val requestedFor = consentKey
                    scope.launch {
                        val accepted = try { onAcceptTerms?.invoke() == true }
                        catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                        catch (_: Exception) { false }
                        if (currentConsentKey != requestedFor) return@launch
                        termsBusy = false
                        if (accepted) {
                            termsOk = true
                            termsPrompt = false
                            val parent = pendingParent
                            pendingParent = ""
                            openComposer(parent)
                        } else {
                            termsError = tNow("শর্তাবলিতে সম্মতি সংরক্ষণ করা যায়নি।")
                        }
                    }
                }
            },
            onDismiss = {
                termsPrompt = false
                pendingParent = ""
            }
        )
    }

    // The thread itself, which is content too.
    if (reportThread) {
        val loaded = thread
        ContentReportDialog(
            title = t("এই আলোচনাটি রিপোর্ট করুন"),
            onReport = { reason ->
                reportContent("discussion", loaded?.discussion?.id.orEmpty(), loaded?.discussion?.authorId.orEmpty(), reason)
            },
            onBlock = if (isSignedIn && !loaded?.discussion?.authorId.isNullOrBlank()) {
                { blockAuthor(loaded?.discussion?.authorId.orEmpty()) }
            } else {
                null
            },
            onDismiss = { reportThread = false }
        )
    }
}

/** শীর্ষ / সাম্প্রতিক — the order the answers are read in, and nothing else. */
@Composable
private fun ForumAnswerOrderChips(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.xxs)
            .testTag("forum_answer_chips"),
        horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
    ) {
        FilterChip(
            selected = selected == ForumThread.ANSWER_TOP,
            onClick = { onSelect(ForumThread.ANSWER_TOP) },
            label = { Text(t("শীর্ষ উত্তর"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold) },
            leadingIcon = { Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.testTag("forum_answers_top")
        )
        FilterChip(
            selected = selected == ForumThread.ANSWER_RECENT,
            onClick = { onSelect(ForumThread.ANSWER_RECENT) },
            label = { Text(t("সাম্প্রতিক"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold) },
            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) },
            modifier = Modifier.testTag("forum_answers_recent")
        )
    }
}

/** What arrived live on the open thread: the row it belongs to, and whether it was a reaction on that row. */
private data class ForumLiveNotice(val reply: ForumReply, val reaction: Boolean)

private fun forumLiveNoticeText(notice: ForumLiveNotice): String = when {
    notice.reaction -> tNow("নতুন প্রতিক্রিয়া এসেছে — দেখতে চাপুন")
    notice.reply.parentId.isBlank() -> tNow("নতুন উত্তর এসেছে — দেখতে চাপুন")
    else -> tNow("নতুন জবাব এসেছে — দেখতে চাপুন")
}

/**
 * The live-arrival notice at the top of the discussion page. Tapping it
 * scrolls straight to the new answer, reply or reaction and lights that
 * line for a few seconds; the close cross waves it away without moving.
 */
@Composable
private fun ForumLiveNotice(
    notice: ForumLiveNotice,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalEditorialTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(EditorialShape.thumb),
        color = tokens.accent,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .testTag("forum_live_notice")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EditorialSpace.sm),
            modifier = Modifier.padding(horizontal = EditorialSpace.md, vertical = EditorialSpace.xs)
        ) {
            Icon(
                Icons.Default.Notifications,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = forumLiveNoticeText(notice),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(13.5),
                lineHeight = leading(13.5),
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp).testTag("forum_live_notice_close")
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * The mark a removed answer leaves in the thread (058): who removed it, and
 * nothing they wrote. One quiet row — the thread still reads as one argument,
 * and nobody wonders whether the answer vanished or was never there.
 */
@Composable
private fun ForumDeletedAnswer(name: String, modifier: Modifier = Modifier) {
    val tokens = LocalEditorialTokens.current
    Surface(
        shape = RoundedCornerShape(EditorialShape.thumb),
        color = tokens.surfaceSunken,
        modifier = modifier
            .fillMaxWidth()
            .testTag("forum_deleted_answer")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs),
            modifier = Modifier.padding(horizontal = EditorialSpace.sm, vertical = EditorialSpace.xs)
        ) {
            Icon(
                Icons.Default.DeleteOutline,
                contentDescription = null,
                tint = tokens.inkMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = t("{1} উত্তর মুছে ফেলেছেন।", name),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12.5),
                lineHeight = leading(12.5),
                color = tokens.inkMuted
            )
        }
    }
}

/**
 * One answer, with its own answers inside it.
 *
 * The replies are drawn *within* the answer's card, indented 22 dp and behind a
 * line down their left: the owner asked for the argument to read as one answer,
 * and one card with a marked-out inside is what that looks like. The indentation
 * is one step and only one — an answer to an answer is attached to the answer it
 * belongs to, in the database as well as here, so nothing marches off the right
 * of the screen however long the argument runs.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForumAnswerCard(
    answer: ForumReply,
    replies: List<ForumReply>,
    showAll: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleAll: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onReply: () -> Unit,
    onReact: (ForumReply, String) -> Unit,
    onCardClick: () -> Unit,
    onOpenAttachment: (ForumAttachment) -> Unit,
    expandedIds: Set<String> = emptySet(),
    /** Who may act on an answer here, and what the open actions are doing. */
    replyActions: ForumReplyActions = ForumReplyActions.NONE,
    /** A live arrival to light up for a few seconds (the notice jump), or blank. */
    highlightId: String = ""
) {
    val tokens = LocalEditorialTokens.current
    val shown = if (showAll) replies else replies.takeLast(1)
    val hidden = (replies.size - shown.size).coerceAtLeast(0)

    // A removed answer stands as its mark (058) — no words, no reactions,
    // nothing to long-press. Its answers were folded onto its parent by the
    // server, so there are no children to draw under it either.
    if (answer.isDeleted) {
        ForumDeletedAnswer(
            name = answer.authorName,
            modifier = Modifier.padding(horizontal = EditorialSpace.gutter)
        )
        return
    }

    // A live arrival lights this card with two soft bounces inside one
    // second (the notice jump), then the colour settles back.
    val answerLit = highlightId == answer.id
    var answerPulse by remember(answer.id) { mutableStateOf(false) }
    LaunchedEffect(answerLit) {
        if (answerLit) {
            answerPulse = true
            delay(250)
            answerPulse = false
            delay(250)
            answerPulse = true
            delay(250)
            answerPulse = false
        }
    }
    val answerTint by animateColorAsState(
        targetValue = if (answerLit && answerPulse) tokens.accentSoft else MaterialTheme.colorScheme.surface,
        animationSpec = tween(220),
        label = "answerHighlight"
    )

    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(EditorialShape.card),
        color = answerTint,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .clip(RoundedCornerShape(EditorialShape.card))
            // A tap on the card is a tap on the card: it puts the keyboard away
            // and nothing else. Reactions belong to their own icons — one tap
            // there is a count.
            //
            // The long press belongs to whoever is reading: on your own answer it
            // shows সম্পাদনা and মুছে ফেলুন, and on anyone else's it opens the report
            // sheet — which is the control Play's UGC policy asks for, on the
            // content itself rather than buried in a menu.
            .combinedClickable(
                onLongClick = {
                    if (answer.isMine) replyActions.onLongPress(answer)
                    else replyActions.onReport(answer)
                },
                onClick = onCardClick
            )
            .testTag("forum_answer_${answer.id}")
    ) {
        Column(
            // Less air between the parts of an answer: the face, the words, the
            // icons and the reply row are one block and were reading as four.
            modifier = Modifier.padding(
                start = EditorialSpace.sm,
                end = EditorialSpace.sm,
                top = EditorialSpace.xs,
                bottom = EditorialSpace.xs
            ),
            verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ForumAuthorRow(
                    name = answer.authorName,
                    avatarUrl = answer.authorAvatarUrl,
                    date = answer.createdAt,
                    edited = answer.isEdited,
                    showTime = true,
                    avatarSize = 34,
                    nameSize = textSize(13.5),
                    onClick = { onAuthorClick(answer.authorId) },
                    modifier = Modifier.weight(1f)
                )
                if (answer.isOfficial) {
                    AdminBadge()
                }
            }
            ForumBody(
                html = answer.body,
                expanded = expanded || !answer.isLong,
                canExpand = answer.isLong,
                onToggleExpand = onToggleExpand,
                onOpenAttachment = onOpenAttachment,
                testTag = "forum_answer_body_${answer.id}"
            )
            ForumReactionRow(
                reply = answer,
                onReact = { kind -> onReact(answer, kind) }
            )
            // The উত্তর দিন row, brought in off its own margins. TextButton's
            // built-in height is forty-eight dp of nothing; a line of text with a
            // small icon in front of it is what this row needs, and the padding
            // below it is the next answer's.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EditorialSpace.sm)
            ) {
                ForumInlineAction(
                    label = tNow("উত্তর দিন"),
                    icon = Icons.Default.Reply,
                    onClick = onReply,
                    modifier = Modifier.testTag("forum_reply_to_${answer.id}")
                )
                if (replies.isNotEmpty()) {
                    ForumInlineAction(
                        label = if (showAll) {
                            tNow("উত্তরগুলো লুকান")
                        } else {
                            tNow("সব উত্তর দেখুন ({1})", toBengaliNumeral(replies.size))
                        },
                        icon = null,
                        color = tokens.accent,
                        onClick = onToggleAll,
                        modifier = Modifier.testTag("forum_replies_toggle_${answer.id}")
                    )
                }
            }

            // The author's own two actions, inline, under the answer.
            if (replyActions.openId == answer.id) {
                ForumAnswerActions(
                    confirming = replyActions.confirmId == answer.id,
                    onEdit = { replyActions.onEdit(answer) },
                    onDelete = { replyActions.onDelete(answer) },
                    onConfirm = { replyActions.onConfirmDelete(answer) },
                    onCancel = replyActions.onCancel
                )
            }

            if (replies.isNotEmpty()) {
                Hairline()
                if (hidden > 0) {
                    Text(
                        text = tNow("আরও {1} টি উত্তর — সব উত্তর দেখুন চাপুন", toBengaliNumeral(hidden)),
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(11.5),
                        lineHeight = leading(11.5),
                        color = tokens.inkMuted,
                        modifier = Modifier.padding(start = FORUM_REPLY_INDENT)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = FORUM_REPLY_INDENT)
                        // A line down the left of the replies: they are inside
                        // this answer, and the line is what says so.
                        .drawBehind {
                            val stroke = 2.dp.toPx()
                            drawRoundRect(
                                color = tokens.accentSoft,
                                topLeft = Offset(0f, 0f),
                                size = Size(stroke, size.height),
                                cornerRadius = CornerRadius(stroke)
                            )
                        }
                        .padding(start = EditorialSpace.xs),
                    // Answers inside an answer sit closer together than the
                    // answers themselves: they are one argument.
                    verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)
                ) {
                    shown.forEach { nested ->
                        ForumNestedReply(
                            reply = nested,
                            expanded = expandedIds.contains(nested.id),
                            onToggleExpand = onToggleExpand,
                            onAuthorClick = onAuthorClick,
                            onReply = onReply,
                            onReact = onReact,
                            onCardClick = onCardClick,
                            onOpenAttachment = onOpenAttachment,
                            actionsOpen = replyActions.openId == nested.id,
                            confirmingDelete = replyActions.confirmId == nested.id,
                            onLongPress = { replyActions.onLongPress(nested) },
                            onEdit = { replyActions.onEdit(nested) },
                            onDelete = { replyActions.onDelete(nested) },
                            onConfirmDelete = { replyActions.onConfirmDelete(nested) },
                            onCancelActions = replyActions.onCancel,
                            onReport = { replyActions.onReport(nested) },
                            highlighted = highlightId == nested.id
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForumNestedReply(
    reply: ForumReply,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onReply: () -> Unit,
    onReact: (ForumReply, String) -> Unit,
    onCardClick: () -> Unit,
    onOpenAttachment: (ForumAttachment) -> Unit,
    // No default lambdas on this one: an empty lambda in a signature is the first
    // matched pair of braces inside the function, and everything that reads a body
    // by counting braces — the tests, and an editor's outline — stops there.
    actionsOpen: Boolean,
    confirmingDelete: Boolean,
    onLongPress: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelActions: () -> Unit,
    onReport: () -> Unit,
    highlighted: Boolean
) {
    val tokens = LocalEditorialTokens.current
    if (reply.isDeleted) {
        ForumDeletedAnswer(name = reply.authorName)
        return
    }
    var nestedPulse by remember(reply.id) { mutableStateOf(false) }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            nestedPulse = true
            delay(250)
            nestedPulse = false
            delay(250)
            nestedPulse = true
            delay(250)
            nestedPulse = false
        }
    }
    val nestedTint by animateColorAsState(
        targetValue = if (highlighted && nestedPulse) tokens.accentSoft else tokens.surfaceSunken,
        animationSpec = tween(220),
        label = "replyHighlight"
    )

    Surface(
        shape = RoundedCornerShape(EditorialShape.thumb),
        color = nestedTint,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(EditorialShape.thumb))
            .combinedClickable(
                onLongClick = { if (reply.isMine) onLongPress() else onReport() },
                onClick = onCardClick
            )
            .testTag("forum_reply_${reply.id}")
    ) {
        Column(
            modifier = Modifier.padding(
                start = EditorialSpace.xs,
                end = EditorialSpace.xs,
                top = 6.dp,
                bottom = 6.dp
            ),
            verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ForumAuthorRow(
                    name = reply.authorName,
                    avatarUrl = reply.authorAvatarUrl,
                    date = reply.createdAt,
                    edited = reply.isEdited,
                    showTime = true,
                    avatarSize = 26,
                    nameSize = textSize(12.5),
                    onClick = { onAuthorClick(reply.authorId) },
                    modifier = Modifier.weight(1f)
                )
                if (reply.isOfficial) {
                    AdminBadge()
                }
            }
            ForumBody(
                html = reply.body,
                expanded = expanded || !reply.isLong,
                canExpand = reply.isLong,
                onToggleExpand = onToggleExpand,
                onOpenAttachment = onOpenAttachment,
                testTag = "forum_reply_body_${reply.id}"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
            ) {
                ForumReactionRow(reply = reply, onReact = { kind -> onReact(reply, kind) }, small = true)
                Spacer(Modifier.weight(1f))
                // উত্তর, with the arrow icon it was missing: the owner asked for
                // the same mark the top-level answers use, so the same gesture
                // reads the same twice.
                ForumInlineAction(
                    label = tNow("উত্তর"),
                    icon = Icons.Default.Reply,
                    onClick = onReply,
                    modifier = Modifier.testTag("forum_reply_nested_to_${reply.id}")
                )
            }

            if (actionsOpen) {
                ForumAnswerActions(
                    confirming = confirmingDelete,
                    onEdit = onEdit,
                    onDelete = onDelete,
                    onConfirm = onConfirmDelete,
                    onCancel = onCancelActions
                )
            }
        }
    }
}

/**
 * Who may act on an answer, and what is open.
 *
 * One holder rather than five parameters: the thread keeps one of these, the
 * answer cards pass it down, and a nested reply is drawn by the same code as the
 * answer that owns it. Only the database's `is_mine` gets as far as offering the
 * long press — an answer someone else wrote, or one the dashboard wrote, has
 * nothing to open.
 */
private data class ForumReplyActions(
    val openId: String = "",
    val confirmId: String = "",
    val onLongPress: (ForumReply) -> Unit = {},
    val onEdit: (ForumReply) -> Unit = {},
    val onDelete: (ForumReply) -> Unit = {},
    val onConfirmDelete: (ForumReply) -> Unit = {},
    val onCancel: () -> Unit = {},
    /**
     * Someone else's answer: a long press asks why it is wrong (migration 040).
     * Blank when the screen has nothing to report to — the forum home, a preview.
     */
    val onReport: (ForumReply) -> Unit = {}
) {
    companion object {
        val NONE = ForumReplyActions()
    }
}

/**
 * What a long press on the reader's own answer shows, in the card itself.
 *
 * Two rows, both drawn inline under the answer — no dialog, because the owner has
 * already said once that a control that opens a window to ask a second question is
 * a control the reader stops using, and because the answer being edited is *right
 * there*. **সম্পাদনা** opens the thread's own composer with the answer already in
 * it; **মুছে ফেলুন** asks once, in the same place, and then the answer goes.
 */
@Composable
private fun ForumAnswerActions(
    confirming: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(EditorialShape.thumb))
            .background(tokens.surfaceSunken)
            .padding(horizontal = EditorialSpace.xs, vertical = 2.dp)
            .testTag("forum_answer_actions"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EditorialSpace.sm)
    ) {
        if (confirming) {
            Text(
                text = t("মুছে ফেলবেন?"),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12.5),
                lineHeight = leading(12.5),
                color = tokens.inkMuted,
                modifier = Modifier.weight(1f)
            )
            ForumInlineAction(
                label = t("হ্যাঁ"),
                icon = Icons.Default.Check,
                color = MaterialTheme.colorScheme.error,
                onClick = onConfirm,
                modifier = Modifier.testTag("forum_answer_delete_yes")
            )
            ForumInlineAction(
                label = "না",
                icon = Icons.Default.Close,
                onClick = onCancel,
                modifier = Modifier.testTag("forum_answer_delete_no")
            )
        } else {
            Text(
                text = t("আপনার উত্তর"),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12.5),
                lineHeight = leading(12.5),
                color = tokens.inkMuted,
                modifier = Modifier.weight(1f)
            )
            ForumInlineAction(
                label = t("সম্পাদনা"),
                icon = Icons.Default.Edit,
                onClick = onEdit,
                modifier = Modifier.testTag("forum_answer_edit")
            )
            ForumInlineAction(
                label = t("মুছে ফেলুন"),
                icon = Icons.Default.DeleteOutline,
                color = MaterialTheme.colorScheme.error,
                onClick = onDelete,
                modifier = Modifier.testTag("forum_answer_delete")
            )
        }
    }
}

/**
 * উত্তর দিন / উত্তর — a word, an icon, and no box around them.
 *
 * `TextButton` was carrying forty-eight dp of vertical padding and a ripple the
 * size of a card; this is the same control at the size of the line it sits on,
 * which is what the owner asked for when they said the row above the answers and
 * the reaction row took too much room.
 */
@Composable
private fun ForumInlineAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified
) {
    val ink = if (color == Color.Unspecified) {
        MaterialTheme.colorScheme.onSurface
    } else {
        color
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(EditorialShape.thumb))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            fontFamily = LocalAppFont.current,
            fontWeight = FontWeight.SemiBold,
            fontSize = textSize(13),
            lineHeight = leading(13),
            color = ink
        )
    }
}

/**
 * The three reactions as icons — the count beside each one, and the reader's own
 * in the accent colour.
 *
 * **One tap counts it.** The owner's ninth correction, and the plainest of the
 * nine: the icons used to raise a popup that asked again which reaction was
 * meant, and a tap that has to be repeated is a tap the reader stops making. Each
 * icon now sends its own kind straight out; tapping the kind that is already
 * there takes it back, which is the database's own rule — the counters that come
 * back are the ones the call left behind.
 *
 * The words are gone with the popup and the icons stay: "লাইক" under every answer,
 * three times, is a wall of text where a thumb will do. The `contentDescription`
 * keeps the words for a screen reader and for a long press.
 */
@Composable
private fun ForumReactionRow(
    reply: ForumReply,
    onReact: (String) -> Unit,
    small: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ForumReactionCount(
            icon = Icons.Default.ThumbUp,
            label = t("লাইক"),
            count = reply.likes,
            mine = reply.myReaction == ForumReply.REACTION_LIKE,
            onClick = { onReact(ForumReply.REACTION_LIKE) },
            small = small,
            modifier = Modifier.testTag("forum_likes_${reply.id}")
        )
        ForumReactionCount(
            icon = Icons.Default.CheckCircle,
            label = t("একমত"),
            count = reply.agrees,
            mine = reply.myReaction == ForumReply.REACTION_AGREE,
            onClick = { onReact(ForumReply.REACTION_AGREE) },
            small = small,
            modifier = Modifier.testTag("forum_agrees_${reply.id}")
        )
        ForumReactionCount(
            icon = Icons.Default.ThumbDown,
            label = t("অপছন্দ"),
            count = reply.dislikes,
            mine = reply.myReaction == ForumReply.REACTION_DISLIKE,
            onClick = { onReact(ForumReply.REACTION_DISLIKE) },
            small = small,
            modifier = Modifier.testTag("forum_dislikes_${reply.id}")
        )
    }
}

@Composable
private fun ForumReactionCount(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    mine: Boolean,
    onClick: () -> Unit,
    small: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    val colour = if (mine) tokens.accent else tokens.inkMuted
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(EditorialShape.chip))
            .clickable(onClick = onClick)
            // Tight enough that three icons and their numbers sit in the width of
            // the sentence they replaced, and still wide enough to hit.
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colour,
            modifier = Modifier.size(if (small) 15.dp else 17.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = toBengaliNumeral(count),
            fontFamily = LocalAppFont.current,
            fontSize = textSize(if (small) 12f else 12.5f),
            lineHeight = leading(if (small) 12f else 12.5f),
            fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
            color = colour
        )
    }
}

// ---------------------------------------------------------------------------
// সাম্প্রতিক আলোচনা, on the home page
// ---------------------------------------------------------------------------

/**
 * The forum's newest five threads, on the home page, for a signed-in reader.
 *
 * The owner asked for a card after the header with the latest discussions in it,
 * an inline list rather than a sideways rail, five of them, and for registered
 * readers only. It sits here, beside the rest of the forum, because it is drawn
 * from the same pieces: the same face, the same font sizes, the same date, the
 * same থাম্বনেইল with অনুমোদিত on its corner.
 *
 * A *list*, not a rail: five rows that each say what the thread is — a
 * thumbnail, the title on two lines, and one line of facts (রুম, কতজন দেখেছে,
 * কত উত্তর) — so a reader reads it top to bottom rather than swiping through it.
 * The row is the whole target, and `সব দেখুন` opens the forum itself.
 */
@Composable
internal fun HomeForumBlock(
    discussions: List<ForumDiscussion>,
    loading: Boolean,
    error: String?,
    onDiscussionClick: (String) -> Unit,
    onSeeAll: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    Surface(
        border = cardBorder(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(EditorialShape.card),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .testTag("home_forum_block")
    ) {
        Column(modifier = Modifier.padding(vertical = EditorialSpace.sm)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EditorialSpace.md)
                    .padding(bottom = EditorialSpace.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Forum,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(EditorialSpace.xs))
                Text(
                    text = t("সাম্প্রতিক আলোচনা"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(17),
                    lineHeight = leading(17),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = t("সব দেখুন"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(12.5),
                    lineHeight = leading(12.5),
                    color = tokens.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(EditorialShape.thumb))
                        .clickable(onClick = onSeeAll)
                        .padding(horizontal = EditorialSpace.xs, vertical = 2.dp)
                        .testTag("home_forum_see_all")
                )
            }

            Hairline(Modifier.padding(horizontal = EditorialSpace.md))

            when {
                // First, so a reader never sees "no discussions yet" for the second
                // and a half it takes to fetch them.
                loading && discussions.isEmpty() -> Box(
                    modifier = Modifier.padding(
                        horizontal = EditorialSpace.md,
                        vertical = EditorialSpace.sm
                    )
                ) { ForumInlineLoading() }

                discussions.isEmpty() && error != null -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialSpace.md, vertical = EditorialSpace.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = error,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(12.5),
                        lineHeight = leading(12.5),
                        color = tokens.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = t("আবার"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = textSize(12.5),
                        lineHeight = leading(12.5),
                        color = tokens.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(EditorialShape.thumb))
                            .clickable(onClick = onRetry)
                            .padding(horizontal = EditorialSpace.xs, vertical = 2.dp)
                            .testTag("home_forum_retry")
                    )
                }

                discussions.isEmpty() -> Text(
                    text = t("ফোরামে এখনো কোনো আলোচনা নেই।"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12.5),
                    lineHeight = leading(12.5),
                    color = tokens.inkMuted,
                    modifier = Modifier.padding(
                        horizontal = EditorialSpace.md,
                        vertical = EditorialSpace.sm
                    )
                )

                else -> discussions.forEachIndexed { index, discussion ->
                    if (index > 0) {
                        Hairline(Modifier.padding(horizontal = EditorialSpace.md))
                    }
                    HomeForumRow(
                        discussion = discussion,
                        onClick = { onDiscussionClick(discussion.id) }
                    )
                }
            }
        }
    }
}

/** One thread on the home page: picture on the left, words and facts beside it. */
@Composable
private fun HomeForumRow(
    discussion: ForumDiscussion,
    onClick: () -> Unit
) {
    val tokens = LocalEditorialTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            // Eight points above and below, not twelve: with five of these stacked
            // the gap between one row and the next was the loudest space on the
            // card. The picture is what sets the row's height, so the words beside
            // it lose nothing.
            .padding(horizontal = EditorialSpace.md, vertical = EditorialSpace.xs)
            .testTag("home_forum_thread_${discussion.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(HOME_FORUM_THUMB)) {
            // Every thread has a picture — the reader's own or the stand-in its id
            // makes — so the row never has a hole in it, and the same thread shows
            // the same picture here as it does on the forum page.
            Surface(
                shape = RoundedCornerShape(EditorialShape.thumb),
                color = tokens.surfaceSunken,
                modifier = Modifier.fillMaxSize()
            ) {
                ForumCover.Photo(
                    id = discussion.id,
                    coverUrl = discussion.coverImageUrl,
                    title = discussion.title,
                    glyphSize = textSize(22),
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (discussion.isOfficial) {
                // The tick, in the thumbnail's top-right corner, with the word
                // left off it like everywhere else.
                VerifiedMark(
                    onImage = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("home_forum_official_${discussion.id}")
                )
            }
        }

        // Eight points between the picture and the words, down from twelve: the
        // owner's note is that this gap and the row's own spacing read as one
        // stretch of empty space between two things that belong together.
        Spacer(Modifier.width(EditorialSpace.xs))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = discussion.title,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(14.5),
                lineHeight = textSize(17.5),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // The lines of the column are tight: a title, the facts under it, the
            // date — one block of words, not three lines with air between them.
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = discussion.categoryTitle,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(11.5),
                    lineHeight = leading(11.5),
                    color = tokens.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(EditorialSpace.xs))
                ForumCounters(
                    discussions = discussion.views,
                    replies = discussion.replies,
                    views = true,
                    answered = discussion.hasReplies
                )
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = formatBengaliDate(discussion.lastActivityAt),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(10.5),
                lineHeight = leading(10.5),
                color = tokens.inkMuted,
                maxLines = 1
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Opening a thread
// ---------------------------------------------------------------------------

@Composable
fun NewDiscussionScreen(
    preselectSlug: String,
    isSignedIn: Boolean,
    termsAccepted: Boolean = false,
    consentKey: String = "",
    onAcceptTerms: suspend () -> Boolean,
    loadCategories: suspend (String) -> Result<List<ForumCategory>>,
    draftStore: ForumDraftStore,
    post: suspend (String, String, String, String, String) -> Result<ForumThread>,
    onPosted: (ForumThread) -> Unit,
    onSignInClick: () -> Unit,
    onBackClick: () -> Unit
) {
    val tokens = LocalEditorialTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rooms by remember { mutableStateOf<List<ForumCategory>?>(null) }
    var categoriesError by remember { mutableStateOf<String?>(null) }

    var categorySlug by remember { mutableStateOf(preselectSlug.trim()) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var coverUrl by remember { mutableStateOf("") }
    var coverDeleteUrl by remember { mutableStateOf("") }
    var coverUploading by remember { mutableStateOf(false) }
    var coverError by remember { mutableStateOf<String?>(null) }
    var attachments by remember { mutableStateOf(listOf<ForumAttachment>()) }
    var attaching by remember { mutableStateOf(false) }
    var attachError by remember { mutableStateOf<String?>(null) }

    var posting by remember { mutableStateOf(false) }
    var postError by remember { mutableStateOf<String?>(null) }
    var postNotice by remember { mutableStateOf<String?>(null) }
    var showWaitingApproval by remember { mutableStateOf(false) }
    val currentConsentKey by rememberUpdatedState(consentKey)
    var termsOk by remember(termsAccepted, consentKey) { mutableStateOf(termsAccepted) }
    var termsPrompt by remember(consentKey) { mutableStateOf(false) }
    var termsBusy by remember(consentKey) { mutableStateOf(false) }
    var termsError by remember(consentKey) { mutableStateOf<String?>(null) }
    var restored by remember { mutableStateOf(false) }

    LaunchedEffect(preselectSlug) {
        loadCategories(preselectSlug)
            .onSuccess { rooms = it }
            .onFailure { categoriesError = it.message ?: tNow("বিভাগ লোড হয়নি।") }
    }

    // What was left half-written comes back, cover and all.
    LaunchedEffect(Unit) {
        val saved = draftStore.composer()
        if (saved != null) {
            if (saved.categorySlug.isNotBlank()) categorySlug = saved.categorySlug
            title = saved.title
            body = saved.body
            coverUrl = saved.coverImageUrl
            coverDeleteUrl = saved.coverDeleteUrl
            attachments = saved.attachments
        }
        restored = true
    }

    // Saved as it is typed, so nothing is lost to a phone call or a wrong turn.
    LaunchedEffect(restored, categorySlug, title, body, coverUrl, coverDeleteUrl, attachments) {
        if (!restored) return@LaunchedEffect
        delay(FORUM_SEARCH_DELAY_MS)
        draftStore.saveComposer(
            ForumDraftStore.ComposerDraft(
                categorySlug = categorySlug,
                title = title,
                body = body,
                coverImageUrl = coverUrl,
                coverDeleteUrl = coverDeleteUrl,
                attachments = attachments
            )
        )
    }

    // The same picker the reply box uses: pictures and PDFs, five at most.
    val attachmentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            attaching = true
            attachError = null
            val picked = uris.take(ForumAttachmentUploader.roomLeft(attachments.size))
            if (picked.size < uris.size) {
                attachError =
                    tNow("একটি আলোচনায় সর্বোচ্চ {1}টি ফাইল যুক্ত করা যাবে।", toBengaliNumeral(ForumAttachmentUploader.MAX_FILES))
            }
            picked.forEachIndexed { index, uri ->
                ForumAttachmentUploader.upload(context, uri, index)
                    .onSuccess { file -> attachments = attachments + file }
                    .onFailure { failure ->
                        attachError = failure.message ?: tNow("ফাইল যুক্ত করা যায়নি।")
                    }
            }
            attaching = false
        }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            coverUploading = true
            coverError = null
            ImgBbUploader.uploadFromUri(context, uri, "forum_cover_${System.currentTimeMillis()}")
                .onSuccess { image ->
                    coverUrl = image.displayUrl.ifBlank { image.url }
                    coverDeleteUrl = image.deleteUrl
                }
                .onFailure { coverError = it.message ?: tNow("ছবি আপলোড হয়নি।") }
            coverUploading = false
        }
    }

    val titleProblem = ForumText.titleProblem(title)
    // The editor answers with HTML; what is counted and refused is the text in
    // it, so `<p></p>` is an empty post and not eight characters of one.
    val bodyProblem = ForumText.bodyProblem(forumPlainText(body))
    val canPost = isSignedIn && categorySlug.isNotBlank() && titleProblem == null &&
        bodyProblem == null && !posting

    ForumScaffold(
        title = tNow("নতুন আলোচনা"),
        subtitle = rooms?.firstOrNull { it.slug == categorySlug }?.title
            ?: tNow("বিভাগ বেছে নিন"),
        onBackClick = onBackClick
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .testTag("forum_new_screen"),
            contentPadding = PaddingValues(
                start = EditorialSpace.gutter,
                end = EditorialSpace.gutter,
                top = FORUM_TOP_SPACE,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(EditorialSpace.sm)
        ) {
            item {
                ForumSectionTitle(
                    title = tNow("বিভাগ"),
                    count = rooms?.size,
                    modifier = Modifier.padding(horizontal = EditorialSpace.gutter)
                )
                when {
                    rooms == null && categoriesError == null -> ForumInlineLoading()
                    categoriesError != null -> Text(
                        text = categoriesError.orEmpty(),
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(12),
                        lineHeight = leading(12),
                        color = MaterialTheme.colorScheme.error
                    )
                    else -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("forum_room_picker"),
                        horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
                    ) {
                        rooms.orEmpty().forEach { room ->
                            FilterChip(
                                selected = room.slug == categorySlug,
                                onClick = { categorySlug = room.slug },
                                label = {
                                    Text(room.title, fontFamily = LocalAppFont.current, fontWeight = FontWeight.SemiBold)
                                },
                                enabled = !room.isLocked,
                                modifier = Modifier.testTag("forum_new_category_${room.slug}")
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(tNow("শিরোনাম"), fontFamily = LocalAppFont.current) },
                    isError = title.isNotBlank() && titleProblem != null,
                    supportingText = {
                        Text(
                            text = titleProblem ?: tNow("{1} অক্ষর", toBengaliNumeral(ForumText.units(title))),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(11),
                            lineHeight = leading(11)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forum_new_title")
                )
            }

            item {
                ForumCoverPicker(
                    coverUrl = coverUrl,
                    uploading = coverUploading,
                    error = coverError,
                    onPick = { coverPicker.launch("image/*") },
                    onRemove = {
                        coverUrl = ""
                        coverDeleteUrl = ""
                    }
                )
            }

            item {
                Text(
                    text = tNow("আলোচনার কথা *"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(13),
                    lineHeight = leading(13)
                )
                Spacer(Modifier.height(EditorialSpace.xs))
                // The article composer's editor in its compact shape: bold,
                // italic, underline and a list, without the selection popup the
                // owner did not want over a forum post. A thread's picture is its
                // cover, so there is nothing to attach here.
                HtmlContentEditor(
                    value = body,
                    onValueChange = { body = it },
                    editorHeight = 180,
                    selectionPopup = false,
                    compact = true,
                    maxGrow = 420,
                    placeholder = tNow("আলোচনার কথা লিখুন…"),
                    testTag = "forum_new_body"
                )
                // The cover is the thread's face; these are its files, and they
                // are attached the same way a reply's are.
                ForumAttachmentRow(
                    attachments = attachments,
                    attaching = attaching,
                    onAttach = { attachmentPicker.launch(ForumAttachmentUploader.PICKER_TYPES) },
                    onRemove = { file -> attachments = attachments - file },
                    tagPrefix = "forum_new",
                    modifier = Modifier.padding(top = EditorialSpace.xs)
                )
                attachError?.let { message ->
                    Text(
                        text = message,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(11.5),
                        lineHeight = leading(11.5),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("forum_new_attach_error")
                    )
                }
                if (bodyProblem != null && forumHasText(body)) {
                    Text(
                        text = bodyProblem,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(11),
                        lineHeight = leading(11),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = EditorialSpace.xxs)
                    )
                }
            }

            postError?.let { message ->
                item {
                    Text(
                        text = message,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(12),
                        lineHeight = leading(12),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("forum_new_error")
                    )
                }
            }
            postNotice?.let { message ->
                item {
                    Text(
                        text = message,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(12),
                        lineHeight = leading(12),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("forum_new_pending")
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        if (!termsOk) {
                            termsPrompt = true
                        } else scope.launch {
                            posting = true
                            postError = null
                            postNotice = null
                            // The files ride with the body, on their way out — and
                            // only here, so nothing is inserted into the writing.
                            post(
                                categorySlug,
                                title,
                                forumWithAttachments(body, attachments),
                                coverUrl,
                                coverDeleteUrl
                            )
                                .onSuccess { created ->
                                    // Cleared only here: the draft has been posted,
                                    // and there is nothing to come back to.
                                    draftStore.clearComposer()
                                    if (created.discussion.status == "Draft") {
                                        postNotice = tNow("আলোচনা জমা হয়েছে। প্রশাসকের অনুমোদনের পর এটি প্রকাশ পাবে।")
                                        showWaitingApproval = true
                                    } else {
                                        onPosted(created)
                                    }
                                }
                                .onFailure { failure ->
                                    postError = when (failure) {
                                        is PortalError.SignedOut -> PortalError.SignedOut.SESSION_EXPIRED
                                        else -> failure.message ?: tNow("আলোচনা খোলা যায়নি।")
                                    }
                                }
                            posting = false
                        }
                    },
                    enabled = canPost,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forum_new_submit")
                ) {
                    if (posting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                        Spacer(Modifier.width(EditorialSpace.xs))
                        Text(
                            text = tNow("পর্যালোচনার জন্য পাঠান"),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!isSignedIn) {
                item { ForumSignInPrompt(onSignInClick) }
            }

            item {
                Text(
                    text = tNow("লেখা জমা না হওয়া পর্যন্ত এখানে সংরক্ষিত থাকে — ফিরে এলে যা লিখেছিলেন তাই পাবেন।"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(11),
                    lineHeight = leading(11),
                    color = tokens.inkMuted
                )
            }
        }
    }
    if (termsPrompt) {
        TermsConsentDialog(
            accepting = termsBusy,
            error = termsError,
            onAccept = {
                if (!termsBusy) {
                    termsBusy = true
                    termsError = null
                    val requestedFor = consentKey
                    scope.launch {
                        val accepted = try { onAcceptTerms() }
                        catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
                        catch (_: Exception) { false }
                        if (currentConsentKey != requestedFor) return@launch
                        termsBusy = false
                        if (accepted) {
                            termsOk = true
                            termsPrompt = false
                            Toast.makeText(context, tNow("সম্মতি সংরক্ষিত। জমা দিতে আবার চাপুন।"), Toast.LENGTH_LONG).show()
                        } else {
                            termsError = tNow("শর্তাবলিতে সম্মতি সংরক্ষণ করা যায়নি।")
                        }
                    }
                }
            },
            onDismiss = { termsPrompt = false }
        )
    }
    if (showWaitingApproval) {
        WaitingApprovalDialog(
            message = postNotice ?: tNow("আলোচনা জমা হয়েছে। প্রশাসকের অনুমোদনের পর এটি প্রকাশ পাবে।"),
            onDismiss = {
                showWaitingApproval = false
                onBackClick()
            }
        )
    }
}

/** The optional ImgBB cover: pick, see, or take it back. */
@Composable
private fun ForumCoverPicker(
    coverUrl: String,
    uploading: Boolean,
    error: String?,
    onPick: () -> Unit,
    onRemove: () -> Unit
) {
    val tokens = LocalEditorialTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = t("কভার ছবি (ঐচ্ছিক)"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.SemiBold,
                fontSize = textSize(13),
                lineHeight = leading(13),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onPick, enabled = !uploading, modifier = Modifier.testTag("forum_cover_pick")) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(EditorialSpace.xxs))
                Text(
                    text = if (coverUrl.isBlank()) t("ছবি যোগ করুন") else t("ছবি বদলান"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(12.5),
                    lineHeight = leading(12.5)
                )
            }
            if (coverUrl.isNotBlank()) {
                TextButton(onClick = onRemove, modifier = Modifier.testTag("forum_cover_remove")) {
                    Text(t("সরান"), fontFamily = LocalAppFont.current, fontSize = textSize(12.5), lineHeight = leading(12.5), color = tokens.inkMuted)
                }
            }
        }
        when {
            uploading -> ForumInlineLoading()
            coverUrl.isNotBlank() -> Surface(
                shape = RoundedCornerShape(EditorialShape.card),
                color = tokens.surfaceSunken,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                PortalAsyncImage(
                    url = coverUrl,
                    contentDescription = t("কভার ছবি"),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("forum_cover_preview")
                )
            }
            else -> Text(
                text = error ?: t("ছবি আপলোড হবে; না দিলেও আলোচনা খোলা যাবে।"),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(11),
                lineHeight = leading(11),
                color = if (error != null) MaterialTheme.colorScheme.error else tokens.inkMuted
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Pieces the four screens share
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForumScaffold(
    title: String,
    subtitle: String,
    onBackClick: (() -> Unit)?,
    refreshing: Boolean = false,
    onRefreshClick: (() -> Unit)? = null,
    /** What the bar's magnifier does: toggles the search field under the bar
     *  open (focused, keyboard up) or closed again — the music page's pattern. */
    onSearchClick: (() -> Unit)? = null,
    /** The field itself — only the forum home has one to give. It sits under
     *  the bar only while the magnifier has it open. */
    searchField: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    val tokens = LocalEditorialTokens.current
    Scaffold(
        topBar = {
            // Scaffold places every child of the `topBar` slot at the same origin —
            // `topBarPlaceables.fastForEach { it.place(0, 0) }` in Material 3 — so a
            // second child of the slot is drawn *over* the bar rather than under it.
            // That is what the field did: opening the search blanketed the title, the
            // back arrow and both icons, the magnifier that put it there included, and
            // there was no way back out of it. The bar, the field and the refresh line
            // are stacked in this Column, so the field sits under the bar — where the
            // owner wants to see it — and the bar itself stays whole.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                TopAppBar(
                    title = {
                        Column(Modifier.padding(vertical = EditorialSpace.xxs)) {
                            Text(
                                text = title,
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(17),
                                lineHeight = leading(17),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(11.5),
                                lineHeight = leading(11.5),
                                color = tokens.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        if (onBackClick != null) {
                            IconButton(
                                onClick = onBackClick,
                                modifier = Modifier.testTag("forum_back")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("পেছনে"))
                            }
                        }
                    },
                    // No bell here: notices are the dashboard's, and the forum's bar
                    // belongs to the forum. The search stays an icon in the corner,
                    // **before** the reload icon — the owner's order — and the tap
                    // toggles the field under the bar: open (focused, keyboard up)
                    // or closed again, exactly like the music page's search.
                    actions = {
                        if (onSearchClick != null) {
                            IconButton(
                                onClick = onSearchClick,
                                modifier = Modifier.testTag("forum_search_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = t("আলোচনা খুঁজুন")
                                )
                            }
                        }
                        if (onRefreshClick != null) {
                            IconButton(
                                onClick = onRefreshClick,
                                modifier = Modifier.testTag("forum_refresh")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = t("রিফ্রেশ")
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                // The field slides out from under the bar and back into it, with the
                // page underneath simply making room — no jump, no blank frame.
                if (searchField != null) searchField()
                // A refresh behind content that is already on screen: a line under
                // the bar says so without taking the thread off the page.
                if (refreshing) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forum_thread_refreshing")
                    )
                }
            }
        },
        bottomBar = { bottomBar?.invoke() },
        content = { padding ->
            if (onRefreshClick != null) {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = onRefreshClick,
                    modifier = Modifier.fillMaxSize()
                ) { content(padding) }
            } else {
                content(padding)
            }
        }
    )
}

/**
 * A section's heading, with its counter in brackets **on the left**, right after
 * the word: "উত্তরসমূহ (৩)".
 *
 * The owner asked for exactly that — the number belongs to the word it counts,
 * and a numeral floating at the far edge of the row reads as a different thing.
 * The heading is a size bigger than it was, and its horizontal padding is the
 * caller's: the thread's own heading starts at the very left edge (0 dp), while
 * the forum home's keeps the page gutter.
 */
@Composable
private fun ForumSectionTitle(title: String, count: Int? = null, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = EditorialSpace.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (count == null) title else "$title (${toBengaliNumeral(count)})",
            fontFamily = LocalAppFont.current,
            fontWeight = FontWeight.Bold,
            fontSize = textSize(17),
            lineHeight = leading(17),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("forum_section_title")
        )
    }
}

/**
 * The search field, small.
 *
 * The owner's words were that the input was "too big text" and that the page
 * wanted "only the search icon beside the header right corner before the reload
 * icon"; later they asked for the input to be visible again. Both stand: the field
 * is a 48 dp line at the forum's own body size with no second magnifier inside it,
 * it sits on the page under the bar rather than behind a tap, and the icon in the
 * corner puts the caret in it.
 */
@Composable
private fun ForumSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    searching: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = EditorialSpace.gutter,
                    end = EditorialSpace.gutter,
                    bottom = EditorialSpace.xs
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text(t("আলোচনা খুঁজুন"), fontFamily = LocalAppFont.current, fontSize = textSize(13), lineHeight = leading(13)) },
                trailingIcon = {
                    when {
                        searching -> CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        value.isNotBlank() -> IconButton(onClick = { onValueChange("") }) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = t("মুছুন"),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                textStyle = TextStyle(fontFamily = LocalAppFont.current, fontSize = textSize(13), lineHeight = leading(13)),
                shape = RoundedCornerShape(EditorialShape.chip),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .focusRequester(focusRequester)
                    .testTag("forum_search")
            )
        }
    }
}

/**
 * The two lines a card shows of a discussion.
 *
 * A hundred characters, then an ellipsis: the same hundred the thread itself folds
 * at, so the sentence a card cuts off is the sentence the thread finishes. The
 * database hands the app a slightly longer excerpt than that, which is why the cut
 * is made here rather than trusted to the server's own limit.
 */
private fun forumExcerpt(text: String, limit: Int = FORUM_FOLD_CHARS): String {
    val plain = text.trim()
    if (plain.length <= limit) return plain
    return plain.take(limit).trimEnd() + "…"
}

/**
 * One আলোচনা, as the home and the category screens show it.
 *
 * The owner's corrections, one by one:
 *
 *  * **Two columns, always.** The picture goes to the left — a full-height
 *    column — and everything a reader needs stays beside it, so the eye never has
 *    to travel back across a full-width picture to find out what the card is
 *    about. Every card has a picture ([ForumCover]), including the stand-in a
 *    thread with no photograph of its own gets, so this is no longer a shape a
 *    card may or may not have.
 *  * **Tighter lines.** Line spacing here was the loosest thing on the page; the
 *    title's own line height and the gaps between the parts of the card both came
 *    down, so five cards fit where four did.
 *  * **The counters live in the picture's top-left corner.** Views and answers
 *    are what a reader scans a rail of cards for, and the owner's latest word on
 *    them is that they belong on the cover rather than on the category's line —
 *    `align(Alignment.TopStart)` inside the cover's `Box`, in white because the
 *    corner is a photograph or one of the solid stand-in fills.
 *  * **The verified tick, not the word.** অনুমোদিত is no longer written on a card:
 *    the admin's threads carry the tick alone, in the picture's other top corner.
 *  * **The author block: face left, name over date.** The date is on its own
 *    line under the name ([ForumAuthorRow]), and the two lines together are the
 *    height of the face beside them.
 */
@Composable
private fun ForumDiscussionCard(
    discussion: ForumDiscussion,
    onClick: () -> Unit,
    onAuthorClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(EditorialShape.card),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .clip(RoundedCornerShape(EditorialShape.card))
            .testTag("forum_discussion_${discussion.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // EVERY card on the page is the same height — the owner's
                // third sentence about this list, and the reason the words on it
                // are capped: a two-line title, a one-line description, and a
                // cover filling whatever is left beside them.
                .height(FORUM_CARD_HEIGHT)
                .clickable(onClick = onClick)
                .padding(EditorialSpace.sm),
            verticalAlignment = Alignment.Top
        ) {
            // The cover is the card's full height on the left: a column of words
            // beside a picture, not a picture above a column of words. It is not a
            // branch any more — every thread has a picture, the reader's own or the
            // stand-in its id makes.
            Box(
                modifier = Modifier
                    .width(FORUM_CARD_COVER_WIDTH)
                    .fillMaxHeight()
            ) {
                Surface(
                    shape = RoundedCornerShape(EditorialShape.thumb),
                    color = tokens.surfaceSunken,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("forum_card_cover_${discussion.id}")
                ) {
                    ForumCover.Photo(
                        id = discussion.id,
                        coverUrl = discussion.coverImageUrl,
                        title = discussion.title,
                        glyphSize = textSize(34),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // The corner the numbers sit in is a photograph or one of the
                // solid stand-in fills, so a short scrim fades out of the top of
                // the cover under them — the same trick the thread's own cover uses
                // at its foot. Not a pill: the counters keep no box of their own,
                // which is the owner's standing correction to this card.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(topStart = EditorialShape.thumb, topEnd = EditorialShape.thumb))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x8C000000), Color.Transparent)
                            )
                        )
                        .testTag("forum_card_counter_scrim_${discussion.id}")
                )
                // How many have read the thread, and how many have answered it, in
                // the picture's own top-left corner. They have moved three times in
                // this card's life and this is the owner's last word on them: on the
                // cover, where a reader scanning a rail of cards sees them without
                // reading the card.
                ForumCounters(
                    discussions = discussion.views,
                    replies = discussion.replies,
                    views = true,
                    answered = discussion.hasReplies,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(EditorialSpace.xxs)
                        .testTag("forum_card_counters_${discussion.id}")
                )
                if (discussion.isOfficial) {
                    // The tick, in the picture's other top corner. The words are
                    // gone from the card: a tick says the same thing and does not
                    // need reading.
                    VerifiedMark(
                        onImage = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("forum_card_official_${discussion.id}")
                    )
                }
            }
            Spacer(Modifier.width(EditorialSpace.xs))

            // The column takes the card's whole height, which is what lets the
            // author block sit on the floor of it while the words above stay put.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // The category, and nothing else: the counters are on the picture
                // and so is the tick, so this line has no second occupant and needs
                // no `Row` to share itself between one.
                Text(
                    text = discussion.categoryTitle,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12),
                    lineHeight = textSize(14),
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(3.dp))

                Text(
                    text = discussion.title,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    // One size and one line height for every card now: with a
                    // cover column on all of them, they all have the same width for
                    // their words.
                    fontSize = textSize(16),
                    lineHeight = textSize(19),
                    // Two lines, on every card, cover or no cover: with the
                    // description under it that is what fits the height they all
                    // share, and a title that ran on would push the description
                    // out of the card instead of shortening itself.
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val excerpt = forumExcerpt(discussion.excerpt)
                if (excerpt.isNotBlank()) {
                    Text(
                        text = excerpt,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(13),
                        lineHeight = textSize(15.5),
                        color = tokens.inkMuted,
                        // One line and then an ellipsis: beside a cover that is
                        // what the shared card height leaves for the summary.
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                ForumAuthorRow(
                    name = discussion.authorName,
                    avatarUrl = discussion.authorAvatarUrl,
                    date = discussion.lastActivityAt,
                    avatarSize = 30,
                    nameSize = textSize(12.5),
                    onClick = onAuthorClick
                )
            }
        }
    }
}

/**
 * অ্যাডমিন — an answer the dashboard wrote.
 *
 * The owner asked for exactly this, in the thread: an answer that came from the
 * CMS is marked, on the right-hand side of its own header, with a background and
 * in colour. It carries the same accent as the thread's অনুমোদিত badge, because it
 * is the same fact about a row — the magazine wrote it — and the two only ever
 * differ in where they sit.
 */
@Composable
private fun AdminBadge(modifier: Modifier = Modifier) {
    val tokens = LocalEditorialTokens.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(EditorialShape.chip))
            .background(tokens.accentSoft)
            .padding(horizontal = EditorialSpace.xs, vertical = 1.dp)
            .testTag("forum_admin_badge"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Verified,
            contentDescription = null,
            tint = tokens.accent,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = t("অ্যাডমিন"),
            fontFamily = LocalAppFont.current,
            fontSize = textSize(10.5),
            lineHeight = leading(10.5),
            fontWeight = FontWeight.Bold,
            color = tokens.accent
        )
    }
}

/**
 * The verified mark — the admin opened this one.
 *
 * The owner's latest word on it removed the label: **the tick, without the word
 * অনুমোদিত**, on the discussion card and on the thread. What is left is one mark,
 * used in both places, so the two can never drift apart again.
 *
 * `onImage` is which of the two surfaces it is drawn on. Over a picture it is a
 * dark scrim with a white tick: a photograph can be any colour at all, and the
 * scrim is the one thing that reads over every one of them — the same reason the
 * old badge was a solid fill there. In a line of words, beside the thread's own
 * numbers, it is the pale accent chip it always was.
 *
 * The meaning is in `contentDescription`, which a screen reader reads out: the
 * word is off the screen, not out of the app.
 */
@Composable
private fun VerifiedMark(onImage: Boolean = false, modifier: Modifier = Modifier) {
    val tokens = LocalEditorialTokens.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(EditorialShape.chip))
            .background(if (onImage) Color(0xCC0B0E14) else tokens.accentSoft)
            .padding(if (onImage) 3.dp else 4.dp)
            .testTag("forum_verified_mark"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Verified,
            contentDescription = t("অনুমোদিত"),
            tint = if (onImage) Color.White else tokens.accent,
            modifier = Modifier.size(if (onImage) 13.dp else 14.dp)
        )
    }
}

/** What the reader typed, without the editor's markup. */
/** The room card's counters, for a room seen on its own. */
@Composable
private fun ForumCountsRow(discussions: Number, replies: Number, locked: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EditorialSpace.sm)
    ) {
        ForumCounter(Icons.Default.Forum, discussions)
        ForumCounter(
            icon = Icons.Default.ChatBubbleOutline,
            value = replies,
            tint = if (replies.toInt() > 0) LocalEditorialTokens.current.accent else LocalEditorialTokens.current.inkMuted
        )
        if (locked) {
            ForumCounter(Icons.Default.Lock, 0)
        }
    }
}

@Composable
private fun ForumCounters(
    discussions: Number = 0,
    replies: Number = 0,
    views: Boolean = false,
    answered: Boolean = false,
    /** Overrides both inks. The card passes white: they sit on its cover. */
    tint: Color? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    val reads = tint ?: tokens.inkMuted
    // A thread nobody has answered yet reads differently from one that has —
    // unless the caller has its own ink for both.
    val answeredInk = tint ?: if (answered) tokens.accent else tokens.inkMuted
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (views) {
            ForumCounter(Icons.Default.Visibility, discussions, reads)
        } else {
            ForumCounter(Icons.Default.Forum, discussions, reads)
        }
        ForumCounter(
            icon = Icons.Default.ChatBubbleOutline,
            value = replies,
            tint = answeredInk
        )
    }
}

@Composable
private fun ForumCounter(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: Number,
    tint: Color = LocalEditorialTokens.current.inkMuted
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = toBengaliNumeral(value),
            fontFamily = LocalAppFont.current,
            fontSize = textSize(12.5),
            lineHeight = leading(12.5),
            color = tint
        )
    }
}

@Composable
private fun ForumAvatar(url: String, name: String, size: Int) {
    val tokens = LocalEditorialTokens.current
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(tokens.surfaceSunken)
            .border(1.5.dp, tokens.accent.copy(alpha = 0.4f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (url.isNotBlank()) {
            PortalAsyncImage(
                url = url,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = name.trim().take(1).ifBlank { "ন" },
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(size / 2f),
                lineHeight = leading(size / 2f),
                color = tokens.accent
            )
        }
    }
}

/**
 * Picture, then the name with the date beside it.
 *
 * The owner's note was that the name and the date were stacked with a gap
 * between them; they are one line now, the date in the muted ink and a size
 * down. [showTime] adds the clock, which is what an answer needs and a
 * discussion card does not.
 */
/**
 * A face, a name, and the date under it.
 *
 * The owner's third pass on this block: the date used to sit inline beside the
 * name, and the two together were asked to read as **one** unit the height of the
 * face beside them. So the name and the date are two tight lines — no gap between
 * them, each with its own line height — and the pair is centred against a 34–38 dp
 * avatar. The whole block is still the tap target for the reader's page.
 */
@Composable
private fun ForumAuthorRow(
    name: String,
    avatarUrl: String,
    date: String,
    onClick: () -> Unit,
    avatarSize: Int = 34,
    nameSize: androidx.compose.ui.unit.TextUnit = textSize(13),
    showTime: Boolean = false,
    /** The words changed after writing (060): the stamp says so. */
    edited: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    val stamp = if (showTime) formatBengaliDateTime(date) else formatBengaliDate(date)
    val shownStamp = if (edited && stamp.isNotBlank()) "$stamp · ${t("সম্পাদিত")}" else stamp
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(EditorialShape.thumb))
            .clickable(onClick = onClick)
            .testTag("forum_author_$name"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ForumAvatar(url = avatarUrl, name = name, size = avatarSize)
        Spacer(Modifier.width(EditorialSpace.xs))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Text(
                text = name,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.SemiBold,
                fontSize = nameSize,
                lineHeight = nameSize * 1.15f,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (shownStamp.isNotBlank()) {
                Text(
                    text = shownStamp,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(10.5),
                    lineHeight = textSize(12),
                    color = tokens.inkMuted,
                    maxLines = 1,
                    modifier = Modifier.testTag("forum_author_date")
                )
            }
        }
    }
}

/**
 * A body, folded until asked for, and its attachments under it.
 *
 * The words and the files are asked for separately, and that is the whole of the
 * fix the owner needed twice: a body with a picture in it used to be handed to
 * the text renderer whole, and HtmlCompat draws an `<img>` as U+FFFC — the one
 * character the platform keeps for "an object I cannot draw", which a reader sees
 * as a boxed "obj". The picture is drawn by the app now, as a preview, and the
 * text renderer never sees it.
 *
 * Folding counts the words only ([ForumReply.isLong]), so a short answer with a
 * file in it no longer hides behind a "see more" for the sake of a tag.
 */
@Composable
private fun ForumBody(
    html: String,
    expanded: Boolean,
    canExpand: Boolean,
    onToggleExpand: () -> Unit,
    onOpenAttachment: (ForumAttachment) -> Unit,
    testTag: String
) {
    val tokens = LocalEditorialTokens.current
    val markup = forumBodyMarkup(html)
    val images = forumBodyImages(html)
    val docs = forumBodyDocs(html)
    Column(verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)) {
        if (markup.isNotBlank()) {
            if (expanded) {
                RichHtmlArticleBody(
                    html = markup,
                    // A size up, with the rest of the forum: 14 sp was the
                    // dashboard's body size, and a thread is read at arm's length.
                    fontSizeSp = 15f,
                    lineSpacingMultiplier = 1.4f,
                    onOpenLink = { },
                    modifier = Modifier.testTag(testTag)
                )
            } else {
                com.ningshingche.app.ui.components.HtmlFormattedText(
                    html = markup,
                    fontSize = textSize(15),
                    lineHeight = leading(15),
                    maxLines = FORUM_FOLD_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(testTag)
                )
            }
        }
        if (images.isNotEmpty() || docs.isNotEmpty()) {
            // Pictures first, then documents: a name tells a reader nothing about
            // a picture, and a picture tells them nothing about a page.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                images.forEach { url ->
                    ForumAttachmentPreview(
                        file = ForumAttachment.fromReference(url, ""),
                        onClick = onOpenAttachment
                    )
                }
                docs.forEach { doc ->
                    ForumAttachmentPreview(file = doc, onClick = onOpenAttachment)
                }
            }
        }
        if (canExpand) {
            // Small, plain, no border and no fill — the owner asked for exactly
            // that, and a boxed button would shout over the text it is hiding.
            Text(
                text = if (expanded) t("কম দেখান") else t("আরও দেখুন"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(13.5),
                lineHeight = leading(13.5),
                color = tokens.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(EditorialShape.thumb))
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = EditorialSpace.xxs)
                    .testTag("${testTag}_more")
            )
        }
    }
}

/**
 * One attached file, as a post shows it: a picture as a small preview, a
 * document as its icon and its name. A tap opens the viewer.
 */
@Composable
private fun ForumAttachmentPreview(file: ForumAttachment, onClick: (ForumAttachment) -> Unit) {
    val tokens = LocalEditorialTokens.current
    if (file.isPdf) {
        Surface(
            shape = RoundedCornerShape(EditorialShape.thumb),
            color = tokens.surfaceSunken,
            modifier = Modifier
                .clip(RoundedCornerShape(EditorialShape.thumb))
                .clickable { onClick(file) }
                .testTag("forum_body_attachment")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    start = EditorialSpace.xs,
                    end = EditorialSpace.sm,
                    top = EditorialSpace.xs,
                    bottom = EditorialSpace.xs
                )
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(EditorialSpace.xs))
                Text(
                    text = file.label,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12),
                    lineHeight = leading(12),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 168.dp)
                )
            }
        }
    } else {
        PortalAsyncImage(
            url = file.url,
            contentDescription = file.label,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(FORUM_ATTACHMENT_PREVIEW)
                .clip(RoundedCornerShape(EditorialShape.thumb))
                .clickable { onClick(file) }
                .testTag("forum_body_attachment")
        )
    }
}

/** The opening post: cover, creator, numbers, and what they wrote. */
@Composable
private fun ForumOpeningPost(
    discussion: ForumDiscussion,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onAuthorClick: () -> Unit,
    onCardClick: () -> Unit,
    onCoverClick: () -> Unit,
    onOpenAttachment: (ForumAttachment) -> Unit
) {
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(EditorialShape.card),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter)
            .clip(RoundedCornerShape(EditorialShape.card))
            .clickable(onClick = onCardClick)
            .testTag("forum_opening_post")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // The cover is the thread's face, and every thread has one: the
            // reader's photograph, or the stand-in built from the thread's own id
            // with the first letter of the title centred on it. The category and
            // the title are written across its foot over a gradient dark enough to
            // read white on. Tapping it opens the picture on its own — the
            // stand-in has nothing of its own to open, so the tap goes nowhere.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FORUM_THREAD_COVER_HEIGHT)
                    .clip(RoundedCornerShape(topStart = EditorialShape.card, topEnd = EditorialShape.card))
                    .clickable(enabled = discussion.hasCover, onClick = onCoverClick)
                    .testTag("forum_thread_cover")
            ) {
                ForumCover.Photo(
                    id = discussion.id,
                    coverUrl = discussion.coverImageUrl,
                    title = discussion.title,
                    glyphSize = textSize(66),
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xCC000000)),
                                    startY = size.height * 0.42f
                                )
                            )
                        }
                )
                // The same two numbers, in the same corner of the picture as on
                // every card: views on the left, then the answers. The owner's
                // sentence is about the forum's cover, and the thread's own cover
                // is a cover; a reader who has just come from the list finds them
                // exactly where they left them.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(topStart = EditorialShape.card, topEnd = EditorialShape.card))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x8C000000), Color.Transparent)
                            )
                        )
                )
                ForumCounters(
                    discussions = discussion.views,
                    replies = discussion.replies,
                    views = true,
                    answered = discussion.hasReplies,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(EditorialSpace.xxs)
                        .testTag("forum_thread_counters")
                )
                if (discussion.isOfficial) {
                    // The verified tick, in the cover's other top corner — the
                    // same place a card puts it, so the mark reads as one thing
                    // wherever a thread is drawn. No word anywhere: the tick is
                    // the badge.
                    VerifiedMark(
                        onImage = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("forum_thread_verified")
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            start = EditorialSpace.sm,
                            end = EditorialSpace.sm,
                            bottom = EditorialSpace.sm
                        ),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Text(
                        text = discussion.categoryTitle,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(12),
                        lineHeight = textSize(14),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = discussion.title,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(19),
                        lineHeight = textSize(22),
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(
                modifier = Modifier.padding(
                    start = EditorialSpace.sm,
                    end = EditorialSpace.sm,
                    top = EditorialSpace.sm,
                    bottom = EditorialSpace.xs
                )
            ) {
                ForumOpeningMeta(
                    discussion = discussion,
                    onAuthorClick = onAuthorClick
                )
            }
            Column(
                modifier = Modifier.padding(
                    start = EditorialSpace.sm,
                    end = EditorialSpace.sm,
                    bottom = EditorialSpace.sm
                ),
                verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)
            ) {
                Hairline()
                ForumBody(
                    html = discussion.body,
                    // The opening post folds on its words like an answer does;
                    // its pictures are previews under the text, not a reason to
                    // hide it.
                    expanded = expanded ||
                        forumBodyText(discussion.body).length <= FORUM_FOLD_CHARS,
                    canExpand = forumBodyText(discussion.body).length > FORUM_FOLD_CHARS,
                    onToggleExpand = onToggleExpand,
                    onOpenAttachment = onOpenAttachment,
                    testTag = "forum_opening_body"
                )
            }
        }
    }
}

/**
 * Under the cover: the creator's face on the left, their name with the date on
 * the next line.
 *
 * The numbers used to be held to the right of that pair and the verified tick
 * after them; both have moved onto the cover above ([ForumOpeningPost]), which is
 * where the owner wants the numbers and where a card already puts its tick. What
 * is left here is the one thing that belongs under a picture: who wrote it, and
 * when.
 */
@Composable
private fun ForumOpeningMeta(
    discussion: ForumDiscussion,
    onAuthorClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ForumAuthorRow(
            name = discussion.authorName,
            avatarUrl = discussion.authorAvatarUrl,
            date = discussion.createdAt,
            showTime = true,
            avatarSize = 38,
            nameSize = textSize(14),
            onClick = onAuthorClick
        )
    }
}

/**
 * উত্তর যোগ করুন — the one control a thread shows when nobody is writing in it.
 *
 * A button, and only a button: it sits in the corner over the page's own
 * background rather than inside a full-width bar with a tone of its own. The
 * owner's words were that the strip it used to live in "occupied BG over the
 * bottom of the page" — the page is a page, and the button is a control on it.
 * The scaffold still reserves the button's height, so nothing the thread says is
 * ever underneath it.
 */
@Composable
private fun ForumReplyLauncher(onClick: () -> Unit) {
    val tokens = LocalEditorialTokens.current
    Box(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(
                start = EditorialSpace.gutter,
                end = EditorialSpace.gutter,
                top = EditorialSpace.xs,
                bottom = EditorialSpace.xs
            )
            .testTag("forum_reply_launcher"),
        contentAlignment = Alignment.CenterEnd
    ) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            containerColor = tokens.accent,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 4.dp,
                pressedElevation = 8.dp
            ),
            modifier = Modifier.testTag("forum_reply_open")
        ) {
            Icon(
                imageVector = Icons.Default.Reply,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(EditorialSpace.xs))
            Text(
                text = t("উত্তর যোগ করুন"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(13.5),
                lineHeight = leading(13.5)
            )
        }
    }
}

/**
 * The reply box, once it has been asked for.
 *
 * It starts at [FORUM_COMPOSER_HEIGHT] — a reply is usually a line or two, and a
 * box the height of a paragraph is a box that has taken the thread off the
 * screen — and grows with what is written in it up to [FORUM_COMPOSER_MAX], after
 * which it scrolls inside itself. The keyboard lifts the whole strip
 * (`imePadding`) rather than covering it.
 *
 * Four buttons over the text — bold, italic, underline, a list — and nothing
 * else: the owner took the picture button out of this row, because files are
 * attached on the row under the box, where a picture cannot be dropped into the
 * middle of a sentence by a mistimed tap. [onCollapse] is the chevron that puts
 * the box away without posting anything; the draft stays where it is.
 */
@Composable
private fun ForumReplyComposer(
    body: String,
    onBodyChange: (String) -> Unit,
    attachments: List<ForumAttachment>,
    attaching: Boolean,
    onAttach: () -> Unit,
    onRemoveAttachment: (ForumAttachment) -> Unit,
    targetName: String?,
    /** True while the box holds an existing answer rather than a new one. */
    editing: Boolean = false,
    onClearTarget: () -> Unit,
    onCollapse: () -> Unit,
    posting: Boolean,
    error: String?,
    onSubmit: () -> Unit,
    controller: HtmlEditorController
) {
    val tokens = LocalEditorialTokens.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .testTag("forum_reply_box")
    ) {
        Column(
            modifier = Modifier.padding(
                start = EditorialSpace.sm,
                end = EditorialSpace.sm,
                top = EditorialSpace.xs,
                bottom = EditorialSpace.xs
            ),
            verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        editing -> tNow("উত্তর সম্পাদনা")
                        targetName != null -> tNow("{1} কে উত্তর", targetName)
                        else -> tNow("নতুন উত্তর")
                    },
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(12),
                    lineHeight = leading(12),
                    color = if (editing || targetName != null) tokens.accent else tokens.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("forum_reply_box_label")
                )
                if (targetName != null || editing) {
                    TextButton(
                        onClick = onClearTarget,
                        modifier = Modifier.testTag("forum_reply_target_clear")
                    ) {
                        Text(tNow("বাতিল"), fontFamily = LocalAppFont.current, fontSize = textSize(12), lineHeight = leading(12), color = tokens.inkMuted)
                    }
                }
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("forum_reply_collapse")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = tNow("লেখা বন্ধ করুন"),
                        modifier = Modifier.size(18.dp),
                        tint = tokens.inkMuted
                    )
                }
            }

            HtmlContentEditor(
                value = body,
                onValueChange = onBodyChange,
                editorHeight = FORUM_COMPOSER_HEIGHT,
                maxGrow = FORUM_COMPOSER_MAX,
                selectionPopup = false,
                compact = true,
                placeholder = tNow("উত্তর লিখুন…"),
                testTag = "forum_reply_field",
                controller = controller
            )

            // The files live here, on the row with the button that added them —
            // never over the formatting buttons, and never in the text.
            ForumAttachmentRow(
                attachments = attachments,
                attaching = attaching,
                onAttach = onAttach,
                onRemove = onRemoveAttachment,
                tagPrefix = "forum_reply"
            )

            error?.let { message ->
                Text(
                    text = message,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(11.5),
                    lineHeight = leading(11.5),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("forum_reply_error")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onSubmit,
                    enabled = !posting && ForumText.replyProblem(forumPlainText(body)) == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("forum_reply_submit")
                ) {
                    if (posting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(EditorialSpace.xxs))
                        Text(
                            text = tNow("পাঠান"),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * The paperclip, and what it has taken so far.
 *
 * Five files at most, pictures and PDFs: a picture is drawn as itself, small,
 * with a cross on its corner; a document is drawn as its icon and its file name,
 * because a page of text cannot be a thumbnail and a reader who attached three
 * PDFs has to be able to tell them apart. The cross is on every file, pictures
 * and documents alike, and taking one back never touches the others.
 *
 * [tagPrefix] lets the two composers that use this row — the reply box and the
 * new-thread composer — be driven apart in a UI test.
 */
@Composable
private fun ForumAttachmentRow(
    attachments: List<ForumAttachment>,
    attaching: Boolean,
    onAttach: () -> Unit,
    onRemove: (ForumAttachment) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
    ) {
        IconButton(
            onClick = onAttach,
            enabled = !attaching && ForumAttachmentUploader.canAdd(attachments.size),
            modifier = Modifier
                .size(32.dp)
                .testTag("${tagPrefix}_attach")
        ) {
            if (attaching) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = Icons.Default.AttachFile,
                    contentDescription = t("ফাইল সংযুক্ত করুন"),
                    modifier = Modifier.size(18.dp),
                    tint = tokens.inkMuted
                )
            }
        }
        attachments.forEach { file ->
            if (file.isPdf) {
                Surface(
                    shape = RoundedCornerShape(EditorialShape.thumb),
                    color = tokens.surfaceSunken,
                    modifier = Modifier.testTag("${tagPrefix}_attachment")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            start = EditorialSpace.xs,
                            end = EditorialSpace.xxs,
                            top = EditorialSpace.xxs,
                            bottom = EditorialSpace.xxs
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = file.label,
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(11.5),
                            lineHeight = leading(11.5),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 132.dp)
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.size(FORUM_ATTACHMENT_THUMB).testTag("${tagPrefix}_attachment")) {
                    PortalAsyncImage(
                        url = file.url,
                        contentDescription = file.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(EditorialShape.thumb))
                    )
                }
            }
            IconButton(
                onClick = { onRemove(file) },
                modifier = Modifier
                    .size(22.dp)
                    .testTag("${tagPrefix}_attachment_remove")
            ) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = t("সংযুক্তি সরান"),
                    modifier = Modifier
                        .size(14.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun ForumSignInPrompt(onSignInClick: () -> Unit) {
    val tokens = LocalEditorialTokens.current
    Surface(
        color = tokens.surfaceSunken,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("forum_reply_sign_in")
    ) {
        Row(
            modifier = Modifier.padding(EditorialSpace.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = t("উত্তর দিতে সাইন ইন করুন"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(14),
                    lineHeight = leading(14)
                )
                Text(
                    text = t("পড়া যায় সবার — লেখা যায় নিজের নামে।"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(11.5),
                    lineHeight = leading(11.5),
                    color = tokens.inkSoft
                )
            }
            Button(
                onClick = onSignInClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(t("সাইন ইন করুন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ForumLoading(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ForumInlineLoading() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(EditorialSpace.xs))
        Text(t("লোড হচ্ছে…"), fontFamily = LocalAppFont.current, fontSize = textSize(12), lineHeight = leading(12))
    }
}

private fun Set<String>.toggle(id: String): Set<String> =
    if (contains(id)) this - id else this + id

/**
 * The forum on a reader's own dashboard and public page: three counts and the
 * two lists behind them. Shared because both places answer the same question,
 * and a second copy would eventually answer it differently.
 */
@Composable
fun ForumActivityBlock(
    activity: ForumActivity,
    onOpenDiscussion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(EditorialSpace.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
        ) {
            ForumActivityCount(t("আলোচনা"), activity.discussions, Modifier.weight(1f))
            ForumActivityCount(t("উত্তর"), activity.replies, Modifier.weight(1f))
            ForumActivityCount(t("প্রতিক্রিয়া"), activity.reactions, Modifier.weight(1f))
        }
        if (!activity.hasAnything) {
            Text(
                text = t("এখনো ফোরামে কিছু লেখা হয়নি।"),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(12),
                lineHeight = leading(12),
                color = tokens.inkMuted
            )
        }
        activity.threads.forEach { thread ->
            Surface(
                border = cardBorder(),
                shape = RoundedCornerShape(EditorialShape.card),
                color = tokens.surfaceSunken,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(EditorialShape.card))
                    .clickable { onOpenDiscussion(thread.id) }
                    .testTag("forum_activity_thread_${thread.id}")
            ) {
                Column(
                    modifier = Modifier.padding(EditorialSpace.sm),
                    verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)
                ) {
                    Text(
                        text = thread.title,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = textSize(13.5),
                        lineHeight = leading(13.5),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${thread.categoryTitle} · ${formatBengaliDate(thread.createdAt)}",
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(10.5),
                        lineHeight = leading(10.5),
                        color = tokens.inkMuted
                    )
                    ForumCounters(
                        discussions = thread.views,
                        replies = thread.replies,
                        views = true,
                        answered = thread.replies > 0
                    )
                }
            }
        }
        activity.answers.take(5).forEach { answer ->
            Surface(
                border = cardBorder(),
                shape = RoundedCornerShape(EditorialShape.card),
                color = tokens.surfaceSunken,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(EditorialShape.card))
                    .clickable { onOpenDiscussion(answer.discussionId) }
                    .testTag("forum_activity_reply_${answer.id}")
            ) {
                Column(
                    modifier = Modifier.padding(EditorialSpace.sm),
                    verticalArrangement = Arrangement.spacedBy(EditorialSpace.xxs)
                ) {
                    Text(
                        text = answer.discussionTitle,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = textSize(13),
                        lineHeight = leading(13),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = answer.excerpt,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(12),
                        lineHeight = leading(12),
                        color = tokens.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = t("লাইক {1} ·", toBengaliNumeral(answer.likes)) +
                            t("একমত {1} ·", toBengaliNumeral(answer.agrees)) +
                            t("অপছন্দ {1} ·", toBengaliNumeral(answer.dislikes)) +
                            formatBengaliDateTime(answer.createdAt),
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(10.5),
                        lineHeight = leading(10.5),
                        color = tokens.inkMuted
                    )
                }
            }
        }
    }
}

/**
 * The reader's own forum work, as a dashboard card.
 *
 * [activity] is null until the call answers, and a failure is only ever "we do
 * not know" — the card says so and offers the forum itself, rather than showing
 * a zero that would read as "you have written nothing".
 */
@Composable
fun ForumCard(
    activity: ForumActivity?,
    onOpenForum: () -> Unit,
    onOpenThread: (String, String) -> Unit,
    /** Asked for a bigger page when the database has more than this card holds. */
    onLoadMore: (() -> Unit)? = null,
    loadingMore: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(EditorialShape.card),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(EditorialSpace.sm),
            verticalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Forum,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(EditorialSpace.xs))
                Text(
                    text = tNow("ফোরামে আপনার কাজ"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(15),
                    lineHeight = leading(15),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenForum, modifier = Modifier.testTag("dashboard_forum_open")) {
                    Text(
                        text = tNow("ফোরামে যান"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = textSize(12.5),
                        lineHeight = leading(12.5),
                        color = tokens.accent
                    )
                }
            }
            Hairline()
            if (activity == null) {
                Text(
                    text = tNow("ফোরামের হিসাব লোড হচ্ছে…"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12),
                    lineHeight = leading(12),
                    color = tokens.inkMuted
                )
            } else {
                ForumActivityBlock(
                    activity = activity,
                    onOpenDiscussion = { id -> onOpenThread(id, "") }
                )
                // Five items to a page, and the rest behind this button — which
                // is the owner's rule for the dashboard's forum section. The
                // database is asked again for a bigger window each time, so the
                // list is never a copy of what the app already had.
                if (onLoadMore != null) {
                    TextButton(
                        onClick = { if (!loadingMore) onLoadMore() },
                        enabled = !loadingMore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_forum_more")
                    ) {
                        if (loadingMore) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = tNow("আরও লোড করুন"),
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = textSize(12.5),
                                lineHeight = leading(12.5),
                                color = tokens.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumActivityCount(label: String, value: Int, modifier: Modifier = Modifier) {
    val tokens = LocalEditorialTokens.current
    Surface(
        border = cardBorder(),
        shape = RoundedCornerShape(EditorialShape.card),
        color = tokens.surfaceSunken,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = EditorialSpace.xs),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = toBengaliNumeral(value),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(16),
                lineHeight = leading(16),
                color = tokens.accent
            )
            Text(
                text = label,
                fontFamily = LocalAppFont.current,
                fontSize = textSize(10.5),
                lineHeight = leading(10.5),
                color = tokens.inkMuted
            )
        }
    }
}
