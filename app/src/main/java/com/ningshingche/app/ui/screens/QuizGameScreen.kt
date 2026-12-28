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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ningshingche.app.games.QuizLogic
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.Kalpurush
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize

/**
 * বাংলা কুইজ: twelve general-knowledge questions from [QuizLogic]'s
 * bank, options shuffled each round. Tapping an option locks the
 * answer in — the right one lights up whatever was picked — and the
 * next question follows from the button. The score lands at the end.
 * Pure Compose state, no clock, no canvas: the questions are the game.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizGameScreen(onBackClick: () -> Unit) {
    var questions by remember { mutableStateOf(QuizLogic.shuffledQuestions()) }
    var index by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    val finished = index >= questions.size

    val roundSetup = remember(index, questions) {
        if (index < questions.size) QuizLogic.shuffledOptions(questions[index]) else null
    }
    val currentOptions = roundSetup?.first ?: emptyList()
    val correctIndex = roundSetup?.second ?: -1
    val currentQuestion = if (finished) null else questions[index]

    val optionLetters = listOf("ক", "খ", "গ", "ঘ")

    fun tapOption(option: Int) {
        if (finished || selected != null) return
        selected = option
        if (option == correctIndex) score++
    }

    fun nextQuestion() {
        if (index + 1 >= questions.size) {
            index = questions.size
        } else {
            index++
            selected = null
        }
    }

    fun restart() {
        questions = QuizLogic.shuffledQuestions()
        index = 0
        selected = null
        score = 0
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t("বাংলা কুইজ"), fontFamily = Kalpurush, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick, modifier = Modifier.testTag("quiz_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("ফিরুন"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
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
                            fontFamily = Kalpurush,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(26),
                            lineHeight = leading(26),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("quiz_final_score")
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = t("খেলাটি আবার খেলুন"),
                            fontFamily = Kalpurush,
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
                        fontFamily = Kalpurush,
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
                                fontFamily = Kalpurush,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(12),
                                lineHeight = leading(12),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = currentQuestion.question,
                            fontFamily = Kalpurush,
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
                                    fontFamily = Kalpurush,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = textSize(14),
                                    lineHeight = leading(14),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = optionText,
                                fontFamily = Kalpurush,
                                fontWeight = if (revealed && (isCorrect || isChosen)) FontWeight.Bold else FontWeight.Normal,
                                fontSize = textSize(16),
                                lineHeight = leading(16),
                                color = rowInk,
                                modifier = Modifier.weight(1f)
                            )
                            if (revealed && isCorrect) {
                                Text(
                                    text = "✓",
                                    fontFamily = Kalpurush,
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
                            fontFamily = Kalpurush,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(15),
                            lineHeight = leading(15)
                        )
                    }
                }
            }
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
                fontFamily = Kalpurush,
                fontSize = textSize(11),
                lineHeight = leading(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = Kalpurush,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(17),
                lineHeight = leading(17),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
