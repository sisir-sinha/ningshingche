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

/**
 * One follower of the signed-in reader, as the `my_followers` RPC (077)
 * hands it to the dashboard's follower list: who they are and when the
 * follow began. The name falls back to blank when a profile carries
 * neither a composed name nor the legacy one; the UI shows a generic
 * reader word then.
 */
data class FollowerRecord(
    val followerId: String,
    val fullName: String = "",
    val avatarUrl: String = "",
    val designation: String = "",
    val followedAt: String = ""
) {
    companion object {
        fun fromJson(json: JSONObject): FollowerRecord? {
            val id = json.optString("follower_id")
            if (id.isBlank()) return null
            return FollowerRecord(
                followerId = id,
                fullName = json.optString("full_name"),
                avatarUrl = json.optString("avatar_url"),
                designation = json.optString("designation"),
                followedAt = json.optString("followed_at")
            )
        }
    }
}
