package com.ningshingche.app.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ningshingche.app.data.auth.EmailAuthException
import com.ningshingche.app.data.auth.EmailAuthMessages
import com.ningshingche.app.data.auth.GoogleAuthException
import com.ningshingche.app.data.auth.GoogleAuthMapper
import com.ningshingche.app.data.auth.PasswordCredentialStore
import com.ningshingche.app.NinghsingCheApp
import com.ningshingche.app.data.auth.GoogleAuthRepository
import com.ningshingche.app.data.remote.SupabaseClient
import com.ningshingche.app.data.remote.UserProfile
import com.ningshingche.app.data.i18n.TranslationRepository
import com.ningshingche.app.data.model.AppFontChoice
import com.ningshingche.app.data.model.AppPalette
import com.ningshingche.app.data.model.AppThemeMode
import com.ningshingche.app.data.model.ContentLanguage
import com.ningshingche.app.data.model.Article
import com.ningshingche.app.data.model.Author
import com.ningshingche.app.data.model.Category
import com.ningshingche.app.data.model.PdfCategory
import com.ningshingche.app.data.model.PdfDocument
import com.ningshingche.app.data.model.PdfReaderSettings
import com.ningshingche.app.data.model.ReaderPreferences
import com.ningshingche.app.data.model.ReadingHistory
import com.ningshingche.app.data.model.YearArchive
import com.ningshingche.app.data.preferences.UserPreferencesRepository
import com.ningshingche.app.data.portal.PdfBook
import com.ningshingche.app.data.portal.PortalRepository
import com.ningshingche.app.data.repository.ArticleRepository
import com.ningshingche.app.data.repository.WebsiteSyncState
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.ningshingche.app.ui.i18n.tNow

// Home ViewModel
class HomeViewModel(
    private val repository: ArticleRepository
) : ViewModel() {

    val allArticles: StateFlow<List<Article>> = repository.getAllArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val featuredArticles: StateFlow<List<Article>> = repository.getFeaturedArticles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<Category>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.getCategories())

    val authors: StateFlow<List<Author>> = repository.authors
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.getAuthors())

    val yearArchives: StateFlow<List<YearArchive>> = repository.yearArchives
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.getYearArchives())

    val pdfDocuments: StateFlow<List<PdfDocument>> = repository.pdfDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.getPdfDocuments())

    val syncState: StateFlow<WebsiteSyncState> = repository.syncState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WebsiteSyncState())

    val readingHistory: StateFlow<List<ReadingHistory>> = repository.getReadingHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _scrollToTop = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val scrollToTop: SharedFlow<Unit> = _scrollToTop.asSharedFlow()


    fun refreshFromWebsite() {
        viewModelScope.launch {
            repository.syncFromWebsite()
        }
    }
}

data class SavedCategory(val slug: String, val title: String, val count: Int)

/**
 * App-wide saved-article state: the set of bookmarked ids plus a toggle. One
 * instance lives for the whole activity so every article card (home, lists,
 * explore, reader) shows the same save state instantly.
 *
 * Saves belong to the account (073): the local Room rows are the offline
 * cache, and while signed in the account's own rows ride on top — read at
 * sign-in, mirrored locally, and written through on every flip. A guest's
 * saves stay on the device and travel up to the account at the next sign-in.
 */
