package com.ningshingche.app.games

import kotlin.random.Random

/**
 * বাংলা কুইজ — a small bank of Bengali general-knowledge questions.
 * Options are shuffled per round by [shuffledOptions] so the answer is
 * never parked in the same seat. Like [WordLogic]'s bank this is
 * content data (see CONTENT_FILES in i18n/wrap_i18n.py), not interface
 * copy: the screen's chrome goes through t(), the questions do not.
 */
data class QuizQuestion(
    val question: String,
    /** Exactly four options; [answerIndex] points at the right one. */
    val options: List<String>,
    val answerIndex: Int,
    val category: String
)

object QuizLogic {

    val QUESTIONS: List<QuizQuestion> = listOf(
        QuizQuestion(
            "বাংলাদেশের জাতীয় ফল কোনটি?",
            listOf("আম", "কাঁঠাল", "লিচু", "কলা"), 1, "সাধারণ জ্ঞান"
        ),
        QuizQuestion(
            "বিশ্বের সবচেয়ে বড় মহাসাগর কোনটি?",
            listOf("আটলান্টিক মহাসাগর", "ভারত মহাসাগর", "প্রশান্ত মহাসাগর", "উত্তরীয় মহাসাগর"), 2, "ভূগোল"
        ),
        QuizQuestion(
            "'বর্ণপরিচয়' বইয়ের লেখক কে?",
            listOf("রবীন্দ্রনাথ ঠাকুর", "কাজী নজরুল ইসলাম", "বঙ্কিমচন্দ্র চট্টোপাধ্যায়", "ঈশ্বরচন্দ্র বিদ্যাসাগর"), 3, "সাহিত্য"
        ),
        QuizQuestion(
            "পৃথিবীর দ্রুততম স্থলপ্রাণী কোনটি?",
            listOf("ঘোড়া", "চিতাবাঘ", "হরিণ", "খরগোশ"), 1, "প্রাণী"
        ),
        QuizQuestion(
            "প্রাপ্তবয়স্ক মানুষের শরীরে হাড়ের সংখ্যা কত?",
            listOf("২০৬টি", "১৮০টি", "২৫০টি", "৩০০টি"), 0, "শরীর"
        ),
        QuizQuestion(
            "বাংলাদেশের জাতীয় মাছ কোনটি?",
            listOf("রুই", "কাতলা", "ইলিশ", "পাবদা"), 2, "সাধারণ জ্ঞান"
        ),
        QuizQuestion(
            "সূর্যের সবচেয়ে কাছের গ্রহ কোনটি?",
            listOf("শুক্র", "মঙ্গল", "পৃথিবী", "বুধ"), 3, "মহাকাশ"
        ),
        QuizQuestion(
            "কোন দেশকে 'উদীয়মান সূর্যের দেশ' বলা হয়?",
            listOf("জাপান", "চীন", "কোরিয়া", "ভারত"), 0, "ভূগোল"
        ),
        QuizQuestion(
            "পানির রাসায়নিক সংকেত কোনটি?",
            listOf("CO2", "O2", "H2O", "N2"), 2, "বিজ্ঞান"
        ),
        QuizQuestion(
            "বাংলাদেশ কত সালে স্বাধীন হয়?",
            listOf("১৯৪৭", "১৯৫২", "১৯৭১", "১৯৭২"), 2, "ইতিহাস"
        ),
        QuizQuestion(
            "বিশ্বের দীর্ঘতম সমুদ্র সৈকত কোনটি?",
            listOf("কুয়াকাটা", "কক্সবাজার", "সেন্টমার্টিন", "পতেঙ্গা"), 1, "ভূগোল"
        ),
        QuizQuestion(
            "রবীন্দ্রনাথ ঠাকুর কোন সালে নোবেল পুরস্কার পান?",
            listOf("১৯০১", "১৯১৩", "১৯২১", "১৯৩৪"), 1, "সাহিত্য"
        )
    )

    /** The whole bank in a fresh order. */
    fun shuffledQuestions(random: Random = Random.Default): List<QuizQuestion> =
        QUESTIONS.shuffled(random)

    /**
     * The question's options in a fresh order, with the new index of the
     * correct one — shuffling pairs of (text, wasCorrect) keeps the
     * answer attached to its text wherever it lands.
     */
    fun shuffledOptions(question: QuizQuestion, random: Random = Random.Default): Pair<List<String>, Int> {
        val tagged = question.options.mapIndexed { index, text -> text to (index == question.answerIndex) }
        val shuffled = tagged.shuffled(random)
        return shuffled.map { it.first } to shuffled.indexOfFirst { it.second }
    }
}
