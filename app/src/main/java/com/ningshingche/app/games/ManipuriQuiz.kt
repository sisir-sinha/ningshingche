package com.ningshingche.app.games

import kotlin.random.Random

data class ManipuriQuestion(
    val id: Int,
    val category: String,
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    /** 1 easy, 2 medium, 3 hard — see DIFF_* below. */
    val difficulty: Int = 2
)

/**
 * মণিপুরী কুইজ: the question bank lives in
 * `assets/games/manipuri_quiz.csv` (id, category, question, option1..4,
 * answer_index, source, difficulty) so the owner can review, resubmit and extend it
 * without touching code. Fields never contain commas by construction,
 * so the parser stays a plain split.
 *
 * Dealing is the owner's rule: 10 fresh questions per game, and a new
 * game never repeats a question already seen until the whole bank has
 * been dealt — only then does the seen-set reset and old questions
 * cycle back in. The seen-set is persisted per user by the screen.
 * Questions also carry a difficulty (1 easy, 2 medium, 3 hard, from
 * the CSV's last column); dealing filters to one tier when asked, and
 * exhausting a tier resets only that tier's seen questions.
 */
object ManipuriQuiz {

    const val QUESTIONS_PER_GAME = 10

    const val DIFF_EASY = 1
    const val DIFF_MEDIUM = 2
    const val DIFF_HARD = 3

    fun parseCsv(text: String): List<ManipuriQuestion> {
        val out = ArrayList<ManipuriQuestion>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("id,")) continue
            val fields = line.split(",")
            if (fields.size != 10) continue
            val id = fields[0].trim().toIntOrNull() ?: continue
            val answer = fields[7].trim().toIntOrNull() ?: continue
            val difficulty = fields[9].trim().toIntOrNull() ?: continue
            if (difficulty !in 1..3) continue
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
                answerIndex = answer,
                difficulty = difficulty
            )
        }
        return out
    }

    /**
     * Deals one game from [bank] avoiding [seenIds] while unseen
     * questions remain. [difficulty] limits the deal to one tier
     * (1 easy, 2 medium, 3 hard; 0 deals from the whole bank).
     * Returns the dealt questions and the new seen-set to persist.
     * When the pool runs out mid-deal, its seen questions reset to
     * just this round's picks so the next game cycles through the
     * pool again without immediate repeats, while other tiers keep
     * their seen memory untouched.
     */
    fun deal(
        bank: List<ManipuriQuestion>,
        seenIds: Set<Int>,
        count: Int = QUESTIONS_PER_GAME,
        difficulty: Int = 0,
        random: Random = Random.Default
    ): Pair<List<ManipuriQuestion>, Set<Int>> {
        val pool = if (difficulty in 1..3) bank.filter { it.difficulty == difficulty } else bank
        if (pool.isEmpty()) return emptyList<ManipuriQuestion>() to seenIds
        val take = minOf(count, pool.size)
        val remaining = pool.filter { it.id !in seenIds }.shuffled(random)
        val picked = ArrayList<ManipuriQuestion>()
        picked += remaining.take(take)
        if (picked.size < take) {
            val pickedIds = picked.map { it.id }.toSet()
            val fresh = pool.filter { it.id !in pickedIds }.shuffled(random)
            picked += fresh.take(take - picked.size)
            // Reset only this pool's seen questions (the whole bank when
            // no tier was asked for); other tiers keep their memory.
            val poolIds = pool.map { it.id }.toSet()
            return picked to ((seenIds - poolIds) + picked.map { it.id }.toSet())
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
