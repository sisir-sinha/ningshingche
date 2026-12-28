package com.ningshingche.app.games

import android.content.Context
import androidx.core.content.edit

// Local-only scoreboard for the mini-games. Scores are keyed by the signed-in
// user's id so two accounts on one phone never share a board, and they never
// leave the device (no server round-trip, by design).
class GameScoreStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun best(userId: String, game: String): Int =
        prefs.getInt(bestKey(userId, game), 0)

    fun plays(userId: String, game: String): Int =
        prefs.getInt(playsKey(userId, game), 0)

    fun totalScore(userId: String, game: String): Int =
        prefs.getInt(totalKey(userId, game), 0)

    /** Records one finished game; returns the new best for that game. */
    fun record(userId: String, game: String, score: Int): Int {
        val newBest = maxOf(best(userId, game), score)
        prefs.edit {
            putInt(bestKey(userId, game), newBest)
            putInt(playsKey(userId, game), plays(userId, game) + 1)
            putInt(totalKey(userId, game), totalScore(userId, game) + score)
        }
        return newBest
    }

    fun clearUser(userId: String) {
        val prefix = "u_${userId.replace(Regex("[^A-Za-z0-9_-]"), "_")}_"
        prefs.edit {
            val keys = prefs.all.keys.filter { it.startsWith(prefix) }
            for (key in keys) remove(key)
        }
    }

    private fun bestKey(userId: String, game: String) = "u_${safe(userId)}_${game}_best"
    private fun playsKey(userId: String, game: String) = "u_${safe(userId)}_${game}_plays"
    private fun totalKey(userId: String, game: String) = "u_${safe(userId)}_${game}_total"

    private fun safe(userId: String): String =
        userId.ifBlank { "guest" }.replace(Regex("[^A-Za-z0-9_-]"), "_")

    companion object {
        const val PREFS = "nsc_game_scores"
        const val GAME_WORD = "word"
        const val GAME_PUZZLE = "puzzle"
        const val GAME_CHESS = "chess"
        const val GAME_MEMORY = "memory"
        const val GAME_NUMBERS = "numbers"
        const val GAME_QUIZ = "quiz"
    }
}