class SavedArticlesViewModel(
    private val repository: ArticleRepository,
    private val fetchRemoteSaved: suspend () -> Set<String> = { emptySet() },
    private val saveRemote: suspend (String) -> Boolean = { true },
    private val unsaveRemote: suspend (String) -> Boolean = { true }
) : ViewModel() {

    private var accountId: String = ""

    /** The account's saves (073), empty while signed out. */
    private val _remoteIds = MutableStateFlow<Set<String>>(emptySet())

    val savedIds: StateFlow<Set<String>> = combine(
        repository.getAllBookmarks(), _remoteIds
    ) { bookmarks, remote -> bookmarks.map { it.articleId }.toSet() + remote }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /**
     * The account behind the saves changed. Signing in reads the account's
     * rows, mirrors them into the local cache, and pushes this device's
     * guest saves up once; signing out (or switching) drops the remote
     * half, so nobody else's saves are ever painted under this reader.
     */
    fun setAccount(id: String?) {
        val uid = id.orEmpty()
        if (uid == accountId) return
        // The departing account's saves leave the device cache with it, so
        // they are never uploaded to whoever signs in next on this phone.
        // Pure guest saves (never synced) stay put for the next sign-in.
        val departing = _remoteIds.value
        accountId = uid
        _remoteIds.value = emptySet()
        if (uid.isBlank()) {
            if (departing.isNotEmpty()) {
                viewModelScope.launch { repository.removeLocalBookmarks(departing) }
            }
            return
        }
        viewModelScope.launch {
            if (departing.isNotEmpty()) repository.removeLocalBookmarks(departing)
            val remote = runCatching { fetchRemoteSaved() }.getOrDefault(emptySet())
            if (accountId != uid) return@launch
            _remoteIds.value = remote
            if (remote.isNotEmpty()) repository.ensureLocalBookmarks(remote)
            val localOnly = repository.getAllBookmarks().first()
                .map { it.articleId }.toSet() - remote
            for (localId in localOnly) {
                if (accountId != uid) return@launch
                if (runCatching { saveRemote(localId) }.getOrDefault(false)) {
                    _remoteIds.value = _remoteIds.value + localId
                }
            }
        }
    }

    fun toggle(articleId: String, announce: Boolean = true) {
        if (articleId.isBlank()) return
        val wasSaved = articleId in savedIds.value
        viewModelScope.launch {
            repository.toggleBookmark(articleId)
            if (accountId.isBlank()) return@launch
            // The account copy follows the local one; a refused write puts
            // both halves back and says so, like the follow controller.
            val nowSaved = !wasSaved
            _remoteIds.value = if (nowSaved) {
                _remoteIds.value + articleId
            } else {
                _remoteIds.value - articleId
            }
            val ok = runCatching {
                if (nowSaved) saveRemote(articleId) else unsaveRemote(articleId)
            }.getOrDefault(false)
            if (!ok) {
                _remoteIds.value = if (nowSaved) {
                    _remoteIds.value - articleId
                } else {
                    _remoteIds.value + articleId
                }
                repository.toggleBookmark(articleId)
                com.ningshingche.app.ui.components.AppToasts.show(
                    tNow("কাজটি হয়নি — আবার চেষ্টা করুন")
                )
            }
        }
        if (!announce) return
        if (wasSaved) {
            com.ningshingche.app.ui.components.AppToasts.undo(tNow("সংরক্ষণ সরানো হয়েছে")) {
                toggle(articleId, announce = false)
            }
        } else {
            com.ningshingche.app.ui.components.AppToasts.undo(tNow("প্রবন্ধ সংরক্ষণ হয়েছে")) {
                toggle(articleId, announce = false)
            }
        }
    }
}

