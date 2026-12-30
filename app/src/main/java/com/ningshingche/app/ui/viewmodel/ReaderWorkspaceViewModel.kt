package com.ningshingche.app.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ningshingche.app.NinghsingCheApp
import com.ningshingche.app.data.auth.GoogleAuthRepository
import com.ningshingche.app.data.remote.AdminMessageRecord
import com.ningshingche.app.data.remote.FollowerRecord
import com.ningshingche.app.data.remote.CommentRecord
import com.ningshingche.app.data.remote.ImgBbUploader
import com.ningshingche.app.data.remote.InboxSync
import com.ningshingche.app.data.remote.SubmittedBlogRecord
import com.ningshingche.app.data.remote.SubmittedMusicRecord
import com.ningshingche.app.data.remote.SatoruUploadClient
import com.ningshingche.app.data.portal.ContributorScore
import com.ningshingche.app.data.portal.ForumActivity
import com.ningshingche.app.data.portal.PortalRepository
import com.ningshingche.app.data.portal.ViewDay
import com.ningshingche.app.data.preferences.UserPreferencesRepository
import com.ningshingche.app.data.remote.ReaderSessionRequiredException
import com.ningshingche.app.data.remote.SupabaseClient
import com.ningshingche.app.data.remote.TermsAcceptanceRequiredException
import com.ningshingche.app.data.remote.ArticleSubmissionUnavailableException
import com.ningshingche.app.data.remote.ArticleSubmissionRejectedException
import com.ningshingche.app.data.remote.UserNotificationRecord
import com.ningshingche.app.data.remote.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import com.ningshingche.app.ui.i18n.tNow
import com.ningshingche.app.ui.components.TERMS_VERSION

data class ReaderMetrics(
    val articlesAvailable: Boolean = false,
    val songsAvailable: Boolean = false,
    val commentsAvailable: Boolean = false,
    val viewsAvailable: Boolean = false,
    val totalArticles: Int = 0,
    val pendingArticles: Int = 0,
    val publishedArticles: Int = 0,
    val rejectedArticles: Int = 0,
    val comments: Int = 0,
    val songs: Int = 0,
    /** Article views, as the database counts them. */
    val articleViews: Long = 0L,
    /** Plays of the reader's songs, as the database counts them. */
    val musicViews: Long = 0L,
    /** Views of the threads the reader started. */
    val forumViews: Long = 0L,
    /** Different people, where [totalViews] counts visits: one reader who came back is both. */
    val visitors: Long = 0L,
    /** Of the views, how many came from a signed-in reader and how many from a guest. */
    val registeredViews: Long = 0L,
    val guestViews: Long = 0L,
    /** Minutes of the reader's songs that were really listened to. */
    val minutesListened: Long = 0L
) {
    val totalViews: Long get() = articleViews + musicViews + forumViews
}

/** Days of view history the dashboard chart asks the database for. */
private const val VIEW_SERIES_DAYS = 30

/**
 * How many forum items the dashboard shows at a time, and how far the app will
 * grow that window.
 *
 * `forum_activity` takes a limit and no offset, so "load more" is the same API
 * call asked for a bigger page: five items, then ten, then fifteen. The ceiling
 * is the repository's own (`portalRepository.forumActivity` coerces to 50), and
 * the button goes away when the counts say everything has been read.
 */
private const val FORUM_ACTIVITY_PAGE = 5
private const val FORUM_ACTIVITY_MAX = 50

/**
 * Where the reader should be taken after a submission has gone through.
 *
 * The screens that submit ask the dashboard to land on its content tab; this is
 * the note they leave for it, with the row to highlight. It carries the time it
 * was written because a note is only good for the trip it was left for — a
 * signal from an hour ago must not drag the reader out of wherever they are.
 */
