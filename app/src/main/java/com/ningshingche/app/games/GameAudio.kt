package com.ningshingche.app.games

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.core.content.edit
import com.ningshingche.app.R

// Game audio: synthesized effects and looping music beds, all generated
// locally (res/raw) so the app needs no network and no licensed audio files.
// SoundPool keeps effects light and instant; one MediaPlayer loops the music
// only while a game screen is on screen — paused when the app leaves
// the foreground and resumed when it returns (see pauseMusic) — and
// each game has its own track (see MUSIC_TRACKS) so the bed changes
// with the game being played. Muting
// is stored locally and the engine is a process-wide singleton created
// lazily from the first game.
object GameAudio {

    private var pool: SoundPool? = null
    private var musicPlayer: MediaPlayer? = null
    private val soundIds = HashMap<String, Int>()
    private var appContext: Context? = null
    private var musicStarted = false
    private var musicPaused = false
    private var currentTrackKey: String? = null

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
            "error" to R.raw.game_wrong,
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

    /** Starts [game]'s own looping track (the shared bed when [game] is
     * null or unknown). Switching games swaps the player to that game's
     * track; re-entering the same game resumes its track. */
    fun startMusic(context: Context, game: String? = null) {
        ensure(context)
        if (!musicEnabled) return
        val trackKey = game ?: "default"
        if (musicStarted && currentTrackKey == trackKey) {
            // Already this game's bed — but if the app backgrounded and
            // paused it, being asked again must actually play it.
            if (musicPaused) {
                try {
                    musicPlayer?.start()
                    musicPaused = false
                } catch (_: Exception) {
                }
            }
            return
        }
        val ctx = appContext ?: return
        try {
            if (musicPlayer == null || currentTrackKey != trackKey) {
                musicPlayer?.release()
                val resId = MUSIC_TRACKS[game] ?: R.raw.game_music
                musicPlayer = MediaPlayer.create(ctx, resId)?.apply {
                    isLooping = true
                    setVolume(0.35f, 0.35f)
                }
                currentTrackKey = trackKey
            }
            musicPlayer?.start()
            musicStarted = true
            musicPaused = false
        } catch (_: Exception) {
        }
    }

    fun stopMusic() {
        try {
            musicPlayer?.pause()
        } catch (_: Exception) {
        }
        musicStarted = false
        musicPaused = false
    }

    /** Pauses the music bed because the app is no longer active (the
     *  activity paused: home button, app switcher, screen lock). Only a
     *  bed that was actually playing is marked, so [resumeMusic] never
     *  wakes music the player had already stopped. */
    fun pauseMusic() {
        if (!musicStarted || musicPaused) return
        try {
            if (musicPlayer?.isPlaying == true) {
                musicPlayer?.pause()
                musicPaused = true
            }
        } catch (_: Exception) {
        }
    }

    /** Resumes a bed [pauseMusic] paused, once the app is active again
     *  and a game screen still wants it ([musicStarted]). */
    fun resumeMusic() {
        if (!musicEnabled || !musicStarted || !musicPaused) return
        try {
            musicPlayer?.start()
            musicPaused = false
        } catch (_: Exception) {
        }
    }

    /** Releases everything; called when the app's process is finishing. */
    fun release() {
        try {
            musicPlayer?.release()
        } catch (_: Exception) {
        }
        musicPlayer = null
        musicStarted = false
        musicPaused = false
        currentTrackKey = null
        try {
            pool?.release()
        } catch (_: Exception) {
        }
        pool = null
        soundIds.clear()
        appContext = null
    }

    private val MUSIC_TRACKS = mapOf(
        GameScoreStore.GAME_WORD to R.raw.game_music_word,
        GameScoreStore.GAME_PUZZLE to R.raw.game_music_puzzle,
        GameScoreStore.GAME_CHESS to R.raw.game_music_chess,
        GameScoreStore.GAME_MEMORY to R.raw.game_music_memory,
        GameScoreStore.GAME_NUMBERS to R.raw.game_music_numbers,
        GameScoreStore.GAME_QUIZ to R.raw.game_music_quiz
    )

    private const val PREFS = "nsc_game_audio"
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_MUSIC = "music_enabled"
}