// Bookmarks ViewModel
class BookmarksViewModel(
    private val repository: ArticleRepository,
    /**
     * The activity-wide saved state, wired by the navigation host. When it
     * is present an unsave here goes through it, so the account copy (073)
     * is removed too instead of resurrecting at the next sign-in.
     */
    var savedArticlesViewModel: SavedArticlesViewModel? = null
) : ViewModel() {

    private val _searchSavedQuery = MutableStateFlow("")
    val searchSavedQuery: StateFlow<String> = _searchSavedQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter.asStateFlow()

    /** Saved articles, newest save first (regardless of search/filter). */
    private val savedArticles: StateFlow<List<Article>> = combine(
        repository.getAllBookmarks(),
        repository.getAllArticles()
    ) { bookmarks, allArticles ->
        val savedAt = bookmarks.associate { it.articleId to it.savedAtTimestamp }
        allArticles.filter { it.id in savedAt }
            .sortedByDescending { savedAt[it.id] ?: 0L }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedCount: StateFlow<Int> = savedArticles
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Categories that actually contain saved articles, with counts. */
    val savedCategories: StateFlow<List<SavedCategory>> = savedArticles
        .map { articles ->
            articles.groupBy { it.categorySlug }
                .map { (slug, items) -> SavedCategory(slug, items.first().category.ifBlank { slug }, items.size) }
                .sortedWith(compareByDescending<SavedCategory> { it.count }.thenBy { it.title })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarkedArticles: StateFlow<List<Article>> = combine(
        savedArticles,
        _searchSavedQuery,
        _selectedCategoryFilter
    ) { saved, query, categoryFilter ->
        saved.filter { art ->
            val matchQuery = query.isBlank() ||
                art.title.contains(query, ignoreCase = true) ||
                art.authorName.contains(query, ignoreCase = true) ||
                art.category.contains(query, ignoreCase = true)
            val matchCategory = categoryFilter == null || art.categorySlug == categoryFilter
            matchQuery && matchCategory
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onSearchQueryChange(query: String) {
        _searchSavedQuery.value = query
    }

    fun setCategoryFilter(slug: String?) {
        _selectedCategoryFilter.value = if (_selectedCategoryFilter.value == slug) null else slug
    }

    fun removeBookmark(articleId: String, announce: Boolean = true) {
        val shared = savedArticlesViewModel
        if (shared != null) {
            shared.toggle(articleId, announce)
            return
        }
        viewModelScope.launch {
            repository.toggleBookmark(articleId)
        }
        if (announce) {
            com.ningshingche.app.ui.components.AppToasts.undo(tNow("সংরক্ষণ সরানো হয়েছে")) {
                removeBookmark(articleId, announce = false)
            }
        }
    }
}

// Settings ViewModel
class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val articleRepository: ArticleRepository,
    private val googleAuthRepository: GoogleAuthRepository,
    private val supabaseClient: SupabaseClient,
    private val translations: TranslationRepository
) : ViewModel() {

    val preferences: StateFlow<ReaderPreferences> = preferencesRepository.readerPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderPreferences())

    val currentUser: StateFlow<UserProfile?> = googleAuthRepository.currentUser

    private val _googleAuthInProgress = MutableStateFlow(false)
    val googleAuthInProgress: StateFlow<Boolean> = _googleAuthInProgress.asStateFlow()

    private val _googleAuthMessage = MutableStateFlow<String?>(null)
    val googleAuthMessage: StateFlow<String?> = _googleAuthMessage.asStateFlow()

    fun signInWithGoogle(activityContext: android.content.Context) {
        if (_googleAuthInProgress.value || _emailAuthInProgress.value) return
        _googleAuthInProgress.value = true
        viewModelScope.launch {
            _googleAuthMessage.value = null
            try {
                val result = googleAuthRepository.signInWithGoogle(activityContext)
                result.onSuccess {
                    _googleAuthMessage.value = null
                }.onFailure { error ->
                    if (error is GoogleAuthException.Cancelled || error is GoogleAuthException.InProgress) {
                        _googleAuthMessage.value = null
                    } else {
                        _googleAuthMessage.value = GoogleAuthMapper.userMessage(error)
                    }
                }
            } finally {
                _googleAuthInProgress.value = false
            }
        }
    }

    fun signOutAccount() {
        viewModelScope.launch {
            googleAuthRepository.signOut()
            _googleAuthMessage.value = null
        }
    }

    // ----------------------------------------------------- email and password
    //
    // The same screen serves three jobs: signing in, creating an account, and
    // recovering a forgotten password. The recovery flow has three steps and one
    // trap — verifying the code *starts a session*, so without [passwordResetActive]
    // the screen would see a user and navigate into the app before the reader has
    // chosen a new password. The flag holds the navigation back until the password
    // is saved, or the reader cancels.

    private val _emailAuthInProgress = MutableStateFlow(false)
    val emailAuthInProgress: StateFlow<Boolean> = _emailAuthInProgress.asStateFlow()

    private val _emailAuthMessage = MutableStateFlow<String?>(null)
    val emailAuthMessage: StateFlow<String?> = _emailAuthMessage.asStateFlow()

    /** Account exists, but its profile needs the reader's attention. */
    private val _registrationProfileWarning = MutableStateFlow<String?>(null)
    val registrationProfileWarning: StateFlow<String?> = _registrationProfileWarning.asStateFlow()
    fun acknowledgeRegistrationProfileWarning() { _registrationProfileWarning.value = null }

    /** True once the recovery code is accepted, until a new password is saved. */
    private val _passwordResetActive = MutableStateFlow(false)
    val passwordResetActive: StateFlow<Boolean> = _passwordResetActive.asStateFlow()

    /** True once the code has been requested, so the screen can ask for it. */
    private val _resetCodeSent = MutableStateFlow(false)
    val resetCodeSent: StateFlow<Boolean> = _resetCodeSent.asStateFlow()

    fun clearEmailAuthMessage() {
        _emailAuthMessage.value = null
    }

    fun signInWithEmail(email: String, password: String) {
        runEmailAuth(credential = email to password) { supabaseClient.signInWithEmail(email, password) }
    }

    /**
     * Creates an account and signs the reader straight in.
     *
     * `signUpWithEmail` returns a session when the project does not require an
     * email confirmation, and the view model saves it — so a reader who has just
     * registered never sees the sign-in form. Names and the avatar go into auth
     * metadata; optional contact details and the image deletion link are saved
     * to the reader's profile. A failed profile write is shown explicitly.
     */
    fun signUpWithEmail(
        firstName: String,
        lastName: String,
        email: String,
        password: String,
        avatarUrl: String = "",
        avatarDeleteUrl: String = "",
        phone: String = "",
        address: String = ""
    ) {
        if (_emailAuthInProgress.value || _googleAuthInProgress.value) return
        _emailAuthInProgress.value = true
        viewModelScope.launch {
            _emailAuthMessage.value = null
            _registrationProfileWarning.value = null
            try {
                // One signup request only; Supabase is authoritative for duplicates.
                supabaseClient
                    .signUpWithEmail(email, password, firstName, lastName, avatarUrl)
                    .onSuccess { profile ->
                        val completed = profile.copy(
                            firstName = firstName.trim(),
                            lastName = lastName.trim(),
                            fullName = listOf(firstName.trim(), lastName.trim())
                                .filter { it.isNotBlank() }.joinToString(" ")
                                .ifBlank { profile.fullName },
                            avatarUrl = avatarUrl.ifBlank { profile.avatarUrl },
                            imgbbDeleteUrl = avatarDeleteUrl.ifBlank { profile.imgbbDeleteUrl },
                            phone = phone.trim(),
                            address = address.trim()
                        )
                        supabaseClient.upsertReaderProfile(completed).onFailure {
                            _registrationProfileWarning.value =
                                tNow("অ্যাকাউন্ট তৈরি হয়েছে, কিন্তু প্রোফাইলের তথ্য সার্ভারে সংরক্ষিত হয়নি। পরে প্রোফাইল সম্পাদনা করে আবার সংরক্ষণ করুন।")
                        }
                        PasswordCredentialStore.save(email, password)
                    }
                    .onFailure { _emailAuthMessage.value = EmailAuthMessages.userMessage(it) }
            } finally {
                _emailAuthInProgress.value = false
            }
        }
    }

    fun sendResetCode(email: String) {
        if (_emailAuthInProgress.value) return
        viewModelScope.launch {
            _emailAuthInProgress.value = true
            _emailAuthMessage.value = null
            try {
                supabaseClient.sendPasswordResetCode(email)
                    .onSuccess { _resetCodeSent.value = true }
                    .onFailure { _emailAuthMessage.value = EmailAuthMessages.userMessage(it) }
            } finally {
                _emailAuthInProgress.value = false
            }
        }
    }

    fun verifyResetCode(email: String, code: String) {
        if (_emailAuthInProgress.value) return
        viewModelScope.launch {
            _emailAuthInProgress.value = true
            _emailAuthMessage.value = null
            try {
                supabaseClient.verifyPasswordResetCode(email, code)
                    .onSuccess { _passwordResetActive.value = true }
                    .onFailure { _emailAuthMessage.value = EmailAuthMessages.userMessage(it) }
            } finally {
                _emailAuthInProgress.value = false
            }
        }
    }

    fun saveNewPassword(newPassword: String) {
        if (_emailAuthInProgress.value) return
        viewModelScope.launch {
            _emailAuthInProgress.value = true
            _emailAuthMessage.value = null
            try {
                supabaseClient.updatePassword(newPassword)
                    .onSuccess {
                        _passwordResetActive.value = false
                        _resetCodeSent.value = false
                        currentUser.value?.email?.takeIf { it.isNotBlank() }?.let { email ->
                            PasswordCredentialStore.save(email, newPassword)
                        }
                    }
                    .onFailure { _emailAuthMessage.value = EmailAuthMessages.userMessage(it) }
            } finally {
                _emailAuthInProgress.value = false
            }
        }
    }

    fun cancelPasswordReset() {
        _passwordResetActive.value = false
        _resetCodeSent.value = false
        _emailAuthMessage.value = null
        // A cancelled recovery may have left a session behind; drop it so the reader
        // is back to being a guest unless they choose to sign in.
        supabaseClient.signOut()
    }

    private fun runEmailAuth(
        credential: Pair<String, String>? = null,
        block: suspend () -> Result<UserProfile>
    ) {
        if (_emailAuthInProgress.value || _googleAuthInProgress.value) return
        _emailAuthInProgress.value = true
        viewModelScope.launch {
            _emailAuthMessage.value = null
            try {
                block()
                    .onSuccess { profile ->
                        supabaseClient.upsertReaderProfile(profile)
                        // The pair is proven good now: offer it to the system
                        // password manager (the save prompt names the reader's
                        // Google account on most devices).
                        credential?.let { (email, password) ->
                            PasswordCredentialStore.save(email, password)
                        }
                    }
                    .onFailure { _emailAuthMessage.value = EmailAuthMessages.userMessage(it) }
            } finally {
                _emailAuthInProgress.value = false
            }
        }
    }

    // ------------------------------------------------------ account deletion
    //
    // Required by Google Play's User Data policy: an app that lets a person create
    // an account has to let them delete it, and deleting has to mean the account and
    // its data, not a hidden row. The work happens in one RPC (migration 039); this
    // only reports progress and the outcome to the settings screen.

    private val _deletingAccount = MutableStateFlow(false)
    val deletingAccount: StateFlow<Boolean> = _deletingAccount.asStateFlow()

    private val _accountDeletionError = MutableStateFlow<String?>(null)
    val accountDeletionError: StateFlow<String?> = _accountDeletionError.asStateFlow()

    private val _accountDeleted = MutableStateFlow(false)
    val accountDeleted: StateFlow<Boolean> = _accountDeleted.asStateFlow()

    fun deleteAccount() {
        if (_deletingAccount.value) return
        viewModelScope.launch {
            _deletingAccount.value = true
            _accountDeletionError.value = null
            try {
                supabaseClient.deleteMyAccount()
                    .onSuccess {
                        _accountDeleted.value = true
                        // The repository keeps the profile cache; clearing it stops a
                        // deleted name reappearing on the next screen.
                        googleAuthRepository.signOut()
                    }
                    .onFailure { error ->
                        _accountDeletionError.value = error.message
                            ?: "The account could not be deleted."
                    }
            } finally {
                _deletingAccount.value = false
            }
        }
    }

    /** Called once the confirmation for a completed deletion has been shown. */
    fun acknowledgeAccountDeletion() {
        _accountDeleted.value = false
    }

    fun clearAccountDeletionError() {
        _accountDeletionError.value = null
    }


    fun updateAppThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesRepository.updateAppThemeMode(mode)
        }
    }

    /** Switches the app's palette; every screen repaints from `LocalEditorialTokens`. */
    fun updateAppPalette(palette: AppPalette) {
        viewModelScope.launch {
            preferencesRepository.updateAppPalette(palette)
        }
    }

    /** The text face the whole app is drawn in, from the Settings picker. */
    fun updateAppFont(choice: AppFontChoice) {
        viewModelScope.launch {
            preferencesRepository.updateAppFont(choice)
        }
    }

    /** Moves the custom palette's wheel. Writes only while the custom palette is the one in use. */
    fun updateCustomWheel(hue: Int, saturation: Int) {
        viewModelScope.launch {
            preferencesRepository.updateCustomWheel(hue, saturation)
        }
    }

    /** Switches the interface language; the app fetches that language's file. */
    fun updateContentLanguage(language: ContentLanguage) {
        viewModelScope.launch {
            preferencesRepository.updateContentLanguage(language)
            translations.refresh(language)
        }
    }

    /** Pulls the current language file again (dashboard edits land without an update). */
    fun refreshTranslations() {
        viewModelScope.launch {
            val language = preferencesRepository.readerPreferences.first().contentLanguage
            translations.refresh(language)
        }
    }

    fun toggleNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationsEnabled(enabled)
            supabaseClient.syncNotificationsEnabled(enabled)
        }
    }

    fun toggleNewArticlesNotif(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationNew(enabled)
        }
    }

    fun toggleFeaturedNotif(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationFeatured(enabled)
        }
    }

    fun toggleVideosNotif(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationVideos(enabled)
        }
    }

    fun togglePdfsNotif(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationPdfs(enabled)
        }
    }

    fun toggleSystemNotif(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationSystem(enabled)
        }
    }

    fun toggleOtherNotif(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateNotificationOther(enabled)
        }
    }

    fun completeOnboarding(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            // The language was picked on the first step of the same flow, so both
            // flags land together and neither step can come back on its own.
            preferencesRepository.markLanguageChosen()
            preferencesRepository.markOnboardingComplete()
            onDone()
        }
    }

    /**
     * The onboarding consent screen: every policy box was explicitly checked
     * there. Recorded locally for this account (or this installation) and,
     * when signed in, on the server through the same acceptance the posting
     * gate already requires. A server failure (offline) never blocks entry:
     * the local record stands, and the server copy is written by the existing
     * terms flow the next time the reader posts.
     */
    fun acceptOnboardingPolicies(onDone: () -> Unit = {}) {
        val version = com.ningshingche.app.ui.components.TERMS_VERSION
        val accountId = currentUser.value?.id
        viewModelScope.launch {
            preferencesRepository.acceptTerms(version, accountId)
            preferencesRepository.markPoliciesAccepted(version)
            if (accountId != null) {
                runCatching { supabaseClient.acceptCurrentTerms() }
            }
            onDone()
        }
    }

    /** Settings replay: the player tutorial runs again next time it opens. */
    fun replayMusicTutorial() {
        viewModelScope.launch { preferencesRepository.resetMusicTutorial() }
    }

    /** Settings replay: the forum guide runs again next time the forum opens. */
    fun resetForumTutorial() {
        viewModelScope.launch { preferencesRepository.resetForumTutorial() }
    }

    /** Settings replay: the dashboard guide runs again next time it opens. */
    fun replayDashboardTutorial() {
        viewModelScope.launch { preferencesRepository.resetDashboardTutorial() }
    }

    /** Settings replay: the home guide runs again next time home opens. */
    fun replayHomeTutorial() {
        viewModelScope.launch { preferencesRepository.resetHomeTutorial() }
    }

    fun clearCache() {
        viewModelScope.launch {
            articleRepository.clearAllCache()
            com.ningshingche.app.data.portal.PortalProvider.clearPublicCache()
            com.ningshingche.app.data.portal.PortalProvider.repository().invalidatePublicMemoryCache()
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            articleRepository.clearHistory()
        }
    }
}

