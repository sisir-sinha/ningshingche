package com.ningshingche.app.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ningshingche.app.data.auth.GoogleAuthRepository
import com.ningshingche.app.data.preferences.CommenterDetailsStore
import com.ningshingche.app.data.portal.ArticleDetail
import com.ningshingche.app.data.remote.UserProfile
import com.ningshingche.app.data.portal.ArticleSummary
import com.ningshingche.app.data.portal.AuthorRef
import com.ningshingche.app.data.portal.CategoryRef
import com.ningshingche.app.data.portal.CommentItem
import com.ningshingche.app.data.portal.HomeFeed
import com.ningshingche.app.data.portal.MusicTrack
import com.ningshingche.app.data.portal.MUSIC_PAGE_SIZE
import com.ningshingche.app.data.portal.VideoItem
import com.ningshingche.app.data.portal.Page
import com.ningshingche.app.data.portal.PortalError
import com.ningshingche.app.NinghsingCheApp
import com.ningshingche.app.data.portal.Contributor
import com.ningshingche.app.data.portal.ForumDiscussion
import com.ningshingche.app.data.portal.ForumOverview
import com.ningshingche.app.data.portal.PortalRepository
import com.ningshingche.app.data.portal.GalleryItem
import com.ningshingche.app.data.portal.IssueSummary
import com.ningshingche.app.data.portal.IssueTags
import com.ningshingche.app.data.portal.PortalConfig
import com.ningshingche.app.data.portal.PortalProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.components.AppToasts
import com.ningshingche.app.ui.components.GatePrompts
import com.ningshingche.app.ui.i18n.tNow

/**
 * ViewModels for the public reader.
 *
 * One rule runs through all of them: **the UI state is a single sealed value**,
 * so a screen is either loading, has content, or has an error — never two of
 * those at once. Paged screens additionally keep `isLoadingMore` and `total`
 * alongside a `Ready` state so a "load more" failure does not blank the list.
 */

private fun PortalError?.message(): String =
    (this as? PortalError)?.message ?: tNow("তথ্য লোড করতে সমস্যা হয়েছে।")

// ---------------------------------------------------------------------------
// Home
// ---------------------------------------------------------------------------

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(val feed: HomeFeed, val isRefreshing: Boolean = false) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

/** How many names the home page shows before "সব দেখুন". */
private const val HOME_CONTRIBUTOR_COUNT = 5

/** How many threads the home page's forum strip shows. */
private const val HOME_FORUM_COUNT = 5

data class MusicSearchState(
    val query: String = "", val tracks: List<MusicTrack> = emptyList(),
    val loading: Boolean = false, val loadingMore: Boolean = false,
    val hasMore: Boolean = false, val error: String? = null
)

/**
 * The music list in a shuffled order for one refresh.
 *
 * Deterministic for a given [seed] (a seeded shuffle, stable for the same
 * seed string), so a page that is re-emitted keeps its order, while every reload —
 * opening the music page, or pulling to refresh — mints a new seed in
 * [HomeViewModel.refreshMusicPage] and the songs come back in a new order
 * instead of the same ten rows in the same order every time. Only the page
 * being loaded is shuffled; pages already on screen do not jump around while
 * the reader scrolls into the next one.
 */
internal fun shuffleMusicTracks(tracks: List<MusicTrack>, seed: String): List<MusicTrack> =
    if (tracks.size < 2) tracks else tracks.shuffled(kotlin.random.Random(seed.hashCode()))

class HomeViewModel(private val repository: PortalRepository) : ViewModel() {

    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** Set when the feed falls back to cached/stale data after a failure. */
    private val _offlineNotice = MutableStateFlow<String?>(null)
    val offlineNotice: StateFlow<String?> = _offlineNotice.asStateFlow()

    private val _videoCatalog = MutableStateFlow<List<VideoItem>>(emptyList())
    val videoCatalog: StateFlow<List<VideoItem>> = _videoCatalog.asStateFlow()

    private val _videosLoading = MutableStateFlow(false)
    val videosLoading: StateFlow<Boolean> = _videosLoading.asStateFlow()

    /**
     * This month's contributor board. Empty for a guest: the database refuses the
     * read without a session, so there is nothing to ask for.
     */
    private val _contributors = MutableStateFlow<List<Contributor>>(emptyList())
    val contributors: StateFlow<List<Contributor>> = _contributors.asStateFlow()

    private val _contributorsLoading = MutableStateFlow(false)
    val contributorsLoading: StateFlow<Boolean> = _contributorsLoading.asStateFlow()

    /**
     * Why the board is empty, when it is empty because the request failed. The
     * home page shows it with a retry: a board nobody can read and a board
     * nobody is on must not look the same.
     */
    private val _contributorsError = MutableStateFlow<String?>(null)
    val contributorsError: StateFlow<String?> = _contributorsError.asStateFlow()

    /** True when the board was refused for want of a session, not merely unreachable. */
    private val _contributorsRefused = MutableStateFlow(false)
    val contributorsRefused: StateFlow<Boolean> = _contributorsRefused.asStateFlow()

    /**
     * The month the board covers, as the database names it (`2026-09`).
     *
     * The subtitle says "সেপ্টেম্বর মাস", and the month comes from the answer
     * rather than the phone's clock: near midnight on the last of a month the
     * two can disagree, and the board is the database's.
     */
    private val _contributorsMonth = MutableStateFlow("")
    val contributorsMonth: StateFlow<String> = _contributorsMonth.asStateFlow()

    /**
     * The forum's newest threads, for the home page.
     *
     * A registered-readers section, like the contributor board above it: the
     * request is gated here rather than the display, so a guest does not ask the
     * database for something the page will not show them.
     */
    private val _forumLatest = MutableStateFlow<List<ForumDiscussion>>(emptyList())
    val forumLatest: StateFlow<List<ForumDiscussion>> = _forumLatest.asStateFlow()

    private val _forumLatestError = MutableStateFlow<String?>(null)
    val forumLatestError: StateFlow<String?> = _forumLatestError.asStateFlow()

    private val _forumLatestLoading = MutableStateFlow(false)
    val forumLatestLoading: StateFlow<Boolean> = _forumLatestLoading.asStateFlow()

    private val _musicCatalog = MutableStateFlow<List<MusicTrack>>(emptyList())
    val musicCatalog: StateFlow<List<MusicTrack>> = _musicCatalog.asStateFlow()