data class ReaderSubmission(
    val kind: String,
    val id: String,
    val title: String = "",
    val at: Long = System.currentTimeMillis()
) {
    fun isFresh(now: Long = System.currentTimeMillis()): Boolean = now - at in 0..SUBMISSION_FRESH_MS

    /**
     * What the dashboard says when it lands on a fresh submission.
     *
     * The composer screen used to show this and then go away; the reader has to
     * hear it on the screen they are looking at, so the words travel with the
     * note. Blank when there is nothing to confirm.
     */
    val confirmation: String
        get() = when (kind) {
            KIND_ARTICLE -> tNow("লেখা জমা হয়েছে। সম্পাদকীয় পর্যালোচনার পর প্রকাশিত হবে।")
            KIND_SONG -> tNow("গান জমা হয়েছে। সম্পাদকীয় পর্যালোচনার পর যুক্ত হবে।")
            else -> ""
        }

    companion object {
        const val KIND_ARTICLE = "article"
        const val KIND_SONG = "song"

        /** How long a landing note is worth acting on. */
        const val SUBMISSION_FRESH_MS = 3L * 60L * 1000L
    }
}

enum class TermsAcceptanceState {
    UNKNOWN,
    CHECKING,
    REQUIRED,
    ACCEPTING,
    ACCEPTED,
    ERROR
}

