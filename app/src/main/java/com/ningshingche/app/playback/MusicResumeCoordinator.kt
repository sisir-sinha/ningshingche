@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.ningshingche.app.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player

/** Records and restores positions on the actual service player, including notification controls. */
internal class MusicResumeCoordinator(context: Context, private val player: Player) {
    private val preferences = context.applicationContext.getSharedPreferences("music_resume_positions_v1", Context.MODE_PRIVATE)
    private val positions = MusicResumePositions(object : MusicPositionStore {
        override fun position(id: String): Long = preferences.getLong(id, 0L)
        override fun save(id: String, positionMs: Long) {
            val edit = preferences.edit()
            if (positionMs <= 0L) edit.remove(id) else edit.putLong(id, positionMs)
            edit.apply()
        }
    })
    private var explicitSeekTarget: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            if (player.isPlaying) saveCurrent()
            handler.postDelayed(this, CHECKPOINT_INTERVAL_MS)
        }
    }
    private val listener = object : Player.Listener {
        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            val oldId = oldPosition.mediaItem?.mediaId
            val newId = newPosition.mediaItem?.mediaId
            // A client can explicitly seek to a nonzero position in another
            // item. That deliberate seek takes precedence over the bookmark.
            explicitSeekTarget = if (reason == Player.DISCONTINUITY_REASON_SEEK &&
                oldId != newId && newPosition.positionMs > 0L) newId else null
            positions.discontinuity(
                oldId, oldPosition.positionMs, newId, newPosition.positionMs,
                automatic = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
            )
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId
            val explicitlySeeked = id != null && explicitSeekTarget == id
            explicitSeekTarget = null
            val saved = positions.transition(id) ?: return
            // Only changing items is restored: repeat-one, a seek within the
            // same song, and a deliberate cross-item seek keep Media3's position.
            if (!explicitlySeeked) player.seekTo(saved)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            // Buffering during a transition is not a user pause. Saving its
            // initial zero could overwrite the destination's saved position.
            if (!isPlaying && (!player.playWhenReady || player.playbackState == Player.STATE_ENDED)) saveCurrent()
        }

        override fun onPlayerError(error: PlaybackException) { saveCurrent() }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) saveCurrent()
        }
    }

    init {
        player.addListener(listener)
        handler.postDelayed(ticker, CHECKPOINT_INTERVAL_MS)
    }

    private fun saveCurrent() {
        positions.saveCurrent(player.currentMediaItem?.mediaId, player.currentPosition,
            ended = player.playbackState == Player.STATE_ENDED)
    }

    fun release() {
        handler.removeCallbacks(ticker)
        saveCurrent()
        player.removeListener(listener)
    }

    private companion object { const val CHECKPOINT_INTERVAL_MS = 5_000L }
}