    private val _musicLoading = MutableStateFlow(false)
    val musicLoading: StateFlow<Boolean> = _musicLoading.asStateFlow()

    private val _musicError = MutableStateFlow<String?>(null)
    val musicError: StateFlow<String?> = _musicError.asStateFlow()

    // The All tab is separate from the complete catalogue used by shelves,
    // playlist resolution and search; opening it requests only ten rows.
    // Each refresh shuffles those rows (see shuffleMusicTracks).
    private val _musicPageTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val musicPageTracks: StateFlow<List<MusicTrack>> = _musicPageTracks.asStateFlow()
    private val _musicPageLoading = MutableStateFlow(false)
    val musicPageLoading: StateFlow<Boolean> = _musicPageLoading.asStateFlow()
    private val _musicPageMoreLoading = MutableStateFlow(false)
    val musicPageMoreLoading: StateFlow<Boolean> = _musicPageMoreLoading.asStateFlow()
    private val _musicPageError = MutableStateFlow<String?>(null)
    val musicPageError: StateFlow<String?> = _musicPageError.asStateFlow()
    private val _musicPageRefreshFailed = MutableStateFlow(false)
    val musicPageRefreshFailed: StateFlow<Boolean> = _musicPageRefreshFailed.asStateFlow()
    private val _musicPageHasMore = MutableStateFlow(false)
    val musicPageHasMore: StateFlow<Boolean> = _musicPageHasMore.asStateFlow()
    private var musicOffset = 0
    private var musicPageJob: Job? = null
    private var musicPageGeneration = 0L
    private var musicSeed = ""
    private var musicShuffleSeed = ""
    private var musicSnapshot: String? = null
    private var musicRanked = false

    fun refreshMusicPage() {
        val generation = ++musicPageGeneration
        // Commit the new paging session only after its first page succeeds.
        // A failed refresh must leave the previous seed/order usable.
        val seed = java.util.UUID.randomUUID().toString()
        musicPageJob?.cancel()
        _musicPageMoreLoading.value = false
        _musicPageLoading.value = true
        _musicPageError.value = null
        _musicPageRefreshFailed.value = false
        musicPageJob = viewModelScope.launch {
            try {
                // Last-good cached page is shown immediately while a forced API
                // request follows; never clear existing rows on failure.
                if (_musicPageTracks.value.isEmpty()) {
                    repository.musicTrackPage(0, forceNetwork = false).onSuccess { cached ->
                        if (musicPageGeneration == generation) {
                            _musicPageTracks.value = shuffleMusicTracks(cached.tracks, seed)
                            musicShuffleSeed = seed
                            musicOffset = cached.rawCount
                            musicRanked = false
                            musicSnapshot = null
                            _musicPageHasMore.value = cached.rawCount == MUSIC_PAGE_SIZE
                        }
                    }
                }
                val result = repository.musicTrackPage(0, forceNetwork = true, seed = seed)
                if (musicPageGeneration != generation) return@launch
                result.onSuccess { page ->
                    _musicPageTracks.value = shuffleMusicTracks(page.tracks, seed)
                    musicShuffleSeed = seed
                    musicOffset = page.rawCount
                    musicSeed = seed
                    musicRanked = page.ranked
                    musicSnapshot = page.rankingSnapshot
                    _musicPageHasMore.value = page.rawCount == MUSIC_PAGE_SIZE
                    _musicPageError.value = null
                }.onFailure { error ->
                    _musicPageRefreshFailed.value = true
                    // A failed refresh must not block paging of an existing
                    // last-good direct page; keep refresh and paging errors separate.
                    _musicPageError.value = if (_musicPageTracks.value.isEmpty())
                        (error as? PortalError).message() else null
                }
            } finally {
                if (musicPageGeneration == generation) _musicPageLoading.value = false
            }
        }
    }

    fun loadMoreMusic() {
        if (_musicPageLoading.value || _musicPageMoreLoading.value || !_musicPageHasMore.value) return
        _musicPageMoreLoading.value = true
        _musicPageError.value = null
        val generation = musicPageGeneration
        val offset = musicOffset
        musicPageJob = viewModelScope.launch {
            try {
                val result = repository.musicTrackPage(offset, forceNetwork = true,
                    seed = musicSeed.takeIf { musicRanked }, snapshot = musicSnapshot)
                if (musicPageGeneration != generation) return@launch
                result.onSuccess { page ->
                    val shuffledPage = shuffleMusicTracks(
                        page.tracks, musicShuffleSeed.ifBlank { musicSeed }
                    )
                    _musicPageTracks.value = (_musicPageTracks.value + shuffledPage).distinctBy { it.id }
                    musicOffset = offset + page.rawCount
                    _musicPageHasMore.value = page.rawCount == MUSIC_PAGE_SIZE
                }.onFailure { error -> _musicPageError.value = (error as? PortalError).message() }
            } finally {
                if (musicPageGeneration == generation) _musicPageMoreLoading.value = false
            }
        }
    }

    private val _musicSearch = MutableStateFlow(MusicSearchState())
    val musicSearch: StateFlow<MusicSearchState> = _musicSearch.asStateFlow()
    private var musicSearchJob: Job? = null
    private var musicSearchGeneration = 0L
    private var musicSearchOffset = 0
    private var musicSearchSeed = ""
    private var musicSearchSnapshot: String? = null
    private var musicSearchRanked = false

    fun searchMusic(query: String, immediate: Boolean = false) {
        val term = query.trim()
        val generation = ++musicSearchGeneration
        musicSearchJob?.cancel()
        musicSearchOffset = 0
        musicSearchSnapshot = null
        musicSearchRanked = false
        musicSearchSeed = java.util.UUID.randomUUID().toString()
        val seed = musicSearchSeed
        _musicSearch.value = MusicSearchState(query = term, loading = term.isNotEmpty())
        if (term.isEmpty()) return
        musicSearchJob = viewModelScope.launch {
            if (!immediate) delay(320)
            val result = repository.musicTrackPage(0, forceNetwork = true, seed = seed, query = term)
            if (generation != musicSearchGeneration) return@launch
            result.onSuccess { page ->
                musicSearchOffset = page.rawCount
                musicSearchSnapshot = page.rankingSnapshot
                musicSearchRanked = page.ranked
                _musicSearch.value = MusicSearchState(query = term, tracks = page.tracks,
                    hasMore = page.rawCount == MUSIC_PAGE_SIZE)
            }.onFailure { _musicSearch.value = MusicSearchState(query = term, error = (it as? PortalError).message()) }
        }
    }

