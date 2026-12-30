package com.ningshingche.app.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.games.GameScoreStore
import com.ningshingche.app.games.PuzzleLogic
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The sliding puzzle: tap a tile beside the empty space and it slides.
 *
 * Drawn on Canvas with faked depth — a soft offset shadow, a lighter top
 * sheen and a darker bottom shade per tile, all plain rects (no shadow
 * layers, no per-frame gradient objects). The number paint is created
 * once and reused; a slide animates the moving tile only, then the board
 * state commits. A repaint therefore happens only while a tile moves.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PuzzleGameScreen(
    userName: String,
    userId: String,
    onBackClick: () -> Unit
) {
    var size by remember { mutableIntStateOf(3) }
    val context = LocalContext.current
    val recordScore = rememberGameScore(userId, GameScoreStore.GAME_PUZZLE)
    var finalScore by remember(size) { mutableIntStateOf(0) }
    var completionShown by remember(size) { mutableStateOf(false) }
    var board by remember(size) { mutableStateOf(PuzzleLogic.shuffled(size)) }
    var moves by remember(size) { mutableIntStateOf(0) }
    var seconds by remember(size) { mutableIntStateOf(0) }
    val solved = PuzzleLogic.isSolved(board)

    LaunchedEffect(size, solved) {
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
    val liveScore = if (solved) finalScore else maxOf(100, 900 - moves * 3 - seconds * 2)

    LaunchedEffect(solved) {
        if (solved) {
            val earned = maxOf(100, 900 - moves * 3 - seconds * 2)
            finalScore = earned
            recordScore(earned)
            completionShown = true
            GameAudio.play(context, "complete")
        }
    }

    val slideProgress = remember { Animatable(0f) }
    var slidingTile by remember { mutableIntStateOf(0) }
    var slideFrom by remember { mutableIntStateOf(-1) }
    var slideTo by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()

    fun tapTile(position: Int) {
        if (slidingTile != 0 || solved) return
        val next = PuzzleLogic.slide(board, size, position)
        if (next == null) {
            // Not next to the blank space: a wrong move gets the error sound.
            GameAudio.play(context, "wrong")
            return
        }
        GameAudio.play(context, "move")
        slidingTile = board[position]
        slideFrom = position
        slideTo = PuzzleLogic.blankIndex(board)
        scope.launch {
            slideProgress.snapTo(0f)
            slideProgress.animateTo(1f, tween(170))
            board = next
            moves++
            slidingTile = 0
            slideFrom = -1
            slideTo = -1
        }
    }

    fun newGame() {
        board = PuzzleLogic.shuffled(size)
        moves = 0
        seconds = 0
        slidingTile = 0
        finalScore = 0
        completionShown = false
    }

    val panel = MaterialTheme.colorScheme.surfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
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
                title = t("স্লাইডিং পাজল"),
                userName = userName,
                userId = userId,
                gameKey = GameScoreStore.GAME_PUZZLE,
                backTag = "puzzle_back_button",
                onBack = onBackClick
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 4).forEach { option ->
                        val selected = option == size
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    GameAudio.play(context, "select")
                                    size = option
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                .testTag("puzzle_size_$option"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${toBengaliNumeral(option)}×${toBengaliNumeral(option)}",
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(14),
                                lineHeight = leading(14),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    text = clockText(seconds),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(16),
                    lineHeight = leading(16),
                    color = ink,
                    modifier = Modifier.testTag("puzzle_clock")
                )
                Text(
                    text = t("{1}টি চাল", toBengaliNumeral(moves)),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(14),
                    lineHeight = leading(14),
                    color = muted,
                    modifier = Modifier.testTag("puzzle_moves")
                )
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("puzzle_score")
                ) {
                    Text(
                        text = "${t("স্কোর")} ${toBengaliNumeral(liveScore)}",
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(14),
                        lineHeight = leading(14),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = panel,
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
                        .padding(12.dp)
                        .testTag("puzzle_board")
                        .pointerInput(board, size, slidingTile) {
                            detectTapGestures { offset ->
                                val cell = minOf(this.size.width, this.size.height).toFloat() / size.toFloat()
                                val col = (offset.x / cell).toInt()
                                val row = (offset.y / cell).toInt()
                                if (col in 0 until size && row in 0 until size) {
                                    tapTile(row * size + col)
                                }
                            }
                        }
                ) {
                    val boardPx = this.size.minDimension
                    val cell = boardPx / size
                    val gap = cell * 0.055f
                    val radius = CornerRadius(cell * 0.16f, cell * 0.16f)
                    val progress = slideProgress.value

                    // The empty space: a dark inset seat.
                    val blank = PuzzleLogic.blankIndex(board)
                    val br = blank / size
                    val bc = blank % size
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.22f),
                        topLeft = Offset(bc * cell + gap, br * cell + gap),
                        size = Size(cell - gap * 2, cell - gap * 2),
                        cornerRadius = radius
                    )

                    board.forEachIndexed { index, tile ->
                        if (tile == 0) return@forEachIndexed
                        var r = index / size
                        var c = index % size
                        if (tile == slidingTile && slideFrom >= 0 && slideTo >= 0) {
                            val fromR = slideFrom / size
                            val fromC = slideFrom % size
                            val toR = slideTo / size
                            val toC = slideTo % size
                            r = fromR
                            c = fromC
                            val dx = (toC - fromC) * cell * progress
                            val dy = (toR - fromR) * cell * progress
                            drawPuzzleTile(
                                x = c * cell + gap + dx,
                                y = r * cell + gap + dy,
                                w = cell - gap * 2,
                                h = cell - gap * 2,
                                radius = radius,
                                tile = tile,
                                home = tile - 1,
                                size = size,
                                atHome = index == tile - 1,
                                paint = numberPaint
                            )
                            return@forEachIndexed
                        }
                        drawPuzzleTile(
                            x = c * cell + gap,
                            y = r * cell + gap,
                            w = cell - gap * 2,
                            h = cell - gap * 2,
                            radius = radius,
                            tile = tile,
                            home = tile - 1,
                            size = size,
                            atHome = index == tile - 1,
                            paint = numberPaint
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (solved) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = t("অভিনন্দন! পাজল মিলে গেছে।"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(16),
                        lineHeight = leading(16),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp)
                            .testTag("puzzle_solved")
                    )
                }
                Spacer(Modifier.height(12.dp))
            } else {
                Text(
                    text = t("পাশের টাইলে চাপ দিলে টাইলটি সরে যাবে।"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    color = muted,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
            }

            Button(
                onClick = {
                    GameAudio.play(context, "select")
                    newGame()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("puzzle_new_button")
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
            title = t("অভিনন্দন!"),
            message = t("পাজল মিলে গেছে।"),
            score = finalScore,
            bestScore = rememberGameBestScore(userId, GameScoreStore.GAME_PUZZLE),
            onPlayAgain = { newGame() },
            onClose = { completionShown = false }
        )
        }
    }
}

