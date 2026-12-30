package com.ningshingche.app.data.remote

import org.json.JSONObject
import java.util.UUID

data class UserNotificationRecord(
    val id: String = UUID.randomUUID().toString(),
    val userId: String,
    val kind: String,
    val title: String,
    val body: String = "",
    val relatedId: String = "",
    val isRead: Boolean = false,
    val createdAt: String = "",
    /** Who did the thing (060+); blank on the older kinds, whose rows predate it. */
    val actorId: String = "",
    val actorName: String = "",
    /** The discussion or article the notice points at (060+); related_id carries it on older rows. */
    val targetId: String = "",
    /** The answer, reply or comment itself (060+); related_id's second part on older rows. */
    val subjectId: String = "",
    /** Which forum reaction this was (067): like / agree / dislike. */
    val reactionKind: String = ""
) {
    val isArticle: Boolean get() = kind == KIND_ARTICLE
    val isComment: Boolean get() = kind == KIND_COMMENT
    val isAdminMessage: Boolean get() = kind == KIND_ADMIN

    /** A thread opened in the forum (migration 030's trigger writes these). */
    val isForumThread: Boolean get() = kind == KIND_FORUM_THREAD

    /** A new answer in a thread this reader is already part of. */
    val isForumReply: Boolean get() = kind == KIND_FORUM_REPLY

    val isForum: Boolean get() = isForumThread || isForumReply

    /** The precise kinds (060): the notice knows the very answer, reply or comment. */
    val isForumLive: Boolean
        get() = kind == KIND_FORUM_ANSWER || kind == KIND_FORUM_REPLY_MINE ||
            kind == KIND_FORUM_EDITED || kind == KIND_FORUM_REACTION

    val isArticleLive: Boolean
        get() = kind == KIND_ARTICLE_COMMENT || kind == KIND_ARTICLE_COMMENT_EDITED

    /** A followed reader or author published (063): the notice opens the article. */
    val isFollowedArticle: Boolean
        get() = kind == KIND_FOLLOWED_ARTICLE

    /** A reader just started following this one (077): the notice opens the follower's page. */
    val isNewFollower: Boolean
        get() = kind == KIND_NEW_FOLLOWER

    /** This reader's own discussion was approved and published (072). */
    val isForumPublished: Boolean
        get() = kind == KIND_FORUM_PUBLISHED

    /** This reader's own uploaded song was approved and published (072). */
    val isMusicPublished: Boolean
        get() = kind == KIND_MUSIC_PUBLISHED

    /** The re-engagement sweep's nudge (072): a stale music / forum habit. */
    val isReengageMusic: Boolean
        get() = kind == KIND_REENGAGE_MUSIC

    val isReengageForum: Boolean
        get() = kind == KIND_REENGAGE_FORUM

    /** Kinds that raise a live toast (and a tray notice) the moment they land. */
    val isLiveKind: Boolean
        get() = isForumLive || isArticleLive || isFollowedArticle || isNewFollower || isAdminMessage ||
            isForumPublished || isMusicPublished || isReengageMusic || isReengageForum ||
            kind == "staff_notice"

    /** Where the notice points: the column first, then related_id's head. */
    val liveTargetId: String get() = targetId.ifBlank { relatedId.substringBefore(':') }

    /** The answer/reply/comment itself: the column, then related_id's second part. */
    val liveSubjectId: String get() = subjectId.ifBlank {
        if (relatedId.contains(':')) relatedId.substringAfter(':').substringBefore(':') else ""
    }

    /** The reaction itself (067): the column, then related_id's last part on older rows. */
    val liveReactionKind: String get() = reactionKind.ifBlank {
        relatedId.split(":").getOrNull(3)?.takeIf { it in setOf("like", "agree", "dislike") } ?: ""
    }

    /** The thread to open: both kinds carry the discussion id. */
    val forumDiscussionId: String get() = if (isForum) relatedId else ""

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("user_id", userId)
        put("kind", kind)
        put("title", title)
        put("body", body)
        put("related_id", relatedId)
        put("is_read", isRead)
    }

    companion object {
        const val KIND_ARTICLE = "article_published"
        const val KIND_COMMENT = "comment_published"
        const val KIND_ADMIN = "admin_message"

        /**
         * The forum's two kinds, written by migration 030's triggers: one row per
         * reader per thread. `related_id` is the discussion — that is what the
         * bell opens, whichever kind it is.
         */
        const val KIND_FORUM_THREAD = "forum_thread"
        const val KIND_FORUM_REPLY = "forum_reply"

        /** The precise kinds (060-062): related_id is "target:subject[:extra]". */
        const val KIND_FORUM_ANSWER = "forum_answer"
        const val KIND_FORUM_REPLY_MINE = "forum_reply_mine"
        const val KIND_FORUM_EDITED = "forum_edited"
        const val KIND_FORUM_REACTION = "forum_reaction"
        const val KIND_ARTICLE_COMMENT = "article_comment"
        const val KIND_ARTICLE_COMMENT_EDITED = "article_comment_edited"

        /** Someone this reader follows published a new article (063). */
        const val KIND_FOLLOWED_ARTICLE = "followed_article"

        /** A reader started following this one (077); target is the follower. */
        const val KIND_NEW_FOLLOWER = "new_follower"

        /** This reader's own work went public (072): approval of a discussion,
         *  a song, or a submitted article. `related_id` is the published id. */
        const val KIND_FORUM_PUBLISHED = "forum_published"
        const val KIND_MUSIC_PUBLISHED = "music_published"

        /** The re-engagement sweep's weekly nudges (072). */
        const val KIND_REENGAGE_MUSIC = "reengage_music"
        const val KIND_REENGAGE_FORUM = "reengage_forum"

        fun fromJson(json: JSONObject): UserNotificationRecord = UserNotificationRecord(
            id = json.optString("id", UUID.randomUUID().toString()),
            userId = json.optString("user_id", ""),
            kind = json.optString("kind", ""),
            title = json.optString("title", ""),
            body = json.optString("body", ""),
            relatedId = json.optString("related_id", ""),
            isRead = json.optBoolean("is_read", false),
            createdAt = json.optString("created_at", ""),
            actorId = json.optString("actor_id", ""),
            actorName = json.optString("actor_name", ""),
            targetId = json.optString("target_id", ""),
            subjectId = json.optString("subject_id", ""),
            reactionKind = json.optString("reaction_kind", "")
        )
    }
}