class ReaderWorkspaceViewModel(
    private val googleAuthRepository: GoogleAuthRepository,
    private val supabaseClient: SupabaseClient,
    private val portalRepository: PortalRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val currentUser: StateFlow<UserProfile?> = googleAuthRepository.currentUser

    /** Followers of a user/author target (063), or null when it cannot be read. */
    suspend fun followerCount(targetType: String, targetId: String): Int? =
        supabaseClient.getFollowerCount(targetType, targetId).getOrNull()

    /** The signed-in reader's own followers (077), for the dashboard list. */
    suspend fun myFollowersList(): List<FollowerRecord> =
        supabaseClient.getMyFollowers().getOrDefault(emptyList())

    private val _articles = MutableStateFlow<List<SubmittedBlogRecord>>(emptyList())
    val articles: StateFlow<List<SubmittedBlogRecord>> = _articles.asStateFlow()

    private val _tracks = MutableStateFlow<List<SubmittedMusicRecord>>(emptyList())
    val tracks: StateFlow<List<SubmittedMusicRecord>> = _tracks.asStateFlow()

    private val _comments = MutableStateFlow<List<CommentRecord>>(emptyList())
    val comments: StateFlow<List<CommentRecord>> = _comments.asStateFlow()

    private val _notifications = MutableStateFlow<List<UserNotificationRecord>>(emptyList())
    val notifications: StateFlow<List<UserNotificationRecord>> = _notifications.asStateFlow()

    private val _adminMessages = MutableStateFlow<List<AdminMessageRecord>>(emptyList())
    val adminMessages: StateFlow<List<AdminMessageRecord>> = _adminMessages.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val _metrics = MutableStateFlow(ReaderMetrics())
    val metrics: StateFlow<ReaderMetrics> = _metrics.asStateFlow()

    /** The reader's own contributor points: this month and since they joined. */
    private val _contributorScore = MutableStateFlow<ContributorScore?>(null)
    val contributorScore: StateFlow<ContributorScore?> = _contributorScore.asStateFlow()

    /** The reader's views per day, for the dashboard's views-over-time chart. */
    private val _forumActivity = MutableStateFlow<ForumActivity?>(null)
    val forumActivity: StateFlow<ForumActivity?> = _forumActivity.asStateFlow()

    /** Whether the database has more forum work than the page on screen holds. */
    private val _forumHasMore = MutableStateFlow(false)
    val forumHasMore: StateFlow<Boolean> = _forumHasMore.asStateFlow()

    private val _forumLoadingMore = MutableStateFlow(false)
    val forumLoadingMore: StateFlow<Boolean> = _forumLoadingMore.asStateFlow()

    /** How far the forum window has been grown; a page at a time, up to the RPC's ceiling. */
    private var forumLimit: Int = FORUM_ACTIVITY_PAGE

    /** What has just been submitted, for the dashboard to open on. */
    private val _submission = MutableStateFlow<ReaderSubmission?>(null)
    val submission: StateFlow<ReaderSubmission?> = _submission.asStateFlow()

    private val _viewSeries = MutableStateFlow<List<ViewDay>>(emptyList())
    val viewSeries: StateFlow<List<ViewDay>> = _viewSeries.asStateFlow()

    /** How many days of history [viewSeries] covers. */
    val viewSeriesDays: Int = VIEW_SERIES_DAYS

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _avatarUploading = MutableStateFlow(false)
    val avatarUploading: StateFlow<Boolean> = _avatarUploading.asStateFlow()

    private val _termsAcceptance = MutableStateFlow(TermsAcceptanceState.UNKNOWN)
    val termsAcceptance: StateFlow<TermsAcceptanceState> = _termsAcceptance.asStateFlow()
    private var termsOwnerId: String? = null

    private var termsRevision = 0L

    /** Read this account's acceptance from this device; never call the network. */
    fun refreshTermsAcceptance() {
        val requestedFor = currentUser.value?.id
        if (requestedFor == null) {
            termsRevision++
            termsOwnerId = null
            _termsAcceptance.value = TermsAcceptanceState.ERROR
            return
        }
        if (termsOwnerId == requestedFor &&
            (_termsAcceptance.value == TermsAcceptanceState.CHECKING ||
             _termsAcceptance.value == TermsAcceptanceState.ACCEPTING)) return
        val revision = ++termsRevision
        termsOwnerId = requestedFor
        _termsAcceptance.value = TermsAcceptanceState.CHECKING
        viewModelScope.launch {
            try {
                val accepted = preferencesRepository.termsAcceptedFor(requestedFor, TERMS_VERSION).first()
                if (termsRevision != revision || currentUser.value?.id != requestedFor) return@launch
                _termsAcceptance.value = if (accepted) TermsAcceptanceState.ACCEPTED else TermsAcceptanceState.REQUIRED
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                if (termsRevision == revision && currentUser.value?.id == requestedFor) {
                    _termsAcceptance.value = TermsAcceptanceState.ERROR
                }
            }
        }
    }

    /** Explicit consent persists locally, without an API call. */
    suspend fun acceptCurrentTerms(): Boolean {
        val requestedFor = currentUser.value?.id ?: return false
        if (termsOwnerId == requestedFor && _termsAcceptance.value == TermsAcceptanceState.ACCEPTING) return false
        val revision = ++termsRevision
        termsOwnerId = requestedFor
        _termsAcceptance.value = TermsAcceptanceState.ACCEPTING
        _message.value = null
        return try {
            preferencesRepository.acceptTerms(TERMS_VERSION, requestedFor)
            if (termsRevision != revision || currentUser.value?.id != requestedFor) return false
            _termsAcceptance.value = TermsAcceptanceState.ACCEPTED
            true
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: Exception) {
            if (termsRevision == revision && currentUser.value?.id == requestedFor) {
                _termsAcceptance.value = TermsAcceptanceState.ERROR
                _message.value = tNow("শর্তাবলিতে সম্মতি সংরক্ষণ করা যায়নি।")
            }
            false
        }
    }

    private var metricsOwnerId: String? = null

    fun refresh() {
        val user = currentUser.value ?: return
        if (metricsOwnerId != user.id) {
            metricsOwnerId = user.id
            _metrics.value = ReaderMetrics()
            _articles.value = emptyList()
            _tracks.value = emptyList()
            _comments.value = emptyList()
            _viewSeries.value = emptyList()
        }
        viewModelScope.launch {
            _isLoading.value = true
            val articleResult = supabaseClient.getMySubmittedBlogs(user.id, user.email)
            val commentResult = supabaseClient.getMyComments(user.id, user.email)
            val trackResult = supabaseClient.getMyMusicTracks(user.id)
            val articles = articleResult.getOrDefault(_articles.value)
            val comments = commentResult.getOrDefault(_comments.value)
            val tracks = trackResult.getOrDefault(_tracks.value)
            val songs = tracks.size
            // The view counter is the database's number, not the app's guess:
            // `user_view_totals` sums the counts on the blogs this reader's
            // submissions became plus the plays of the tracks they uploaded.
            // `userViewTotals` answers with the totals or with null, not with a
            // Result, so there is no `getOrNull()` to unwrap.
            val viewTotals = supabaseClient.userViewTotals(user.id)
            val seriesResult = supabaseClient.userViewSeries(user.id, VIEW_SERIES_DAYS)
            val series = seriesResult.getOrDefault(emptyList())
            val score = portalRepository.contributorPoints(user.id).getOrNull()
            // The reader's own forum work: three counts and the two lists, in one
            // call, read from the same function their public page uses.
            val forum = portalRepository.forumActivity(user.id, limit = forumLimit).getOrNull()
            if (currentUser.value?.id != user.id) { _isLoading.value = false; return@launch }
            if (forum != null) _forumHasMore.value = forum.hasMoreThan(forumLimit)
            val previous = _metrics.value
            _articles.value = articles
            _tracks.value = tracks
            _comments.value = comments
            _metrics.value = ReaderMetrics(
                articlesAvailable = articleResult.isSuccess,
                commentsAvailable = commentResult.isSuccess,
                songsAvailable = trackResult.isSuccess,
                viewsAvailable = viewTotals != null,
                totalArticles = articles.size,
                pendingArticles = articles.count { it.status.equals("Pending", true) },
                publishedArticles = articles.count {
                    it.status.equals("Published", true) || it.status.equals("Approved", true)
                },
                rejectedArticles = articles.count { it.status.equals("Rejected", true) },
                comments = comments.size,
                songs = songs,
                articleViews = viewTotals?.articleViews ?: previous.articleViews,
                musicViews = viewTotals?.musicViews ?: previous.musicViews,
                forumViews = viewTotals?.forumViews ?: previous.forumViews,
                visitors = viewTotals?.visitors ?: previous.visitors,
                registeredViews = viewTotals?.registeredViews ?: previous.registeredViews,
                guestViews = viewTotals?.guestViews ?: previous.guestViews,
                minutesListened = viewTotals?.minutesListened ?: previous.minutesListened
            )
            _viewSeries.value = series
            _contributorScore.value = score
            _forumActivity.value = forum
            articleResult.exceptionOrNull()?.message?.let { _message.value = it }
            commentResult.exceptionOrNull()?.message?.let { if (_message.value == null) _message.value = it }
            if (articleResult.isFailure || commentResult.isFailure || trackResult.isFailure || viewTotals == null || seriesResult.isFailure) {
                _message.value = tNow("কিছু তথ্য লোড হয়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।")
            }
            refreshInbox(user.id, articles, comments, notifySystem = true, markSeen = false)
            _isLoading.value = false
        }
    }

    /**
     * Only the view figures — for a screen that shows them and nothing else.
     *
     * `refresh()` gathers everything a reader owns, which the dashboard wants and
     * a profile page does not: it needs one number, its parts, and who read them.
     * The totals come from the same call the dashboard's ভিউ section uses, so the
     * profile and the dashboard cannot show two different figures for one reader.
     * The other counts on [metrics] are left exactly as they were — this adds to
     * them rather than replacing what another screen has already loaded.
     */
    fun refreshViews() {
        val user = currentUser.value ?: return
        if (metricsOwnerId != user.id) {
            metricsOwnerId = user.id
            _metrics.value = ReaderMetrics()
            _articles.value = emptyList()
            _tracks.value = emptyList()
            _comments.value = emptyList()
            _viewSeries.value = emptyList()
        }
        viewModelScope.launch {
            val totals = supabaseClient.userViewTotals(user.id) ?: run {
                if (currentUser.value?.id == user.id) _metrics.value = _metrics.value.copy(viewsAvailable = false)
                return@launch
            }
            if (currentUser.value?.id != user.id) return@launch
            _metrics.value = _metrics.value.copy(
                viewsAvailable = true,
                articleViews = totals.articleViews,
                musicViews = totals.musicViews,
                forumViews = totals.forumViews,
                visitors = totals.visitors,
                registeredViews = totals.registeredViews,
                guestViews = totals.guestViews,
                minutesListened = totals.minutesListened
            )
        }
    }

    /**
     * Five more items of forum work, from the database.
     *
     * The RPC takes a limit and no offset, so this asks for a bigger page rather
     * than a second one: `forum_activity(p_limit := 10)` after `p_limit := 5`.
     * It stops at the repository's own ceiling, where [forumHasMore] goes false
     * and the button in the dashboard disappears.
     */
    fun loadMoreForumActivity() {
        val user = currentUser.value ?: return
        if (_forumLoadingMore.value) return
        val next = (forumLimit + FORUM_ACTIVITY_PAGE).coerceAtMost(FORUM_ACTIVITY_MAX)
        if (next <= forumLimit) {
            _forumHasMore.value = false
            return
        }
        forumLimit = next
        viewModelScope.launch {
            _forumLoadingMore.value = true
            portalRepository.forumActivity(user.id, limit = forumLimit)
                .onSuccess { forum ->
                    _forumActivity.value = forum
                    _forumHasMore.value = forum.hasMoreThan(forumLimit)
                }
            _forumLoadingMore.value = false
        }
    }

    /** The dashboard has landed on what was submitted; the note is spent. */
    fun clearSubmission() {
        _submission.value = null
    }

    fun refreshInbox(markSeen: Boolean = false) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            refreshInbox(
                userId = user.id,
                articles = _articles.value,
                comments = _comments.value,
                notifySystem = !markSeen,
                markSeen = markSeen
            )
        }
    }

    private suspend fun refreshInbox(
        userId: String,
        articles: List<SubmittedBlogRecord>,
        comments: List<CommentRecord>,
        notifySystem: Boolean,
        markSeen: Boolean
    ) {
        val remote = supabaseClient.getMyNotifications().getOrDefault(emptyList())
        val existingKeys = remote.map { "${it.kind}:${it.relatedId}" }.toSet()
        val generated = InboxSync.noticesFromPublished(userId, articles, comments, existingKeys)
        generated.forEach { supabaseClient.upsertNotification(it) }
        val merged = if (generated.isEmpty()) {
            remote
        } else {
            supabaseClient.getMyNotifications().getOrDefault(remote + generated)
        }
        val notices = merged.distinctBy { "${it.kind}:${it.relatedId}" }
            .sortedByDescending { it.createdAt }
        var messages = supabaseClient.getAdminMessages().getOrDefault(emptyList())
            .sortedBy { it.createdAt }
        var seenNotices = notices
        if (markSeen) {
            supabaseClient.markAllNotificationsRead()
            supabaseClient.markAdminMessagesRead()
            seenNotices = notices.map { it.copy(isRead = true) }
            messages = messages.map { item ->
                if (item.isFromAdmin) item.copy(isRead = true) else item
            }
        }
        _notifications.value = seenNotices
        _adminMessages.value = messages
        recountUnread(seenNotices, messages)
        runCatching {
            NinghsingCheApp.instance.contentUpdateNotifier.ingestInbox(
                userNotices = notices,
                messages = messages,
                notify = notifySystem
            )
        }
    }

    private fun recountUnread(
        notices: List<UserNotificationRecord> = _notifications.value,
        messages: List<AdminMessageRecord> = _adminMessages.value
    ) {
        val noticeUnread = notices.count { !it.isRead }
        val messageUnread = messages.count { it.isFromAdmin && !it.isRead }
        _unreadCount.value = noticeUnread + messageUnread
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            supabaseClient.markNotificationRead(id)
            _notifications.value = _notifications.value.map {
                if (it.id == id) it.copy(isRead = true) else it
            }
            recountUnread()
        }
    }

    /**
     * Called when the notices page is actually on screen. Viewing that page is
     * what "seeing" a notification means, so the counter must drop to zero
     * afterwards instead of waiting for the user to tap every card.
     *
     * Does nothing when there is nothing unread, so simply swiping back to the
     * page does not fire a pointless write on every visit.
     */
    fun markAllNotificationsRead() {
        if (_notifications.value.none { !it.isRead }) return
        viewModelScope.launch {
            supabaseClient.markAllNotificationsRead()
            _notifications.value = _notifications.value.map { it.copy(isRead = true) }
            recountUnread()
        }
    }

    /**
     * Called when the messages page is on screen: an open chat marks the
     * admin's side read, same as any messenger. The unread badge counts admin
     * messages as well as notices, so without this the counter could never
     * reach zero after the notices were seen.
     */
    fun markAdminMessagesRead() {
        if (_adminMessages.value.none { it.isFromAdmin && !it.isRead }) return
        viewModelScope.launch {
            supabaseClient.markAdminMessagesRead()
            _adminMessages.value = _adminMessages.value.map { item ->
                if (item.isFromAdmin) item.copy(isRead = true) else item
            }
            recountUnread()
        }
    }


    fun sendAdminMessage(body: String) {
        if (body.isBlank()) {
            _message.value = tNow("বার্তা লিখুন।")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            supabaseClient.sendAdminMessage(body)
                .onSuccess { sent ->
                    // The new bubble appears in the chat immediately, so a
                    // "message sent" toast would only repeat what the user can
                    // already see. Failures still surface through _message.
                    val merged = (_adminMessages.value + sent).distinctBy { it.id }.sortedBy { it.createdAt }
                    _adminMessages.value = merged
                }
                .onFailure { error ->
                    _message.value = error.message ?: tNow("বার্তা পাঠানো যায়নি।")
                }
            _isSaving.value = false
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun saveProfile(updated: UserProfile) {
        if (updated.displayFirstName.isBlank() || updated.displayLastName.isBlank()) {
            _message.value = tNow("নামের প্রথম ও শেষ অংশ পূরণ করুন।")
            return
        }
        if (updated.designation.isBlank()) {
            _message.value = tNow("পদবি / পরিচয় দিন।")
            return
        }
        if (updated.about.isBlank()) {
            _message.value = tNow("নিজের সম্পর্কে সংক্ষিপ্ত পরিচিতি লিখুন।")
            return
        }
        if (updated.phone.isBlank()) {
            _message.value = tNow("ফোন নম্বর দিন।")
            return
        }
        if (updated.address.isBlank()) {
            _message.value = tNow("ঠিকানা দিন।")
            return
        }
        if (updated.avatarUrl.isBlank()) {
            _message.value = tNow("প্রোফাইল ছবি আপলোড করুন।")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            _message.value = null
            val result = supabaseClient.updateReaderProfile(updated)
            result.onSuccess {
                _message.value = tNow("প্রোফাইল সংরক্ষিত হয়েছে।")
            }.onFailure { error ->
                _message.value = error.message ?: tNow("প্রোফাইল সংরক্ষণ যায়নি।")
            }
            _isSaving.value = false
        }
    }

    fun uploadAvatar(context: Context, uri: Uri) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            _avatarUploading.value = true
            _message.value = null
            val upload = ImgBbUploader.uploadFromUri(context, uri, "avatar_${user.id}")
            upload.onSuccess { image ->
                val next = user.copy(avatarUrl = image.displayUrl.ifBlank { image.url }, imgbbDeleteUrl = image.deleteUrl)
                val result = supabaseClient.updateReaderProfile(next)
                result.onSuccess {
                    _message.value = tNow("প্রোফাইল ছবি আপডেট হয়েছে।")
                }.onFailure { _message.value = it.message ?: tNow("ছবি সংরক্ষণ যায়নি।") }
            }.onFailure {
                _message.value = it.message ?: tNow("ছবি আপলোড যায়নি।")
            }
            _avatarUploading.value = false
        }
    }

    // Keep the same id for a retry of the same draft after an ambiguous network failure.
    private var pendingArticleKey: String? = null
    private var pendingArticleId: String? = null

    fun submitArticle(title: String, content: String, thumbnailUri: Uri?, context: Context) {
        if (_isSaving.value) return
        val user = currentUser.value ?: return
        if (!user.isProfileComplete) {
            _message.value = tNow("নতুন প্রবন্ধ জমা দিতে আগে প্রোফাইল সম্পূর্ণ করুন।")
            return
        }
        val plain = content.replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .trim()
        if (title.isBlank() || plain.isBlank()) {
            _message.value = tNow("শিরোনাম ও লেখা আবশ্যক।")
            return
        }
        if (termsOwnerId != user.id || _termsAcceptance.value != TermsAcceptanceState.ACCEPTED) {
            _message.value = tNow("জমা দেওয়ার আগে বর্তমান ব্যবহারের শর্তাবলিতে সম্মতি দিন।")
            return
        }
        val requestKey = listOf(user.id, title.trim(), content.trim(), thumbnailUri?.toString().orEmpty()).joinToString("\u0000")
        if (pendingArticleKey != requestKey) {
            pendingArticleKey = requestKey
            pendingArticleId = UUID.randomUUID().toString()
        }
        val requestId = requireNotNull(pendingArticleId)
        // Set before launching, so two taps in the same event loop cannot race.
        _isSaving.value = true
        viewModelScope.launch {
            try {
            _message.value = null
            var thumbnail = ""
            var deleteUrl = ""
            if (thumbnailUri != null) {
                val upload = ImgBbUploader.uploadFromUri(context, thumbnailUri, "article_${System.currentTimeMillis()}")
                val image = upload.getOrElse {
                    _isSaving.value = false
                    _message.value = it.message ?: tNow("ছবি আপলোড যায়নি।")
                    return@launch
                }
                thumbnail = image.displayUrl.ifBlank { image.url }
                deleteUrl = image.deleteUrl
            }
            val record = SubmittedBlogRecord(
                id = requestId,
                title = title.trim(),
                designation = user.designation,
                address = user.address,
                phone = user.phone,
                thumbnail = thumbnail,
                imgbbDeleteUrl = deleteUrl,
                writerName = user.composedFullName(),
                writerDesignation = user.designation,
                writerProfileImage = user.avatarUrl,
                writerEmail = user.email,
                writerFacebook = user.facebookId,
                contentTitle = title.trim(),
                content = content.trim(),
                status = "Pending",
                userId = user.id
            )
            val result = supabaseClient.submitReaderArticle(record)
            result.onSuccess {
                pendingArticleKey = null
                pendingArticleId = null
                _message.value = tNow("লেখা জমা হয়েছে। সম্পাদকীয় পর্যালোচনার পর প্রকাশিত হবে।")
                // The note the dashboard lands on: the content tab, with the row
                // the reader has just written highlighted.
                _submission.value = ReaderSubmission(
                    kind = ReaderSubmission.KIND_ARTICLE,
                    id = record.id,
                    title = record.title
                )
                refresh()
            }.onFailure { failure ->
                _message.value = when (failure) {
                    is TermsAcceptanceRequiredException -> {
                        _termsAcceptance.value = TermsAcceptanceState.REQUIRED
                        tNow("প্রবন্ধ জমা দেওয়ার আগে বর্তমান ব্যবহারের শর্তাবলিতে সম্মতি দিন।")
                    }
                    is ReaderSessionRequiredException ->
                        tNow("সেশন শেষ হয়েছে। আবার সাইন ইন করুন।")
                    is IllegalStateException ->
                        tNow("নতুন প্রবন্ধ জমা দিতে আগে প্রোফাইল সম্পূর্ণ করুন।")
                    is ArticleSubmissionUnavailableException ->
                        tNow("প্রবন্ধ জমা দেওয়ার সার্ভার সেবা চালু নেই। প্রশাসকের সঙ্গে যোগাযোগ করুন।")
                    is ArticleSubmissionRejectedException ->
                        tNow("সার্ভার প্রবন্ধটি গ্রহণ করেনি। প্রশাসকের সঙ্গে যোগাযোগ করুন।")
                    is java.io.IOException -> tNow("লেখা জমা যায়নি। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।")
                    else -> tNow("লেখা জমা যায়নি। প্রশাসকের সঙ্গে যোগাযোগ করুন।")
                }
            }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun submitMusic(
        title: String,
        artist: String,
        album: String,
        genre: String,
        audioUri: Uri?,
        coverUri: Uri?,
        artistImageUri: Uri? = null,
        albumImageUri: Uri? = null,
        context: Context
    ) {
        val user = currentUser.value ?: return
        if (!user.isProfileComplete) {
            _message.value = tNow("নতুন গান জমা দিতে আগে প্রোফাইল সম্পূর্ণ করুন।")
            return
        }
        if (title.isBlank()) {
            _message.value = tNow("শিরোনাম আবশ্যক।")
            return
        }
        if (audioUri == null) {
            _message.value = tNow("এমপি৩ ফাইল নির্বাচন করুন।")
            return
        }
        if (termsOwnerId != user.id || _termsAcceptance.value != TermsAcceptanceState.ACCEPTED) {
            _message.value = tNow("জমা দেওয়ার আগে বর্তমান ব্যবহারের শর্তাবলিতে সম্মতি দিন।")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            _message.value = null
            val audio = uploadSong(context, user.id, audioUri).getOrElse {
                _isSaving.value = false
                _message.value = it.message ?: tNow("অডিও আপলোড যায়নি।")
                return@launch
            }
            // Cover, artist picture and album picture ride the same image
            // host; any one failing stops the submit with its own message.
            suspend fun uploadOptionalImage(uri: Uri?, prefix: String): String {
                if (uri == null) return ""
                val image = ImgBbUploader
                    .uploadFromUri(context, uri, "${prefix}_${System.currentTimeMillis()}")
                    .getOrElse { throw it }
                return image.displayUrl.ifBlank { image.url }
            }
            val coverUrl: String
            val artistImageUrl: String
            val albumImageUrl: String
            try {
                coverUrl = uploadOptionalImage(coverUri, "music")
                artistImageUrl = uploadOptionalImage(artistImageUri, "music_artist")
                albumImageUrl = uploadOptionalImage(albumImageUri, "music_album")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _isSaving.value = false
                _message.value = e.message ?: tNow("ছবি আপলোড যায়নি।")
                return@launch
            }
            val durationSec = runCatching {
                val retriever = android.media.MediaMetadataRetriever()
                retriever.setDataSource(context, audioUri)
                val ms = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                retriever.release()
                (ms / 1000L).toInt()
            }.getOrDefault(0)
            val result = supabaseClient.submitReaderMusic(
                title = title.trim(),
                artist = artist.trim().ifBlank { user.composedFullName() },
                album = album.trim(),
                genre = genre.trim(),
                audioUrl = audio.publicUrl,
                thumbnailUrl = coverUrl,
                artistImageUrl = artistImageUrl,
                albumImageUrl = albumImageUrl,
                userId = user.id,
                storagePath = audio.storagePath,
                durationSeconds = durationSec,
                fileSizeMb = audio.sizeBytes / 1_000_000.0
            )
            result.onSuccess {
                _message.value = tNow("গান জমা হয়েছে। সম্পাদকীয় পর্যালোচনার পর যুক্ত হবে।")
                // A song's row id is made by the database, so the note carries
                // what the app knows: the tab to land on and what it was called.
                _submission.value = ReaderSubmission(
                    kind = ReaderSubmission.KIND_SONG,
                    id = "",
                    title = title.trim()
                )
                refresh()
            }.onFailure {
                _message.value = it.message ?: tNow("গান জমা যায়নি।")
            }
            _isSaving.value = false
        }
    }

    /** Every book category the backend knows, for the Add Book dropdown. */
    suspend fun pdfBookCategories(): Result<List<String>> =
        supabaseClient.getPdfBookCategories()

    suspend fun bookSubmissionReady(): Result<Unit> {
        val user = currentUser.value ?: return Result.failure(ReaderSessionRequiredException())
        if (termsOwnerId != user.id || _termsAcceptance.value != TermsAcceptanceState.ACCEPTED) {
            return Result.failure(TermsAcceptanceRequiredException())
        }
        return supabaseClient.bookSubmissionReady()
    }
    suspend fun submitReaderBook(payload: org.json.JSONObject): Result<Unit> {
        val user = currentUser.value ?: return Result.failure(ReaderSessionRequiredException())
        if (termsOwnerId != user.id || _termsAcceptance.value != TermsAcceptanceState.ACCEPTED) {
            return Result.failure(TermsAcceptanceRequiredException())
        }
        return supabaseClient.submitReaderBook(payload)
    }
    suspend fun myReaderBooks() = supabaseClient.myReaderBooks()

    /**
     * Adds a song file to the host: `upload.satoru.click` first, because it
     * needs no session and takes up to 200 MB, then Supabase Storage if that
     * host cannot be reached — a submission should not be lost to a third party
     * being down. The two paths differ only in where the file lives, which is
     * what `file_provider` records.
     */
    private suspend fun uploadSong(
        context: Context,
        userId: String,
        uri: Uri
    ): Result<SatoruUploadClient.UploadedSong> {
        val host = SatoruUploadClient.uploadAudio(context, uri)
        if (host.isSuccess) return host
        if (SatoruUploadClient.isTooLarge(SatoruUploadClient.describe(context, uri).sizeBytes)) {
            // Reported already; the fallback's 32 MB ceiling would only be a
            // second, more confusing error.
            return host
        }
        return supabaseClient.uploadUserMusicFile(context, userId, uri).map { upload ->
            SatoruUploadClient.UploadedSong(
                publicUrl = upload.publicUrl,
                storagePath = upload.storagePath,
                sizeBytes = upload.sizeBytes
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            googleAuthRepository.signOut()
            termsRevision++
            termsOwnerId = null
            _termsAcceptance.value = TermsAcceptanceState.UNKNOWN
            _articles.value = emptyList()
            _tracks.value = emptyList()
            _comments.value = emptyList()
            _notifications.value = emptyList()
            _adminMessages.value = emptyList()
            _unreadCount.value = 0
            _metrics.value = ReaderMetrics()
            metricsOwnerId = null
            _viewSeries.value = emptyList()
        }
    }
}
