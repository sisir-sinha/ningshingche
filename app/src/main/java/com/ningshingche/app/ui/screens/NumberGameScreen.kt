package com.ningshingche.app.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.games.GameScoreStore
import com.ningshingche.app.games.NumberLogic
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.delay

private const val NUMBERS_COUNT = 25
private const val NUMBERS_SIDE = 5

/**
 * সংখ্যা খোঁজ: numbers 1–25 scattered over a 5×5 field — tap them in
 * ascending order against the clock. Each number is a raised disc on
 * Canvas (offset shadow, glossy face); a found number settles into the
 * primary tint with a tick, a wrong tap flashes its ring and counts a
 * mistake. Repaints happen on taps only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NumberGameScreen(
    userName: String,
    userId: String,
    onBackClick: () -> Unit
) {
    var grid by remember { mutableStateOf(NumberLogic.newGrid(NUMBERS_COUNT)) }
    val context = LocalContext.current
    val recordScore = rememberGameScore(userId, GameScoreStore.GAME_NUMBERS)
    var finalScore by remember { mutableIntStateOf(0) }
    var completionShown by remember { mutableStateOf(false) }
    var nextNumber by remember { mutableIntStateOf(1) }
    var mistakes by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(0) }
    var wrongIndex by remember { mutableStateOf<Int?>(null) }
    val solved = nextNumber > NUMBERS_COUNT

    LaunchedEffect(solved) {
        if (!solved) {
            while (true) {
                delay(1000)
                seconds++
            }
        }
    }

    // The score the current run is earning right now, shown on the game
    // window as it stands; on solving it freezes as the final score and is
    // stored locally (best / plays / total in GameScoreStore).
    val liveScore = if (solved) finalScore else maxOf(50, 500 - mistakes * 15 - seconds * 2)

    LaunchedEffect(solved) {
        if (solved) {
            val earned = maxOf(50, 500 - mistakes * 15 - seconds * 2)
            finalScore = earned
            recordScore(earned)
            completionShown = true
            GameAudio.play(context, "complete")
        }
    }

    LaunchedEffect(wrongIndex) {
        if (wrongIndex != null) {
            delay(450)
            wrongIndex = null
        }
    }

    fun tapCell(index: Int) {
        if (solved) return
        val value = grid[index]
        when {
            value == nextNumber -> {
                nextNumber++
                GameAudio.play(context, "tap")
            }
            value > nextNumber -> {
                wrongIndex = index
                mistakes++
                GameAudio.play(context, "wrong")
            }
            else -> Unit // already found; ignore quietly
        }
    }

    fun newGame() {
        grid = NumberLogic.newGrid(NUMBERS_COUNT)
        nextNumber = 1
        mistakes = 0
        seconds = 0
        wrongIndex = null
        finalScore = 0
        completionShown = false
    }

    val foundColor = MaterialTheme.colorScheme.primary
    val wrongColor = MaterialTheme.colorScheme.error
    val numberPaint = remember {
        Paint().apply {
            isAntiAlias = true
            isFakeBoldText = true
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
    }

    Scaffold(
        topBar = {
            GameTopBar(
                title = t("সংখ্যা খোঁজ"),
                userName = userName,
                userId = userId,
                gameKey = GameScoreStore.GAME_NUMBERS,
                backTag = "numbers_back_button",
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NumberStatChip(
                    label = t("সময়"),
                    value = numbersClock(seconds),
                    tag = "numbers_clock",
                    modifier = Modifier.weight(1f)
                )
                NumberStatChip(
                    label = t("পরের সংখ্যা"),
                    value = if (solved) "✓" else toBengaliNumeral(nextNumber),
                    tag = "numbers_target",
                    modifier = Modifier.weight(1f)
                )
                NumberStatChip(
                    label = t("ভুল"),
                    value = toBengaliNumeral(mistakes),
                    tag = "numbers_mistakes",
                    modifier = Modifier.weight(1f)
                )
                NumberStatChip(
                    label = t("স্কোর"),
                    value = toBengaliNumeral(liveScore),
                    tag = "numbers_score",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .testTag("numbers_board")
                        .pointerInput(grid, nextNumber, solved) {
                            detectTapGestures { offset ->
                                val cell = minOf(this.size.width, this.size.height).toFloat() / NUMBERS_SIDE.toFloat()
                                val col = (offset.x / cell).toInt().coerceIn(0, NUMBERS_SIDE - 1)
                                val row = (offset.y / cell).toInt().coerceIn(0, NUMBERS_SIDE - 1)
                                tapCell(row * NUMBERS_SIDE + col)
                            }
                        }
                ) {
                    val cell = this.size.minDimension / NUMBERS_SIDE
                    val radius = cell * 0.40f
                    numberPaint.textSize = cell * 0.40f

                    for (index in grid.indices) {
                        val value = grid[index]
                        val row = index / NUMBERS_SIDE
                        val col = index % NUMBERS_SIDE
                        val centerX = (col + 0.5f) * cell
                        val centerY = (row + 0.5f) * cell
                        val found = value < nextNumber
                        val isWrong = wrongIndex == index

                        drawCircle(
                            color = Color.Black.copy(alpha = 0.18f),
                            radius = radius,
                            center = Offset(centerX, centerY + cell * 0.045f)
                        )
                        drawCircle(
                            color = if (found) foundColor
                            else Color.hsl((value * 47) % 360f, 0.52f, 0.54f),
                            radius = radius,
                            center = Offset(centerX, centerY)
                        )
                        // Glossy top crescent.
                        drawCircle(
                            color = Color.White.copy(alpha = 0.20f),
                            radius = radius * 0.62f,
                            center = Offset(centerX, centerY - radius * 0.28f)
                        )
                        if (isWrong) {
                            drawCircle(
                                color = wrongColor,
                                radius = radius * 1.06f,
                                center = Offset(centerX, centerY),
                                style = Stroke(width = cell * 0.06f)
                            )
                        }

                        numberPaint.color = android.graphics.Color.WHITE
                        val baseline = centerY - (numberPaint.descent() + numberPaint.ascent()) / 2f
                        drawContext.canvas.nativeCanvas.drawText(
                            if (found) "✓" else toBengaliNumeral(value),
                            centerX,
                            baseline,
                            numberPaint
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = if (solved) t("সাবাশ! সব সংখ্যা পেয়েছেন।") else t("ছোট থেকে বড় ক্রমে টিপুন"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(16),
                lineHeight = leading(16),
                color = if (solved) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("numbers_status")
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    GameAudio.play(context, "select")
                    newGame()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("numbers_new_button")
            ) {
                Text(
                    text = if (solved) t("আবার খেলুন") else t("নতুন খেলা"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(15),
                    lineHeight = leading(15)
                )
            }
        }
        GameCelebration(show = solved)
        GameCompletionModal(
            show = solved && completionShown,
            title = t("সাবাশ!"),
            message = t("সব সংখ্যা পেয়েছেন।"),
            score = finalScore,
            bestScore = rememberGameBestScore(userId, GameScoreStore.GAME_NUMBERS),
            onPlayAgain = { newGame() },
            onClose = { completionShown = false }
        )
        }
    }
}

@Composable
private fun NumberStatChip(label: String, value: String, tag: String, modifier: Modifier = Modifier) {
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

private fun numbersClock(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val secondsPart = totalSeconds % 60
    fun two(n: Int): String {
        val s = toBengaliNumeral(n)
        return if (s.length < 2) toBengaliNumeral(0) + s else s
    }
    return "${two(minutes)}:${two(secondsPart)}"
}
