package com.ningshingche.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import com.ningshingche.app.R
import com.ningshingche.app.data.music.MusicGenres
import com.ningshingche.app.data.music.UserPlaylist
import com.ningshingche.app.data.portal.MusicTrack
import com.ningshingche.app.playback.MusicController
import com.ningshingche.app.playback.MusicPlayerUiState
import com.ningshingche.app.playback.RepeatMode
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.SocialEmbedPlayer
import com.ningshingche.app.ui.theme.BrandGoldLight
import com.ningshingche.app.ui.theme.BrandIndigo
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.Panel
import com.ningshingche.app.ui.theme.PanelDeep
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow
import com.ningshingche.app.ui.editorial.toBengaliNumeral

val LocalMusicController = staticCompositionLocalOf<MusicController> {
    error("MusicController is not provided")
}

private enum class PlayerSheet { None, Menu, Playlist, Details, Sleep, NewPlaylist }

/** How far the player has to be pulled down before letting go puts it away. */
private val PlayerMinimizeDrag = 110.dp

/** Drag on the artwork that covers the whole volume range, quiet to loud. */
private val CoverVolumeDrag = 260.dp

/**
 * Drag on the artwork that counts as "put the player away" instead of a volume
 * change. Longer than [PlayerMinimizeDrag] because the artwork's own gesture is
 * volume, and only a deliberate pull should mean minimize there.
 */
private val CoverMinimizeDrag = 190.dp

@Composable
fun MusicMiniPlayerBar(controller: MusicController, aboveBottomNavigation: Boolean = false) {
    val state by controller.state.collectAsState()
    if (!state.visible || state.expanded || state.track == null) return
    MiniMusicPlayer(
        state = state,
        onExpand = controller::expand,
        onToggle = controller::togglePlayPause,
        onNext = controller::skipNext,
        onDismiss = controller::dismiss,
        aboveBottomNavigation = aboveBottomNavigation
    )
}

@Composable
fun MusicFullPlayerOverlay(
    controller: MusicController,
    /** Opens the singer's page; the player collapses itself first. */
    onArtistClick: (String) -> Unit = {},
    /** Opens the album's page; the player collapses itself first. */
    onAlbumClick: (String) -> Unit = {},
    /** Opens the genre's page; the player collapses itself first. */
    onGenreClick: (String) -> Unit = {},
    /** First-time tutorial gate: true once the reader has seen it (or skipped). */
    musicTutorialComplete: Boolean = true,
    /** Persists tutorial completion when the walkthrough ends or is skipped. */
    onMusicTutorialFinished: () -> Unit = {}
) {
    val state by controller.state.collectAsState()
    if (!state.visible || state.track == null) return

    LaunchedEffect(state.statusMessage) {
        if (!state.statusMessage.isNullOrBlank()) {
            delay(2800)
            controller.clearStatus()
        }
    }

    AnimatedVisibility(
        visible = state.expanded,
        enter = fadeIn() + slideInVertically { it / 6 },
        exit = fadeOut() + slideOutVertically { it / 6 },
        modifier = Modifier.fillMaxSize()
    ) {
        FullMusicPlayer(
            controller = controller,
            state = state,
            onArtistClick = onArtistClick,
            onAlbumClick = onAlbumClick,
            onGenreClick = onGenreClick,
            musicTutorialComplete = musicTutorialComplete,
            onMusicTutorialFinished = onMusicTutorialFinished
        )
    }
}

@Composable
private fun MiniMusicPlayer(
    state: MusicPlayerUiState,
    onExpand: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    aboveBottomNavigation: Boolean
) {
    val track = state.track ?: return
    val tokens = LocalEditorialTokens.current
    val progress = if (state.durationMs > 0) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 12.dp,
        // The bottom navigation owns the system inset when present. Otherwise
        // the player applies it inside the surface so its background reaches
        // the edge of the screen.
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = if (aboveBottomNavigation) Modifier else Modifier.navigationBarsPadding()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(tokens.rule)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.dp)
                        .background(tokens.accent)
                )
            }
            // Compact strip: the bar only has to say what is playing and give
            // pause / next / close, so it stays as short as the controls allow.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArt(url = track.thumbnailUrl, modifier = Modifier.size(42.dp), corner = 8.dp, placeholderSize = 22.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(14),
                        lineHeight = leading(14),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = track.artist.ifBlank { tNow("নিংশিং চে") },
                        fontFamily = LocalAppFont.current,
                        fontSize = textSize(11),
                        lineHeight = leading(11),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = tokens.inkMuted
                    )
                }
                MiniPlayerButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) t("বিরতি") else t("চালান"),
                        tint = tokens.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                MiniPlayerButton(onClick = onNext, enabled = state.hasNext) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = t("পরের গান"),
                        tint = if (state.hasNext) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                MiniPlayerButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = t("বন্ধ করুন"),
                        tint = tokens.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * A 40dp control for the mini bar.
 *
 * [IconButton] cannot be shrunk: it enforces a 48dp minimum touch target
 * whatever size modifier it is given, which alone would keep the bar taller
 * than the artwork. The mini bar is a glanceable control strip, so it trades
 * the full touch target for height — the icons are tinted by the caller, so
 * the disabled state still reads correctly.
 */
