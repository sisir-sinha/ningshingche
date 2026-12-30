package com.ningshingche.app.ui.reader

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import kotlinx.coroutines.delay
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ningshingche.app.data.portal.ArticleDetail
import com.ningshingche.app.data.portal.ArticleSummary
import com.ningshingche.app.data.portal.AuthorRef
import com.ningshingche.app.data.portal.CommentItem
import com.ningshingche.app.data.portal.websiteArticleUrl
import com.ningshingche.app.data.remote.AuthorProfiles
import com.ningshingche.app.ui.components.DialogImeAdjustResize
import com.ningshingche.app.ui.components.ContentReportDialog
import com.ningshingche.app.ui.components.TermsConsentDialog
import com.ningshingche.app.ui.components.VerifiedBadge
import com.ningshingche.app.ui.components.rememberBookmarkStateFor
import com.ningshingche.app.ui.components.keyboardAvoidingPadding
import com.ningshingche.app.ui.editorial.ArticleRow
import com.ningshingche.app.ui.editorial.EditorialShape
import com.ningshingche.app.ui.editorial.EditorialSpace
import com.ningshingche.app.ui.editorial.ErrorState
import com.ningshingche.app.ui.editorial.Hairline
import com.ningshingche.app.ui.editorial.LoadingFeed
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.SectionHeader
import com.ningshingche.app.ui.editorial.formatBengaliDate
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.APP_LEADING
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.LocalAppFont
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

/**
 * How large an article's body opens, and how large the reader may make it.
 *
 * The body is the one text in the app that is not sized by `textSize` — the reader
 * sets it themselves, and the sheet names the number — so the default moved with
 * the rest of the app (18 → 20 sp) and the ceiling was raised, because the owner's
 * note was that the app reads small and a limit of 28 sp is not much room on a
 * long Bengali article. Both bounds now live here: the slider and the two buttons
 * read the same ones instead of each writing 14f..28f out.
 */
private const val DEFAULT_READER_SP = 20f
private val READER_SP_RANGE = 16f..34f

