package com.ningshingche.app.games

import kotlin.random.Random

data class ManipuriQuestion(
    val id: Int,
    val category: String,
    val question: String,
    val options: List<String>,
    val answerIndex: Int
)

/**
 * মণিপুরী কুইজ: the question bank lives in
 * `assets/games/manipuri_quiz.csv` (id, category, question, option1..4,
 * answer_index, source) so the owner can review, resubmit and extend it
 * without touching code. Fields never contain commas by construction,
 * so the parser stays a plain split.
 *
 * Dealing is the owner's rule: 10 fresh questions per game, and a new
 * game never repeats a question already seen until the whole bank has
 * been dealt — only then does the seen-set reset and old questions
 * cycle back in. The seen-set is persisted per user by the screen.
 */
object ManipuriQuiz {

    const val QUESTIONS_PER_GAME = 10

    fun parseCsv(text: String): List<ManipuriQuestion> {
        val out = ArrayList<ManipuriQuestion>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("id,")) continue
            val fields = line.split(",")
            if (fields.size != 9) continue
            val id = fields[0].trim().toIntOrNull() ?: continue
            val answer = fields[7].trim().toIntOrNull() ?: continue
            val options = listOf(
                fields[3].trim(), fields[4].trim(), fields[5].trim(), fields[6].trim()
            )
            if (answer !in 0..3) continue
            if (options.any { it.isEmpty() } || options.distinct().size != options.size) continue
            out += ManipuriQuestion(
                id = id,
                category = fields[1].trim(),
                question = fields[2].trim(),
                options = options,
                answerIndex = answer
            )
        }
        return out
    }

    /**
     * Deals one game from [bank] avoiding [seenIds] while unseen
     * questions remain. Returns the dealt questions and the new
     * seen-set to persist. When the bank runs out mid-deal, the
     * seen-set resets to just this round's picks so the next game
     * cycles through the whole bank again without immediate repeats.
     */
    fun deal(
        bank: List<ManipuriQuestion>,
        seenIds: Set<Int>,
        count: Int = QUESTIONS_PER_GAME,
        random: Random = Random.Default
    ): Pair<List<ManipuriQuestion>, Set<Int>> {
        if (bank.isEmpty()) return emptyList<ManipuriQuestion>() to seenIds
        val take = minOf(count, bank.size)
        val remaining = bank.filter { it.id !in seenIds }.shuffled(random)
        val picked = ArrayList<ManipuriQuestion>()
        picked += remaining.take(take)
        if (picked.size < take) {
            val pickedIds = picked.map { it.id }.toSet()
            val fresh = bank.filter { it.id !in pickedIds }.shuffled(random)
            picked += fresh.take(take - picked.size)
            return picked to picked.map { it.id }.toSet()
        }
        return picked to (seenIds + picked.map { it.id })
    }

    /** Shuffles a question's options, returning them with the new correct index. */
    fun shuffledOptions(
        question: ManipuriQuestion,
        random: Random = Random.Default
    ): Pair<List<String>, Int> {
        val correctText = question.options[question.answerIndex]
        val options = question.options.shuffled(random)
        return options to options.indexOf(correctText)
    }
}