@Composable
private fun MiniPlayerButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun FullMusicPlayer(
    controller: MusicController,
    state: MusicPlayerUiState,
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onGenreClick: (String) -> Unit = {},
    musicTutorialComplete: Boolean = true,
    onMusicTutorialFinished: () -> Unit = {}
) {
    val track = state.track ?: return
    var showQueue by remember { mutableStateOf(false) }
    BackHandler(onBack = {
        when {
            showQueue -> showQueue = false
            else -> controller.collapse()
        }
    })

    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var sheet by remember { mutableStateOf(PlayerSheet.None) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var gestureHint by remember { mutableStateOf<String?>(null) }
    // Volume read-out shown while the artwork is dragged: -1f means nothing to
    // show, which is how the HUD hides itself without a second flag.
    var volumeHud by remember { mutableFloatStateOf(-1f) }
    var minimizeHint by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val minimizePx = with(density) { PlayerMinimizeDrag.toPx() }
    LaunchedEffect(gestureHint) {
        if (gestureHint != null) {
            delay(700)
            gestureHint = null
        }
    }
    LaunchedEffect(volumeHud, minimizeHint) {
        if (volumeHud < 0f && !minimizeHint) return@LaunchedEffect
        delay(900)
        volumeHud = -1f
        minimizeHint = false
    }
    val duration = state.durationMs.coerceAtLeast(1L)
    val sliderValue = if (dragging) dragValue else state.positionMs.toFloat().coerceIn(0f, duration.toFloat())
    val playlists by controller.library.playlists().collectAsState(initial = emptyList())

    // First-time player tutorial: spotlight steps over the real controls,
    // gated by the persisted flag held by NavHost. Settings can replay it,
    // which clears the flag and reopens the player. Step targets are recorded
    // by `tutorialAnchor` as the controls are laid out.
    val tutorialTargets = remember { mutableStateMapOf<String, Rect>() }
    val tutorialSteps = remember(track.id) { playerTutorialSteps(track) }
    var tutorialStep by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        if (!musicTutorialComplete && tutorialStep < 0) tutorialStep = 0
    }
    val finishTutorial = {
        tutorialStep = -1
        onMusicTutorialFinished()
    }
    val queue = state.queue.ifEmpty { listOf(track) }
    val playingIndex = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = playingIndex, pageCount = { queue.size.coerceAtLeast(1) })

    LaunchedEffect(track.id, queue.size) {
        val index = queue.indexOfFirst { it.id == track.id }
        if (index >= 0 && pagerState.currentPage != index && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(index)
        }
    }
    LaunchedEffect(pagerState, queue) {
        snapshotFlow { Triple(pagerState.currentPage, pagerState.currentPageOffsetFraction, pagerState.isScrollInProgress) }
            .collect { (page, fraction, scrolling) ->
                if (scrolling || abs(fraction) > 0.02f) return@collect
                val item = queue.getOrNull(page) ?: return@collect
                if (item.id != controller.state.value.track?.id) {
                    controller.playQueueItem(item)
                }
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = offsetY }
            .background(
                Brush.verticalGradient(
                    listOf(PanelDeep, BrandIndigo, PanelDeep)
                )
            )
            .pointerInput(showQueue, state.showVideo, minimizePx) {
                // The embedded player owns vertical touches while video is up:
                // seeking must not accidentally minimize and destroy WebView.
                if (showQueue || state.showVideo) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = {
                        // A drag this long is a minimize, and the offset is
                        // left where the finger stopped so the exit animation
                        // carries on from there.
                        if (offsetY > minimizePx) controller.collapse()
                        // Either way the offset is released rather than
                        // snapped back to zero: resetting it on release put the
                        // player back at the top for a frame right before the
                        // exit animation took it down, which read as the sheet
                        // bouncing on the way out.
                        if (offsetY > 0f) {
                            val from = offsetY
                            scope.launch {
                                animate(from, 0f, animationSpec = tween(300)) { value, _ ->
                                    offsetY = value
                                }
                            }
                        }
                    },
                    onVerticalDrag = { change, amount ->
                        if (amount > 0f || offsetY > 0f) {
                            change.consume()
                            offsetY = (offsetY + amount).coerceAtLeast(0f)
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 4.dp)
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.35f))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = controller::collapse) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = t("ছোট করুন"),
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = t("এখন বাজছে"),
                        fontFamily = LocalAppFont.current,
                        color = BrandGoldLight,
                        fontSize = textSize(13),
                        lineHeight = leading(13),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { sheet = PlayerSheet.Menu }, modifier = Modifier.tutorialAnchor("menu", tutorialTargets)) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = t("আরও"),
                            tint = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                userScrollEnabled = !state.showVideo,
                beyondViewportPageCount = 1
            ) { page ->
                val pageTrack = queue.getOrNull(page) ?: track
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp)
                    ) {
                        // The full song name on one line at the top: centred
                        // while it fits, running as a marquee only when it is
                        // wider than the player.
                        var titleOverflows by remember(pageTrack.id, pageTrack.title) { mutableStateOf(false) }
                        Text(
                            text = pageTrack.title,
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(22),
                            lineHeight = leading(22),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            textAlign = TextAlign.Center,
                            // A short title simply sits centred; the marquee
                            // (latched on once measured too wide) only runs
                            // for names that do not fit on one line.
                            onTextLayout = {
                                if (!titleOverflows) titleOverflows = it.hasVisualOverflow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (titleOverflows) Modifier.basicMarquee() else Modifier)
                        )
                        // The singer's name alone, centred — no "Singer:"
                        // label and no icon — and a link to their page.
                        Text(
                            text = pageTrack.artist.ifBlank { tNow("নিংশিং চে") },
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(15),
                            lineHeight = leading(15),
                            color = BrandGoldLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .clickable(enabled = pageTrack.artist.isNotBlank()) {
                                    controller.collapse()
                                    onArtistClick(pageTrack.artist)
                                }
                                .tutorialAnchor("artist", tutorialTargets, pageTrack.id == track.id)
                        )
                        // The count the database keeps. For the playing track it
                        // is the live one from the view RPC; for the pages either
                        // side of it, the count their catalogue row carried.
                        val viewsForPage = if (pageTrack.id == track.id) {
                            state.viewsCount.coerceAtLeast(pageTrack.viewsCount)
                        } else {
                            pageTrack.viewsCount
                        }
                        // Album under the singer, centred, as a link to its
                        // page (white, no underline, like the singer's line).
                        // The genre is not shown in this header any more; it
                        // is still listed (bordered, tappable) in the song
                        // details sheet.
                        if (pageTrack.album.isNotBlank()) {
                            Text(
                                text = pageTrack.album,
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(13),
                                lineHeight = leading(13),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 3.dp)
                                    .clickable {
                                        controller.collapse()
                                        onAlbumClick(pageTrack.album)
                                    }
                                    .tutorialAnchor("album", tutorialTargets, pageTrack.id == track.id)
                            )
                        }
                        // The listen count on its own line, centred under
                        // the album.
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = t("{1} বার শোনা হয়েছে", toBengaliNumeral(viewsForPage)),
                                fontFamily = LocalAppFont.current,
                                fontSize = textSize(12),
                                lineHeight = leading(12),
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                    }
                    TrackCoverCanvas(
                        pageTrack = pageTrack,
                        isCurrent = pageTrack.id == track.id,
                        state = state,
                        controller = controller,
                        gestureHint = gestureHint,
                        onGestureHint = { gestureHint = it },
                        onVolumeHud = { volumeHud = it },
                        onMinimizeDrag = { delta ->
                            // The pull on the artwork keeps moving the sheet, so
                            // the two gestures look like the same one.
                            minimizeHint = true
                            offsetY = (offsetY + delta).coerceAtLeast(0f)
                        },
                        onMinimizeFinish = {
                            minimizeHint = false
                            controller.collapse()
                            val from = offsetY
                            if (from > 0f) {
                                scope.launch {
                                    animate(from, 0f, animationSpec = tween(300)) { value, _ ->
                                        offsetY = value
                                    }
                                }
                            }
                        },
                        tutorialAnchors = tutorialTargets,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 10.dp)
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerIcon(
                    icon = if (state.liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    tint = if (state.liked) Color(0xFFFF6B81) else Color.White,
                    label = t("পছন্দ"),
                    modifier = Modifier.tutorialAnchor("like", tutorialTargets),
                ) { controller.toggleLike() }
                PlayerIcon(
                    icon = Icons.Default.Shuffle,
                    tint = if (state.shuffle) BrandGoldLight else Color.White.copy(alpha = 0.7f),
                    label = t("শাফেল")
                ) { controller.toggleShuffle() }
                PlayerIcon(
                    icon = if (state.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    tint = if (state.repeatMode == RepeatMode.OFF) Color.White.copy(alpha = 0.7f) else BrandGoldLight,
                    label = t("রিপিট")
                ) { controller.cycleRepeat() }
                PlayerIcon(
                    icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                    tint = if (state.autoPlay) BrandGoldLight else Color.White.copy(alpha = 0.7f),
                    label = t("অটোপ্লে")
                ) { controller.toggleAutoPlay() }
                PlayerIcon(
                    icon = Icons.Default.Download,
                    tint = if (state.offline) BrandGoldLight else Color.White.copy(alpha = 0.7f),
                    label = t("ডাউনলোড"),
                    modifier = Modifier.tutorialAnchor("download", tutorialTargets),
                ) { controller.saveCurrentOffline() }
                PlayerIcon(
                    icon = Icons.Default.Lyrics,
                    tint = if (state.showLyrics) BrandGoldLight else Color.White.copy(alpha = 0.7f),
                    label = t("লিরিক"),
                    modifier = Modifier.tutorialAnchor("lyrics", tutorialTargets),
                ) { controller.toggleLyrics() }
            }

            Slider(
                modifier = Modifier.tutorialAnchor("seek", tutorialTargets),
                value = sliderValue,
                onValueChange = {
                    dragging = true
                    dragValue = it
                },
                onValueChangeFinished = {
                    dragging = false
                    controller.seekTo(dragValue.toLong())
                },
                valueRange = 0f..duration.toFloat(),
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(BrandGoldLight)
                    )
                },
                track = { sliderState ->
                    SliderDefaults.Track(
                        sliderState = sliderState,
                        modifier = Modifier.height(3.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = BrandGoldLight,
                            activeTrackColor = BrandGoldLight,
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                        )
                    )
                },
                colors = SliderDefaults.colors(
                    thumbColor = BrandGoldLight,
                    activeTrackColor = BrandGoldLight,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatMs(sliderValue.toLong()), color = Color.White.copy(alpha = 0.85f), fontSize = textSize(15), lineHeight = leading(15), fontWeight = FontWeight.SemiBold)
                Text(formatMs(duration), color = Color.White.copy(alpha = 0.85f), fontSize = textSize(15), lineHeight = leading(15), fontWeight = FontWeight.SemiBold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.tutorialAnchor("sleep", tutorialTargets)) {
                    SleepTimerControl(
                        untilMs = state.sleepUntilMs,
                        onClick = { sheet = PlayerSheet.Sleep }
                    )
                }
                IconButton(onClick = controller::skipPrevious, modifier = Modifier.size(56.dp).tutorialAnchor("prev", tutorialTargets)) {
                    Icon(Icons.Default.SkipPrevious, t("আগের গান"), tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Surface(
                    onClick = controller::togglePlayPause,
                    shape = CircleShape,
                    color = BrandGoldLight,
                    modifier = Modifier.size(76.dp).tutorialAnchor("playpause", tutorialTargets)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isPlaying) t("বিরতি") else t("চালান"),
                            tint = PanelDeep,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                IconButton(onClick = controller::skipNext, enabled = state.hasNext, modifier = Modifier.size(56.dp).tutorialAnchor("next", tutorialTargets)) {
                    Icon(
                        Icons.Default.SkipNext,
                        t("পরের গান"),
                        tint = if (state.hasNext) Color.White else Color.White.copy(alpha = 0.3f),
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = { showQueue = true }, modifier = Modifier.size(48.dp).tutorialAnchor("queue", tutorialTargets)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = t("তালিকা"),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            }
        }

        PlayerHud(
            volume = volumeHud,
            minimize = minimizeHint,
            modifier = Modifier.align(Alignment.Center)
        )

        QueueSidebar(
            visible = showQueue,
            queue = queue,
            currentId = track.id,
            playing = state.isPlaying,
            onSelect = {
                controller.playQueueItem(it)
                showQueue = false
            },
            onClose = { showQueue = false }
        )

        if (sheet != PlayerSheet.None) {
            PlayerSheets(
                sheet = sheet,
                track = track,
                state = state,
                playlists = playlists,
                onClose = { sheet = PlayerSheet.None },
                onOpen = { sheet = it },
                controller = controller,
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick,
                onGenreClick = onGenreClick
            )
        }

        if (tutorialStep >= 0) {
            PlayerTutorialOverlay(
                step = tutorialSteps[tutorialStep.coerceIn(0, tutorialSteps.lastIndex)],
                stepIndex = tutorialStep,
                stepCount = tutorialSteps.size,
                targets = tutorialTargets,
                onNext = {
                    if (tutorialStep >= tutorialSteps.lastIndex) finishTutorial()
                    else tutorialStep += 1
                },
                onSkip = finishTutorial
            )
        }
    }
}