private fun clockText(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val secs = totalSeconds % 60
    fun two(n: Int): String {
        val s = toBengaliNumeral(n)
        return if (s.length < 2) toBengaliNumeral(0) + s else s
    }
    return "${toBengaliNumeral(minutes)}:${two(secs)}"
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPuzzleTile(
    x: Float, y: Float, w: Float, h: Float,
    radius: CornerRadius,
    tile: Int, home: Int, size: Int,
    atHome: Boolean,
    paint: Paint
) {
    val hue = (home * 47f) % 360f
    val base = Color.hsl(hue, if (atHome) 0.52f else 0.34f, if (atHome) 0.54f else 0.48f)
    val light = Color.hsl(hue, if (atHome) 0.58f else 0.40f, if (atHome) 0.68f else 0.62f)
    val dark = Color.hsl(hue, if (atHome) 0.55f else 0.38f, if (atHome) 0.38f else 0.34f)

    // Soft drop shadow (fake, offset — much cheaper than a shadow layer).
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.20f),
        topLeft = Offset(x, y + h * 0.055f),
        size = Size(w, h),
        cornerRadius = radius
    )
    // Face.
    drawRoundRect(color = base, topLeft = Offset(x, y), size = Size(w, h), cornerRadius = radius)
    // Top sheen.
    drawRoundRect(
        color = light.copy(alpha = 0.85f),
        topLeft = Offset(x + w * 0.05f, y + h * 0.045f),
        size = Size(w * 0.90f, h * 0.42f),
        cornerRadius = CornerRadius(radius.x * 0.75f, radius.y * 0.75f)
    )
    // Bottom shade.
    drawRoundRect(
        color = dark.copy(alpha = 0.55f),
        topLeft = Offset(x + w * 0.05f, y + h * 0.80f),
        size = Size(w * 0.90f, h * 0.15f),
        cornerRadius = CornerRadius(radius.x * 0.6f, radius.y * 0.6f)
    )
    // Top edge highlight.
    drawRoundRect(
        color = Color.White.copy(alpha = 0.35f),
        topLeft = Offset(x + w * 0.10f, y + h * 0.02f),
        size = Size(w * 0.80f, h * 0.045f),
        cornerRadius = radius
    )

    // Number: dark copy underneath (the emboss), white copy on top.
    paint.textSize = h * 0.44f
    val cx = x + w / 2f
    val cy = y + h / 2f - (paint.descent() + paint.ascent()) / 2f
    paint.color = android.graphics.Color.argb(80, 0, 0, 0)
    drawContext.canvas.nativeCanvas.drawText(
        toBengaliNumeral(tile), cx, cy + h * 0.025f, paint
    )
    paint.color = android.graphics.Color.WHITE
    drawContext.canvas.nativeCanvas.drawText(
        toBengaliNumeral(tile), cx, cy, paint
    )
}