    fun loadMoreMusicSearch() {
        val current = _musicSearch.value
        if (current.loading || current.loadingMore || !current.hasMore || current.query.isBlank()) return
        _musicSearch.value = current.copy(loadingMore = true, error = null)
        val generation = musicSearchGeneration
        val offset = musicSearchOffset
        musicSearchJob = viewModelScope.launch {
            val result = repository.musicTrackPage(offset, forceNetwork = true,
                seed = musicSearchSeed.takeIf { musicSearchRanked }, snapshot = musicSearchSnapshot,
                query = current.query)
            if (generation != musicSearchGeneration) return@launch
            result.onSuccess { page ->
                musicSearchOffset = offset + page.rawCount
                _musicSearch.value = current.copy(tracks = (current.tracks + page.tracks).distinctBy { it.id },
                    loadingMore = false, hasMore = page.rawCount == MUSIC_PAGE_SIZE)
            }.onFailure { _musicSearch.value = current.copy(loadingMore = false, error = (it as? PortalError).message()) }
        }
    }

    init {
        load()
        viewModelScope.launch {
            var refreshJob: Job? = null
            PortalProvider.cacheChanges()?.collect {
                refreshJob?.cancel()
                refreshJob = launch {
                    delay(1000)
                    repository.invalidatePublicMemoryCache()
                    if (_state.value is HomeUiState.Ready) load()
                }
            }
        }
    }

    fun loadVideoCatalog(force: Boolean = false) {
        viewModelScope.launch {
            _videosLoading.value = true
            repository.videos(limit = 200, forceRefresh = force)
                .onSuccess { _videoCatalog.value = it }
                .onFailure {
                    if (_videoCatalog.value.isEmpty()) {
                        _videoCatalog.value =
                            (_state.value as? HomeUiState.Ready)?.feed?.videos.orEmpty()
                    }
                }
            _videosLoading.value = false
        }
    }

    /**
     * The top contributors, for the home page. `isSignedIn` gates the request
     * rather than the display: an unsigned reader never calls the RPC, so the
     * board is not merely hidden from them.
     */
    fun loadContributors(isSignedIn: Boolean, force: Boolean = false) {
        if (!isSignedIn) {
            _contributors.value = emptyList()
            _contributorsError.value = null
            _contributorsRefused.value = false
            return
        }
        if (_contributorsLoading.value) return
        if (!force && _contributors.value.isNotEmpty()) return
        viewModelScope.launch {
            _contributorsLoading.value = true
            _contributorsError.value = null
            _contributorsRefused.value = false
            repository.contributorBoard(limit = HOME_CONTRIBUTOR_COUNT)
                .onSuccess {
                    _contributors.value = it.contributors
                    _contributorsMonth.value = it.monthKey
                    _contributorsError.value = null
                }
                .onFailure { failure ->
                    val refused = failure is PortalError.SignedOut
                    // Never the database's own sentence: it is English, and it
                    // reads as a permission problem to somebody who is signed in.
                    _contributorsError.value = if (refused) {
                        PortalError.SignedOut.SESSION_EXPIRED
                    } else {
                        (failure as? PortalError).message()
                    }
                    _contributorsRefused.value = refused
                }
            _contributorsLoading.value = false
        }
    }

    /**
     * সাম্প্রতিক আলোচনা for the home page: the five threads that moved last.
     *
     * `recent` is the forum's own default order — a new thread, or an old one that
     * has just been answered — so the strip is what a reader would see at the top
     * of the forum itself.
     */
    fun loadForumLatest(isSignedIn: Boolean, force: Boolean = false) {
        if (!isSignedIn) {
            _forumLatest.value = emptyList()
            _forumLatestError.value = null
            return
        }
        if (_forumLatestLoading.value) return
        if (!force && _forumLatest.value.isNotEmpty()) return
        viewModelScope.launch {
            _forumLatestLoading.value = true
            _forumLatestError.value = null
            repository.forumOverview(limit = HOME_FORUM_COUNT, order = ForumOverview.ORDER_RECENT)
                .onSuccess { _forumLatest.value = it.latest.take(HOME_FORUM_COUNT) }
                .onFailure { failure ->
                    // The strip is a way into the forum, not the forum: a failure
                    // is said in one quiet line under the heading, and the reader
                    // has the Forum row in the account menu either way.
                    _forumLatestError.value = (failure as? PortalError)?.message()
                        ?: tNow("আলোচনা আনা যায়নি।")
                }
            _forumLatestLoading.value = false
        }
    }

    fun loadMusicCatalog(force: Boolean = false) {
        viewModelScope.launch {
            _musicLoading.value = true
            _musicError.value = null
            repository.musicTracks(limit = 500, forceRefresh = force)
                .onSuccess {
                    _musicCatalog.value = it
                    _musicError.value = null
                }
                .onFailure { error ->
                    if (_musicCatalog.value.isEmpty()) {
                        _musicCatalog.value =
                            (_state.value as? HomeUiState.Ready)?.feed?.music.orEmpty()
                    }
                    if (_musicCatalog.value.isEmpty()) {
                        _musicError.value = (error as? PortalError).message()
                    }
                }
            _musicLoading.value = false
        }
    }

    fun load(force: Boolean = false) {
        if (force) PortalProvider.refreshPublicCacheSoon()
        viewModelScope.launch {
            if (force) repository.invalidatePublicMemoryCache()
            val isRefresh = _state.value is HomeUiState.Ready
            if (isRefresh) {
                _state.update { current ->
                    if (current is HomeUiState.Ready) current.copy(isRefreshing = true) else current
                }
            } else {
                _state.value = HomeUiState.Loading
            }

            repository.homeFeed()
                .onSuccess { feed ->
                    _state.value = HomeUiState.Ready(feed)
                    _offlineNotice.value = null
                    val notifier = runCatching { NinghsingCheApp.instance.contentUpdateNotifier }.getOrNull()
                    notifier?.ingest(feed, notify = false)
                }
                .onFailure { error ->
                    val portalError = error as? PortalError
                    val previous = (_state.value as? HomeUiState.Ready)?.feed
                    if (previous != null) {
                        // Keep showing what we have; pull-to-refresh just stops.
                        _state.value = HomeUiState.Ready(previous)
                        _offlineNotice.value = portalError.message()
                    } else {
                        _state.value = HomeUiState.Error(portalError.message())
                    }
                }
        }
    }
}