/**
 * The read-out the artwork gestures show.
 *
 * [volume] is `-1f` when there is nothing to say; [minimize] takes over once a
 * long pull is on its way to putting the player away. It only ever displays —
 * the box has no pointer handling, so a finger that is still on the artwork
 * keeps driving the gesture underneath.
 */
@Composable
private fun PlayerHud(volume: Float, minimize: Boolean, modifier: Modifier = Modifier) {
    if (!minimize && volume < 0f) return
    val level = volume.coerceIn(0f, 1f)
    Surface(
        modifier = modifier,
        color = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (minimize) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = t("ছেড়ে দিলে ছোট হয়ে যাবে"),
                    fontFamily = LocalAppFont.current,
                    color = Color.White,
                    fontSize = textSize(13),
                    lineHeight = leading(13)
                )
            } else {
                Text(
                    text = t("ভলিউম {1}%", toBengaliNumeral((level * 100f).roundToInt().toLong())),
                    fontFamily = LocalAppFont.current,
                    color = Color.White,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .width(132.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(level)
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(BrandGoldLight)
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepTimerControl(untilMs: Long?, onClick: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(untilMs) {
        while (untilMs != null) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (untilMs != null) {
            val left = (untilMs - now).coerceAtLeast(0L)
            Text(
                text = formatMs(left),
                color = BrandGoldLight,
                fontSize = textSize(10),
                lineHeight = leading(10),
                fontWeight = FontWeight.Bold,
                fontFamily = LocalAppFont.current
            )
        }
        IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = Icons.Default.Timer,
                contentDescription = t("স্লিপ টাইমার"),
                tint = if (untilMs != null) BrandGoldLight else Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun QueueSidebar(
    visible: Boolean,
    queue: List<MusicTrack>,
    currentId: String,
    playing: Boolean,
    onSelect: (MusicTrack) -> Unit,
    onClose: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally { it },
        exit = fadeOut() + slideOutHorizontally { it },
        modifier = Modifier.fillMaxSize()
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = onClose)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { },
                            onVerticalDrag = { change, amount ->
                                if (amount > 18f) {
                                    change.consume()
                                    onClose()
                                }
                            }
                        )
                    }
            )
            Surface(
                color = Panel,
                modifier = Modifier
                    .fillMaxHeight()
                    .width(304.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, amount ->
                                if (amount > 18f) {
                                    change.consume()
                                    onClose()
                                }
                            }
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color.White.copy(alpha = 0.28f))
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(t("তালিকা"), fontFamily = LocalAppFont.current, fontWeight = FontWeight.Bold, color = Color.White, fontSize = textSize(18), lineHeight = leading(18))
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        items(queue, key = { it.id }) { item ->
                            QueueRow(
                                item = item,
                                selected = item.id == currentId,
                                playing = playing,
                                onClick = { onSelect(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerSheets(

    sheet: PlayerSheet,
    track: MusicTrack,
    state: MusicPlayerUiState,
    playlists: List<UserPlaylist>,
    onClose: () -> Unit,
    onOpen: (PlayerSheet) -> Unit,
    controller: MusicController,
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onGenreClick: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var newTitle by remember { mutableStateOf("") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClose)
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = Panel,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.28f))
                )
                Spacer(Modifier.height(14.dp))
                when (sheet) {
                    PlayerSheet.Menu -> {
                        SheetRow(Icons.Default.PlaylistAdd, t("প্লেলিস্টে যোগ করুন")) { onOpen(PlayerSheet.Playlist) }
                        SheetRow(Icons.Default.Info, t("গানের বিবরণ")) { onOpen(PlayerSheet.Details) }
                        SheetRow(
                            Icons.Default.Download,
                            if (state.offline) t("অফলাইনে সংরক্ষিত") else t("অ্যাপে MP3 সংরক্ষণ")
                        ) {
                            controller.saveCurrentOffline()
                            onClose()
                        }
                        SheetRow(Icons.Default.Timer, t("স্লিপ টাইমার")) { onOpen(PlayerSheet.Sleep) }
                    }
                    PlayerSheet.Playlist -> {
                        Text(t("প্লেলিস্টে যোগ করুন"), fontFamily = LocalAppFont.current, color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        playlists.filter { !it.isLoved }.forEach { playlist ->
                            SheetRow(Icons.Default.MusicNote, playlist.title) {
                                controller.addCurrentToPlaylist(playlist.id)
                                onClose()
                            }
                        }
                        SheetRow(Icons.Default.PlaylistAdd, t("নতুন প্লেলিস্ট")) { onOpen(PlayerSheet.NewPlaylist) }
                    }
                    PlayerSheet.NewPlaylist -> {
                        Text(t("নতুন প্লেলিস্ট"), fontFamily = LocalAppFont.current, color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            placeholder = { Text(t("নাম লিখুন"), fontFamily = LocalAppFont.current) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = BrandGoldLight,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(onClick = {
                            scope.launch {
                                val created = controller.createPlaylist(newTitle)
                                controller.addCurrentToPlaylist(created.id)
                                onClose()
                            }
                        }) {
                            Text(t("তৈরি করুন"), fontFamily = LocalAppFont.current, color = BrandGoldLight)
                        }
                    }
                    PlayerSheet.Details -> {
                        // Song info scrolls: a long description must not run
                        // off the sheet (or the screen). The height cap is
                        // what gives the scroll somewhere to scroll within.
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 520.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(track.title, fontFamily = LocalAppFont.current, color = Color.White, fontWeight = FontWeight.Bold, fontSize = textSize(20), lineHeight = leading(20))
                            Spacer(Modifier.height(8.dp))
                            if (track.artist.isNotBlank()) {
                                DetailLine(t("শিল্পী"), track.artist, onClick = {
                                    onClose()
                                    controller.collapse()
                                    onArtistClick(track.artist)
                                })
                            } else {
                                DetailLine(t("শিল্পী"), tNow("নিংশিং চে"))
                            }
                            if (track.album.isNotBlank()) {
                                DetailLine(t("অ্যালবাম"), track.album, onClick = {
                                    onClose()
                                    controller.collapse()
                                    onAlbumClick(track.album)
                                })
                            }
                            if (track.genre.isNotBlank()) {
                                Text(
                                    t("ধরন"),
                                    fontFamily = LocalAppFont.current,
                                    color = BrandGoldLight,
                                    fontSize = textSize(14),
                                    lineHeight = leading(14),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                ) {
                                    MusicGenres.parse(track.genre).forEach { genre ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .border(1.dp, BrandGoldLight.copy(alpha = 0.7f), RoundedCornerShape(50))
                                                    .clickable {
                                                        onClose()
                                                        controller.collapse()
                                                        onGenreClick(genre)
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    genre,
                                                    fontFamily = LocalAppFont.current,
                                                    color = Color.White,
                                                    fontSize = textSize(13),
                                                    lineHeight = leading(13),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                }
                            }
                            if (track.videoLink.isNotBlank()) DetailLine(t("ভিডিও"), track.videoLink)
                            if (track.durationSeconds > 0) DetailLine(t("সময়"), formatMs(track.durationSeconds * 1000L))
                            if (track.description.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(track.description, fontFamily = LocalAppFont.current, color = Color.White.copy(alpha = 0.8f), fontSize = textSize(14), lineHeight = leading(14))
                            }
                        }
                    }
                    PlayerSheet.Sleep -> {
                        Text(t("স্লিপ টাইমার"), fontFamily = LocalAppFont.current, color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        listOf(5, 15, 30, 45, 60).forEach { minutes ->
                            SheetRow(Icons.Default.Timer, t("{1} মিনিট", minutes)) {
                                controller.setSleepTimer(minutes)
                                onClose()
                            }
                        }
                        SheetRow(Icons.Default.Close, t("বন্ধ করুন")) {
                            controller.setSleepTimer(0)
                            onClose()
                        }
                    }
                    PlayerSheet.None -> Unit
                }
            }
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = BrandGoldLight, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, fontFamily = LocalAppFont.current, color = Color.White, fontSize = textSize(16), lineHeight = leading(16))
    }
}

@Composable
private fun DetailLine(label: String, value: String, onClick: (() -> Unit)? = null) {
    Text(
        text = "$label · $value",
        fontFamily = LocalAppFont.current,
        color = if (onClick != null) BrandGoldLight else Color.White.copy(alpha = 0.82f),
        fontSize = textSize(14),
        lineHeight = leading(14),
        textDecoration = if (onClick != null) TextDecoration.Underline else TextDecoration.None,
        modifier = Modifier
            .padding(vertical = 2.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    )
}

@Composable
private fun PlayerIcon(
    icon: ImageVector,
    tint: Color,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = modifier.size(40.dp)) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun QueueRow(
    item: MusicTrack,
    selected: Boolean,
    playing: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(url = item.thumbnailUrl, modifier = Modifier.size(40.dp), corner = 8.dp, placeholderSize = 20.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                fontFamily = LocalAppFont.current,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
            Text(
                text = item.artist.ifBlank { tNow("নিংশিং চে") },
                fontFamily = LocalAppFont.current,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = textSize(12),
                lineHeight = leading(12),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected && playing) {
            Icon(Icons.Default.MusicNote, null, tint = BrandGoldLight, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun TrackCoverCanvas(
    pageTrack: MusicTrack,
    isCurrent: Boolean,
    state: MusicPlayerUiState,
    controller: MusicController,
    gestureHint: String?,
    onGestureHint: (String) -> Unit,
    onVolumeHud: (Float) -> Unit,
    onMinimizeDrag: (Float) -> Unit,
    onMinimizeFinish: () -> Unit,
    tutorialAnchors: MutableMap<String, Rect>? = null
) {
    val showVideo = isCurrent && state.showVideo && pageTrack.hasVideo()
    val rotation by animateFloatAsState(
        targetValue = if (showVideo) 180f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "coverFlip"
    )
    val density = LocalDensity.current.density
    val camera = 18f * density
    val coverVolumePx = with(LocalDensity.current) { CoverVolumeDrag.toPx() }
    val coverMinimizePx = with(LocalDensity.current) { CoverMinimizeDrag.toPx() }
    var keepVideo by remember(pageTrack.id) { mutableStateOf(false) }
    var videoRetry by remember(pageTrack.id) { mutableIntStateOf(0) }
    LaunchedEffect(showVideo) {
        if (showVideo) keepVideo = true
    }
    LaunchedEffect(rotation, showVideo) {
        if (!showVideo && rotation < 2f) keepVideo = false
    }

    Box(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .aspectRatio(0.95f)
            .shadow(24.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .then(if (tutorialAnchors != null && isCurrent) Modifier.tutorialAnchor("cover", tutorialAnchors) else Modifier)
            .pointerInput(pageTrack.id, showVideo) {
                if (showVideo) return@pointerInput
                detectTapGestures(
                    onDoubleTap = { offset ->
                        val third = size.width / 3f
                        when {
                            offset.x < third -> {
                                controller.seekBy(-5_000L)
                                onGestureHint("Backward -5s")
                            }
                            offset.x > third * 2f -> {
                                controller.seekBy(5_000L)
                                onGestureHint("Forward +5s")
                            }
                            else -> controller.togglePlayPause()
                        }
                    }
                )
            }
            // The artwork is the volume control: pull down for quiet, up for
            // loud. Horizontal swipes still reach the pager, and a long pull
            // stops being a volume change and puts the player away instead —
            // the volume the pull had already changed is put back, so the
            // listener never loses the level they had.
            .pointerInput(pageTrack.id, showVideo, coverVolumePx, coverMinimizePx) {
                if (showVideo) return@pointerInput
                var dragged = 0f
                var startVolume = 1f
                var minimizing = false
                detectVerticalDragGestures(
                    onDragStart = {
                        dragged = 0f
                        minimizing = false
                        startVolume = controller.state.value.volume
                    },
                    onDragEnd = {
                        if (minimizing) {
                            onMinimizeFinish()
                        } else {
                            onVolumeHud(-1f)
                        }
                    },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        if (minimizing) {
                            onMinimizeDrag(amount)
                        } else {
                            dragged += amount
                            if (dragged > coverMinimizePx) {
                                minimizing = true
                                controller.setVolume(startVolume)
                                onVolumeHud(-1f)
                                onMinimizeDrag(0f)
                            } else {
                                // Clamped before it is shown: a negative value
                                // is the HUD's own "nothing to say" marker, so
                                // dragging past the ends has to stop at 0% and
                                // 100% rather than hide the read-out.
                                val next = (startVolume - dragged / coverVolumePx).coerceIn(0f, 1f)
                                controller.setVolume(next)
                                onVolumeHud(next)
                            }
                        }
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = camera
                    alpha = if (rotation <= 90f) 1f else 0f
                }
        ) {
            CoverArt(
                url = pageTrack.thumbnailUrl,
                modifier = Modifier.fillMaxSize(),
                corner = 28.dp
            )
            if (state.showLyrics && isCurrent && !showVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0x99000000))
                        .padding(16.dp)
                ) {
                    Text(
                        text = pageTrack.lyrics.ifBlank { tNow("এই গানের লিরিক এখনো যোগ করা হয়নি।") },
                        fontFamily = LocalAppFont.current,
                        color = Color.White,
                        fontSize = textSize(16),
                        lineHeight = leading(16),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
        }

        if (keepVideo || rotation > 90f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = rotation - 180f
                        cameraDistance = camera
                        alpha = if (rotation > 90f) 1f else 0f
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.Black)
            ) {
                if (keepVideo || showVideo) {
                    SocialEmbedPlayer(
                        url = pageTrack.videoLink,
                        modifier = Modifier.fillMaxSize(),
                        autoplay = true,
                        retryKey = videoRetry
                    )
                }
            }
        }

        if (state.isBuffering && isCurrent && !showVideo) {
            CircularProgressIndicator(
                color = BrandGoldLight,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
            )
        }
        gestureHint?.takeIf { isCurrent && !showVideo }?.let { hint ->
            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = hint,
                    color = Color.White,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(16),
                    lineHeight = leading(16),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
        if (showVideo) {
            // Manual recovery for network/provider stalls. This reloads the
            // embed (and may restart it), without changing the audio queue.
            Surface(
                onClick = { videoRetry += 1 },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp).size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Refresh, contentDescription = t("আবার চেষ্টা করুন"),
                        tint = BrandGoldLight, modifier = Modifier.size(22.dp))
                }
            }
        }
        if (pageTrack.hasVideo() && isCurrent) {
            Surface(
                onClick = controller::toggleVideo,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(if (showVideo) Alignment.TopEnd else Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(44.dp)
                    .then(if (tutorialAnchors != null) Modifier.tutorialAnchor("video", tutorialAnchors) else Modifier)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (showVideo) Icons.Default.MusicNote else Icons.Default.Videocam,
                        contentDescription = if (showVideo) tNow("অডিওতে ফিরুন") else tNow("ভিডিও চালান"),
                        tint = BrandGoldLight,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverArt(
    url: String,
    modifier: Modifier,
    corner: androidx.compose.ui.unit.Dp,
    placeholderSize: androidx.compose.ui.unit.Dp = 150.dp
) {
    val shape = RoundedCornerShape(corner)
    val coverUrl = url.trim()
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0x33FFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        if (coverUrl.isBlank()) {
            // Fixed modest size, centred by the Box: the note must never
            // swallow the whole cover the way the raw asset sizing did.
            MusicPlaceholderArt(Modifier.size(placeholderSize))
        } else {
            // Load failures land on the same small centred placeholder.
            MusicThumbImage(
                url = coverUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                shape = shape,
                placeholderSize = placeholderSize
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60
    val s = total % 60
    return tNow("{1}:{2}", toBengaliNumeral(m), toBengaliNumeral(s + 100).takeLast(2))
}

/**
 * Records where a player control sits, in root coordinates, so the tutorial
 * spotlight can cut a hole around the real button instead of guessing.
 * [active] mutes pager neighbours: only the page that is playing may claim
 * an anchor, otherwise an off-screen copy would win the last write.
 */
private fun Modifier.tutorialAnchor(
    key: String,
    targets: MutableMap<String, Rect>,
    active: Boolean = true
): Modifier =
    if (!active) this else onGloballyPositioned { targets[key] = it.boundsInRoot() }

private data class PlayerTutorialStep(
    val targetKey: String?,
    val title: String,
    val body: String
)

/**
 * The first-time player tour, in control order. Steps whose control a given
 * track cannot offer — no artist name, no album, no video — are left out
 * rather than pointing at empty air; every step that remains names a
 * control that really does what the copy says.
 */
private fun playerTutorialSteps(track: MusicTrack): List<PlayerTutorialStep> {
    val steps = mutableListOf(
        PlayerTutorialStep(
            null,
            t("প্লেয়ার টিউটোরিয়ালে স্বাগতম"),
            t("কয়েক ধাপে প্লেয়ারের সব বাটন চিনে নিন — যেকোনো ধাপে এড়িয়ে যেতে পারেন।")
        ),
        PlayerTutorialStep(
            "playpause",
            t("চালান / বিরতি"),
            t("মাঝখানের বড় বাটনটি গান চালু ও বন্ধ করে।")
        ),
        PlayerTutorialStep(
            "prev",
            t("আগের গান"),
            t("আগের গানে ফিরতে এই বাটন চাপুন।")
        ),
        PlayerTutorialStep(
            "next",
            t("পরের গান"),
            t("পরের গানে যেতে এই বাটন চাপুন।")
        ),
        PlayerTutorialStep(
            "seek",
            t("জায়গা বদলানো"),
            t("এই বার ধরে টেনে গানের যেকোনো জায়গায় যেতে পারেন।")
        ),
        PlayerTutorialStep(
            "cover",
            t("ছবিতে ডাবল-ট্যাপ"),
            t("ছবির বাম দিকে ডাবল-ট্যাপ করলে ৫ সেকেন্ড পেছনে, ডান দিকে করলে ৫ সেকেন্ড সামনে যাবে।")
        ),
        PlayerTutorialStep(
            "sleep",
            t("স্লিপ টাইমার"),
            t("নির্দিষ্ট সময় পর গান নিজে থেকে বন্ধ হবে — ঘুমানোর আগে দারুণ।")
        ),
        PlayerTutorialStep(
            "lyrics",
            t("লিরিক্স"),
            t("গানের কথা পড়তে এই বাটন চাপুন।")
        )
    )
    if (track.videoLink.isNotBlank()) {
        steps += PlayerTutorialStep(
            "video",
            t("ভিডিও দেখুন"),
            t("এই গানের ভিডিও থাকলে এই বাটনে ভিডিও চালু হবে; আবার চাপলে অডিওতে ফিরবেন।")
        )
    }
    steps += PlayerTutorialStep(
        "menu",
        t("গানের তথ্য"),
        t("উপরের মেনু থেকে গানের বিবরণ ও প্লেলিস্টের অপশন পাবেন।")
    )
    if (track.artist.isNotBlank()) {
        steps += PlayerTutorialStep(
            "artist",
            t("শিল্পীর প্রোফাইল"),
            t("শিল্পীর নামে ট্যাপ করলে তার প্রোফাইল খুলবে।")
        )
        steps += PlayerTutorialStep(
            "artist",
            t("শিল্পীর সব গান"),
            t("প্রোফাইল থেকে শিল্পীর সব গান একসাথে শুনতে পারবেন।")
        )
    }
    if (track.album.isNotBlank()) {
        steps += PlayerTutorialStep(
            "album",
            t("অ্যালবাম"),
            t("অ্যালবামের নামে ট্যাপ করলে অ্যালবামের পাতা খুলবে।")
        )
        steps += PlayerTutorialStep(
            "album",
            t("অ্যালবামের ট্র্যাক"),
            t("অ্যালবাম পাতায় সব ট্র্যাকের তালিকা পাবেন — যেকোনোটিতে ট্যাপ করে শুনুন।")
        )
    }
    steps += PlayerTutorialStep(
        "queue",
        t("কিউ"),
        t("এরপর কোন কোন গান বাজবে, এখানে দেখুন ও বদলান।")
    )
    steps += PlayerTutorialStep(
        "like",
        t("পছন্দ"),
        t("হার্ট বাটনে ট্যাপ করলে গানটি পছন্দের তালিকায় যাবে।")
    )
    steps += PlayerTutorialStep(
        "download",
        t("অফলাইন ডাউনলোড"),
        t("ইন্টারনেট ছাড়া শুনতে এই বাটনে গানটি ডাউনলোড করে রাখুন।")
    )
    steps += PlayerTutorialStep(
        null,
        t("সব তৈরি!"),
        t("টিউটোরিয়াল শেষ। শুভ শ্রবণ!")
    )
    return steps
}

/**
 * The spotlight itself: a dim scrim with a gold-ringed hole over the step's
 * control, and the explanation card parked beside it. Tapping anywhere
 * outside the card advances, the card's buttons do the same explicitly,
 * and Back skips the rest — finishing always persists, wherever it exits.
 */
@Composable
private fun PlayerTutorialOverlay(
    step: PlayerTutorialStep,
    stepIndex: Int,
    stepCount: Int,
    targets: Map<String, Rect>,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    BackHandler { onSkip() }
    val rect = step.targetKey?.let { targets[it] }
    var cardHeightPx by remember { mutableFloatStateOf(0f) }
    var cardRect by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("music_player_tutorial")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(stepIndex) {
                    detectTapGestures(onTap = { offset ->
                        val insideCard = cardRect?.let {
                            offset.x >= it.left && offset.x <= it.right &&
                                offset.y >= it.top && offset.y <= it.bottom
                        } ?: false
                        if (!insideCard) onNext()
                    })
                }
        ) {
            val hole = rect?.let {
                Rect(it.left - 26f, it.top - 26f, it.right + 26f, it.bottom + 26f)
            }
            val path = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                if (hole != null) {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            hole,
                            CornerRadius(20f, 20f)
                        )
                    )
                }
            }
            drawPath(path, Color.Black.copy(alpha = 0.74f))
            if (hole != null) {
                drawRoundRect(
                    color = BrandGoldLight,
                    topLeft = hole.topLeft,
                    size = hole.size,
                    cornerRadius = CornerRadius(20f, 20f),
                    style = Stroke(width = 2.5f)
                )
            }
        }

        val cardWidth = (maxWidth - 32.dp).coerceAtMost(330.dp)
        val measuredHeight = with(density) { cardHeightPx.toDp() }
        val estimatedHeight = if (measuredHeight > 0.dp) measuredHeight else 210.dp
        val xDp = if (rect == null) {
            (maxWidth - cardWidth) / 2
        } else {
            with(density) { rect.left.toDp() }
                .coerceIn(16.dp, (maxWidth - cardWidth - 16.dp).coerceAtLeast(16.dp))
        }
        val belowY = if (rect == null) {
            (maxHeight - estimatedHeight) / 2
        } else {
            with(density) { rect.bottom.toDp() } + 34.dp
        }
        val yDp = if (rect != null && belowY + estimatedHeight > maxHeight - 16.dp) {
            (with(density) { rect.top.toDp() } - estimatedHeight - 34.dp).coerceAtLeast(16.dp)
        } else {
            belowY.coerceIn(16.dp, (maxHeight - estimatedHeight - 16.dp).coerceAtLeast(16.dp))
        }

        Surface(
            modifier = Modifier
                .width(cardWidth)
                .offset {
                    IntOffset(
                        with(density) { xDp.toPx() }.toInt(),
                        with(density) { yDp.toPx() }.toInt()
                    )
                }
                .onGloballyPositioned {
                    cardRect = it.boundsInRoot()
                    cardHeightPx = it.size.height.toFloat()
                },
            shape = RoundedCornerShape(20.dp),
            color = PanelDeep,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                BrandGoldLight.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = t("ধাপ {1} / {2}", (stepIndex + 1).toString(), stepCount.toString()),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(11.5),
                    lineHeight = leading(11.5),
                    color = BrandGoldLight
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = step.title,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(17),
                    lineHeight = leading(17),
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = step.body,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(13.5),
                    lineHeight = leading(20),
                    color = Color.White.copy(alpha = 0.82f)
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onSkip) {
                        Text(
                            text = t("এড়িয়ে যান"),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(13.5),
                            lineHeight = leading(13.5),
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onNext) {
                        Text(
                            text = if (stepIndex >= stepCount - 1) t("শেষ করুন") else t("পরবর্তী"),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(13.5),
                            lineHeight = leading(13.5)
                        )
                    }
                }
            }
        }
    }
}
