package com.ningshingche.app.ui.reader

import com.ningshingche.app.data.portal.MusicTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MusicShuffleTest {

    private fun track(id: String) = MusicTrack(
        id = id,
        title = "Song $id",
        artist = "Singer",
        album = "",
        genre = "",
        description = "",
        thumbnailUrl = "",
        audioUrl = "https://example.com/$id.mp3",
        durationSeconds = 180,
        fileSizeMb = 1.0
    )

    private val tracks = (0 until 20).map { track("track-$it") }

    @Test fun `the same seed shuffles to the same order every time`() {
        assertEquals(
            shuffleMusicTracks(tracks, "seed-one").map { it.id },
            shuffleMusicTracks(tracks, "seed-one").map { it.id }
        )
    }

    @Test fun `a new seed - a reload - shuffles to a new order of the same songs`() {
        val first = shuffleMusicTracks(tracks, "11111111-1111-1111-1111-111111111111")
        val second = shuffleMusicTracks(tracks, "22222222-2222-2222-2222-222222222222")
        assertEquals(tracks.map { it.id }.toSet(), first.map { it.id }.toSet())
        assertEquals(first.size, second.size)
        assertNotEquals(first.map { it.id }, second.map { it.id })
    }

    @Test fun `empty and single-song lists are untouched`() {
        assertEquals(emptyList<MusicTrack>(), shuffleMusicTracks(emptyList(), "seed"))
        assertEquals(listOf("only"), shuffleMusicTracks(listOf(track("only")), "seed").map { it.id })
    }
}