/**
 * Article Reading Screen for NingshingChe Reader.
 *
 * Features:
 * - The app font (the reader's Settings face) applied across all titles, buttons, links, and content
 * - Interactive Font Size and Line Spacing control
 * - Voice Synthesis (Text-to-Speech) player bar
 * - Small author image + 2-row layout (Row 1: Author name & designation, Row 2: Date)
 * - Clickable author navigating to Author profile
 * - WYSIWYG HTML article content rendering (headings, blockquotes, lists, bold/italic, code, links)
 * - 100% width images with tap-to-enlarge modal dialog and zoom/pan support
 * - Rounded category badge with fill color and border
 * - Clickable tag chips navigating to category/tag search
 * - Redesigned modern comment section with user avatars and feedback
 * - Tactile haptic vibration on long-press of links and tags
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleScreen(
    viewModel: ArticleViewModel,
    onBackClick: () -> Unit,
    onRelatedClick: (String) -> Unit,
    onCategoryClick: (String) -> Unit = { },
    onAuthorClick: (String) -> Unit = { },
    onTagClick: (String) -> Unit = { },
    isSignedIn: Boolean = false,
    onSignInClick: () -> Unit = {},
    scrollToComments: Boolean = false,
    /** Arriving from a notice (060+): the comment to light, "" = none. */
    highlightCommentId: String = "",
    /**
     * Play's UGC policy: the terms are accepted before anything is written. A
     * comment is UGC like a forum answer, so the same gate stands in front of the
     * comment form — and behind it, because a form that submits is the moment the
     * promise is made.
     */
    termsAccepted: Boolean = false,
    onAcceptTerms: (suspend () -> Boolean)? = null,
    consentKey: String = "",
    reportArticle: (suspend (String, String, String) -> Result<Boolean>)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    var fontSizeSp by remember { mutableFloatStateOf(DEFAULT_READER_SP) }
    var lineSpacingMultiplier by remember { mutableFloatStateOf(APP_LEADING) }
    var showFontSizeSheet by remember { mutableStateOf(false) }
    var showArticleReport by remember { mutableStateOf(false) }
    // Terms, once per install, on the way into the comment form.
    val scope = rememberCoroutineScope()
    val currentConsentKey by rememberUpdatedState(consentKey)
    var termsOk by remember(termsAccepted, consentKey) { mutableStateOf(termsAccepted) }
    var termsPrompt by remember(consentKey) { mutableStateOf(false) }
    var termsBusy by remember(consentKey) { mutableStateOf(false) }
    var termsError by remember(consentKey) { mutableStateOf<String?>(null) }

    var ttsPlayState by remember { mutableStateOf(TtsPlayState.IDLE) }
    var ttsErrorMessage by remember { mutableStateOf<String?>(null) }
    val ttsController = remember {
        ArticleTtsController(
            context = context,
            onStateChange = { newState -> ttsPlayState = newState },
            onError = { msg -> ttsErrorMessage = msg }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            ttsController.shutdown()
        }
    }

    val listState = rememberLazyListState()
    // Android Back while scrolled down first returns to the top of the article.
    RegisterScrollToTop {
        if (listState.canScrollBackward) {
            scope.launch { listState.animateScrollToItem(0) }
            true
        } else {
            false
        }
    }
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val readingProgress by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            if (totalItems <= 1) {
                0f
            } else {
                val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()
                if (lastVisibleItem == null) {
                    0f
                } else if (lastVisibleItem.index >= totalItems - 1) {
                    1f
                } else {
                    val firstVisibleIndex = listState.firstVisibleItemIndex.toFloat()
                    val firstVisibleOffset = listState.firstVisibleItemScrollOffset.toFloat()
                    val estimatedItemHeight = lastVisibleItem.size.toFloat().coerceAtLeast(1f)
                    val currentPosition = firstVisibleIndex + (firstVisibleOffset / estimatedItemHeight)
                    (currentPosition / (totalItems - 1).toFloat()).coerceIn(0f, 1f)
                }
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = { },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tNow("পেছনে"))
                        }
                    },
                    actions = {
                        // Voice Play/Pause button (before text control)
                        val readyArticle = (state as? ArticleUiState.Ready)?.article
                        IconButton(
                            onClick = {
                                if (readyArticle != null) {
                                    when (ttsPlayState) {
                                        TtsPlayState.PLAYING -> ttsController.pause()
                                        TtsPlayState.PAUSED -> ttsController.resume()
                                        TtsPlayState.INITIALIZING -> { /* waiting */ }
                                        TtsPlayState.IDLE, TtsPlayState.COMPLETED, TtsPlayState.ERROR -> {
                                            ttsErrorMessage = null
                                            ttsController.start(readyArticle.title, readyArticle.html)
                                        }
                                    }
                                }
                            },
                            enabled = readyArticle != null
                        ) {
                            when (ttsPlayState) {
                                TtsPlayState.INITIALIZING -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                TtsPlayState.PLAYING -> {
                                    Icon(
                                        imageVector = Icons.Default.Pause,
                                        contentDescription = tNow("ভয়েস থামান"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                TtsPlayState.PAUSED -> {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = tNow("ভয়েস পুনরায় চালু করুন"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                TtsPlayState.IDLE, TtsPlayState.COMPLETED, TtsPlayState.ERROR -> {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = tNow("ভয়েস শুনুন"),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Save / bookmark toggle (shared app-wide state)
                        val bookmarkState = readyArticle?.let { rememberBookmarkStateFor(it.summary.id) }
                        if (bookmarkState != null) {
                            IconButton(
                                onClick = bookmarkState.second,
                                modifier = Modifier.testTag("article_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (bookmarkState.first) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = if (bookmarkState.first) tNow("সংরক্ষণ বাতিল করুন") else tNow("সংরক্ষণ করুন"),
                                    tint = if (bookmarkState.first) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (reportArticle != null && readyArticle != null) {
                            IconButton(onClick = { showArticleReport = true }) {
                                Icon(Icons.Default.Flag, contentDescription = tNow("প্রবন্ধ রিপোর্ট করুন"))
                            }
                        }

                        // Font Size Control Button
                        IconButton(onClick = { showFontSizeSheet = true }) {
                            Icon(Icons.Default.FormatSize, contentDescription = tNow("অক্ষরের আকার"))
                        }

                        // Share Button
                        IconButton(onClick = {
                            val article = (state as? ArticleUiState.Ready)?.article ?: return@IconButton
                            val url = websiteArticleUrl(article.summary.websiteSlug, article.summary.websiteDate)
                            if (url == null) {
                                Toast.makeText(context, tNow("প্রবন্ধের লিংক পাওয়া যায়নি; শুধু শিরোনাম শেয়ার করা হচ্ছে।"), Toast.LENGTH_LONG).show()
                            }
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, listOfNotNull(article.title, url).joinToString("\n"))
                                putExtra(Intent.EXTRA_SUBJECT, article.title)
                            }
                            context.startActivity(Intent.createChooser(send, tNow("শেয়ার করুন")))
                        }) {
                            Icon(Icons.Default.Share, contentDescription = tNow("শেয়ার"))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                // Reading percentage bar as bottom border bar of the sticky top bar
                LinearProgressIndicator(
                    progress = { readingProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                )
            }
        },
    ) { padding ->
        val isRefreshing = (state as? ArticleUiState.Ready)?.isRefreshing == true

        Box(Modifier.fillMaxSize().padding(padding)) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize()
            ) {
                when (val current = state) {
                    ArticleUiState.Loading -> LoadingFeed()

                    is ArticleUiState.Error -> ErrorState(
                        message = current.message,
                        onRetry = { viewModel.retry() }
                    )

                    is ArticleUiState.Ready -> {
                        ArticleReaderContent(
                            article = current.article,
                            author = current.author,
                            comments = current.comments,
                            related = current.related,
                            padding = PaddingValues(0.dp),
                            fontSizeSp = fontSizeSp,
                            lineSpacingMultiplier = lineSpacingMultiplier,
                            listState = listState,
                            scrollToComments = scrollToComments,
                            highlightCommentId = highlightCommentId,
                            onRelatedClick = onRelatedClick,
                            onCategoryClick = onCategoryClick,
                            onAuthorClick = onAuthorClick,
                            onTagClick = onTagClick,
                            onOpenLink = { url ->
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                } catch (_: Exception) { }
                            },
                            onPostComment = {
                                if (!isSignedIn) onSignInClick()
                                else if (termsOk) viewModel.postComment() else termsPrompt = true
                            },
                            isSignedIn = isSignedIn,
                            onSignInClick = onSignInClick,
                            commentForm = viewModel.commentForm.collectAsState().value,
                            onCommentFormChange = viewModel::updateCommentForm,
                            commentStatus = viewModel.commentStatus.collectAsState().value,
                            isPostingComment = viewModel.isPostingComment.collectAsState().value,
                            viewerId = viewModel.currentUserId.collectAsState().value,
                            deletingCommentId = current.deletingCommentId,
                            onDeleteComment = viewModel::deleteComment
                        )

                        // Font Size & Spacing Bottom Sheet
                        if (showFontSizeSheet) {
                            FontSizeControlBottomSheet(
                                fontSizeSp = fontSizeSp,
                                lineSpacing = lineSpacingMultiplier,
                                onFontSizeChange = { fontSizeSp = it },
                                onLineSpacingChange = { lineSpacingMultiplier = it },
                                onReset = {
                                    fontSizeSp = DEFAULT_READER_SP
                                    lineSpacingMultiplier = APP_LEADING
                                },
                                onDismiss = { showFontSizeSheet = false }
                            )
                        }

                    }
                }
            }
            if (state is ArticleUiState.Ready && !keyboardVisible) {
                val jumpUp = listState.canScrollBackward
                val scrollable = listState.canScrollBackward || listState.canScrollForward
                // The top/bottom jump button eases in and out with the scroll
                // state instead of popping: it scales/fades in once the article
                // can scroll (and away when it fits on screen), and its arrow
                // cross-slides as the direction flips — the up arrow rises from
                // below, the down arrow sinks from above. Tapping it now
                // animates the scroll instead of jumping instantly.
                AnimatedVisibility(
                    visible = scrollable,
                    enter = fadeIn() + scaleIn(initialScale = 0.7f),
                    exit = fadeOut() + scaleOut(targetScale = 0.7f),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 16.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            scope.launch {
                                if (jumpUp) {
                                    listState.animateScrollToItem(0)
                                } else {
                                    val last = listState.layoutInfo.totalItemsCount - 1
                                    if (last >= 0) {
                                        // The negative offset scrolls past the final
                                        // item's start, so the list clamps to the very
                                        // bottom even if that item exceeds the viewport.
                                        listState.animateScrollToItem(last, scrollOffset = -100_000)
                                    }
                                }
                            }
                        },
                        enabled = scrollable,
                        modifier = Modifier.size(48.dp).testTag("article_jump_toggle")
                    ) {
                        AnimatedContent(
                            targetState = jumpUp,
                            transitionSpec = {
                                if (targetState) {
                                    (slideInVertically(initialOffsetY = { it / 2 }) + fadeIn()) togetherWith
                                        (slideOutVertically(targetOffsetY = { -it / 2 }) + fadeOut())
                                } else {
                                    (slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn()) togetherWith
                                        (slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut())
                                }
                            },
                            label = "article_jump_direction"
                        ) { up ->
                            Icon(
                                if (up) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (up) t("উপরে যান") else t("নিচে যান")
                            )
                        }
                    }
                }
            }
        }
    }

    val reportTarget = (state as? ArticleUiState.Ready)?.article?.id
    if (showArticleReport && reportTarget != null && reportArticle != null) {
        ContentReportDialog(
            title = t("প্রবন্ধ রিপোর্ট করুন"),
            onReport = { reason -> reportArticle(reportTarget, reason, "") },
            onReportWithNote = { reason, note -> reportArticle(reportTarget, reason, note) },
            onDismiss = { showArticleReport = false }
        )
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
                        val accepted = try { onAcceptTerms?.invoke() == true }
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
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ArticleReaderContent(
    article: ArticleDetail,
    author: AuthorRef?,
    comments: List<CommentItem>,
    related: List<ArticleSummary>,
    padding: PaddingValues,
    fontSizeSp: Float,
    lineSpacingMultiplier: Float,
    listState: LazyListState = rememberLazyListState(),
    scrollToComments: Boolean = false,
    highlightCommentId: String = "",
    onRelatedClick: (String) -> Unit,
    onCategoryClick: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onTagClick: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onPostComment: () -> Unit,
    isSignedIn: Boolean,
    onSignInClick: () -> Unit,
    commentForm: CommentFormState,
    onCommentFormChange: (CommentFormState) -> Unit,
    commentStatus: String?,
    isPostingComment: Boolean,
    viewerId: String = "",
    deletingCommentId: String = "",
    onDeleteComment: (String) -> Unit = {}
) {
    val tokens = LocalEditorialTokens.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var enlargedHeroImageUrl by remember { mutableStateOf<String?>(null) }

    val commentsIndex = remember(article.id, article.summary.imageUrl, article.summary.tags, article.videoLink, article.pdfLink) {
        var index = 0
        if (article.summary.imageUrl.isNotBlank()) index++
        index++ // header
        index++ // body
        if (article.summary.tags.isNotEmpty()) index++
        if (article.videoLink.isNotBlank() || article.pdfLink.isNotBlank()) index++
        index
    }
    LaunchedEffect(scrollToComments, commentsIndex, article.id) {
        if (!scrollToComments || highlightCommentId.isNotBlank()) return@LaunchedEffect
        kotlinx.coroutines.delay(400)
        listState.animateScrollToItem(commentsIndex.coerceAtLeast(0))
    }

    // A notice-arrived comment lights with a soft pulse for a few
    // seconds (060+); the list scroll lands on the comment itself.
    var highlightedComment by remember { mutableStateOf("") }
    var consumedComment by remember { mutableStateOf("") }
    val highlightDue = highlightCommentId.isNotBlank() &&
        comments.any { it.id == highlightCommentId }
    LaunchedEffect(highlightCommentId, comments) {
        val target = highlightCommentId
        if (target.isBlank() || target == consumedComment) return@LaunchedEffect
        val at = comments.indexOfFirst { it.id == target }
        if (at < 0) {
            if (scrollToComments) listState.animateScrollToItem(commentsIndex.coerceAtLeast(0))
            return@LaunchedEffect
        }
        consumedComment = target
        highlightedComment = target
        listState.animateScrollToItem(commentsIndex + at + 1)
        delay(1_000)
        if (highlightedComment == target) highlightedComment = ""
    }
    LaunchedEffect(highlightDue) {
        if (highlightDue) {
            delay(1_000)
            highlightedComment = ""
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(bottom = EditorialSpace.xxl)
    ) {
        // 1. Hero Image (100% width, tap to enlarge modal)
        if (article.summary.imageUrl.isNotBlank()) {
            item {
                FullWidthArticleImage(
                    url = article.summary.imageUrl,
                    alt = article.title,
                    onClick = { enlargedHeroImageUrl = article.summary.imageUrl },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        triggerTactileVibration(context)
                    },
                    modifier = Modifier.padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.sm)
                )
            }
        }

        // 2. Article Header (Category Badge, Publication Date, Title, Subtitle, Reading Stats, Author Profile)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.sm)
            ) {
                // Row with Category Pill and Publication Date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Category Pill with rounded border and fill color
                    ArticleCategoryPill(
                        categoryTitle = article.summary.categoryTitle,
                        categorySlug = article.summary.categorySlug.ifBlank { article.summary.categoryId.orEmpty() },
                        onClick = { onCategoryClick(it) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            triggerTactileVibration(context)
                        }
                    )

                    // Publishing date on Title section
                    if (article.summary.publishedDate.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(tokens.surfaceSunken)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = tokens.accent
                            )
                            Text(
                                text = formatBengaliDate(article.summary.publishedDate).ifBlank { article.summary.publishedDate },
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(12),
                                lineHeight = leading(12),
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(EditorialSpace.sm))

                // Headline
                Text(
                    text = article.title,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(26),
                    lineHeight = leading(26),
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Subtitle / Lede
                if (article.summary.subTitle.isNotBlank()) {
                    Spacer(Modifier.height(EditorialSpace.xs))
                    Text(
                        text = article.summary.subTitle,
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(17),
                        lineHeight = leading(17),
                        color = tokens.inkSoft
                    )
                }

                // Views below the title, when available.
                if (article.summary.viewsCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(top = EditorialSpace.xs, bottom = EditorialSpace.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = tokens.inkMuted
                        )
                        Text(
                            text = tNow("{1} বার পঠিত", toBengaliNumeral(article.summary.viewsCount.toInt())),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(12),
                            lineHeight = leading(12),
                            color = tokens.inkMuted
                        )
                    }
                }

                Spacer(Modifier.height(EditorialSpace.xs))

                // Author image (small, left col) + Name & Designation (right col)
                ArticleAuthorMetaCard(
                    authorName = article.summary.authorName,
                    authorId = article.summary.authorId.orEmpty(),
                    authorImageUrl = author?.imageUrl ?: article.summary.authorImageUrl,
                    authorDesignation = author?.designation.orEmpty(),
                    isVerified = author?.isVerified == true || AuthorProfiles.isOfficial(author?.imageUrl ?: article.summary.authorImageUrl),
                    onAuthorClick = { onAuthorClick(it) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        triggerTactileVibration(context)
                    }
                )

                Spacer(Modifier.height(EditorialSpace.md))
                Hairline()
            }
        }

        // 3. Article Content (WYSIWYG HTML rendering)
        item {
            RichHtmlArticleBody(
                html = article.html,
                fontSizeSp = fontSizeSp,
                lineSpacingMultiplier = lineSpacingMultiplier,
                onOpenLink = onOpenLink,
                modifier = Modifier.padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.sm)
            )
        }

        // 4. Tags as Clickable Links
        if (article.summary.tags.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.md)
                ) {
                    Text(
                        text = tNow("ট্যাগসমূহ"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(14),
                        lineHeight = leading(14),
                        color = tokens.inkMuted
                    )
                    Spacer(Modifier.height(EditorialSpace.xs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        article.summary.tags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(EditorialShape.chip),
                                color = tokens.surfaceSunken,
                                border = BorderStroke(1.dp, tokens.rule),
                                modifier = Modifier.combinedClickable(
                                    onClick = { onTagClick(tag) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        triggerTactileVibration(context)
                                    }
                                )
                            ) {
                                Text(
                                    text = "#$tag",
                                    fontFamily = LocalAppFont.current,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = textSize(13),
                                    lineHeight = leading(13),
                                    color = tokens.accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Media attachments (Video / PDF)
        if (article.videoLink.isNotBlank() || article.pdfLink.isNotBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.sm),
                    horizontalArrangement = Arrangement.spacedBy(EditorialSpace.sm)
                ) {
                    if (article.videoLink.isNotBlank()) {
                        FilledTonalButton(
                            onClick = { onOpenLink(article.videoLink) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tNow("ভিডিও দেখুন"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (article.pdfLink.isNotBlank()) {
                        FilledTonalButton(
                            onClick = { onOpenLink(article.pdfLink) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tNow("পিডিএফ বই"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 6. Comments Section (Redesigned)
        item {
            Hairline(modifier = Modifier.padding(vertical = EditorialSpace.md))
            SectionHeader(
                title = tNow("মন্তব্য"),
                subtitle = if (comments.isEmpty()) tNow("এখনো কোনো মন্তব্য নেই") else tNow("{1}টি মন্তব্য", comments.size)
            )
        }

        if (comments.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.surfaceSunken,
                    border = BorderStroke(1.dp, tokens.rule.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.xs)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Comment,
                            contentDescription = null,
                            tint = tokens.inkMuted,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tNow("প্রথম মন্তব্যটি আপনিই লিখুন।"),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(15),
                            lineHeight = leading(15),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = tNow("আপনার নতুন মন্তব্য এখানেই প্রকাশিত হবে।"),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(13),
                            lineHeight = leading(13),
                            color = tokens.inkMuted
                        )
                    }
                }
            }
        } else {
            items(comments, key = { it.id }) { comment ->
                ModernCommentCard(
                    highlighted = comment.id == highlightedComment || comment.id == highlightCommentId,
                    comment = comment,
                    mine = viewerId.isNotBlank() && comment.userId == viewerId,
                    deleting = deletingCommentId == comment.id,
                    onDeleteComment = onDeleteComment
                )
            }
        }

        // Guests can read the conversation but cannot open the posting form.
        item {
            if (isSignedIn) {
                ArticleCommentForm(
                    form = commentForm,
                    status = commentStatus,
                    isPosting = isPostingComment,
                    onFormChange = onCommentFormChange,
                    onSubmit = onPostComment
                )
            } else {
                CommentSignInPrompt(onSignInClick)
            }
        }

        // 7. Related Articles
        if (related.isNotEmpty()) {
            item {
                Spacer(Modifier.height(EditorialSpace.md))
                SectionHeader(title = tNow("এগুলোও পড়ুন"))
            }
            items(related, key = { it.id }) { articleSummary ->
                ArticleRow(
                    article = articleSummary,
                    onClick = { onRelatedClick(articleSummary.id) }
                )
                Hairline(modifier = Modifier.padding(horizontal = EditorialSpace.gutter))
            }
        }
    }

    // Modal dialog for hero image enlargement
    enlargedHeroImageUrl?.let { url ->
        ImageEnlargeModal(
            imageUrl = url,
            onDismiss = { enlargedHeroImageUrl = null }
        )
    }
}

/**
 * Category badge on the article with rounded border and fill color.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArticleCategoryPill(
    categoryTitle: String,
    categorySlug: String,
    onClick: (String) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tokens.accentSoft,
        border = BorderStroke(1.2.dp, tokens.accent.copy(alpha = 0.45f)),
        modifier = modifier.combinedClickable(
            onClick = { onClick(categorySlug) },
            onLongClick = onLongClick
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(tokens.accent)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = categoryTitle,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(13),
                lineHeight = leading(13),
                color = tokens.accent
            )
        }
    }
}

/**
 * Author & Metadata Row:
 * Left Column: Small Author Image (no badge overlay)
 * Right Column:
 *   - Row 1: Author name & verified badge
 *   - Row 2: Author designation
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArticleAuthorMetaCard(
    authorName: String,
    authorId: String,
    authorImageUrl: String,
    authorDesignation: String,
    isVerified: Boolean,
    onAuthorClick: (String) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    val resolvedAvatar = remember(authorName, authorImageUrl) {
        AuthorProfiles.resolve(authorName, authorImageUrl)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tokens.surfaceSunken.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, tokens.rule.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onAuthorClick(authorId) },
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Column: Small Author Image (Clean avatar, no badge overlay)
            AsyncImage(
                model = resolvedAvatar,
                contentDescription = authorName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, tokens.accent.copy(alpha = 0.4f), CircleShape)
                    .background(tokens.accentSoft)
            )

            Spacer(Modifier.width(12.dp))

            // Right Column:
            Column(modifier = Modifier.weight(1f)) {
                // Row 1: Author name & Verified Badge (Badge stays ONLY on name)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = authorName,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(16),
                        lineHeight = leading(16),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isVerified) {
                        VerifiedBadge(size = 15.dp)
                    }
                }

                Spacer(Modifier.height(2.dp))

                val designationText = authorDesignation.ifBlank { tNow("লেখক • নিংশিং চে") }
                Text(
                    text = designationText,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    color = tokens.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun CommentSignInPrompt(onSignInClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth().padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.md)
            .testTag("comment_sign_in_prompt")
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t("মন্তব্য করতে সাইন ইন করুন।"), fontFamily = LocalAppFont.current,
                fontSize = textSize(15), lineHeight = leading(15))
            Button(onClick = onSignInClick, modifier = Modifier.testTag("comment_sign_in_button")) {
                Text(t("সাইন ইন"), fontFamily = LocalAppFont.current, fontSize = textSize(15), lineHeight = leading(15))
            }
        }
    }
}

/**
 * Modern Highlighted Comment Card with left accent strip, user avatar badge, app-font typography, and clean contrast.
 */
@Composable
private fun ModernCommentCard(
    comment: CommentItem,
    mine: Boolean = false,
    highlighted: Boolean = false,
    deleting: Boolean = false,
    onDeleteComment: (String) -> Unit = {}
) {
    val tokens = LocalEditorialTokens.current
    var confirmingDelete by remember(comment.id) { mutableStateOf(false) }

    // A comment its writer removed stays as their mark (057): the name, and
    // that they removed it — never the words, and nothing left to tap.
    if (comment.status == "Deleted") {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.2.dp, tokens.accent.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EditorialSpace.gutter, vertical = 6.dp)
                .testTag("article_comment_deleted")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                CommenterAvatar(name = comment.name, avatarUrl = comment.avatarUrl, size = 36.dp)
                Text(
                    text = t("{1} মন্তব্য মুছে ফেলেছেন।", comment.name),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    color = tokens.inkMuted
                )
            }
        }
        return
    }

    var commentPulse by remember(comment.id) { mutableStateOf(false) }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            commentPulse = true
            delay(250)
            commentPulse = false
            delay(250)
            commentPulse = true
            delay(250)
            commentPulse = false
        }
    }
    val commentTint by animateColorAsState(
        targetValue = if (highlighted && commentPulse) tokens.accentSoft else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(220),
        label = "commentHighlight"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = commentTint,
        border = BorderStroke(1.2.dp, tokens.accent.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Left accent highlight strip, drawn at the card's own
                // height: a fillMaxHeight box cannot know it in a lazy list.
                .drawBehind {
                    drawRect(
                        color = tokens.accent,
                        topLeft = Offset.Zero,
                        size = Size(4.dp.toPx(), size.height)
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .padding(start = 18.dp, top = 14.dp, end = 14.dp, bottom = 14.dp)
                    .weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CommenterAvatar(
                            name = comment.name,
                            avatarUrl = comment.avatarUrl,
                            size = 40.dp
                        )

                        Column {
                            Text(
                                text = comment.name,
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(15),
                                lineHeight = leading(15),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (comment.address.isNotBlank()) {
                                Text(
                                    text = comment.address,
                                    fontFamily = LocalAppFont.current,
                                    fontSize = textSize(12),
                                    lineHeight = leading(12),
                                    color = tokens.inkMuted
                                )
                            }
                        }
                    }

                    if (comment.createdAt.isNotBlank() || comment.isEdited) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = tokens.surfaceSunken,
                            border = BorderStroke(0.8.dp, tokens.rule)
                        ) {
                            Text(
                                text = (formatBengaliDate(comment.createdAt) + if (comment.isEdited) " · " + tNow("সম্পাদিত") else ""),
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(11.5),
                                lineHeight = leading(11.5),
                                color = tokens.inkMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = comment.content,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(14.5),
                    lineHeight = leading(14.5),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.95f)
                )

                // The writer's own remove: asked once, in place, like the
                // forum's answers — never a dialog over the comment.
                if (mine) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (confirmingDelete) {
                            Text(
                                text = t("মুছে ফেলবেন?"),
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(12.5),
                                lineHeight = leading(12.5),
                                color = tokens.inkMuted,
                                modifier = Modifier.weight(1f)
                            )
                            if (deleting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                TextButton(
                                    onClick = { onDeleteComment(comment.id) },
                                    modifier = Modifier.testTag("article_comment_delete_yes")
                                ) {
                                    Text(
                                        t("হ্যাঁ"),
                                        fontFamily = LocalAppFont.current,
                                        fontSize = textSize(13),
                                        lineHeight = leading(13),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                TextButton(
                                    onClick = { confirmingDelete = false },
                                    modifier = Modifier.testTag("article_comment_delete_no")
                                ) {
                                    Text(
                                        "না",
                                        fontFamily = LocalAppFont.current,
                                        fontSize = textSize(13),
                                        lineHeight = leading(13),
                                        color = tokens.inkMuted
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = { confirmingDelete = true },
                                enabled = !deleting,
                                modifier = Modifier.testTag("article_comment_delete")
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    t("মুছে ফেলুন"),
                                    fontFamily = LocalAppFont.current,
                                    fontSize = textSize(13),
                                    lineHeight = leading(13),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontSizeControlBottomSheet(
    fontSizeSp: Float,
    lineSpacing: Float,
    onFontSizeChange: (Float) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = LocalEditorialTokens.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        DialogImeAdjustResize()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .keyboardAvoidingPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = t("পঠন সেটিংস (Font & Spacing)"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(18),
                    lineHeight = leading(18),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onReset) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = t("রিসেট"),
                        tint = tokens.accent
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Font Size Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = t("অক্ষরের আকার"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(15),
                    lineHeight = leading(15)
                )
                Text(
                    text = "${fontSizeSp.toInt()} sp",
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(14),
                    lineHeight = leading(14),
                    color = tokens.accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = { onFontSizeChange((fontSizeSp - 1f).coerceIn(READER_SP_RANGE)) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = t("ছোট করুন"))
                }
                Slider(
                    value = fontSizeSp,
                    onValueChange = onFontSizeChange,
                    valueRange = READER_SP_RANGE,
                    steps = 13,
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.accent,
                        activeTrackColor = tokens.accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                FilledTonalIconButton(
                    onClick = { onFontSizeChange((fontSizeSp + 1f).coerceIn(READER_SP_RANGE)) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = t("বড় করুন"))
                }
            }

            Spacer(Modifier.height(12.dp))

            // Line Spacing Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = t("লাইনের ফাঁক (Line Spacing)"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = textSize(15),
                    lineHeight = leading(15)
                )
                Text(
                    text = String.format("%.1fx", lineSpacing),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(14),
                    lineHeight = leading(14),
                    color = tokens.accent
                )
            }

            Slider(
                value = lineSpacing,
                onValueChange = onLineSpacingChange,
                valueRange = 1.3f..2.2f,
                colors = SliderDefaults.colors(
                    thumbColor = tokens.accent,
                    activeTrackColor = tokens.accent
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            // Live Preview Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tokens.surfaceSunken,
                border = BorderStroke(1.dp, tokens.rule),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = t("লাইভ প্রিভিউ (কালপুরুষ ফন্ট):"),
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(12),
                        lineHeight = leading(12),
                        color = tokens.inkMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = t("বিষ্ণুপ্রিয়া মণিপুরি ভাষা ও সংস্কৃতির ডিজিটাল সংকলন — নিংশিং চে।"),
                        fontFamily = LocalAppFont.current,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * lineSpacing).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