// PDF Archive ViewModel
class PdfArchiveViewModel(
    private val repository: ArticleRepository
) : ViewModel() {
    // Keep the library grouped from the complete, live dashboard catalog.
    val pdfDocuments = repository.pdfDocuments

    val categories: StateFlow<List<com.ningshingche.app.data.model.PdfCategory>> = repository.pdfCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.getPdfCategories())

    private val _selectedCategoryId = MutableStateFlow("pdf-cat-all")
    val selectedCategoryId: StateFlow<String> = _selectedCategoryId.asStateFlow()

    val filteredPdfs: StateFlow<List<com.ningshingche.app.data.model.PdfDocument>> = combine(
        repository.pdfDocuments,
        _selectedCategoryId
    ) { docs, categoryId ->
        if (categoryId == "pdf-cat-all" || categoryId.isBlank()) docs
        else docs.filter { it.categorySlug == categoryId || it.category == categoryId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.getPdfDocuments())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun selectCategory(categoryId: String) {
        _selectedCategoryId.value = categoryId
        _isLoading.value = true
        viewModelScope.launch {
            kotlinx.coroutines.delay(150)
            _isLoading.value = false
        }
    }
}

private fun PdfBook.toPdfDocument(): com.ningshingche.app.data.model.PdfDocument =
    com.ningshingche.app.data.model.PdfDocument(
        id = id,
        title = title,
        edition = edition,
        category = category,
        categorySlug = category,
        year = year,
        authorOrEditor = authorOrEditor,
        pageCount = pageCount,
        fileSizeMb = fileSizeMb.toFloat(),
        pdfUrl = fileUrl,
        coverImageUrl = coverUrl,
        description = description
    )