data class AdminMessageRecord(
    val id: String = UUID.randomUUID().toString(),
    val userId: String,
    val sender: String,
    val subject: String = "",
    val body: String,
    val isRead: Boolean = false,
    val createdAt: String = ""
) {
    val isFromUser: Boolean get() = sender.equals("user", ignoreCase = true)
    val isFromAdmin: Boolean get() = sender.equals("admin", ignoreCase = true)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("user_id", userId)
        put("sender", sender)
        put("subject", subject)
        put("body", body)
        put("is_read", isRead)
    }

    companion object {
        fun fromJson(json: JSONObject): AdminMessageRecord = AdminMessageRecord(
            id = json.optString("id", UUID.randomUUID().toString()),
            userId = json.optString("user_id", ""),
            sender = json.optString("sender", "user"),
            subject = json.optString("subject", ""),
            body = json.optString("body", ""),
            isRead = json.optBoolean("is_read", false),
            createdAt = json.optString("created_at", "")
        )
    }
}

data class SubmittedMusicRecord(
    val id: String,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val genre: String = "",
    val thumbnailUrl: String = "",
    /** Artist and album pictures (019), uploaded from the Add Song form. */
    val artistImage: String = "",
    val albumImage: String = "",
    val audioUrl: String = "",
    val createdAt: String = "",
    /** Pending, Published, or Rejected after editorial review. */
    val status: String = "Pending"
) {
    companion object {
        fun fromJson(json: JSONObject): SubmittedMusicRecord = SubmittedMusicRecord(
            id = json.optString("id", UUID.randomUUID().toString()),
            title = json.optString("title", ""),
            artist = json.optString("artist", ""),
            album = json.optString("album", ""),
            genre = json.optString("genre", ""),
            thumbnailUrl = json.optString("thumbnail_url", ""),
            artistImage = json.optString("artist_image", ""),
            albumImage = json.optString("album_image", ""),
            audioUrl = json.optString("audio_url", ""),
            createdAt = json.optString("created_at", ""),
            status = json.optString("status", "Pending")
        )
    }
}

