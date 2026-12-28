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
 * The word bank is content, not interface copy: like the magazine's own
 * content data it is listed in the inventory as content and left out of
 * the language templates (see CONTENT_FILES in i18n/wrap_i18n.py).
 */
data class WordEntry(
    val word: String,
    val hint: String,
    val category: String,
    /** 1 easy (3 clusters), 2 medium (4), 3 hard (5–6). */
    val level: Int
)

object WordLogic {

    val WORDS: List<WordEntry> = listOf(
        // Level 1 — three clusters.
        WordEntry("পাহাড়", "মেঘ ছুঁয়ে আকাশের দিকে ওঠে", "প্রকৃতি", 1),
        WordEntry("বাগান", "ফুল আর গাছের জায়গা", "প্রকৃতি", 1),
        WordEntry("সকাল", "সূর্য ওঠার সময়", "সময়", 1),
        WordEntry("বিকেল", "সূর্য ঢলার সময়", "সময়", 1),
        WordEntry("কবিতা", "ছন্দে লেখা মনের কথা", "সাহিত্য", 1),
        WordEntry("কচ্ছপ", "ধীরে চলে, পিঠে শক্ত খোলস", "প্রাণী", 1),
        // Level 2 — four clusters.
        WordEntry("বিদ্যালয়", "যেখানে পড়াশোনা হয়", "শিক্ষা", 2),
        WordEntry("বাংলাদেশ", "আমাদের প্রিয় মাতৃভূমি", "দেশ", 2),
        WordEntry("রান্নাঘর", "যেখানে খাবার রাঁধা হয়", "ঘর", 2),
        WordEntry("প্রজাপতি", "রঙিন পাখা মেলে ওড়ে", "প্রাণী", 2),
        WordEntry("আনারস", "কাঁটাযুক্ত মিষ্টি ফল", "ফল", 2),
        WordEntry("সূর্যোদয়", "ভোরে সূর্যের ওঠা", "প্রকৃতি", 2),
        // Level 3 — five and six clusters.
        WordEntry("হাসপাতাল", "অসুখ হলে যেখানে চিকিৎসা হয়", "চিকিৎসা", 3),
        WordEntry("বিশ্ববিদ্যালয়", "উচ্চশিক্ষার বড় প্রতিষ্ঠান", "শিক্ষা", 3),
        WordEntry("মহাবিদ্যালয়", "স্নাতকের পড়াশোনা হয় যেখানে", "শিক্ষা", 3),
        WordEntry("কমলালেবু", "খোসা ছাড়ালে কোয়া, মিষ্টি-টক", "ফল", 3),
        WordEntry("ঐতিহাসিক", "অতীতের গল্প বলে যে", "ইতিহাস", 3)
    )

    fun wordsForLevel(level: Int): List<WordEntry> = WORDS.filter { it.level == level }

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