// PDF Viewer ViewModel
class PdfViewerViewModel(
    private val repository: ArticleRepository,
    private val portalRepository: PortalRepository,
    private val context: Context,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {
    private val _pdfDocument = MutableStateFlow<com.ningshingche.app.data.model.PdfDocument?>(null)
    val pdfDocument: StateFlow<com.ningshingche.app.data.model.PdfDocument?> = _pdfDocument.asStateFlow()

    private val _pageCount = MutableStateFlow(0)
    val pageCount: StateFlow<Int> = _pageCount.asStateFlow()

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _downloadStatus = MutableStateFlow<String?>(null)
    val downloadStatus: StateFlow<String?> = _downloadStatus.asStateFlow()

    private val _localFile = MutableStateFlow<File?>(null)
    val localFile: StateFlow<File?> = _localFile.asStateFlow()

    val readerSettings: StateFlow<PdfReaderSettings> = preferencesRepository.pdfReaderSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PdfReaderSettings())

    private var loadedPdfId: String = ""

    fun loadPdf(pdfId: String) {
        _isLoading.value = true
        _errorMessage.value = null
        _pageCount.value = 0
        _localFile.value = null
        viewModelScope.launch {
            val decoded = runCatching { java.net.URLDecoder.decode(pdfId, "UTF-8") }.getOrDefault(pdfId)
            var doc = repository.getPdfDocumentById(decoded) ?: repository.getPdfDocumentById(pdfId)
            if (doc == null) {
                val books = portalRepository.pdfBooks().getOrNull().orEmpty()
                val book = books.find { it.id == decoded || it.id == pdfId }
                if (book != null) doc = book.toPdfDocument()
            }
            _pdfDocument.value = doc
            loadedPdfId = doc?.id.orEmpty()
            if (doc == null) {
                _errorMessage.value = tNow("বইটি খোলা যায়নি।")
                _isLoading.value = false
                return@launch
            }
            if (doc.pdfUrl.isBlank() && doc.downloadUrl.isBlank()) {
                _errorMessage.value = tNow("এই বইয়ের পিডিএফ লিংক নেই।")
                _isLoading.value = false
                return@launch
            }
            _currentPage.value = preferencesRepository.pdfLastPage(doc.id)
            try {
                val file = com.ningshingche.app.util.PdfHelper.downloadPdfFile(context, doc)
                _localFile.value = file
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: tNow("পিডিএফ খোলা যায়নি।")
                _isLoading.value = false
            }
        }
    }

    fun onDocumentLoaded(pages: Int) {
        _pageCount.value = pages
        _isLoading.value = false
        if (_currentPage.value >= pages) _currentPage.value = (pages - 1).coerceAtLeast(0)
    }

    fun onPageChanged(page: Int, pages: Int) {
        _currentPage.value = page.coerceAtLeast(0)
        if (pages > 0) _pageCount.value = pages
        val id = loadedPdfId
        if (id.isNotBlank()) {
            viewModelScope.launch { preferencesRepository.savePdfLastPage(id, page) }
        }
    }

    fun onViewerError(message: String) {
        _errorMessage.value = message.ifBlank { tNow("পিডিএফ খোলা যায়নি।") }
        _isLoading.value = false
    }

    fun updateSettings(settings: PdfReaderSettings) {
        viewModelScope.launch { preferencesRepository.updatePdfReaderSettings(settings) }
    }

    fun downloadPdf() {
        val doc = _pdfDocument.value ?: return
        viewModelScope.launch {
            _downloadStatus.value = tNow("ডাউনলোড হচ্ছে...")
            val result = com.ningshingche.app.util.PdfHelper.savePdfToDownloads(context, doc)
            _downloadStatus.value = result.getOrElse { tNow("ডাউনলোড ব্যর্থ হয়েছে: {1}", it.message) }
        }
    }

    fun sharePdf() {
        val doc = _pdfDocument.value ?: return
        val file = _localFile.value ?: return
        com.ningshingche.app.util.PdfHelper.sharePdfFile(context, doc, file)
    }

    fun openExternally() {
        val file = _localFile.value ?: return
        com.ningshingche.app.util.PdfHelper.openInExternalApp(context, file)
    }

    fun clearStatus() {
        _downloadStatus.value = null
    }
}

