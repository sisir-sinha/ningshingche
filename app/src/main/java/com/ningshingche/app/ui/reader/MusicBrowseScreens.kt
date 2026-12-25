package com.ningshingche.app.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.basicMarquee
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.ningshingche.app.ui.components.MusicPlaceholderArt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ningshingche.app.data.music.MusicCatalogIndex
import com.ningshingche.app.data.music.MusicGenres
import com.ningshingche.app.data.music.MusicShelf
import com.ningshingche.app.data.music.MusicShelfKind
import com.ningshingche.app.R
import com.ningshingche.app.data.portal.MusicTrack
import com.ningshingche.app.ui.components.LocalMusicController
import com.ningshingche.app.ui.components.PlayingWaveBars
import com.ningshingche.app.ui.editorial.EditorialImage
import com.ningshingche.app.ui.editorial.EditorialShape
import com.ningshingche.app.ui.editorial.EditorialSpace
import com.ningshingche.app.ui.editorial.EditorialType
import com.ningshingche.app.ui.editorial.EmptyState
import com.ningshingche.app.ui.editorial.ErrorState
import com.ningshingche.app.ui.editorial.Hairline
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.theme.Kalpurush
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
internal fun MusicSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Bump to put the cursor in the field and raise the keyboard. */
    focusSignal: Int = 0,
    placeholder: String = tNow("গান, শিল্পী, অ্যালবাম, ধরন…")
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var handledSignal by remember { mutableIntStateOf(focusSignal) }
    LaunchedEffect(focusSignal) {
        if (focusSignal != handledSignal) {
            handledSignal = focusSignal
            if (focusSignal > 0) {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = t("মুছুন"))
                }
            }
        },
        placeholder = { Text(placeholder, fontFamily = Kalpurush) },
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester)
    )
}

@Composable
internal fun MusicTrackList(
    title: String,
    subtitle: String,
    tracks: List<MusicTrack>,
    empty: String,
    onPlay: (MusicTrack) -> Unit,
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onGenreClick: (String) -> Unit = {},
    onUploaderClick: (String) -> Unit = {},
    onLoadMore: (() -> Unit)? = null,
    hasMore: Boolean = false,
    loadingMore: Boolean = false,
    pageError: String? = null,
    onRetryRefresh: (() -> Unit)? = null,
    /** The "সব গান" heading between hairlines; the music page hides it. */
    showHeader: Boolean = true,
    /**
     * Rendered as the list's first item, so it scrolls away with the songs
     * instead of staying pinned (the music page's search field).
     */
    headerContent: (@Composable () -> Unit)? = null,
    /** Bump to jump back to the first item (opening the search field). */
    scrollToTopSignal: Int = 0
) {
    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) listState.animateScrollToItem(0)
    }
    LaunchedEffect(listState, onLoadMore, hasMore, loadingMore, pageError) {
        if (onLoadMore == null || !hasMore || loadingMore || pageError != null) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            listState.isScrollInProgress && info.totalItemsCount > 0 &&
                (info.visibleItemsInfo.lastOrNull()?.index ?: -1) >= info.totalItemsCount - 2
        }.distinctUntilChanged().collect { atEnd -> if (atEnd) onLoadMore() }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        if (headerContent != null) item { headerContent() }
        if (showHeader) item {
            Column(
                modifier = Modifier.padding(
                    horizontal = EditorialSpace.gutter,
                    vertical = EditorialSpace.md
                )
            ) {
                Hairline()
                Spacer(Modifier.height(EditorialSpace.md))
                Text(text = title, style = EditorialType.Headline, color = MaterialTheme.colorScheme.onSurface)
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = EditorialType.Caption,
                        color = LocalEditorialTokens.current.inkMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Spacer(Modifier.height(EditorialSpace.sm))
                Hairline()
            }
        }
        if (onRetryRefresh != null) item {
            Column(Modifier.fillMaxWidth().padding(EditorialSpace.md), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tNow("তালিকা হালনাগাদ করা যায়নি।"), color = MaterialTheme.colorScheme.error)
                Button(onClick = onRetryRefresh) { Text(tNow("আবার চেষ্টা করুন")) }
            }
        }
        if (tracks.isEmpty()) item { EmptyState(message = empty) }
        items(tracks, key = { it.id }) { track ->
            MusicCatalogCard(
                track = track,
                onClick = { onPlay(track) },
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick,
                onGenreClick = onGenreClick,
                onUploaderClick = onUploaderClick
            )
        }
        if (loadingMore) item {
            Box(Modifier.fillMaxWidth().padding(EditorialSpace.md), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }
        if (onLoadMore != null && !loadingMore && (hasMore || pageError != null)) item {
            Column(Modifier.fillMaxWidth().padding(EditorialSpace.md), horizontalAlignment = Alignment.CenterHorizontally) {
                if (pageError != null) Text(pageError, color = MaterialTheme.colorScheme.error)
                Button(onClick = onLoadMore) {
                    Text(if (pageError != null) tNow("আবার চেষ্টা করুন") else tNow("আরও দেখুন"))
                }
            }
        }
    }
}

