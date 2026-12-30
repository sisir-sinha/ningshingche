package com.ningshingche.app.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ningshingche.app.data.portal.AuthorRef
import com.ningshingche.app.data.portal.CategoryRef
import com.ningshingche.app.data.portal.IssueTags
import com.ningshingche.app.data.portal.stripHtml
import com.ningshingche.app.ui.components.FollowButton
import androidx.compose.ui.platform.testTag
import com.ningshingche.app.ui.components.HtmlFormattedText
import com.ningshingche.app.ui.components.VerifiedBadge
import com.ningshingche.app.ui.editorial.ArticleRow
import com.ningshingche.app.ui.editorial.CategoryPill
import com.ningshingche.app.ui.editorial.EditorialImage
import com.ningshingche.app.ui.editorial.EditorialShape
import com.ningshingche.app.ui.editorial.EditorialSpace
import com.ningshingche.app.ui.editorial.EditorialType
import com.ningshingche.app.ui.editorial.EmptyState
import com.ningshingche.app.ui.editorial.ErrorState
import com.ningshingche.app.ui.editorial.Hairline
import com.ningshingche.app.ui.editorial.LoadingFeed
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.SectionHeader
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

/**
 * The three list screens — search, category and author — share one paging
 * contract ([ListUiState]) and one rendering routine ([ArticleList]), so a
 * change to row behaviour or pagination touches a single place.
 */

