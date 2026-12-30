package com.ningshingche.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ningshingche.app.NinghsingCheApp
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.games.GameDatasetStore
import com.ningshingche.app.games.GameScoreStore
import com.ningshingche.app.games.ManipuriQuestion
import com.ningshingche.app.games.ManipuriQuiz
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize

/**
 * মণিপুরী কুইজ: ten questions dealt from the Manipuri bank shipped in
 * `assets/games/manipuri_quiz.csv` (sourced from ningshingche.com),
 * options shuffled each round. Tapping an option locks the answer in
 * — the right one lights up whatever was picked — and the next
 * question follows from the button. Seen questions are remembered
 * per user and only cycle back once the whole bank has been dealt.
 * The সহজ / মাঝারি / কঠিন chips pick a difficulty tier: dealing then
 * draws from that tier alone, and exhausting a tier resets only that
 * tier's seen questions. The score lands at the end, saved locally.
 *
 * The bank comes from Supabase when it can (migration 075, editable in
 * the web dashboard): the last good copy is cached on the device, the
 * shipped CSV is the first-install fallback, and a fresh fetch only
 * changes what the next restart deals — the game in hand is untouched.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizGameScreen(
    userName: String,
    userId: String,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val recordScore = rememberGameScore(userId, GameScoreStore.GAME_QUIZ)
    var bank by remember {
        mutableStateOf(GameDatasetStore.loadQuiz(context) ?: loadManipuriBank(context))
    }
    LaunchedEffect(Unit) {
        val client = runCatching { NinghsingCheApp.instance.supabaseClient }.getOrNull()
            ?: return@LaunchedEffect
        val fresh = client.getManipuriQuizQuestions().getOrNull()
        if (!fresh.isNullOrEmpty()) {
            GameDatasetStore.saveQuiz(context, fresh)
            if (fresh != bank) bank = fresh
        }
    }
    var difficulty by remember { mutableIntStateOf(ManipuriQuiz.DIFF_MEDIUM) }
    val initialDeal = remember(userId) {
        val dealt = ManipuriQuiz.deal(bank, loadSeenQuizIds(context, userId), difficulty = difficulty)
        saveSeenQuizIds(context, userId, dealt.second)
        dealt
    }
    var seenIds by remember(userId) { mutableStateOf(initialDeal.second) }
    var questions by remember(userId) { mutableStateOf(initialDeal.first) }
    var index by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var finalScore by remember { mutableIntStateOf(0) }
    var completionShown by remember { mutableStateOf(false) }
    val finished = bank.isNotEmpty() && index >= questions.size

    LaunchedEffect(finished) {
        if (finished) {
            // Freeze the recorded points: the chip shows correct answers
            // while playing, the stored score is ten points a correct answer.
            finalScore = score * 10
            recordScore(finalScore)
            completionShown = true
            GameAudio.play(context, if (score >= 6) "complete" else "lose")
        }
    }

    val roundSetup = remember(index, questions) {
        if (index < questions.size) ManipuriQuiz.shuffledOptions(questions[index]) else null
    }
    val currentOptions = roundSetup?.first ?: emptyList()
    val correctIndex = roundSetup?.second ?: -1
    val currentQuestion = if (finished || index >= questions.size) null else questions[index]

    val optionLetters = listOf("ক", "খ", "গ", "ঘ")

    fun tapOption(option: Int) {
        if (finished || selected != null) return
        selected = option
        if (option == correctIndex) {
            score++
            GameAudio.play(context, "correct")
        } else {
            GameAudio.play(context, "wrong")
        }
    }

    fun nextQuestion() {
        GameAudio.play(context, "tap")
        if (index + 1 >= questions.size) {
            index = questions.size
        } else {
            index++
            selected = null
        }
    }

    fun restart(forDifficulty: Int = difficulty) {
        completionShown = false
        val dealt = ManipuriQuiz.deal(bank, seenIds, difficulty = forDifficulty)
        questions = dealt.first
        seenIds = dealt.second
        saveSeenQuizIds(context, userId, dealt.second)
        GameAudio.play(context, "select")
        index = 0
        selected = null
        score = 0
    }

    Scaffold(
        topBar = {
            GameTopBar(
                title = t("মণিপুরী কুইজ"),
                userName = userName,
                userId = userId,
                gameKey = GameScoreStore.GAME_QUIZ,
                backTag = "quiz_back_button",
                onBack = onBackClick
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (option in listOf(1, 2, 3)) {
                    val active = option == difficulty
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                if (option != difficulty) {
                                    difficulty = option
                                    restart(option)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .testTag("quiz_level_$option"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (option) {
                                1 -> t("সহজ")
                                2 -> t("মাঝারি")
                                else -> t("কঠিন")
                            },
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(14),
                            lineHeight = leading(14),
                            color = if (active) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuizStatChip(
                    label = t("প্রশ্ন"),
                    value = toBengaliNumeral(minOf(index + 1, questions.size)) + "/" + toBengaliNumeral(questions.size),
                    tag = "quiz_progress",
                    modifier = Modifier.weight(1f)
                )
                QuizStatChip(
                    label = t("স্কোর"),
                    value = toBengaliNumeral(score),
                    tag = "quiz_score",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(16.dp))

            if (finished) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quiz_result")
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = t("{1}/{2} সঠিক উত্তর", toBengaliNumeral(score), toBengaliNumeral(questions.size)),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(26),
                            lineHeight = leading(26),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("quiz_final_score")
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = t("খেলাটি আবার খেলুন"),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(15),
                            lineHeight = leading(15),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = { restart() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("quiz_restart_button")
                ) {
                    Text(
                        text = t("আবার খেলুন"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(15),
                        lineHeight = leading(15)
                    )
                }
            } else if (currentQuestion != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = currentQuestion.category,
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(12),
                                lineHeight = leading(12),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = currentQuestion.question,
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(20),
                            lineHeight = leading(20),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("quiz_question")
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier.testTag("quiz_options"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    currentOptions.forEachIndexed { optionIndex, optionText ->
                        val isChosen = selected == optionIndex
                        val isCorrect = optionIndex == correctIndex
                        val revealed = selected != null
                        val rowColor = when {
                            revealed && isCorrect -> MaterialTheme.colorScheme.primaryContainer
                            revealed && isChosen -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val rowInk = when {
                            revealed && isCorrect -> MaterialTheme.colorScheme.onPrimaryContainer
                            revealed && isChosen -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val rowBorder = when {
                            revealed && isCorrect -> MaterialTheme.colorScheme.primary
                            revealed && isChosen -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(rowColor)
                                .border(1.5.dp, rowBorder, RoundedCornerShape(14.dp))
                                .clickable { tapOption(optionIndex) }
                                .padding(horizontal = 14.dp, vertical = 13.dp)
                                .testTag("quiz_option_$optionIndex"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = optionLetters[optionIndex],
                                    fontFamily = LocalAppFont.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = textSize(14),
                                    lineHeight = leading(14),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = optionText,
                                fontFamily = LocalAppFont.current,
                                fontWeight = if (revealed && (isCorrect || isChosen)) FontWeight.Bold else FontWeight.Normal,
                                fontSize = textSize(16),
                                lineHeight = leading(16),
                                color = rowInk,
                                modifier = Modifier.weight(1f)
                            )
                            if (revealed && isCorrect) {
                                Text(
                                    text = "✓",
                                    fontFamily = LocalAppFont.current,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = textSize(17),
                                    lineHeight = leading(17),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                if (selected != null) {
                    Button(
                        onClick = { nextQuestion() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("quiz_next_button")
                    ) {
                        Text(
                            text = t("পরের প্রশ্ন"),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(15),
                            lineHeight = leading(15)
                        )
                    }
                }
            } else {
                Text(
                    text = t("প্রশ্ন লোড করা যায়নি।"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(16),
                    lineHeight = leading(16),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        GameCelebration(show = finished && score >= 6)
        GameCompletionModal(
            show = finished && completionShown,
            celebrate = score >= 6,
            title = if (score >= 6) t("অভিনন্দন!") else t("খেলা শেষ!"),
            message = t("{1}/{2} সঠিক উত্তর", toBengaliNumeral(score), toBengaliNumeral(questions.size)),
            score = finalScore,
            bestScore = rememberGameBestScore(userId, GameScoreStore.GAME_QUIZ),
            onPlayAgain = { restart() },
            onClose = { completionShown = false }
        )
        }
    }
}

@Composable
private fun QuizStatChip(label: String, value: String, tag: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontFamily = LocalAppFont.current,
                fontSize = textSize(11),
                lineHeight = leading(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(17),
                lineHeight = leading(17),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun loadManipuriBank(context: android.content.Context): List<ManipuriQuestion> {
    return try {
        val text = context.assets.open("games/manipuri_quiz.csv")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        ManipuriQuiz.parseCsv(text)
    } catch (_: Exception) {
        emptyList()
    }
}

private fun loadSeenQuizIds(context: android.content.Context, userId: String): Set<Int> {
    val raw = context.applicationContext
        .getSharedPreferences(GameScoreStore.PREFS, android.content.Context.MODE_PRIVATE)
        .getString("quiz_seen_$userId", "") ?: ""
    if (raw.isBlank()) return emptySet()
    return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
}

private fun saveSeenQuizIds(context: android.content.Context, userId: String, seen: Set<Int>) {
    context.applicationContext
        .getSharedPreferences(GameScoreStore.PREFS, android.content.Context.MODE_PRIVATE)
        .edit()
        .putString("quiz_seen_$userId", seen.joinToString(","))
        .apply()
}
