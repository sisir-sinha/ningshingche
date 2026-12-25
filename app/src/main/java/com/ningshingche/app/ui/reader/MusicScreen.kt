package com.ningshingche.app.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ningshingche.app.R
import com.ningshingche.app.data.music.MusicCatalogIndex
import com.ningshingche.app.data.music.UserPlaylist
import com.ningshingche.app.data.portal.MusicTrack
import com.ningshingche.app.ui.components.LocalMusicController
import com.ningshingche.app.ui.editorial.EditorialImage
import com.ningshingche.app.ui.editorial.Hairline
import com.ningshingche.app.ui.editorial.EditorialShape
import com.ningshingche.app.ui.editorial.EditorialSpace
import com.ningshingche.app.ui.editorial.EditorialType
import com.ningshingche.app.ui.editorial.EmptyState
import com.ningshingche.app.ui.editorial.ErrorState
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.theme.Kalpurush
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

private enum class MusicTab { All, Genres, Artists, Albums, Playlists, Loved, Offline }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(
    viewModel: HomeViewModel,
    onBackClick: () -> Unit,
    onGenreClick: (String) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
    /** A track's uploader: their public page. */
    onUploaderClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val catalog by viewModel.musicCatalog.collectAsState()
    val catalogLoading by viewModel.musicLoading.collectAsState()
    val tracks by viewModel.musicPageTracks.collectAsState()
    val loading by viewModel.musicPageLoading.collectAsState()
    val loadingMore by viewModel.musicPageMoreLoading.collectAsState()
    val hasMore by viewModel.musicPageHasMore.collectAsState()
    val refreshFailed by viewModel.musicPageRefreshFailed.collectAsState()
    val search by viewModel.musicSearch.collectAsState()
    val error by viewModel.musicPageError.collectAsState()
    val player = LocalMusicController.current
    val playlists by player.library.playlists().collectAsState(initial = emptyList())
    val lovedIds by player.library.lovedIds().collectAsState(initial = emptySet())
    val offline by player.library.offlineTracks().collectAsState(initial = emptyList())
    val pagerState = rememberPagerState(pageCount = { MusicTab.entries.size })
    val tab = MusicTab.entries[pagerState.currentPage]
    var query by remember { mutableStateOf("") }
    // The search field is not pinned under the tabs any more: the top bar's
    // search icon toggles it, and it lives as the first item of the visible
    // list so it scrolls away with the songs.
    var searchVisible by remember { mutableStateOf(false) }
    // Bumped when the search icon opens the field: the visible list jumps
    // back to its first item (where the field lives) and the field takes
    // focus with the keyboard raised, instead of hiding off-screen up-top.
    var searchSignal by remember { mutableStateOf(0) }
    val keyboardController = LocalSoftwareKeyboardController.current
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun goToTab(target: MusicTab) {
        scope.launch { pagerState.animateScrollToPage(target.ordinal) }
    }

    LaunchedEffect(Unit) { viewModel.refreshMusicPage() }
    // Shelves and personal playlists still use the reference index; song
    // search and the All tab use paged API requests instead.
    val needsCatalog = tab != MusicTab.All && tab != MusicTab.Offline
    LaunchedEffect(needsCatalog, tab) {
        if (needsCatalog) viewModel.loadMusicCatalog(force = true)
    }
    LaunchedEffect(query, tab) { viewModel.searchMusic(if (tab == MusicTab.All) query else "") }
    LaunchedEffect(tracks) {
        if (tracks.isNotEmpty()) player.prefetchCatalog(tracks)
    }

    val byId = remember(tracks, catalog, offline) {
        (tracks + catalog + offline).associateBy { it.id }
    }
    val genreShelves = remember(catalog, query) {
        MusicCatalogIndex.genres(catalog).filter {
            query.isBlank() || it.name.contains(query, ignoreCase = true)
        }
    }
    val artistShelves = remember(catalog, query) {
        MusicCatalogIndex.artists(catalog).filter {
            query.isBlank() || it.name.contains(query, ignoreCase = true)
        }
    }
    val albumShelves = remember(catalog, query) {
        MusicCatalogIndex.albums(catalog).filter {
            query.isBlank() || it.name.contains(query, ignoreCase = true)
        }
    }

    val searchableTabs = setOf(MusicTab.All, MusicTab.Genres, MusicTab.Artists, MusicTab.Albums)
    // Always composed in the searchable lists so it can animate: the search
    // icon expands it into place and collapses it back out (expand/fade in,
    // shrink/fade out), and because it is the list's first item it still
    // scrolls away with the songs instead of staying pinned.
    val searchFieldHeader: (@Composable () -> Unit)? = {
        AnimatedVisibility(
            visible = searchVisible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            MusicSearchField(
                value = query,
                onValueChange = { query = it },
                focusSignal = searchSignal,
                modifier = Modifier.padding(
                    horizontal = EditorialSpace.gutter,
                    vertical = EditorialSpace.sm
                )
            )
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = tNow("সঙ্গীত"),
                        style = EditorialType.Title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tNow("পেছনে"))
                    }
                },
                actions = {
                    if (tab in searchableTabs) {
                        IconButton(
                            onClick = {
                                searchVisible = !searchVisible
                                if (searchVisible) {
                                    searchSignal++
                                } else {
                                    query = ""
                                    keyboardController?.hide()
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = tNow("গান, শিল্পী, অ্যালবাম, ধরন…")
                            )
                        }
                    }
                    if (tab == MusicTab.Playlists) {
                        IconButton(onClick = { creating = true }) {
                            Icon(Icons.Default.Add, contentDescription = tNow("নতুন প্লেলিস্ট"))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = EditorialSpace.gutter),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { MusicTabChip(tNow("সব"), tab == MusicTab.All) { goToTab(MusicTab.All) } }
                item { MusicTabChip(tNow("ধরন"), tab == MusicTab.Genres) { goToTab(MusicTab.Genres) } }
                item { MusicTabChip(tNow("শিল্পী"), tab == MusicTab.Artists) { goToTab(MusicTab.Artists) } }
                item { MusicTabChip(tNow("অ্যালবাম"), tab == MusicTab.Albums) { goToTab(MusicTab.Albums) } }
                item { MusicTabChip(tNow("প্লেলিস্ট"), tab == MusicTab.Playlists) { goToTab(MusicTab.Playlists) } }
                item { MusicTabChip(tNow("পছন্দ"), tab == MusicTab.Loved) { goToTab(MusicTab.Loved) } }
                item { MusicTabChip(tNow("অফলাইন"), tab == MusicTab.Offline) { goToTab(MusicTab.Offline) } }
            }

            // The pages are real pages, and that is the whole of a bug: the tab
            // row used to drive a `when` off `pagerState.currentPage`, with no
            // pager anywhere to hold the page — so tapping a tab animated a
            // scroll that had nowhere to go and nothing on screen ever changed.
            // One pager, one page per tab, and both ways of moving work now.
            PullToRefreshBox(
                isRefreshing = loading || search.loading || (needsCatalog && catalogLoading),
                onRefresh = {
                    if (tab == MusicTab.All && query.isNotBlank()) viewModel.searchMusic(query, immediate = true)
                    else viewModel.refreshMusicPage()
                    if (needsCatalog) viewModel.loadMusicCatalog(force = true)
                },
                modifier = Modifier.fillMaxSize()
            ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { page -> MusicTab.entries[page].name }
            ) { page ->
                when (MusicTab.entries[page]) {
                    MusicTab.All -> if (query.isNotBlank()) {
                        when {
                            search.query != query.trim() || (search.loading && search.tracks.isEmpty()) -> Box(
                                modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator() }
                            search.error != null && search.tracks.isEmpty() -> ErrorState(
                                message = search.error.orEmpty(),
                                onRetry = { viewModel.searchMusic(query, immediate = true) }
                            )
                            else -> MusicTrackList(
                                title = tNow("খোঁজার ফলাফল"), subtitle = "",
                                tracks = search.tracks, empty = tNow("কোনো গান মেলেনি।"),
                                onPlay = { track -> player.play(track, search.tracks, expand = true) },
                                onArtistClick = onArtistClick, onAlbumClick = onAlbumClick,
                                onGenreClick = onGenreClick, onUploaderClick = onUploaderClick,
                                onLoadMore = viewModel::loadMoreMusicSearch, hasMore = search.hasMore,
                                loadingMore = search.loadingMore, pageError = search.error,
                                showHeader = false, headerContent = searchFieldHeader,
                                scrollToTopSignal = searchSignal
                            )
                        }
                    } else when {
                        loading && tracks.isEmpty() -> Box(
                            modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator(color = LocalEditorialTokens.current.accent, strokeWidth = 2.dp) }
                        tracks.isEmpty() && !error.isNullOrBlank() -> ErrorState(
                            message = error.orEmpty(), onRetry = { viewModel.refreshMusicPage() }
                        )
                        tracks.isEmpty() && !hasMore -> EmptyState(message = tNow("এখনো কোনো গান যোগ করা হয়নি।"))
                        else -> MusicTrackList(
                            onUploaderClick = onUploaderClick, title = tNow("সব গান"), subtitle = "",
                            tracks = tracks, empty = tNow("এখনো কোনো গান যোগ করা হয়নি।"),
                            onPlay = { track -> player.play(track, tracks, expand = true) },
                            onArtistClick = onArtistClick, onAlbumClick = onAlbumClick,
                            onGenreClick = onGenreClick, onLoadMore = viewModel::loadMoreMusic,
                            hasMore = hasMore, loadingMore = loadingMore, pageError = error,
                            onRetryRefresh = if (refreshFailed) viewModel::refreshMusicPage else null,
                            showHeader = false, headerContent = searchFieldHeader,
                            scrollToTopSignal = searchSignal
                        )
                    }
                    MusicTab.Genres -> MusicShelfGrid(
                        shelves = genreShelves,
                        empty = if (query.isBlank()) tNow("কোনো ধরন নেই।") else tNow("কোনো ধরন মেলেনি।"),
                        onOpen = { onGenreClick(it.name) },
                        headerContent = searchFieldHeader,
                        scrollToTopSignal = searchSignal
                    )
                    MusicTab.Artists -> MusicShelfGrid(
                        shelves = artistShelves,
                        empty = if (query.isBlank()) tNow("কোনো শিল্পী নেই।") else tNow("কোনো শিল্পী মেলেনি।"),
                        onOpen = { onArtistClick(it.name) },
                        headerContent = searchFieldHeader,
                        scrollToTopSignal = searchSignal
                    )
                    MusicTab.Albums -> MusicShelfGrid(
                        shelves = albumShelves,
                        empty = if (query.isBlank()) tNow("কোনো অ্যালবাম নেই।") else tNow("কোনো অ্যালবাম মেলেনি।"),
                        onOpen = { onAlbumClick(it.name) },
                        headerContent = searchFieldHeader,
                        scrollToTopSignal = searchSignal
                    )
                    MusicTab.Playlists -> PlaylistPane(
                        playlists = playlists.filter { !it.isLoved },
                        catalog = byId,
                        onPlay = { playlist ->
                            val queue = playlist.trackIds.mapNotNull { byId[it] }
                            queue.firstOrNull()?.let { player.play(it, queue, expand = true) }
                        },
                        onDelete = { scope.launch { player.library.deletePlaylist(it.id) } }
                    )
                    MusicTab.Loved -> {
                        val loved = playlists.firstOrNull { it.isLoved }?.trackIds.orEmpty()
                            .ifEmpty { lovedIds.toList() }
                            .mapNotNull { byId[it] }
                        MusicTrackList(
                            onUploaderClick = onUploaderClick,
                            title = tNow("পছন্দের গান"),
                            subtitle = tNow("আপনার সংরক্ষিত প্লেলিস্ট"),
                            tracks = loved,
                            empty = tNow("এখনো কোনো গান পছন্দ করা হয়নি।"),
                            onPlay = { track -> player.play(track, loved, expand = true) },
                            onArtistClick = onArtistClick,
                            onAlbumClick = onAlbumClick,
                            onGenreClick = onGenreClick,
                            showHeader = false
                        )
                    }
                    MusicTab.Offline -> MusicTrackList(
                        title = tNow("অফলাইন"),
                        subtitle = tNow("এই ডিভাইসে সংরক্ষিত MP3"),
                        tracks = offline,
                        empty = tNow("কোনো গান অ্যাপে সংরক্ষণ করা হয়নি।"),
                        onPlay = { track -> player.play(track, offline, expand = true) },
                        onArtistClick = onArtistClick,
                        onAlbumClick = onAlbumClick,
                        onGenreClick = onGenreClick,
                        showHeader = false
                    )
                }
            }
            }
        }
    }

    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text(tNow("নতুন প্লেলিস্ট"), fontFamily = Kalpurush) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    placeholder = { Text(tNow("প্লেলিস্টের নাম")) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        player.createPlaylist(newName)
                        newName = ""
                        creating = false
                    }
                }) { Text(tNow("তৈরি")) }
            },
            dismissButton = {
                TextButton(onClick = { creating = false }) { Text(tNow("বাতিল")) }
            }
        )
    }
}