@Composable
internal fun ArticleList(
    state: ListUiState,
    onArticleClick: (String) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = { },
    showEndMarker: Boolean = true,
    header: @Composable (() -> Unit)? = null
) {
    val listState = rememberLazyListState()

    // Infinite scroll: request the next page when the last rendered row is
    // within three positions of the end.
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && state is ListUiState.Ready && !state.isLoadingMore && !state.endReached) {
            onLoadMore()
        }
    }

    when (state) {
        ListUiState.Loading -> LoadingFeed(modifier = modifier)

        is ListUiState.Error -> ErrorState(
            message = state.message,
            onRetry = onRetry,
            modifier = modifier
        )

        is ListUiState.Ready -> {
            if (state.articles.isEmpty() && header == null) {
                EmptyState(message = t("এখানে কোনো প্রবন্ধ পাওয়া যায়নি।"), modifier = modifier)
                return
            }
            LazyColumn(
                state = listState,
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = EditorialSpace.xxl)
            ) {
                if (header != null) item { header() }
                if (state.articles.isEmpty()) {
                    item {
                        EmptyState(message = t("এখানে কোনো প্রবন্ধ পাওয়া যায়নি।"))
                    }
                }
                items(state.articles, key = { it.id }) { article ->
                    ArticleRow(article = article, onClick = { onArticleClick(article.id) })
                    Hairline(modifier = Modifier.padding(horizontal = EditorialSpace.gutter))
                }
                item {
                    when {
                        state.isLoadingMore -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(EditorialSpace.lg),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = LocalEditorialTokens.current.accent
                            )
                        }
                        state.endReached && state.articles.isNotEmpty() && showEndMarker -> Text(
                            text = t("— শেষ —"),
                            style = EditorialType.Caption,
                            color = LocalEditorialTokens.current.inkMuted,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(EditorialSpace.lg),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        else -> Spacer(Modifier.height(EditorialSpace.md))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Search
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBackClick: () -> Unit,
    onArticleClick: (String) -> Unit,
    onCategoryClick: (CategoryRef) -> Unit,
    onMusicArtistClick: (String) -> Unit = {},
    onMusicAlbumClick: (String) -> Unit = {},
    onMusicGenreClick: (String) -> Unit = {},
    onUploaderClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()
    val query by viewModel.query.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val songsHasMore by viewModel.songsHasMore.collectAsState()
    val songsLoading by viewModel.songsLoading.collectAsState()
    val songsError by viewModel.songsError.collectAsState()
    val player = com.ningshingche.app.ui.components.LocalMusicController.current
    var field by remember { mutableStateOf(TextFieldValue(query)) }

    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(tNow("অনুসন্ধান"), style = EditorialType.Title) },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tNow("পেছনে"))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                SearchField(
                    value = field,
                    onValueChange = {
                        field = it
                        viewModel.onQueryChange(it.text)
                    },
                    onSubmit = { viewModel.submit(field.text) },
                    modifier = Modifier.padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.xs)
                )
                if (categories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.sm)
                    ) {
                        // Horizontal pager would be overkill; a wrapped row of
                        // chips keeps all fifteen categories reachable.
                        Column(verticalArrangement = Arrangement.spacedBy(EditorialSpace.xs)) {
                            categories.chunked(4).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(EditorialSpace.xs)) {
                                    row.forEach { category ->
                                        CategoryPill(title = category.title, onClick = { onCategoryClick(category) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (query.trim().length < 2) {
            EmptyState(
                message = tNow("অন্তত দুই অক্ষর লিখুন। শিরোনাম, উপশিরোনাম, লেখক, ট্যাগ ও লেখার ভেতরে খোঁজা হয়।"),
                modifier = Modifier.padding(padding)
            )
        } else if ((songs.isNotEmpty() || songsHasMore || songsLoading || songsError != null) && state !is ListUiState.Ready) {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(bottom = EditorialSpace.xxl)
            ) {
                item {
                    SectionHeader(title = tNow("গান"),
                        subtitle = if (!songsHasMore && !songsLoading && songs.isNotEmpty()) tNow("{1}টি মিল", songs.size) else null,
                        actionLabel = when {
                            songsLoading -> null
                            songsError != null -> tNow("আবার চেষ্টা করুন")
                            songsHasMore -> tNow("আরও দেখুন")
                            else -> null
                        },
                        onAction = if (songsError != null && !songsHasMore) viewModel::retrySongs else viewModel::loadMoreSongs)
                    if (songsError != null) Text(songsError.orEmpty(), color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = EditorialSpace.gutter))
                    if (songsLoading) CircularProgressIndicator(modifier = Modifier.padding(horizontal = EditorialSpace.gutter).size(20.dp), strokeWidth = 2.dp)
                }
                items(songs, key = { "song-${it.id}" }) { track ->
                    MusicCatalogCard(
                        track = track,
                        onClick = { player.play(track, songs, expand = true) },
                        onUploaderClick = { onUploaderClick(it) },
                        onArtistClick = onMusicArtistClick,
                        onAlbumClick = onMusicAlbumClick,
                        onGenreClick = onMusicGenreClick
                    )
                }
                item {
                    if (state is ListUiState.Error) {
                        ErrorState(message = (state as ListUiState.Error).message,
                            onRetry = { viewModel.submit(field.text) })
                    } else Box(
                        modifier = Modifier.fillMaxWidth().padding(EditorialSpace.lg),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = LocalEditorialTokens.current.accent
                        )
                    }
                }
            }
        } else {
            ArticleList(
                state = state,
                onArticleClick = onArticleClick,
                onLoadMore = viewModel::loadMore,
                onRetry = { viewModel.submit(field.text) },
                modifier = Modifier.padding(padding)
            ) {
                if (songs.isNotEmpty() || songsHasMore || songsLoading || songsError != null) {
                    SectionHeader(title = tNow("গান"),
                        subtitle = if (!songsHasMore && !songsLoading && songs.isNotEmpty()) tNow("{1}টি মিল", songs.size) else null,
                        actionLabel = when {
                            songsLoading -> null
                            songsError != null -> tNow("আবার চেষ্টা করুন")
                            songsHasMore -> tNow("আরও দেখুন")
                            else -> null
                        },
                        onAction = if (songsError != null && !songsHasMore) viewModel::retrySongs else viewModel::loadMoreSongs)
                    if (songsError != null) Text(songsError.orEmpty(), color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = EditorialSpace.gutter))
                    if (songsLoading) CircularProgressIndicator(modifier = Modifier.padding(horizontal = EditorialSpace.gutter).size(20.dp), strokeWidth = 2.dp)
                    songs.forEach { track ->
                        MusicCatalogCard(
                            track = track, onClick = { player.play(track, songs, expand = true) },
                            onUploaderClick = onUploaderClick, onArtistClick = onMusicArtistClick,
                            onAlbumClick = onMusicAlbumClick, onGenreClick = onMusicGenreClick
                        )
                    }
                }
                if (state is ListUiState.Ready) {
                    val ready = state as ListUiState.Ready
                    SectionHeader(
                        title = if (ready.articles.isEmpty() && songs.isEmpty() && !songsLoading) tNow("কোনো ফলাফল নেই") else tNow("ফলাফল"),
                        subtitle = when {
                            ready.total != null -> tNow("{1} টি প্রবন্ধ", ready.total)
                            // Plain text on purpose: a key with the query spliced into
                            // it is harder to translate than two short strings.
                            ready.articles.isEmpty() -> tNow("অন্য শব্দে চেষ্টা করুন")
                            else -> null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        // The field searched as you typed but the keyboard's search key did
        // nothing, which reads as "search is broken". It now submits.
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        textStyle = EditorialType.Body,
                    placeholder = { Text(t("প্রবন্ধ ও গান খুঁজুন..."), style = EditorialType.Body, color = tokens.inkMuted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = tokens.inkMuted) },
        trailingIcon = {
            if (value.text.isNotEmpty()) {
                IconButton(onClick = { onValueChange(TextFieldValue("")); onSubmit() }) {
                    Icon(Icons.Default.Close, contentDescription = t("মুছুন"), tint = tokens.inkMuted)
                }
            }
        },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(EditorialShape.chip),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        modifier = modifier.fillMaxWidth()
    )
}

// ---------------------------------------------------------------------------
// Category
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    viewModel: CategoryViewModel,
    onBackClick: () -> Unit,
    onArticleClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()
    val category by viewModel.category.collectAsState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = category?.title ?: t("বিভাগ"),
                        style = EditorialType.Title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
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
        ArticleList(
            state = state,
            onArticleClick = onArticleClick,
            onLoadMore = viewModel::loadMore,
            onRetry = { viewModel.load() },
            modifier = Modifier.padding(padding),
            showEndMarker = false
        ) {
            Column(modifier = Modifier.padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.md)) {
                Hairline()
                Spacer(Modifier.height(EditorialSpace.md))
                Text(
                    text = t("ক্যাটাগরির প্রবন্ধহানি"),
                    style = EditorialType.Headline,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (state is ListUiState.Ready) {
                    val total = (state as ListUiState.Ready).total
                    if (total != null) {
                        Spacer(Modifier.height(EditorialSpace.xs))
                        Text(
                            text = t("{1} টি প্রবন্ধ", total),
                            style = EditorialType.Caption,
                            color = LocalEditorialTokens.current.inkMuted
                        )
                    }
                }
                Spacer(Modifier.height(EditorialSpace.sm))
                Hairline()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tag results
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagScreen(
    viewModel: TagViewModel,
    onBackClick: () -> Unit,
    onArticleClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()
    val label = "#${IssueTags.clean(viewModel.tag)}"
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(label, style = EditorialType.Title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
        ArticleList(
            state = state,
            onArticleClick = onArticleClick,
            onLoadMore = viewModel::loadMore,
            onRetry = viewModel::load,
            modifier = Modifier.padding(padding)
        )
    }
}

// ---------------------------------------------------------------------------
// Annual issue
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueScreen(
    viewModel: IssueViewModel,
    onBackClick: () -> Unit,
    onArticleClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()
    val label = "${t("নিংশিং চে")}-${toBengaliNumeral(viewModel.year)}"

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(label, style = EditorialType.Title) },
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
        ArticleList(
            state = state,
            onArticleClick = onArticleClick,
            onLoadMore = viewModel::loadMore,
            onRetry = { viewModel.load() },
            modifier = Modifier.padding(padding)
        ) {
            Column(modifier = Modifier.padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.md)) {
                Text(
                    text = label,
                    style = EditorialType.Display,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(EditorialSpace.xs))
                Text(
                    text = t("বার্ষিক সংখ্যা • {1} সালে প্রকাশিত লেখাসমূহ", toBengaliNumeral(viewModel.year)),
                    style = EditorialType.Body,
                    color = LocalEditorialTokens.current.inkSoft
                )
                if (state is ListUiState.Ready) {
                    val total = (state as ListUiState.Ready).total
                    if (total != null) {
                        Spacer(Modifier.height(EditorialSpace.sm))
                        Text(
                            text = t("{1} টি প্রবন্ধ", toBengaliNumeral(total)),
                            style = EditorialType.Caption,
                            color = LocalEditorialTokens.current.inkMuted
                        )
                    }
                }
                Spacer(Modifier.height(EditorialSpace.sm))
                Hairline()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Author
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorScreen(
    viewModel: AuthorViewModel,
    onBackClick: () -> Unit,
    onArticleClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** This writer is followed (063); a null toggle hides the button. */
    following: Boolean = false,
    onToggleFollow: (() -> Unit)? = null,
    loadFollowerCount: suspend (String) -> Result<Int> = { Result.failure(IllegalStateException("no loader")) }
) {
    val state by viewModel.state.collectAsState()
    val author by viewModel.author.collectAsState()
    var followerCount by remember(author?.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(author?.id) {
        val authorId = author?.id ?: return@LaunchedEffect
        loadFollowerCount(authorId).onSuccess { followerCount = it }
    }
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

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(author?.name ?: t("লেখক"), style = EditorialType.Title) },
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
        ArticleList(
            state = state,
            onArticleClick = onArticleClick,
            onLoadMore = viewModel::loadMore,
            onRetry = { viewModel.load() },
            modifier = Modifier.padding(padding)
        ) {
            AuthorHeader(
                author = author,
                following = following,
                onToggleFollow = toggleFollowNow,
                followerCount = followerCount
            )
        }
    }
}

@Composable
private fun AuthorHeader(
    author: AuthorRef?,
    following: Boolean = false,
    onToggleFollow: (() -> Unit)? = null,
    followerCount: Int? = null
) {
    if (author == null) return
    val isVerified = com.ningshingche.app.data.remote.AuthorProfiles.isOfficial(author.imageUrl) || author.isVerified
    val tokens = LocalEditorialTokens.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = EditorialSpace.gutter, vertical = EditorialSpace.md),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Author profile header container (100% full width)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(all = EditorialSpace.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Author Avatar with subtle border
                Box {
                    EditorialImage(
                        url = author.imageUrl,
                        contentDescription = author.name,
                        modifier = Modifier
                            .size(88.dp)
                            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), CircleShape),
                        shape = CircleShape
                    )
                }

                Spacer(Modifier.height(EditorialSpace.sm))

                // Author Name & Verified Badge (strictly single line)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = EditorialSpace.xs)
                ) {
                    Text(
                        text = author.name,
                        style = EditorialType.Display.copy(
                            fontSize = textSize(20),
                            lineHeight = leading(20),
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (isVerified) {
                        Spacer(Modifier.width(6.dp))
                        VerifiedBadge(size = 18.dp)
                    }
                }

                // Designation
                if (author.designation.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = author.designation,
                        style = EditorialType.Subtitle,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                // Location
                if (author.location.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = tokens.inkMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = author.location,
                            style = EditorialType.Caption,
                            color = tokens.inkMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (followerCount != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tNow("{1} অনুসারী", toBengaliNumeral(followerCount)),
                        style = EditorialType.Caption,
                        color = tokens.inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("author_followers")
                    )
                }

                if (onToggleFollow != null) {
                    Spacer(Modifier.height(EditorialSpace.md))
                    FollowButton(
                        following = following,
                        onToggle = onToggleFollow,
                        modifier = Modifier.testTag("author_follow_button")
                    )
                }

                // Formatted HTML Description from WYSIWYG Editor with See more / See less toggle
                if (author.bio.isNotBlank()) {
                    Spacer(Modifier.height(EditorialSpace.md))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        thickness = 0.8.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(EditorialSpace.md))

                    val plainBio = remember(author.bio) { stripHtml(author.bio).trim() }
                    val isLongBio = plainBio.length > 180
                    var isExpanded by remember { mutableStateOf(false) }

                    HtmlFormattedText(
                        html = author.bio,
                        fontSize = textSize(14.5),
                        lineHeight = leading(14.5),
                        baseTextColor = tokens.inkSoft,
                        maxLines = if (isExpanded || !isLongBio) Int.MAX_VALUE else 3,
                        overflow = if (isExpanded || !isLongBio) TextOverflow.Clip else TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isLongBio) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isExpanded = !isExpanded }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = if (isExpanded) "See less" else "See more",
                                style = EditorialType.Subtitle.copy(
                                    fontSize = textSize(13.5),
                                    lineHeight = leading(13.5),
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(3.dp))
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "See less" else "See more",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(EditorialSpace.lg))

        // Author articles section title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = t("লেখকের রচনাবলী"),
                style = EditorialType.Title,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(EditorialSpace.xs))
        Hairline(modifier = Modifier.fillMaxWidth())
    }
}