fun shortDateTime(iso: String): String {
    if (iso.isBlank()) return ""
    val parsed = parseIsoMillis(iso) ?: return iso.take(16).replace('T', ' ')
    val fmt = com.ningshingche.app.util.DateFormats.of("d MMM, h:mm a", java.util.Locale.getDefault())
    return fmt.format(parsed)
}

fun parseIsoMillis(iso: String): java.util.Date? {
    val candidates = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd HH:mm:ss"
    )
    val trimmed = iso.trim()
    for (pattern in candidates) {
        val fmt = com.ningshingche.app.util.DateFormats.of(pattern)
        fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
        val value = runCatching { fmt.parse(trimmed) }.getOrNull()
        if (value != null) return value
    }
    val compact = trimmed.take(19).replace(' ', 'T')
    val fallback = com.ningshingche.app.util.DateFormats.of("yyyy-MM-dd'T'HH:mm:ss", utc = true)
    fallback.timeZone = java.util.TimeZone.getTimeZone("UTC")
    return runCatching { fallback.parse(compact) }.getOrNull()
}

fun messageAttachmentUrls(body: String): List<String> {
    if (body.isBlank()) return emptyList()
    val found = Regex("""https?://[^\s)]+""", RegexOption.IGNORE_CASE)
        .findAll(body)
        .map { it.value.trimEnd('.', ',', ';') }
        .distinct()
        .toList()
    return found.filter { url ->
        url.contains("i.ibb.co", true) ||
            url.contains("imgbb", true) ||
            url.endsWith(".jpg", true) ||
            url.endsWith(".jpeg", true) ||
            url.endsWith(".png", true) ||
            url.endsWith(".webp", true) ||
            url.endsWith(".gif", true)
    }
}

object InboxSync {
    fun noticesFromPublished(
        userId: String,
        articles: List<SubmittedBlogRecord>,
        comments: List<CommentRecord>,
        existingKeys: Set<String>
    ): List<UserNotificationRecord> {
        if (userId.isBlank()) return emptyList()
        val out = mutableListOf<UserNotificationRecord>()
        articles.filter {
            it.status.equals("Published", true) || it.status.equals("Approved", true)
        }.forEach { article ->
            val key = "${UserNotificationRecord.KIND_ARTICLE}:${article.id}"
            if (key !in existingKeys) {
                out += UserNotificationRecord(
                    userId = userId,
                    kind = UserNotificationRecord.KIND_ARTICLE,
                    title = "প্রবন্ধ প্রকাশিত হয়েছে",
                    body = article.title,
                    relatedId = article.id
                )
            }
        }
        comments.filter { it.isPublished }.forEach { comment ->
            val key = "${UserNotificationRecord.KIND_COMMENT}:${comment.id}"
            if (key !in existingKeys) {
                out += UserNotificationRecord(
                    userId = userId,
                    kind = UserNotificationRecord.KIND_COMMENT,
                    title = "মন্তব্য প্রকাশিত হয়েছে",
                    body = comment.content.take(160),
                    relatedId = comment.blogId.ifBlank { comment.id }
                )
            }
        }
        return out
    }
}
