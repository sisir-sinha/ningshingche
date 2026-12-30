package com.ningshingche.app.notifications

import com.ningshingche.app.data.remote.UserNotificationRecord
import com.ningshingche.app.ui.i18n.tNow

/**
 * The words a live notice carries on this device, in the reader's language.
 * The database stamps Bengali titles for the web dashboard; the phone
 * rebuilds the sentence from the kind and who acted, and keeps the stamp
 * only when neither is known.
 */
fun liveNotificationText(record: UserNotificationRecord): String {
    val name = record.actorName
    return when (record.kind) {
        UserNotificationRecord.KIND_FORUM_ANSWER ->
            if (name.isNotBlank()) tNow("{1} আপনার আলোচনায় উত্তর দিয়েছেন", name)
            else tNow("আপনার আলোচনায় নতুন উত্তর এসেছে")
        UserNotificationRecord.KIND_FORUM_REPLY_MINE ->
            if (name.isNotBlank()) tNow("{1} আপনার উত্তরে জবাব দিয়েছেন", name)
            else tNow("আপনার উত্তরে নতুন জবাব এসেছে")
        UserNotificationRecord.KIND_FORUM_EDITED ->
            if (name.isNotBlank()) tNow("{1} একটি উত্তর সম্পাদনা করেছেন", name)
            else tNow("একটি উত্তর সম্পাদনা করা হয়েছে")
        UserNotificationRecord.KIND_FORUM_REACTION -> {
            val word = when (record.liveReactionKind) {
                "like" -> tNow("পছন্দ")
                "agree" -> tNow("একমত")
                "dislike" -> tNow("অপছন্দ")
                else -> ""
            }
            when {
                name.isNotBlank() && word.isNotBlank() ->
                    tNow("{1} আপনার উত্তরে {2} প্রতিক্রিয়া দিয়েছেন", name, word)
                name.isNotBlank() -> tNow("{1} আপনার উত্তরে প্রতিক্রিয়া দিয়েছেন", name)
                word.isNotBlank() -> tNow("আপনার উত্তরে {1} প্রতিক্রিয়া এসেছে", word)
                else -> tNow("আপনার উত্তরে নতুন প্রতিক্রিয়া এসেছে")
            }
        }
        UserNotificationRecord.KIND_ARTICLE_COMMENT ->
            if (name.isNotBlank()) tNow("{1} আপনার প্রবন্ধে মন্তব্য করেছেন", name)
            else tNow("আপনার প্রবন্ধে নতুন মন্তব্য এসেছে")
        UserNotificationRecord.KIND_FOLLOWED_ARTICLE ->
            if (name.isNotBlank()) tNow("{1} একটি নতুন প্রবন্ধ প্রকাশ করেছেন", name)
            else tNow("অনুসরণ করা লেখকের নতুন প্রবন্ধ এসেছে")
        UserNotificationRecord.KIND_NEW_FOLLOWER ->
            if (name.isNotBlank()) tNow("{1} আপনাকে অনুসরণ করতে শুরু করেছেন", name)
            else tNow("একজন নতুন পাঠক আপনাকে অনুসরণ করতে শুরু করেছেন")
        UserNotificationRecord.KIND_ARTICLE_COMMENT_EDITED ->
            if (name.isNotBlank()) tNow("{1} একটি মন্তব্য সম্পাদনা করেছেন", name)
            else tNow("একটি মন্তব্য সম্পাদনা করা হয়েছে")
        UserNotificationRecord.KIND_FORUM_PUBLISHED ->
            if (record.body.isNotBlank()) tNow("আপনার আলোচনা প্রকাশিত হয়েছে: {1}", record.body)
            else tNow("আপনার আলোচনা প্রকাশিত হয়েছে")
        UserNotificationRecord.KIND_MUSIC_PUBLISHED ->
            if (record.body.isNotBlank()) tNow("আপনার গান প্রকাশিত হয়েছে: {1}", record.body)
            else tNow("আপনার গান প্রকাশিত হয়েছে")
        UserNotificationRecord.KIND_ARTICLE ->
            if (record.body.isNotBlank()) tNow("আপনার প্রবন্ধ প্রকাশিত হয়েছে: {1}", record.body)
            else tNow("আপনার প্রবন্ধ প্রকাশিত হয়েছে")
        UserNotificationRecord.KIND_REENGAGE_MUSIC ->
            tNow("কিছুদিন সঙ্গীত শোনা হয়নি — নতুন প্রকাশিত গান অপেক্ষা করছে")
        UserNotificationRecord.KIND_REENGAGE_FORUM ->
            tNow("কিছুদিন ফোরামে আসা হয়নি — আলোচনায় নতুন কিছু এসেছে")
        else -> record.title.ifBlank { record.body }
    }
}