// Factory
class ViewModelFactory(
    private val repository: ArticleRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val googleAuthRepository: GoogleAuthRepository,
    private val context: Context,
    private val supabaseClient: SupabaseClient,
    private val portalRepository: PortalRepository,
    private val translations: TranslationRepository = NinghsingCheApp.instance.translations
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(repository) as T
            modelClass.isAssignableFrom(BookmarksViewModel::class.java) -> BookmarksViewModel(repository) as T
            modelClass.isAssignableFrom(SavedArticlesViewModel::class.java) -> SavedArticlesViewModel(
                repository,
                fetchRemoteSaved = { supabaseClient.getMySavedArticleIds().getOrDefault(emptySet()) },
                saveRemote = { id -> supabaseClient.saveArticleToAccount(id).getOrDefault(false) },
                unsaveRemote = { id -> supabaseClient.unsaveArticleFromAccount(id).getOrDefault(false) }
            ) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(preferencesRepository, repository, googleAuthRepository, supabaseClient, translations) as T
            modelClass.isAssignableFrom(PdfArchiveViewModel::class.java) -> PdfArchiveViewModel(repository) as T
            modelClass.isAssignableFrom(PdfViewerViewModel::class.java) ->
                PdfViewerViewModel(repository, portalRepository, context, preferencesRepository) as T
            modelClass.isAssignableFrom(ReaderWorkspaceViewModel::class.java) ->
                ReaderWorkspaceViewModel(
                    googleAuthRepository,
                    supabaseClient,
                    portalRepository,
                    preferencesRepository
                ) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