// ---------------------------------------------------------------------------
// Article reader
// ---------------------------------------------------------------------------

sealed interface ArticleUiState {
    data object Loading : ArticleUiState
    data class Ready(
        val article: ArticleDetail,
        val author: AuthorRef? = null,
        val comments: List<CommentItem> = emptyList(),
        val related: List<ArticleSummary> = emptyList(),
        val commentPosted: Boolean = false,
        val isRefreshing: Boolean = false,
        /** The comment being removed right now, or blank. */
        val deletingCommentId: String = ""
    ) : ArticleUiState
    data class Error(val message: String) : ArticleUiState
}

/** In-memory draft only: no SavedStateHandle or persistent comment-content field. */
data class CommentFormState(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val avatarUrl: String = "",
    val content: String = "",
    val detailsLoaded: Boolean = false,
    val identityFromAccount: Boolean = false,
    val isError: Boolean = false
)

class ArticleViewModel(
    private val repository: PortalRepository,
    @Suppress("UNUSED_PARAMETER") commenterDetailsStore: CommenterDetailsStore,
    private val currentUser: kotlinx.coroutines.flow.StateFlow<UserProfile?> = kotlinx.coroutines.flow.MutableStateFlow(null)
) : ViewModel() {

    private val _state = MutableStateFlow<ArticleUiState>(ArticleUiState.Loading)
    val state: StateFlow<ArticleUiState> = _state.asStateFlow()

    private val _commentStatus = MutableStateFlow<String?>(null)
    val commentStatus: StateFlow<String?> = _commentStatus.asStateFlow()

    private val _isPostingComment = MutableStateFlow(false)
    val isPostingComment: StateFlow<Boolean> = _isPostingComment.asStateFlow()

    private val _currentUserId = MutableStateFlow("")
    val currentUserId: StateFlow<String> = _currentUserId.asStateFlow()

    private val _commentForm = MutableStateFlow(CommentFormState())
    val commentForm: StateFlow<CommentFormState> = _commentForm.asStateFlow()

    private var currentIdOrSlug: String = ""

    init {
        viewModelScope.launch {
            // Do not load legacy guest identity or wait on local storage: account
            // identity is the sole source for authenticated comments.
            var previousUserId: String? = null
            currentUser.collect { user ->
                val nextId = user?.id
                val changedAccount = previousUserId != nextId
                previousUserId = nextId
                _currentUserId.value = nextId.orEmpty()
                _commentForm.update { form ->
                    form.copy(
                        name = user?.composedFullName().orEmpty(),
                        email = user?.email.orEmpty(),
                        phone = user?.phone.orEmpty(),
                        address = user?.address.orEmpty(),
                        avatarUrl = user?.avatarUrl.orEmpty(),
                        content = if (changedAccount) "" else form.content,
                        identityFromAccount = user != null && user.id.isNotBlank(),
                        detailsLoaded = true,
                        isError = false
                    )
                }
                if (changedAccount) _commentStatus.value = null
            }
        }
        viewModelScope.launch {
            var refreshJob: Job? = null
            PortalProvider.cacheChanges()?.collect {
                refreshJob?.cancel()
                refreshJob = launch refresh@ {
                    delay(1000)
                    val key = currentIdOrSlug
                    val ready = _state.value as? ArticleUiState.Ready ?: return@refresh
                    val result = repository.article(key)
                    if (result.exceptionOrNull() == PortalError.NotFound) {
                        if (key == currentIdOrSlug) _state.value = ArticleUiState.Error(PortalError.NotFound.message())
                        return@refresh
                    }
                    val updated = result.getOrNull() ?: return@refresh
                    val comments = repository.comments(updated.id).getOrNull()
                    if (key == currentIdOrSlug) _state.update { current ->
                        if (current is ArticleUiState.Ready && current.article.id == ready.article.id)
                            current.copy(article = updated, comments = comments ?: current.comments)
                        else current
                    }
                }
            }
        }
    }

    fun updateCommentForm(form: CommentFormState) {
        if (_isPostingComment.value || !_commentForm.value.detailsLoaded || currentUser.value == null) return
        _commentForm.value = form.copy(detailsLoaded = true, isError = false)
        _commentStatus.value = null
    }

    fun retry() {
        if (currentIdOrSlug.isNotBlank()) {
            load(currentIdOrSlug)
        }
    }

    fun refresh() {
        if (currentIdOrSlug.isBlank()) return
        PortalProvider.refreshPublicCacheSoon()
        val currentReady = _state.value as? ArticleUiState.Ready
        if (currentReady != null) {
            _state.value = currentReady.copy(isRefreshing = true)
        }
        viewModelScope.launch {
            val detail = repository.article(currentIdOrSlug)
            if (detail.isSuccess) {
                val article = detail.getOrThrow()
                val authorId = article.summary.authorId
                val authorRef = if (!authorId.isNullOrBlank()) {
                    repository.author(authorId).getOrNull()
                } else null
                val comments = repository.comments(article.id).getOrNull().orEmpty()
                val related = relatedOf(article)

                _state.value = ArticleUiState.Ready(
                    article = article,
                    author = authorRef ?: currentReady?.author,
                    comments = comments,
                    related = related,
                    isRefreshing = false
                )
            } else {
                if (currentReady != null) {
                    _state.value = currentReady.copy(isRefreshing = false)
                } else {
                    _state.value = ArticleUiState.Error((detail.exceptionOrNull() as? PortalError).message())
                }
            }
        }
    }

    fun load(idOrSlug: String) {
        if (currentIdOrSlug.isNotBlank() && currentIdOrSlug != idOrSlug.trim()) {
            _commentForm.update { it.copy(content = "", isError = false) }
            _commentStatus.value = null
        }
        currentIdOrSlug = idOrSlug.trim()
        if (currentIdOrSlug.isBlank()) {
            _state.value = ArticleUiState.Error(tNow("প্রবন্ধটি পাওয়া যায়নি।"))
            return
        }
        viewModelScope.launch {
            _state.value = ArticleUiState.Loading
            val detail = repository.article(currentIdOrSlug)

            if (detail.isFailure) {
                _state.value = ArticleUiState.Error((detail.exceptionOrNull() as? PortalError).message())
                return@launch
            }

            val article = detail.getOrThrow()
            _state.value = ArticleUiState.Ready(article)

            // View counting is a write, not a prerequisite for showing cached text.
            launch {
                val total = repository.recordArticleView(article.id).getOrNull()
                if (total != null) _state.update { current ->
                    if (current is ArticleUiState.Ready && current.article.id == article.id)
                        current.copy(article = current.article.copy(summary = current.article.summary.copy(viewsCount = total)))
                    else current
                }
            }

            // Load author details if available
            launch {
                val authorId = article.summary.authorId
                if (!authorId.isNullOrBlank()) {
                    val authorRef = repository.author(authorId).getOrNull()
                    if (authorRef != null) {
                        _state.update { current ->
                            (current as? ArticleUiState.Ready)?.copy(author = authorRef) ?: current
                        }
                    }
                }
            }

            // Comments and related reading are secondary: fetch them together
            // and drop either one if it fails rather than failing the article.
            launch {
                val comments = repository.comments(article.id).getOrNull().orEmpty()
                _state.update { current ->
                    (current as? ArticleUiState.Ready)?.copy(comments = comments) ?: current
                }
            }
            launch {
                val related = relatedOf(article)
                _state.update { current ->
                    (current as? ArticleUiState.Ready)?.copy(related = related) ?: current
                }
            }
        }
    }

    /** Same category first, then same author, capped at four. */
    private suspend fun relatedOf(article: ArticleDetail): List<ArticleSummary> {
        val categoryId = article.summary.categoryId
        val authorId = article.summary.authorId
        val picks = mutableListOf<ArticleSummary>()
        if (!categoryId.isNullOrBlank()) {
            repository.articlesByCategory(categoryId, limit = 8)
                .getOrNull()?.items?.let { picks += it }
        }
        if (picks.size < 4 && !authorId.isNullOrBlank()) {
            repository.articlesByAuthor(authorId, limit = 8)
                .getOrNull()?.items?.let { picks += it }
        }
        return picks
            .filter { it.id != article.id }
            .distinctBy { it.id }
            .take(4)
    }

    fun postComment() {
        if (_isPostingComment.value || !_commentForm.value.detailsLoaded) return
        val account = currentUser.value
        if (account == null || account.id.isBlank()) {
            // A guest reached for a database deed: the shared gate modal
            // asks for sign-in (its button walks to the login page).
            GatePrompts.guest()
            _commentStatus.value = tNow("মন্তব্য করতে সাইন ইন করুন।")
            return
        }
        val current = (_state.value as? ArticleUiState.Ready) ?: return
        val form = _commentForm.value
        // Never fall back to a previous reader's saved guest details.
        val name = account.composedFullName().ifBlank { account.fullName }.ifBlank { tNow("পাঠক") }
        val email = account.email
        val phone = account.phone
        val address = account.address
        val avatarUrl = account.avatarUrl
        val invalid = when {
            form.content.isBlank() -> tNow("মন্তব্য আবশ্যক।")
            email.isNotBlank() && !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim()) ->
                tNow("সঠিক ইমেইল দিন অথবা ঐচ্ছিক ঘরটি খালি রাখুন।")
            else -> null
        }
        if (invalid != null) {
            _commentForm.update { it.copy(isError = true) }
            _commentStatus.value = invalid
            return
        }
        // The comments on screen before this post: afterwards, the new one
        // is the row that was not here — that is the one Undo removes.
        val previousCommentIds = current.comments.map { it.id }.toSet()
        // Set synchronously, before launching: rapid taps must not create duplicate POSTs.
        _isPostingComment.value = true
        _commentForm.update { it.copy(isError = false) }
        _commentStatus.value = tNow("মন্তব্য পাঠানো হচ্ছে...")
        viewModelScope.launch {
            try {
                repository.postComment(
                    blogId = current.article.id,
                    blogTitle = current.article.title,
                    name = name,
                    email = email,
                    phone = phone,
                    content = form.content,
                    address = address,
                    avatarUrl = avatarUrl,
                    userId = account.id
                ).onSuccess {
                    if (currentUser.value?.id != account.id) return@onSuccess
                    // Clear the draft ONLY after the server confirms the insert.
                    _commentForm.update {
                        it.copy(
                            name = name.trim(),
                            email = email.trim(),
                            phone = phone.trim(),
                            address = address,
                            avatarUrl = avatarUrl,
                            content = "",
                            isError = false,
                            identityFromAccount = true
                        )
                    }
                    _commentStatus.value = tNow("মন্তব্য প্রকাশিত হয়েছে।")
                    val refreshedComments = repository.comments(current.article.id).getOrNull()
                    _state.update { state ->
                        val readyNow = state as? ArticleUiState.Ready
                        if (readyNow == null || readyNow.article.id != current.article.id) {
                            state
                        } else {
                            readyNow.copy(
                                commentPosted = true,
                                comments = refreshedComments ?: readyNow.comments
                            )
                        }
                    }
                    // The shared bottom toast (with Undo) every database deed
                    // raises: undoing removes the comment just posted.
                    refreshedComments
                        ?.firstOrNull { it.id !in previousCommentIds && it.userId == account.id }
                        ?.let { posted ->
                            AppToasts.undo(tNow("মন্তব্য প্রকাশিত হয়েছে")) {
                                deleteComment(posted.id)
                            }
                        }
                    PortalProvider.refreshPublicCacheSoon()
                }.onFailure { error ->
                    if (currentUser.value?.id != account.id) return@onFailure
                    _commentForm.update { it.copy(isError = true) }
                    _commentStatus.value = if (error is PortalError.Offline) {
                        tNow("ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করুন। আপনার মন্তব্য মুছে ফেলা হয়নি।")
                    } else (error as? PortalError).message()
                }
            } finally {
                _isPostingComment.value = false
            }
        }
    }

    /**
     * Remove one of the reader's own comments (migration 056). The card only
     * offers this on the reader's own comments, and the server checks again —
     * this guard keeps a stale tap from even making the call. On success the
     * row stays as its tombstone (057); on failure it stands and the form
     * status says so.
     */
    fun deleteComment(commentId: String) {
        val id = commentId.trim()
        if (id.isBlank()) return
        val ready = _state.value as? ArticleUiState.Ready ?: return
        if (ready.deletingCommentId.isNotBlank()) return
        val accountId = currentUser.value?.id.orEmpty()
        if (accountId.isBlank()) return
        if (ready.comments.none { it.id == id && it.userId == accountId }) return
        // Kept for the Undo toast: the same words can be posted back.
        val removed = ready.comments.firstOrNull { it.id == id }
        _state.update { state ->
            (state as? ArticleUiState.Ready)?.copy(deletingCommentId = id) ?: state
        }
        viewModelScope.launch {
            repository.deleteArticleComment(id)
                .onSuccess {
                    if (currentUser.value?.id != accountId) {
                        _state.update { state ->
                            (state as? ArticleUiState.Ready)?.copy(deletingCommentId = "") ?: state
                        }
                        return@onSuccess
                    }
                    _state.update { state ->
                        (state as? ArticleUiState.Ready)?.let { current ->
                            current.copy(
                                comments = current.comments.map {
                                    if (it.id == id) it.copy(status = "Deleted") else it
                                },
                                deletingCommentId = ""
                            )
                        } ?: state
                    }
                    // Bottom toast with Undo: the words can come back as a
                    // fresh comment (the tombstone itself stays deleted).
                    val removedComment = removed
                    if (removedComment != null && removedComment.content.isNotBlank()) {
                        AppToasts.undo(tNow("মন্তব্য সরানো হয়েছে")) {
                            restoreComment(removedComment)
                        }
                    }
                }
                .onFailure { error ->
                    _state.update { state ->
                        (state as? ArticleUiState.Ready)?.copy(deletingCommentId = "") ?: state
                    }
                    if (currentUser.value?.id == accountId) {
                        _commentStatus.value = if (error is PortalError.Offline) {
                            tNow("ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করুন। আপনার মন্তব্য মুছে ফেলা হয়নি।")
                        } else (error as? PortalError).message() ?: tNow("মন্তব্য মুছে ফেলা যায়নি।")
                    }
                }
        }
    }

    /**
     * Undo for a just-deleted comment: the same words go back up under the
     * reader's own name as a new comment, and the thread re-reads itself.
     * The tombstone stays deleted (057); what returns is the reader's voice.
     */
    private fun restoreComment(removed: CommentItem) {
        val account = currentUser.value ?: return
        if (account.id.isBlank()) return
        val current = _state.value as? ArticleUiState.Ready ?: return
        viewModelScope.launch {
            repository.postComment(
                blogId = current.article.id,
                blogTitle = current.article.title,
                name = removed.name
                    .ifBlank { account.composedFullName().ifBlank { account.fullName } }
                    .ifBlank { tNow("পাঠক") },
                email = account.email,
                phone = account.phone,
                content = removed.content,
                address = removed.address.ifBlank { account.address },
                avatarUrl = removed.avatarUrl.ifBlank { account.avatarUrl },
                userId = account.id
            ).onSuccess {
                if (currentUser.value?.id != account.id) return@onSuccess
                val refreshedComments = repository.comments(current.article.id).getOrNull()
                _state.update { state ->
                    val readyNow = state as? ArticleUiState.Ready
                    if (readyNow == null || readyNow.article.id != current.article.id) {
                        state
                    } else {
                        readyNow.copy(comments = refreshedComments ?: readyNow.comments)
                    }
                }
                PortalProvider.refreshPublicCacheSoon()
            }
        }
    }

}

