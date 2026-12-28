package com.ningshingche.app.notifications

import android.content.Context

/**
 * Seen/unseen for live notices, kept on this device (063+).
 *
 * The server's is_read stays the shared truth across devices, but what the
 * bell lists and badges on this phone is decided here: an id recorded seen
 * never resurfaces as unseen, and the first baseline on a fresh install
 * records everything already waiting as history — so reinstalling the app
 * never rains old notifications back down as unread.
 */
class LiveSeenStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Ids this device has already declared seen. */
    fun seenIds(): Set<String> =
        HashSet(prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet())

    /** True once the first baseline on this install has been recorded. */
    fun isBaselined(): Boolean = prefs.getBoolean(KEY_BASELINED, false)

    fun markSeen(ids: Collection<String>) {
        val clean = ids.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        val merged = seenIds() + clean
        // Bound the memory: a phone needs the recent past, not forever.
        val kept = if (merged.size > MAX_IDS) merged.take(MAX_IDS).toSet() else merged
        prefs.edit().putStringSet(KEY_IDS, kept).apply()
    }

    fun setBaselined() {
        prefs.edit().putBoolean(KEY_BASELINED, true).apply()
    }

    /** Whose seen memory this is, so a returning account keeps it across
     *  restarts while a different account starts clean. */
    fun accountId(): String = prefs.getString(KEY_ACCOUNT, "").orEmpty()

    fun setAccountId(id: String?) {
        prefs.edit().putString(KEY_ACCOUNT, id.orEmpty()).apply()
    }

    /** Another account on this device: nothing of the last one carries over. */
    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "nsc_live_seen"
        const val KEY_IDS = "seen_ids"
        const val KEY_BASELINED = "baselined"
        const val KEY_ACCOUNT = "account_id"
        const val MAX_IDS = 800
    }
}