@Composable
internal fun MusicShelfGrid(
    shelves: List<MusicShelf>,
    empty: String,
    onOpen: (MusicShelf) -> Unit,
    /** First item of the list (the search field); scrolls away with the rows. */
    headerContent: (@Composable () -> Unit)? = null,
    /** Bump to jump back to the first item (opening the search field). */
    scrollToTopSignal: Int = 0
) {
    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopSignal) {
        if (scrollToTopSignal > 0) listState.animateScrollToItem(0)
    }
    val tokens = LocalEditorialTokens.current
    if (shelves.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (headerContent != null) headerContent()
            EmptyState(message = empty)
        }
        return
    }
    // One flat row per shelf — the same list shape as the song rows, not a
    // grid of big cards: thumb, name and track count, then a divider.
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        if (headerContent != null) item { headerContent() }
        items(shelves, key = { "${it.kind}-${it.name}" }) { shelf ->
            val shape = if (shelf.kind == MusicShelfKind.Artist) CircleShape else RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(shelf) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialSpace.gutter, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(shape)
                            .background(tokens.surfaceSunken)
                            .border(1.dp, tokens.rule, shape)
                    ) {
                        if (shelf.imageUrl.isBlank()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                MusicPlaceholderArt(Modifier.size(28.dp))
                            }
                        } else {
                            EditorialImage(
                                url = shelf.imageUrl,
                                contentDescription = shelf.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                shape = shape,
                                errorRes = R.drawable.ic_music_placeholder
                            )
                        }
                    }
                    Spacer(Modifier.width(EditorialSpace.md))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = shelf.name,
                            style = EditorialType.Title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = Kalpurush
                        )
                        Text(
                            text = t("{1}টি গান", shelf.trackCount),
                            style = EditorialType.Caption,
                            color = tokens.inkMuted,
                            maxLines = 1
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = tokens.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Hairline()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MusicCatalogCard(
    track: MusicTrack,
    onClick: () -> Unit,
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    onGenreClick: (String) -> Unit = {},
    onUploaderClick: (String) -> Unit = {}
) {
    val tokens = LocalEditorialTokens.current
    val player = LocalMusicController.current
    val lovedIds by player.library.lovedIds().collectAsState(initial = emptySet())
    val loved = track.id in lovedIds
    val loveCounts by player.library.loveCounts.collectAsState()
    val loveCount = loveCounts[track.id] ?: track.loveCount
    // The playing row is the only one that wears a mark on its artwork: the
    // wave on a light chip, legible over a photograph (and over the note
    // placeholder). Idle rows show their thumb clean, as in the design.
    val playingId by player.nowPlayingId.collectAsState()
    val isPlaying by player.isPlayingNow.collectAsState()
    val isCurrent = track.id == playingId
    val thumbShape = RoundedCornerShape(12.dp)
    val loveTint = if (loved) Color(0xFFE53935) else tokens.second

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = EditorialSpace.gutter, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(thumbShape)
                    .background(tokens.surfaceSunken)
                    .border(1.dp, tokens.rule, thumbShape)
            ) {
                if (track.thumbnailUrl.isBlank()) {
                    // No artwork of its own: the orange-note placeholder at a
                    // fixed small size, centred in the tile — the raw asset
                    // path used to blow it up past the tile's edges.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MusicPlaceholderArt(Modifier.size(38.dp))
                    }
                } else {
                    EditorialImage(
                        url = track.thumbnailUrl,
                        contentDescription = track.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        shape = thumbShape,
                        // A thumbnail that fails to load shows the music
                        // placeholder, not the app logo.
                        errorRes = R.drawable.ic_music_placeholder
                    )
                }
                if (isCurrent) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        PlayingWaveBars(
                            animated = isPlaying,
                            height = 22.dp,
                            barWidth = 2.5.dp,
                            barGap = 1.5.dp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(EditorialSpace.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                // The title stands alone on its own line at the top of the
                // right column, at a smaller size than before so the artist
                // line has room to carry the love reaction.
                var titleOverflows by remember(track.id, track.title) { mutableStateOf(false) }
                Text(
                    text = track.title,
                    style = EditorialType.Title.copy(
                        fontSize = textSize(15),
                        lineHeight = leading(15)
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    // A title that fits sits still; a long one runs as a
                    // marquee instead of being cut off with an ellipsis.
                    onTextLayout = {
                        if (!titleOverflows) titleOverflows = it.hasVisualOverflow
                    },
                    modifier = Modifier.then(
                        if (titleOverflows) Modifier.basicMarquee() else Modifier
                    )
                )
                // Singer and love reaction share one line: the artist on the
                // left, the heart and its counter paired on the right.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (track.artist.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onArtistClick(track.artist) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = track.artist,
                                style = EditorialType.BodySmall,
                                color = tokens.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { player.toggleLikeFor(track) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (loved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = t("পছন্দ"),
                                tint = loveTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = toBengaliNumeral(loveCount),
                            style = EditorialType.Subtitle,
                            color = if (loved) loveTint else tokens.inkSoft,
                            maxLines = 1
                        )
                    }
                }
                // Genres on one line, scrollable sideways when they overflow
                // instead of wrapping onto a second row.
                val genres = MusicGenres.parse(track.genre)
                if (genres.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        genres.forEach { genre ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, tokens.ruleStrong),
                                modifier = Modifier.clickable { onGenreClick(genre) }
                            ) {
                                Text(
                                    text = genre,
                                    style = EditorialType.Caption,
                                    color = tokens.inkSoft,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
                if (track.uploaderName.isNotBlank()) {
                    val uploaderTint = if (track.uploaderId.isNotBlank()) tokens.accent else tokens.inkMuted
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = if (track.uploaderId.isNotBlank()) {
                            Modifier.clickable { onUploaderClick(track.uploaderId) }
                        } else {
                            Modifier
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonOutline,
                            contentDescription = null,
                            tint = uploaderTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = track.uploaderName,
                            style = EditorialType.BodySmall,
                            color = uploaderTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Hairline()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicEntityScreen(
    kind: MusicShelfKind,
    name: String,
    viewModel: HomeViewModel,
    onBackClick: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit,
    onGenreClick: (String) -> Unit,
    onUploaderClick: (String) -> Unit = {}
) {
    val tracks by viewModel.musicCatalog.collectAsState()
    val loading by viewModel.musicLoading.collectAsState()
    val error by viewModel.musicError.collectAsState()
    val player = LocalMusicController.current
    LaunchedEffect(Unit) { viewModel.loadMusicCatalog() }

    val matched = remember(tracks, kind, name) {
        MusicCatalogIndex.tracksFor(kind, name, tracks)
    }
    val shelf = remember(tracks, kind, name) {
        MusicCatalogIndex.shelf(kind, name, tracks)
    }
    val heading = when (kind) {
        MusicShelfKind.Genre -> t("ধরন")
        MusicShelfKind.Artist -> t("শিল্পী")
        MusicShelfKind.Album -> t("অ্যালবাম")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = shelf?.name ?: name,
                        style = EditorialType.Title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("পেছনে"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = loading,
            onRefresh = { viewModel.loadMusicCatalog(force = true) },
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
        when {
            loading && tracks.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = LocalEditorialTokens.current.accent,
                    strokeWidth = 2.dp
                )
            }
            tracks.isEmpty() && !error.isNullOrBlank() -> ErrorState(
                message = error.orEmpty(),
                onRetry = { viewModel.loadMusicCatalog(force = true) },
                modifier = Modifier.fillMaxSize()
            )
            matched.isEmpty() -> EmptyState(
                message = t("এই {1}-এ কোনো গান নেই।", heading),
                modifier = Modifier.fillMaxSize()
            )
            else -> {
                val round = kind == MusicShelfKind.Artist
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.md),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            EditorialImage(
                                url = shelf?.imageUrl.orEmpty(),
                                contentDescription = shelf?.name ?: name,
                                modifier = Modifier
                                    .size(if (round) 128.dp else 168.dp)
                                    .clip(if (round) CircleShape else RoundedCornerShape(18.dp))
                            )
                            Spacer(Modifier.height(EditorialSpace.md))
                            Text(
                                text = shelf?.name ?: name,
                                style = EditorialType.Headline,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = heading + t("· {1}টি গান", matched.size),
                                style = EditorialType.Caption,
                                color = LocalEditorialTokens.current.inkMuted,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            val bio = shelf?.description.orEmpty()
                            if (bio.isNotBlank()) {
                                Spacer(Modifier.height(EditorialSpace.sm))
                                Text(
                                    text = bio,
                                    style = EditorialType.Body,
                                    color = LocalEditorialTokens.current.inkSoft
                                )
                            }
                            Spacer(Modifier.height(EditorialSpace.md))
                            Button(onClick = {
                                matched.firstOrNull()?.let { player.play(it, matched, expand = true) }
                            }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(t("সব চালান"), fontFamily = Kalpurush)
                            }
                            Spacer(Modifier.height(EditorialSpace.md))
                            Hairline()
                        }
                    }
                    items(matched, key = { it.id }) { track ->
                        MusicCatalogCard(
                            track = track,
                            onClick = { player.play(track, matched, expand = true) },
                            onUploaderClick = onUploaderClick,
                            onArtistClick = onArtistClick,
                            onAlbumClick = onAlbumClick,
                            onGenreClick = onGenreClick
                        )
                    }
                }
            }
        }
        }
    }
}