// ---------------------------------------------------------------------------
// Paged article lists (category, author, search)
// ---------------------------------------------------------------------------

sealed interface ListUiState {
    data object Loading : ListUiState
    data class Ready(
        val articles: List<ArticleSummary>,
        val total: Int? = null,
        val isLoadingMore: Boolean = false,
        val endReached: Boolean = false
    ) : ListUiState
    data class Error(val message: String) : ListUiState
}

/** Shared paging logic so category, author and search lists behave identically. */
private class ArticlePaginator(
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val fetch: suspend (limit: Int, offset: Int) -> Result<Page<ArticleSummary>>
) {
    private val _state = MutableStateFlow<ListUiState>(ListUiState.Loading)
    val state: StateFlow<ListUiState> = _state.asStateFlow()

    fun loadFirst() {
        _state.value = ListUiState.Loading
        scope.launch {
            fetch(PAGE_SIZE, 0)
                .onSuccess { page ->
                    _state.value = ListUiState.Ready(
                        articles = page.items,
                        total = page.total,
                        endReached = page.items.size < PAGE_SIZE
                    )
                }
                .onFailure { _state.value = ListUiState.Error((it as? PortalError).message()) }
        }
    }

    fun loadMore() {
        val current = _state.value as? ListUiState.Ready ?: return
        if (current.isLoadingMore || current.endReached) return
        _state.value = current.copy(isLoadingMore = true)
        scope.launch {
            fetch(PAGE_SIZE, current.articles.size)
                .onSuccess { page ->
                    val merged = (current.articles + page.items).distinctBy { it.id }
                    _state.value = ListUiState.Ready(
                        articles = merged,
                        total = page.total ?: current.total,
                        endReached = page.items.isEmpty() || merged.size >= (page.total ?: Int.MAX_VALUE)
                    )
                }
                .onFailure {
                    _state.value = current.copy(isLoadingMore = false, endReached = true)
                }
        }
    }

    private companion object { const val PAGE_SIZE = 20 }
}

