package com.ningshingche.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ningshingche.app.data.portal.articleIdFromWebsiteUrl
import com.ningshingche.app.MainActivity
import com.ningshingche.app.R
import com.ningshingche.app.ui.i18n.tNow

/**
 * Thin wrapper around Android's [NotificationManager]. Channels are created
 * once; posting is a no-op when the user (or OS) has disabled that channel.
 */
class AppNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_ARTICLES = "nsc_articles"
        const val CHANNEL_VIDEOS = "nsc_videos"
        const val CHANNEL_PDFS = "nsc_pdfs"
        const val CHANNEL_SYSTEM = "nsc_system"
        const val CHANNEL_GENERAL = "nsc_general"
        const val CHANNEL_MESSAGES = "nsc_messages"
        const val CHANNEL_DISCUSSIONS = "nsc_discussions"
        const val CHANNEL_ANNOUNCEMENTS = "nsc_announcements"

        const val EXTRA_ROUTE = "nsc_route"
        const val EXTRA_TARGET_ID = "nsc_target_id"
        const val ROUTE_HOME = "home"
        const val ROUTE_ARTICLE = "article"
        const val ROUTE_PDF = "pdf"
        const val ROUTE_SETTINGS = "settings"
        const val ROUTE_INBOX = "user_inbox"
        const val ROUTE_VIDEOS = "videos"
        const val ROUTE_MUSIC = "music"
        const val ROUTE_COMMENT = "comment"
        const val ROUTE_FORUM = "forum_discussion"
        const val ROUTE_ANNOUNCEMENT = "announcement"
        const val ROUTE_GAMES = "games"
        const val ROUTE_FORUM_HOME = "forum"
        const val ROUTE_EXPLORE = "explore"
        const val EXTRA_SUBJECT_ID = "nsc_subject_id"
    }

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(CHANNEL_ARTICLES, tNow("নতুন প্রবন্ধ"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = tNow("নতুন ও নির্বাচিত প্রবন্ধ প্রকাশিত হলে")
            },
            NotificationChannel(CHANNEL_VIDEOS, tNow("নতুন ভিডিও"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = tNow("নতুন ভিডিও যোগ হলে")
            },
            NotificationChannel(CHANNEL_PDFS, tNow("নতুন PDF বই"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = tNow("নতুন PDF বই প্রকাশিত হলে")
            },
            NotificationChannel(CHANNEL_SYSTEM, tNow("সিস্টেম আপডেট"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = tNow("অ্যাপ ও সাইট হালনাগাদ")
            },
            NotificationChannel(CHANNEL_GENERAL, tNow("অন্যান্য"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = tNow("গ্যালারি ও অন্যান্য আপডেট")
            },
            NotificationChannel(CHANNEL_MESSAGES, tNow("অ্যাডমিন বার্তা"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = tNow("অ্যাডমিন নতুন বার্তা পাঠালে")
            },
            NotificationChannel(CHANNEL_DISCUSSIONS, tNow("আলোচনা ও মন্তব্য"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = tNow("উত্তর, জবাব, প্রতিক্রিয়া আর মন্তব্য এলে")
            },
            NotificationChannel(CHANNEL_ANNOUNCEMENTS, tNow("ঘোষণা"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = tNow("বিজ্ঞপ্তি")
            }
        )
        manager.createNotificationChannels(channels)
    }

    fun areNotificationsEnabled(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun post(draft: NotificationDraft) {
        if (!areNotificationsEnabled()) return
        val channel = channelFor(draft.kind)
        val pending = pendingIntent(draft)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(ContextCompat.getColor(context, R.color.portal_maroon))
            .setContentTitle(draft.title)
            .setContentText(draft.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(draft.body))
            .setAutoCancel(true)
            .setPriority(priorityFor(draft.kind))
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(pending)
            .setGroup("nsc_${draft.kind.name}")
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(draft.notificationId, notification)
        }
    }

    private fun channelFor(kind: NotificationKind): String = when (kind) {
        NotificationKind.ARTICLE, NotificationKind.FEATURED -> CHANNEL_ARTICLES
        NotificationKind.VIDEO -> CHANNEL_VIDEOS
        NotificationKind.PDF -> CHANNEL_PDFS
        NotificationKind.SYSTEM -> CHANNEL_SYSTEM
        NotificationKind.GALLERY -> CHANNEL_GENERAL
        NotificationKind.MESSAGE -> CHANNEL_MESSAGES
        NotificationKind.DISCUSSION, NotificationKind.COMMENT -> CHANNEL_DISCUSSIONS
        NotificationKind.ANNOUNCEMENT -> CHANNEL_ANNOUNCEMENTS
    }

    private fun priorityFor(kind: NotificationKind): Int = when (kind) {
        NotificationKind.ARTICLE, NotificationKind.FEATURED, NotificationKind.SYSTEM, NotificationKind.MESSAGE,
        NotificationKind.DISCUSSION, NotificationKind.COMMENT, NotificationKind.ANNOUNCEMENT ->
            NotificationCompat.PRIORITY_HIGH
        else -> NotificationCompat.PRIORITY_DEFAULT
    }

    private fun pendingIntent(draft: NotificationDraft): PendingIntent {
        val target = targetIdOf(draft)
        val route = routeFor(draft.kind)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ROUTE, route)
            putExtra(EXTRA_TARGET_ID, target)
            if (draft.subjectId.isNotBlank()) {
                putExtra(EXTRA_SUBJECT_ID, draft.subjectId)
            }
            if (route == ROUTE_ARTICLE && target.isNotBlank()) {
                data = Uri.parse("https://ningshingche.com/article/$target")
            }
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, draft.notificationId, intent, flags)
    }

    private fun targetIdOf(draft: NotificationDraft): String {
        val uri = draft.uri
        if (uri.isBlank()) return ""
        if (uri.startsWith("http://") || uri.startsWith("https://")) {
            return articleIdFromWebsiteUrl(uri)
                ?: uri.substringBefore('?').trimEnd('/').substringAfterLast('/').ifBlank { uri }
        }
        return uri
    }

    private fun routeFor(kind: NotificationKind): String = when (kind) {
        NotificationKind.ARTICLE, NotificationKind.FEATURED -> ROUTE_ARTICLE
        NotificationKind.PDF -> ROUTE_PDF
        NotificationKind.SYSTEM -> ROUTE_SETTINGS
        NotificationKind.MESSAGE -> ROUTE_INBOX
        NotificationKind.DISCUSSION -> ROUTE_FORUM
        NotificationKind.COMMENT -> ROUTE_COMMENT
        NotificationKind.VIDEO -> ROUTE_VIDEOS
        NotificationKind.GALLERY -> ROUTE_HOME
        NotificationKind.ANNOUNCEMENT -> ROUTE_ANNOUNCEMENT
    }
}
