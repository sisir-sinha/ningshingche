package com.ningshingche.app.games

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.core.content.edit
import com.ningshingche.app.R

// Game audio: synthesized effects and a looping music bed, all generated
// locally (res/raw) so the app needs no network and no licensed audio files.
// SoundPool keeps effects light and instant; one MediaPlayer loops the music
// only while a game screen is on screen. Muting is stored locally and the
// engine is a process-wide singleton created lazily from the first game.
object GameAudio {

    private var pool: SoundPool? = null
    private var musicPlayer: MediaPlayer? = null
    private val soundIds = HashMap<String, Int>()
    private var appContext: Context? = null
    private var musicStarted = false

    @Volatile
    var soundEnabled: Boolean = true
        private set

    @Volatile
    var musicEnabled: Boolean = true
        private set

    private fun ensure(context: Context) {
        if (pool != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        soundEnabled = prefs.getBoolean(KEY_SOUND, true)
        musicEnabled = prefs.getBoolean(KEY_MUSIC, true)
        pool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        val effects = mapOf(
            "tap" to R.raw.game_tap,
            "select" to R.raw.game_select,
            "flip" to R.raw.game_flip,
            "move" to R.raw.game_move,
            "capture" to R.raw.game_capture,
            "check" to R.raw.game_check,
            "correct" to R.raw.game_correct,
            "wrong" to R.raw.game_wrong,
            "intro" to R.raw.game_intro,
            "complete" to R.raw.game_complete,
            "lose" to R.raw.game_lose
        )
        for ((name, resId) in effects) {
            val id = pool?.load(ctx, resId, 1) ?: 0
            if (id != 0) soundIds[name] = id
        }
    }

    private fun saveFlags() {
        val ctx = appContext ?: return
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_SOUND, soundEnabled)
            putBoolean(KEY_MUSIC, musicEnabled)
        }
    }

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        ensure(context)
        soundEnabled = enabled
        saveFlags()
        if (!enabled) pool?.stop(0)
    }

    fun setMusicEnabled(context: Context, enabled: Boolean) {
        ensure(context)
        musicEnabled = enabled
        saveFlags()
        if (!enabled) stopMusic()
    }

    /** One-shot effect; silently does nothing when muted or unavailable. */
    fun play(context: Context, name: String, rate: Float = 1f) {
        if (!soundEnabled) return
        ensure(context)
        val id = soundIds[name] ?: return
        try {
            pool?.play(id, 0.9f, 0.9f, 1, 0, rate)
        } catch (_: Exception) {
        }
    }

    fun startMusic(context: Context) {
        ensure(context)
        if (!musicEnabled || musicStarted) return
        val ctx = appContext ?: return
        try {
            if (musicPlayer == null) {
                musicPlayer = MediaPlayer.create(ctx, R.raw.game_music)?.apply {
                    isLooping = true
                    setVolume(0.35f, 0.35f)
                }
            }
            musicPlayer?.start()
            musicStarted = true
        } catch (_: Exception) {
        }
    }

    fun stopMusic() {
        try {
            musicPlayer?.pause()
        } catch (_: Exception) {
        }
        musicStarted = false
    }

    /** Releases everything; called when the app's process is finishing. */
    fun release() {
        try {
            musicPlayer?.release()
        } catch (_: Exception) {
        }
        musicPlayer = null
        musicStarted = false
        try {
            pool?.release()
        } catch (_: Exception) {
        }
        pool = null
        soundIds.clear()
        appContext = null
    }

    private const val PREFS = "nsc_game_audio"
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_MUSIC = "music_enabled"
}
