package com.ningshingche.app.games

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * The last good live copy of the two game datasets (075), kept on the
 * device as JSON so a game opens instantly and offline. The screens
 * paint from it (or from the shipped CSV assets on a first install),
 * then refresh from Supabase and write the fresh copy back here; a
 * failed or empty refresh never evicts the copy already held.
 *
 * Validation mirrors the CSV parsers: level/difficulty 1..3, a word
 * with no spaces, four distinct non-empty quiz options, answer 0..3,
 * repeated ids skipped. Corrupt cache text reads as "no cache".
 */
object GameDatasetStore {

    private const val PREFS = "game_datasets_v1"
    private const val KEY_WORDS = "word_tangle_words_json"
    private const val KEY_QUIZ = "manipuri_quiz_json"

    fun loadWords(context: Context): List<WordEntry>? {
        val text = prefs(context).getString(KEY_WORDS, null) ?: return null
        return try {
            val array = JSONArray(text)
            val out = ArrayList<WordEntry>()
            val usedIds = HashSet<Int>()
            for (i in 0 until array.length()) {
                val row = array.getJSONObject(i)
                val id = row.optInt("id", Int.MIN_VALUE)
                val level = row.optInt("level", 0)
                val word = row.optString("word", "").trim()
                val hint = row.optString("hint", "").trim()
                val category = row.optString("category", "").trim()
                if (level !in 1..3 || word.isEmpty() || hint.isEmpty() || category.isEmpty()) continue
                if (' ' in word || !usedIds.add(id)) continue
                out += WordEntry(id, word, hint, category, level)
            }
            out.ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    fun saveWords(context: Context, words: List<WordEntry>) {
        if (words.isEmpty()) return
        val array = JSONArray()
        for (w in words) {
            array.put(
                JSONObject()
                    .put("id", w.id)
                    .put("word", w.word)
                    .put("hint", w.hint)
                    .put("category", w.category)
                    .put("level", w.level)
            )
        }
        prefs(context).edit().putString(KEY_WORDS, array.toString()).apply()
    }

    fun loadQuiz(context: Context): List<ManipuriQuestion>? {
        val text = prefs(context).getString(KEY_QUIZ, null) ?: return null
        return try {
            val array = JSONArray(text)
            val out = ArrayList<ManipuriQuestion>()
            val usedIds = HashSet<Int>()
            for (i in 0 until array.length()) {
                val row = array.getJSONObject(i)
                val id = row.optInt("id", Int.MIN_VALUE)
                val answer = row.optInt("answer_index", -1)
                val difficulty = row.optInt("difficulty", 0)
                val category = row.optString("category", "").trim()
                val question = row.optString("question", "").trim()
                val rawOptions = row.optJSONArray("options") ?: continue
                if (rawOptions.length() != 4) continue
                val options = (0 until 4).map { rawOptions.optString(it, "").trim() }
                if (difficulty !in 1..3 || answer !in 0..3) continue
                if (category.isEmpty() || question.isEmpty()) continue
                if (options.any { it.isEmpty() } || options.distinct().size != options.size) continue
                if (!usedIds.add(id)) continue
                out += ManipuriQuestion(id, category, question, options, answer, difficulty)
            }
            out.ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    fun saveQuiz(context: Context, questions: List<ManipuriQuestion>) {
        if (questions.isEmpty()) return
        val array = JSONArray()
        for (q in questions) {
            val options = JSONArray()
            q.options.forEach { options.put(it) }
            array.put(
                JSONObject()
                    .put("id", q.id)
                    .put("category", q.category)
                    .put("question", q.question)
                    .put("options", options)
                    .put("answer_index", q.answerIndex)
                    .put("difficulty", q.difficulty)
            )
        }
        prefs(context).edit().putString(KEY_QUIZ, array.toString()).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
