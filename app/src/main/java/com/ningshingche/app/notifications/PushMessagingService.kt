package com.ningshingche.app.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.ningshingche.app.NinghsingCheApp
import com.ningshingche.app.data.remote.UserNotificationRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Receives FCM data messages from the push-notify edge function (066) the
 * moment a notification row is written — including when the app process is
 * gone, which is exactly where the WorkManager backstop used to starve on
 * battery-saving phones.
 *
 * The payload is rebuilt into the same [UserNotificationRecord] the poll
 * path reads, so tray wording, channels, deep links and both seen-stores
 * stay in lock-step with the in-app live channel: a push that was shown in
 * the tray is marked seen everywhere, and a push that lands while the app
 * is on screen leaves the toast to the poll instead of doubling it.
 */
class PushMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val id = data["notifId"]?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString()
        val target = data["target"].orEmpty()
        val subject = data["subject"].orEmpty()
        val record = UserNotificationRecord(
            id = id,
            userId = "",
            kind = data["kind"].orEmpty(),
            title = data["title"].orEmpty(),
            body = data["body"].orEmpty(),
            relatedId = listOf(target, subject)
                .filter { it.isNotBlank() }
                .joinToString(":"),
            targetId = target,
            subjectId = subject,
            reactionKind = data["reaction"].orEmpty()
        )
        val app = application as? NinghsingCheApp ?: return
        // The work runs fire-and-forget here; anything it misses is
        // recovered by the next poll ingest.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val seenStore = SeenContentStore(this@PushMessagingService)
                if (record.kind == "announcement") {
                    // Dashboard announcement broadcast (076): the tray entry
                    // carries the row's own title/body; tapping it fetches
                    // and pops up that announcement (LaunchRoute).
                    val notice = ContentNotice(
                        kind = NotificationKind.ANNOUNCEMENT,
                        id = id,
                        title = record.title.ifBlank { record.body },
                        body = record.body.ifBlank { record.title },
                        uri = target.ifBlank { id }
                    )
                    ContentUpdatePolicy.drafts(hasBaseline = true, unseen = listOf(notice))
                        .forEach { app.appNotificationManager.post(it) }
                } else if (record.isLiveKind) {
                    if (appResumed) {
                        // On screen: the poll toasts this once. Marking the
                        // tray seen-store only keeps the tray paths from
                        // doubling the toast with a shade entry.
                        val kind = when {
                            record.isForumLive -> NotificationKind.DISCUSSION
                            record.isFollowedArticle -> NotificationKind.ARTICLE
                            else -> NotificationKind.COMMENT
                        }
                        seenStore.markSeen(
                            keys = listOf(ContentNotice(kind, "live-$id", "").seenKey)
                        )
                    } else {
                        app.contentUpdateNotifier.announceLive(listOf(record))
                        LiveSeenStore(this@PushMessagingService).markSeen(listOf(id))
                    }
                } else {
                    val kind = when (record.kind) {
                        "article_published", "article_updated" -> NotificationKind.ARTICLE
                        else -> NotificationKind.MESSAGE
                    }
                    val notice = ContentNotice(
                        kind = kind,
                        id = id,
                        title = record.title.ifBlank { record.body },
                        body = record.body,
                        uri = target,
                        subjectId = subject
                    )
                    ContentUpdatePolicy.drafts(hasBaseline = true, unseen = listOf(notice))
                        .forEach { app.appNotificationManager.post(it) }
                    seenStore.markSeen(keys = listOf(notice.seenKey))
                    if (!appResumed) {
                        LiveSeenStore(this@PushMessagingService).markSeen(listOf(id))
                    }
                }
            } catch (_: Exception) {
                // A missed push body is recovered by the next poll/worker
                // ingest; never crash from a message callback.
            }
        }
    }

    override fun onNewToken(token: String) {
        runCatching { PushRegistrar.storeToken(this, token) }
        val app = application as? NinghsingCheApp ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.supabaseClient.registerDeviceToken(token)
            } catch (_: Exception) {
                // Signed out right now: the sign-in hook registers it then.
            }
        }
    }

    companion object {
        /** True while MainActivity is resumed; set from the activity. */
        @Volatile
        var appResumed: Boolean = false
    }
}
