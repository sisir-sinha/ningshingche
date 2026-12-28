package com.ningshingche.app.games

import kotlin.random.Random

/**
 * শব্দজট — the Bengali word tangle. A word's letter-clusters are shuffled
 * onto tiles; the player taps them back into order to rebuild the word
 * from its hint.
 *
 * Bengali cannot be split per Char: vowel signs, the virama (্) and marks
 * like ং/ঁ belong to the cluster before them, and a virama joins the next
 * consonant into the same cluster (ক্ষ, দ্যা…). [clustersOf] walks the
 * string keeping each base with its marks — and, after a virama, the
 * joined consonant and ITS marks — so every tile is one pronounceable
 * unit that renders correctly on its own. Pure Kotlin, no Android types,
 * so the bank and the splitter are testable off-device.
 *
 * The word bank lives in `assets/games/word_bank.csv` (id, word, hint,
 * category, level) so the owner can review and extend it without
 * touching code; level is the cluster band — 1 easy (3 clusters),
 * 2 medium (4), 3 hard (5–6). Bank words are content, not interface
 * copy: like the magazine's own content data they are listed in the
 * inventory as content and left out of the language templates (see
 * CONTENT_FILES in i18n/wrap_i18n.py); only the small fallback bank
 * below is written in code, in case the asset cannot be read.
 */
data class WordEntry(
    val id: Int,
    val word: String,
    val hint: String,
    val category: String,
    /** 1 easy (3 clusters), 2 medium (4), 3 hard (5–6). */
    val level: Int
)

object WordLogic {

    /** Mini-bank dealt only when the shipped CSV cannot be read, so the
     *  game never opens on an empty board. */
    val FALLBACK_WORDS: List<WordEntry> = listOf(
        WordEntry(1, "পাহাড়", "মেঘ ছুঁয়ে আকাশের দিকে ওঠে", "প্রকৃতি", 1),
        WordEntry(2, "বাগান", "ফুল আর গাছের জায়গা", "প্রকৃতি", 1),
        WordEntry(3, "কবিতা", "ছন্দে লেখা মনের কথা", "সাহিত্য", 1),
        WordEntry(4, "বিদ্যালয়", "যেখানে পড়াশোনা হয়", "শিক্ষা", 2),
        WordEntry(5, "বাংলাদেশ", "আমাদের প্রিয় মাতৃভূমি", "দেশ", 2),
        WordEntry(6, "আনারস", "কাঁটাযুক্ত মিষ্টি ফল", "ফল", 2),
        WordEntry(7, "হাসপাতাল", "অসুখ হলে যেখানে চিকিৎসা হয়", "চিকিৎসা", 3),
        WordEntry(8, "বিশ্ববিদ্যালয়", "উচ্চশিক্ষার বড় প্রতিষ্ঠান", "শিক্ষা", 3),
        WordEntry(9, "কমলালেবু", "খোসা ছাড়ালে কোয়া মিষ্টি টক", "ফল", 3)
    )

    fun wordsForLevel(bank: List<WordEntry>, level: Int): List<WordEntry> =
        bank.filter { it.level == level }

    /**
     * Parses `assets/games/word_bank.csv` (id, word, hint, category,
     * level). Fields never contain commas by construction, so the
     * parser stays a plain split; malformed rows (wrong field count,
     * bad numbers, blank word/hint/category, a level outside 1..3, a
     * repeated id) are skipped rather than dealt.
     */
    fun parseCsv(text: String): List<WordEntry> {
        val out = ArrayList<WordEntry>()
        val usedIds = HashSet<Int>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("id,")) continue
            val fields = line.split(",")
            if (fields.size != 5) continue
            val id = fields[0].trim().toIntOrNull() ?: continue
            val level = fields[4].trim().toIntOrNull() ?: continue
            val word = fields[1].trim()
            val hint = fields[2].trim()
            val category = fields[3].trim()
            if (level !in 1..3 || word.isEmpty() || hint.isEmpty() || category.isEmpty()) continue
            if (' ' in word || !usedIds.add(id)) continue
            out += WordEntry(id = id, word = word, hint = hint, category = category, level = level)
        }
        return out
    }

    /**
     * Deals the next word of [level] without repeating: words not yet
     * in [seenIds] (the level's dealt set, persisted per user by the
     * screen) are dealt first, and only once the whole level has been
     * seen does the set reset to just the new pick — so a level cycles
     * through its full bank before any word comes back. Falls back to
     * the whole bank when a level has no words of its own.
     */
    fun nextWord(
        bank: List<WordEntry>,
        seenIds: Set<Int>,
        level: Int,
        random: Random = Random.Default
    ): Pair<WordEntry, Set<Int>> {
        val pool = bank.filter { it.level == level }.ifEmpty { bank }
        require(pool.isNotEmpty()) { "word bank is empty" }
        val unseen = pool.filter { it.id !in seenIds }
        return if (unseen.isNotEmpty()) {
            val pick = unseen.random(random)
            pick to (seenIds + pick.id)
        } else {
            val pick = pool.random(random)
            pick to setOf(pick.id)
        }
    }

    /**
     * The word as letter-clusters: a base char carries its combining
     * marks, and a virama pulls the next consonant (and its marks) into
     * the same cluster. Joining the result always gives the word back.
     */
    fun clustersOf(word: String): List<String> {
        val clusters = mutableListOf<String>()
        var i = 0
        while (i < word.length) {
            val cluster = StringBuilder()
            cluster.append(word[i])
            i++
            while (i < word.length) {
                val c = word[i]
                if (!isClusterMark(c)) break
                cluster.append(c)
                i++
                // ি etc. come after their consonant; a virama instead joins
                // the NEXT consonant, whose own marks are then absorbed by
                // the loop continuing.
                if (c == VIRAMA && i < word.length) {
                    cluster.append(word[i])
                    i++
                }
            }
            clusters.add(cluster.toString())
        }
        return clusters
    }

    private const val VIRAMA = '\u09CD'

    private fun isClusterMark(c: Char): Boolean {
        if (c == '\u200D' || c == '\u200C') return true
        val type = Character.getType(c)
        return type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt()
    }

    /**
     * The word's clusters shuffled onto tiles — never handed out already
     * spelled, so the player always has a tangle to undo.
     */
    fun shuffledClusters(entry: WordEntry, random: Random = Random.Default): List<String> {
        val clusters = clustersOf(entry.word)
        if (clusters.size < 2) return clusters
        repeat(24) {
            val shuffled = clusters.shuffled(random)
            if (shuffled != clusters) return shuffled
        }
        return clusters.drop(1) + clusters.first()
    }

    /** True when the placed tiles read as the word. */
    fun isCorrect(entry: WordEntry, placed: List<String>): Boolean =
        placed.joinToString("") == entry.word
}
