package com.ningshingche.app.playback

import org.junit.Assert.*
import org.junit.Test

class MusicResumePositionsTest {
    private class MemoryStore : MusicPositionStore {
        private val saved = mutableMapOf<String, Long>()
        override fun position(id: String) = saved[id] ?: 0L
        override fun save(id: String, positionMs: Long) { saved[id] = positionMs }
    }

    @Test fun `switching songs saves old position and restores each independently`() {
        val store = MemoryStore()
        val tracker = MusicResumePositions(store)
        assertNull(tracker.transition("a"))
        tracker.discontinuity("a", 31_000, "b", 0, automatic = false)
        assertNull(tracker.transition("b"))
        tracker.discontinuity("b", 12_000, "a", 0, automatic = false)
        assertEquals(31_000L, tracker.transition("a"))
        assertEquals(12_000L, store.position("b"))
        tracker.discontinuity("a", 31_000, "b", 0, automatic = false)
        assertEquals(12_000L, tracker.transition("b"))
    }

    @Test fun `checkpoints survive a new tracker and a seek within a song is not overridden`() {
        val store = MemoryStore()
        val first = MusicResumePositions(store)
        first.transition("song")
        first.saveCurrent("song", 42_000, ended = false)
        val afterRestart = MusicResumePositions(store)
        assertEquals(42_000L, afterRestart.transition("song"))
        afterRestart.discontinuity("song", 42_000, "song", 7_000, automatic = false)
        assertNull(afterRestart.transition("song"))
        assertEquals(7_000L, store.position("song"))
    }

    @Test fun `natural end and repeat clear bookmarks instead of resuming at the end`() {
        val store = MemoryStore()
        val tracker = MusicResumePositions(store)
        tracker.transition("a")
        tracker.saveCurrent("a", 50_000, ended = false)
        tracker.discontinuity("a", 60_000, "b", 0, automatic = true)
        assertEquals(0L, store.position("a"))
        tracker.transition("b")
        tracker.saveCurrent("b", 60_000, ended = true)
        // Replacing a finished playlist reports the old final position once more.
        tracker.discontinuity("b", 60_000, "a", 0, automatic = false)
        assertEquals(0L, store.position("b"))
        assertNull(tracker.transition("a"))
        tracker.discontinuity("a", 60_000, "a", 0, automatic = true)
        assertEquals(0L, store.position("a"))
        assertNull(tracker.transition("a"))
    }

    @Test fun `blank ids and negative positions are never persisted`() {
        val store = MemoryStore()
        val tracker = MusicResumePositions(store)
        tracker.saveCurrent("", 99_000, ended = false)
        tracker.discontinuity(null, 500, "a", 0, automatic = false)
        assertEquals(0L, store.position(""))
        tracker.saveCurrent("a", -1, ended = false)
        assertEquals(0L, store.position("a"))
    }
}