class CategoryViewModel(
    private val repository: PortalRepository,
    private val categorySlug: String
) : ViewModel() {

    private val _category = MutableStateFlow<CategoryRef?>(null)
    val category: StateFlow<CategoryRef?> = _category.asStateFlow()

    private val paginator = ArticlePaginator(viewModelScope) { limit, offset ->
        val id = _category.value?.id
            ?: repository.categoryBySlug(categorySlug).getOrNull()?.also { _category.value = it }?.id
        if (id == null) Result.failure(PortalError.NotFound)
        else repository.articlesByCategory(id, limit = limit, offset = offset)
    }
    val state: StateFlow<ListUiState> = paginator.state

    init { load() }

    fun load() {
        viewModelScope.launch {
            repository.categoryBySlug(categorySlug)
                .onSuccess { _category.value = it }
                .onFailure { _category.value = null }
            paginator.loadFirst()
        }
    }

    fun loadMore() = paginator.loadMore()
}

/** Paged results for a topic tag, distinct from categories and annual issues. */
class TagViewModel(
    private val repository: PortalRepository,
    val tag: String
) : ViewModel() {
    private val paginator = ArticlePaginator(viewModelScope) { limit, offset ->
        repository.articlesByTag(tag, limit = limit, offset = offset)
    }
    val state: StateFlow<ListUiState> = paginator.state

    init { load() }

    fun load() = paginator.loadFirst()
    fun loadMore() = paginator.loadMore()
}