@Composable
private fun MusicTabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val tokens = LocalEditorialTokens.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = EditorialType.Caption) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = tokens.accent.copy(alpha = 0.16f),
            selectedLabelColor = tokens.accent
        )
    )
}

@Composable
private fun PlaylistPane(
    playlists: List<UserPlaylist>,
    catalog: Map<String, MusicTrack>,
    onPlay: (UserPlaylist) -> Unit,
    onDelete: (UserPlaylist) -> Unit
) {
    if (playlists.isEmpty()) {
        EmptyState(message = t("প্লেলিস্ট তৈরি করতে উপরের + চাপুন।"))
        return
    }
    val tokens = LocalEditorialTokens.current
    // Flat playlist rows like the song list — thumb, title, count, delete,
    // divider — instead of one big card per playlist.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(playlists, key = { it.id }) { playlist ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlay(playlist) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EditorialSpace.gutter, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cover = playlist.trackIds.firstNotNullOfOrNull { catalog[it]?.thumbnailUrl }.orEmpty()
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(shape)
                            .background(tokens.surfaceSunken)
                            .border(1.dp, tokens.rule, shape)
                    ) {
                        if (cover.isBlank()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                MusicPlaceholderArt(Modifier.size(28.dp))
                            }
                        } else {
                            EditorialImage(
                                url = cover,
                                contentDescription = playlist.title,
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
                            playlist.title,
                            style = EditorialType.Title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = t("{1}টি গান", playlist.trackIds.size),
                            style = EditorialType.Caption,
                            color = tokens.inkMuted
                        )
                    }
                    TextButton(onClick = { onDelete(playlist) }) { Text(t("মুছুন")) }
                }
                Hairline()
            }
        }
    }
}
