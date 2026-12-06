package com.ningshingche.app.playback

/** Local-only playback positions, keyed by the public song ID. */
internal interface MusicPositionStore {
    fun position(id: String): Long
    fun save(id: String, positionMs: Long)
}

/**
 * Pure transition rules shared by all entry points to the media session.
 * The service owns this rather than the Compose screen so notification and
 * headset skips are included too.
 */
internal class MusicResumePositions(private val store: MusicPositionStore) {
    private var currentId: String? = null
    private var completedId: String? = null

    fun discontinuity(oldId: String?, oldPositionMs: Long, newId: String?, newPositionMs: Long, automatic: Boolean) {
        val id = oldId?.takeIf { it.isNotBlank() } ?: return
        when {
            automatic -> {
                store.save(id, 0L) // Finished, including repeat-one.
                completedId = null
            }
            id != newId -> {
                // An ended player may report its final position again while its
                // playlist is replaced; do not resurrect a completed bookmark.
                store.save(id, if (completedId == id) 0L else oldPositionMs.coerceAtLeast(0L))
                if (completedId == id) completedId = null
            }
            else -> {
                completedId = null
                store.save(id, newPositionMs.coerceAtLeast(0L)) // Seek in the same song.
            }
        }
    }

    /** Return a saved position only when entering a different song. */
    fun transition(id: String?): Long? {
        val next = id?.takeIf { it.isNotBlank() }
        if (next == currentId) return null
        currentId = next
        return next?.let { store.position(it).coerceAtLeast(0L) }?.takeIf { it > 0L }
    }

    fun saveCurrent(id: String?, positionMs: Long, ended: Boolean) {
        val current = id?.takeIf { it.isNotBlank() } ?: return
        completedId = if (ended) current else null
        store.save(current, if (ended) 0L else positionMs.coerceAtLeast(0L))
    }
}