class AuthorViewModel(
    private val repository: PortalRepository,
    private val authorId: String
) : ViewModel() {

    private val _author = MutableStateFlow<AuthorRef?>(null)
    val author: StateFlow<AuthorRef?> = _author.asStateFlow()

    private val paginator = ArticlePaginator(viewModelScope) { limit, offset ->
        repository.articlesByAuthor(authorId, limit = limit, offset = offset)
    }
    val state: StateFlow<ListUiState> = paginator.state

    init { load() }

    fun load() {
        viewModelScope.launch {
            repository.author(authorId).onSuccess { _author.value = it }
            paginator.loadFirst()
        }
    }

    fun loadMore() = paginator.loadMore()
}

/** Articles of one annual issue (`নিংশিং চে - YYYY` tag, any spelling). */
class IssueViewModel(
    private val repository: PortalRepository,
    val year: Int
) : ViewModel() {

    private val paginator = ArticlePaginator(viewModelScope) { limit, offset ->
        repository.articlesByIssue(year, limit = limit, offset = offset)
    }
    val state: StateFlow<ListUiState> = paginator.state

    init { load() }

    fun load() = paginator.loadFirst()

    fun loadMore() = paginator.loadMore()
}

// ---------------------------------------------------------------------------
// Explore
// ---------------------------------------------------------------------------

data class CategoryFacet(val category: CategoryRef, val articleCount: Int)

data class AuthorFacet(val author: AuthorRef, val articleCount: Int)

/** Everything the four Explore tabs show, loaded from the live API in one batch. */
data class ExploreData(
    val categories: List<CategoryFacet>,
    val authors: List<AuthorFacet>,
    val issues: List<IssueSummary>,
    val popular: List<ArticleSummary>
)

sealed interface ExploreUiState {
    data object Loading : ExploreUiState
    data class Ready(val data: ExploreData, val isRefreshing: Boolean = false) : ExploreUiState
    data class Error(val message: String) : ExploreUiState
}



/**
 * Explore ("অন্বেষণ ও সংগ্রহ").
 *
 * - **Categories**: the `categories` table with a real published-article count
 *   per category, derived from the facet scan (the table has no counter column).
 * - **Authors**: the `authors` table with a real article count; authors without
 *   a published article are listed last.
 * - **Issues**: annual `নিংশিং চে - YYYY` tags that actually have published
 *   articles (RPC from migration 013 when available, tag scan otherwise).
 * - **Popular & selected**: `is_special_article`/`is_feature` rows first, then
 *   the most viewed articles from the feed.
 */
class ExploreViewModel(private val repository: PortalRepository) : ViewModel() {

    private val _state = MutableStateFlow<ExploreUiState>(ExploreUiState.Loading)
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    private val _offlineNotice = MutableStateFlow<String?>(null)
    val offlineNotice: StateFlow<String?> = _offlineNotice.asStateFlow()

    init { load() }

    fun load(force: Boolean = false) {
        viewModelScope.launch {
            val previous = (_state.value as? ExploreUiState.Ready)?.data
            _state.value = if (previous != null) ExploreUiState.Ready(previous, isRefreshing = true) else ExploreUiState.Loading

            val result = runCatching {
                coroutineScope {
                    val categories = async { repository.categories(forceRefresh = force) }
                    val authors = async { repository.authors(limit = 200, forceRefresh = force) }
                    val facets = async { repository.facets(forceRefresh = force) }
                    val issues = async { repository.issues(forceRefresh = force) }
                    val special = async { repository.specialArticles().getOrNull().orEmpty() }
                    val featured = async { repository.featuredArticles().getOrNull().orEmpty() }
                    val latest = async { repository.latestArticles(limit = PortalConfig.MAX_PAGE_SIZE).getOrNull()?.items.orEmpty() }

                    val facetRows = facets.await().getOrNull().orEmpty()
                    val categoryRefs = categories.await().getOrThrow()
                    val authorRefs = authors.await().getOrThrow()

                    val byCategoryId = facetRows.groupingBy { it.categoryId.orEmpty() }.eachCount()
                    val byCategorySlug = facetRows.groupingBy { it.categorySlug }.eachCount()
                    val byAuthor = facetRows.groupingBy { it.authorId.orEmpty() }.eachCount()

                    val categoryFacets = categoryRefs
                        .map { ref ->
                            CategoryFacet(
                                category = ref,
                                articleCount = byCategoryId[ref.id] ?: byCategorySlug[ref.slug] ?: 0
                            )
                        }
                        .sortedWith(compareByDescending<CategoryFacet> { it.articleCount }.thenBy { it.category.title })

                    val authorFacets = authorRefs
                        .map { ref -> AuthorFacet(author = ref, articleCount = byAuthor[ref.id] ?: 0) }
                        .sortedWith(
                            compareByDescending<AuthorFacet> { it.articleCount > 0 }
                                .thenByDescending { it.author.isVerified }
                                .thenByDescending { it.articleCount }
                                .thenBy { it.author.name }
                        )

                    val issueList = issues.await().getOrElse { error ->
                        if (facetRows.isEmpty()) throw error
                        // Derive from the facet scan so the tab still fills in.
                        facetRows.flatMap { row -> row.tags.mapNotNull { IssueTags.issueYear(it) }.distinct() }
                            .groupingBy { it }.eachCount()
                            .map { (year, count) -> IssueSummary(year, count) }
                            .sortedByDescending { it.year }
                    }

                    val curated = (special.await() + featured.await()).distinctBy { it.id }
                    val mostViewed = latest.await()
                        .filter { article -> curated.none { it.id == article.id } }
                        .sortedByDescending { it.viewsCount }
                    val popular = (curated + mostViewed).take(40)

                    ExploreData(
                        categories = categoryFacets,
                        authors = authorFacets,
                        issues = issueList,
                        popular = popular
                    )
                }
            }

            result
                .onSuccess { data ->
                    _state.value = ExploreUiState.Ready(data)
                    _offlineNotice.value = null
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    val message = (error as? PortalError).message()
                    if (previous != null) {
                        _state.value = ExploreUiState.Ready(previous)
                        _offlineNotice.value = message
                    } else {
                        _state.value = ExploreUiState.Error(message)
                    }
                }
        }
    }

