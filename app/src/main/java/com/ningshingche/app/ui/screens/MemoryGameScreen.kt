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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.ningshingche.app.games.MemoryLogic
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.delay

private const val MEMORY_PAIRS = 6
private const val MEMORY_COLS = 4
private const val MEMORY_ROWS = 3

/**
 * স্মৃতি জোড়া: twelve face-down cards, flip two at a time and keep the
 * pairs that match. Drawn on Canvas with faked depth — an offset shadow,
 * a top sheen on the card back, a gold tint once a pair is kept. A
 * mismatch stays up for a beat (one delayed flip-back), matched pairs
 * stay up for good; repaints happen on taps only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryGameScreen(
    userName: String,
    userId: String,
    onBackClick: () -> Unit
) {
    var deck by remember { mutableStateOf(MemoryLogic.newDeck(MEMORY_PAIRS)) }
    val context = LocalContext.current
    val recordScore = rememberGameScore(userId, GameScoreStore.GAME_MEMORY)
    var finalScore by remember { mutableIntStateOf(0) }
    var completionShown by remember { mutableStateOf(false) }
    var faceUp by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var matched by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var firstPick by remember { mutableStateOf<Int?>(null) }
    var pendingClear by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var moves by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(0) }
    val solved = matched.size == deck.size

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
    val liveScore = if (solved) finalScore else maxOf(50, 600 - moves * 4 - seconds * 2)

    LaunchedEffect(solved) {
        if (solved) {
            val earned = maxOf(50, 600 - moves * 4 - seconds * 2)
            finalScore = earned
            recordScore(earned)
            completionShown = true
            GameAudio.play(context, "complete")
        }
    }

    LaunchedEffect(pendingClear) {
        val pair = pendingClear ?: return@LaunchedEffect
        delay(800)
        faceUp = faceUp - pair.first - pair.second
        pendingClear = null
        firstPick = null
    }

    fun tapCard(index: Int) {
        if (solved || pendingClear != null) return
        if (index in faceUp || index in matched) {
            // Already up or already kept: a wrong tap gets the error sound.
            GameAudio.play(context, "wrong")
            return
        }
        val first = firstPick
        faceUp = faceUp + index
        GameAudio.play(context, "flip")
        if (first == null) {
            firstPick = index
            return
        }
        moves++
        if (deck[index] == deck[first]) {
            matched = matched + first + index
            firstPick = null
            GameAudio.play(context, "correct")
        } else {
            pendingClear = first to index
            GameAudio.play(context, "wrong")
        }
    }

    fun newGame() {
        deck = MemoryLogic.newDeck(MEMORY_PAIRS)
        faceUp = emptySet()
        matched = emptySet()
        firstPick = null
        pendingClear = null
        moves = 0
        seconds = 0
        finalScore = 0
        completionShown = false
    }

    val backColor = MaterialTheme.colorScheme.primary
    val frontColor = MaterialTheme.colorScheme.surface
    val keptColor = MaterialTheme.colorScheme.primaryContainer
    val frontInk = MaterialTheme.colorScheme.onSurface
    val keptInk = MaterialTheme.colorScheme.onPrimaryContainer
    val sheen = Color.White.copy(alpha = 0.18f)
    val symbolPaint = remember {
        Paint().apply {
            isAntiAlias = true
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
    }

    Scaffold(
        topBar = {
            GameTopBar(
                title = t("স্মৃতি জোড়া"),
                userName = userName,
                userId = userId,
                gameKey = GameScoreStore.GAME_MEMORY,
                backTag = "memory_back_button",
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
                MemoryStatChip(
                    label = t("সময়"),
                    value = memoryClock(seconds),
                    tag = "memory_clock",
                    modifier = Modifier.weight(1f)
                )
                MemoryStatChip(
                    label = t("চাল"),
                    value = toBengaliNumeral(moves),
                    tag = "memory_moves",
                    modifier = Modifier.weight(1f)
                )
                MemoryStatChip(
                    label = t("জোড়া"),
                    value = toBengaliNumeral(matched.size / 2) + "/" + toBengaliNumeral(MEMORY_PAIRS),
                    tag = "memory_pairs",
                    modifier = Modifier.weight(1f)
                )
                MemoryStatChip(
                    label = t("স্কোর"),
                    value = toBengaliNumeral(liveScore),
                    tag = "memory_score",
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
                    .aspectRatio(4f / 3f)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .testTag("memory_board")
                        .pointerInput(deck, faceUp, matched, pendingClear, solved) {
                            detectTapGestures { offset ->
                                val cellW = this.size.width / MEMORY_COLS.toFloat()
                                val cellH = this.size.height / MEMORY_ROWS.toFloat()
                                val col = (offset.x / cellW).toInt().coerceIn(0, MEMORY_COLS - 1)
                                val row = (offset.y / cellH).toInt().coerceIn(0, MEMORY_ROWS - 1)
                                tapCard(row * MEMORY_COLS + col)
                            }
                        }
                ) {
                    val cellW = this.size.width / MEMORY_COLS
                    val cellH = this.size.height / MEMORY_ROWS
                    val gapX = cellW * 0.05f
                    val gapY = cellH * 0.05f
                    val radius = CornerRadius(cellW * 0.12f, cellW * 0.12f)

                    for (index in deck.indices) {
                        val row = index / MEMORY_COLS
                        val col = index % MEMORY_COLS
                        val left = col * cellW + gapX
                        val top = row * cellH + gapY
                        val w = cellW - gapX * 2
                        val h = cellH - gapY * 2
                        val isMatched = index in matched
                        val isUp = isMatched || index in faceUp

                        // Offset shadow, the fake depth every card shares.
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.18f),
                            topLeft = Offset(left, top + h * 0.045f),
                            size = Size(w, h),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = when {
                                isMatched -> keptColor
                                isUp -> frontColor
                                else -> backColor
                            },
                            topLeft = Offset(left, top),
                            size = Size(w, h),
                            cornerRadius = radius
                        )

                        if (!isUp) {
                            // Card back: sheen along the top, a keyline inset.
                            drawRoundRect(
                                color = sheen,
                                topLeft = Offset(left + w * 0.08f, top + h * 0.07f),
                                size = Size(w * 0.84f, h * 0.16f),
                                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.35f),
                                topLeft = Offset(left + w * 0.12f, top + h * 0.12f),
                                size = Size(w * 0.76f, h * 0.76f),
                                cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
                                style = Stroke(width = w * 0.035f)
                            )
                        } else {
                            val glyph = MemoryLogic.SYMBOLS[deck[index]]
                            symbolPaint.textSize = minOf(w, h) * 0.52f
                            val ink = if (isMatched) keptInk else frontInk
                            symbolPaint.color = android.graphics.Color.argb(
                                255,
                                (ink.red * 255).toInt(),
                                (ink.green * 255).toInt(),
                                (ink.blue * 255).toInt()
                            )
                            val cx = left + w / 2f
                            val cy = top + h / 2f -
                                (symbolPaint.descent() + symbolPaint.ascent()) / 2f
                            drawContext.canvas.nativeCanvas.drawText(glyph, cx, cy, symbolPaint)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = if (solved) t("সাবাশ! সব জোড়া মিলেছে।") else t("কার্ড উল্টে একই ছবি মিলান"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(16),
                lineHeight = leading(16),
                color = if (solved) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("memory_status")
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
                    .testTag("memory_new_button")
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
            message = t("সব জোড়া মিলেছে।"),
            score = finalScore,
            bestScore = rememberGameBestScore(userId, GameScoreStore.GAME_MEMORY),
            onPlayAgain = { newGame() },
            onClose = { completionShown = false }
        )
        }
    }
}

@Composable
private fun MemoryStatChip(label: String, value: String, tag: String, modifier: Modifier = Modifier) {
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

private fun memoryClock(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val secondsPart = totalSeconds % 60
    fun two(n: Int): String {
        val s = toBengaliNumeral(n)
        return if (s.length < 2) toBengaliNumeral(0) + s else s
    }
    return "${two(minutes)}:${two(secondsPart)}"
}
