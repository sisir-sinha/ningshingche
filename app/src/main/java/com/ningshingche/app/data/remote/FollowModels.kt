package com.ningshingche.app.data.remote

import org.json.JSONObject

/**
 * One row of `user_follows` (063) from this reader's side: who they follow.
 * The target is either an app account ([TYPE_USER]) or an editorial author
 * ([TYPE_AUTHOR]); the follower is always the signed-in reader, so the row
 * the app needs is just the pair.
 */
data class UserFollowRecord(
    val targetType: String,
    val targetId: String
) {
    companion object {
        const val TYPE_USER = "user"
        const val TYPE_AUTHOR = "author"

        fun fromJson(json: JSONObject): UserFollowRecord? {
            val targetId = json.optString("target_id")
            if (targetId.isBlank()) return null
            return UserFollowRecord(
                targetType = json.optString("target_type"),
                targetId = targetId
            )
        }
    }
}