    fun clearOfflineNotice() {
        _offlineNotice.value = null
    }

}

// ---------------------------------------------------------------------------
// Search
// ---------------------------------------------------------------------------

class SearchViewModel(private val repository: PortalRepository) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val paginator = ArticlePaginator(viewModelScope) { limit, offset ->
        repository.searchArticles(_query.value, limit = limit, offset = offset)
    }
    val state: StateFlow<ListUiState> = paginator.state

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _categories = MutableStateFlow<List<CategoryRef>>(emptyList())
    val categories: StateFlow<List<CategoryRef>> = _categories.asStateFlow()

    private val _songs = MutableStateFlow<List<MusicTrack>>(emptyList())
    val songs: StateFlow<List<MusicTrack>> = _songs.asStateFlow()
    private val _songsHasMore = MutableStateFlow(false)
    val songsHasMore: StateFlow<Boolean> = _songsHasMore.asStateFlow()
    private val _songsLoading = MutableStateFlow(false)
    val songsLoading: StateFlow<Boolean> = _songsLoading.asStateFlow()
    private val _songsError = MutableStateFlow<String?>(null)
    val songsError: StateFlow<String?> = _songsError.asStateFlow()
    private var songsOffset = 0
    private var songsSeed = ""
    private var songsSnapshot: String? = null
    private var songsRanked = false

    private var debounceJob: Job? = null
    private var songSearchJob: Job? = null
    private var songSearchGeneration = 0L

    init {
        viewModelScope.launch {
            _categories.value = repository.categories().getOrNull().orEmpty()
        }
        viewModelScope.launch {
            _suggestions.value = repository.categories().getOrNull()
                ?.take(8)?.map { it.title }
                .orEmpty()
        }
    }

    fun onQueryChange(value: String) {
        _query.value = value
        songSearchJob?.cancel()
        songSearchGeneration++
        _songs.value = emptyList()
        _songsHasMore.value = false
        _songsLoading.value = false
        _songsError.value = null
        songsOffset = 0
        debounceJob?.cancel()
        if (value.trim().length < 2) {
            _state_reset()
            return
        }
        debounceJob = viewModelScope.launch {
            delay(320) // debounce so we do not fire a request per keystroke
            paginator.loadFirst()
            searchSongs(value.trim())
        }
    }

    fun submit(query: String) {
        debounceJob?.cancel()
        _query.value = query
        songSearchJob?.cancel()
        songSearchGeneration++
        _songs.value = emptyList()
        _songsHasMore.value = false
        _songsLoading.value = false
        _songsError.value = null
        songsOffset = 0
        paginator.loadFirst()
        if (query.trim().length >= 2) searchSongs(query.trim())
    }

    fun loadMore() = paginator.loadMore()

    private fun searchSongs(term: String) {
        val generation = ++songSearchGeneration
        songSearchJob?.cancel()
        _songsLoading.value = true
        _songsError.value = null
        songsSeed = java.util.UUID.randomUUID().toString()
        songsSnapshot = null
        songsRanked = false
        val seed = songsSeed
        songSearchJob = viewModelScope.launch {
            val result = repository.musicTrackPage(0, forceNetwork = true, seed = seed, query = term)
            if (generation != songSearchGeneration || _query.value.trim() != term) return@launch
            result.onSuccess { page ->
                songsOffset = page.rawCount
                songsSnapshot = page.rankingSnapshot
                songsRanked = page.ranked
                _songs.value = page.tracks
                _songsHasMore.value = page.rawCount == MUSIC_PAGE_SIZE
            }.onFailure { _songsError.value = (it as? PortalError).message() }
            _songsLoading.value = false
        }
    }

    fun retrySongs() {
        val term = _query.value.trim()
        if (term.length >= 2 && !_songsLoading.value) searchSongs(term)
    }

    fun loadMoreSongs() {
        val term = _query.value.trim()
        if (_songsLoading.value || !_songsHasMore.value || term.isBlank()) return
        _songsLoading.value = true
        _songsError.value = null
        val generation = songSearchGeneration
        val offset = songsOffset
        songSearchJob = viewModelScope.launch {
            val result = repository.musicTrackPage(offset, forceNetwork = true,
                seed = songsSeed.takeIf { songsRanked }, snapshot = songsSnapshot, query = term)
            if (generation != songSearchGeneration || _query.value.trim() != term) return@launch
            result.onSuccess { page ->
                songsOffset = offset + page.rawCount
                _songs.value = (_songs.value + page.tracks).distinctBy { it.id }
                _songsHasMore.value = page.rawCount == MUSIC_PAGE_SIZE
            }.onFailure { _songsError.value = (it as? PortalError).message() }
            _songsLoading.value = false
        }
    }

    private fun _state_reset() {
        // Nothing to show before the term reaches two characters.
        viewModelScope.launch { paginator.loadFirst() }
    }
}

// ---------------------------------------------------------------------------
// Factory
// ---------------------------------------------------------------------------

class ReaderViewModelFactory(
    private val repository: PortalRepository,
    private val commenterDetailsStore: CommenterDetailsStore,
    private val googleAuthRepository: GoogleAuthRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(HomeViewModel::class.java) ->
            HomeViewModel(repository) as T
        modelClass.isAssignableFrom(ArticleViewModel::class.java) ->
            ArticleViewModel(repository, commenterDetailsStore, googleAuthRepository.currentUser) as T
        modelClass.isAssignableFrom(SearchViewModel::class.java) ->
            SearchViewModel(repository) as T
        modelClass.isAssignableFrom(ExploreViewModel::class.java) ->
            ExploreViewModel(repository) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}

class IssueViewModelFactory(
    private val repository: PortalRepository,
    private val year: Int
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        IssueViewModel(repository, year) as T
}

/** Keyed factories for the parameterised list screens. */
class CategoryViewModelFactory(
    private val repository: PortalRepository,
    private val categorySlug: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        CategoryViewModel(repository, categorySlug) as T
}

class TagViewModelFactory(
    private val repository: PortalRepository,
    private val tag: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        TagViewModel(repository, tag) as T
}

class AuthorViewModelFactory(
    private val repository: PortalRepository,
    private val authorId: String
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        AuthorViewModel(repository, authorId) as T
}
