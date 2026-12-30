package com.ningshingche.app.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ningshingche.app.games.ChessEngine
import com.ningshingche.app.games.ChessMove
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.games.GameScoreStore
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val WHITE_GLYPHS = arrayOf("", "♙", "♘", "♗", "♖", "♕", "♔")
private val BLACK_GLYPHS = arrayOf("", "♟", "♞", "♝", "♜", "♛", "♚")
private const val RESULT_NONE = 0
private const val RESULT_WIN = 1
private const val RESULT_LOSE = 2
private const val RESULT_DRAW = 3

/**
 * Chess against the built-in engine ([ChessEngine]), you play White.
 *
 * The board is one Canvas: two flat square colours, a tint for the last
 * move, the selection ring and target dots, then the pieces as unicode
 * glyphs drawn three cheap passes deep — offset shadow, filled face,
 * dark keyline on White — which reads as a raised, glossy piece without
 * a single shader or shadow layer. The display board is a snapshot copy
 * that only changes on a committed move, so the engine can search on a
 * background thread without a half-moved board ever reaching the screen.
 * Repaints happen on moves and taps only; there is no frame loop.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChessGameScreen(
    userName: String,
    userId: String,
    onBackClick: () -> Unit
) {
    val engine = remember { ChessEngine() }
    val context = LocalContext.current
    val recordScore = rememberGameScore(userId, GameScoreStore.GAME_CHESS)
    var boardState by remember { mutableStateOf(engine.board.copyOf()) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var lastMove by remember { mutableStateOf<ChessMove?>(null) }
    var thinking by remember { mutableStateOf(false) }
    var depth by remember { mutableIntStateOf(2) }
    var flipped by remember { mutableStateOf(false) }
    var resultKind by remember { mutableIntStateOf(RESULT_NONE) }
    var finalScore by remember { mutableIntStateOf(0) }
    var completionShown by remember { mutableStateOf(false) }
    var movesPlayed by remember { mutableIntStateOf(0) }
    var inCheckNow by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val legalAll = remember(boardState, thinking) {
        if (thinking) emptyList() else engine.legalMoves()
    }

    // The score the current game is earning right now, shown on the game
    // window as it stands: material captured so far; once the game is
    // decided it freezes at the result score, which is stored locally.
    val liveScore = when (resultKind) {
        RESULT_WIN -> 1000
        RESULT_DRAW -> 400
        RESULT_LOSE -> 150
        else -> materialScore(boardState)
    }

    fun syncAfterMove(move: ChessMove) {
        boardState = engine.board.copyOf()
        lastMove = move
        selected = null
        inCheckNow = engine.inCheck(engine.whiteToMove)
        resultKind = when {
            engine.isCheckmate() -> if (engine.whiteToMove) RESULT_LOSE else RESULT_WIN
            engine.isStalemate() -> RESULT_DRAW
            else -> RESULT_NONE
        }
        if (inCheckNow && resultKind == RESULT_NONE) {
            GameAudio.play(context, "check")
        }
    }

    fun playPlayer(move: ChessMove) {
        movesPlayed++
        val isCapture = engine.board[move.to] != ChessEngine.EMPTY
        engine.make(move)
        syncAfterMove(move)
        GameAudio.play(context, if (isCapture) "capture" else "move")
        if (resultKind != RESULT_NONE) return
        thinking = true
        scope.launch {
            val reply = withContext(Dispatchers.Default) { engine.bestMove(depth) }
            thinking = false
            if (reply != null) {
                val replyCapture = engine.board[reply.to] != ChessEngine.EMPTY
                engine.make(reply)
                syncAfterMove(reply)
                GameAudio.play(context, if (replyCapture) "capture" else "move")
            }
        }
    }

    fun newGame() {
        if (thinking) return
        engine.reset()
        boardState = engine.board.copyOf()
        selected = null
        lastMove = null
        resultKind = RESULT_NONE
        inCheckNow = false
        finalScore = 0
        completionShown = false
        movesPlayed = 0
    }

    fun tapSquare(square: Int) {
        if (thinking || resultKind != RESULT_NONE) return
        val current = selected
        if (current != null) {
            val move = legalAll.firstOrNull { it.from == current && it.to == square }
            if (move != null) {
                playPlayer(move)
                return
            }
            // A tap that is neither a legal destination nor one of the
            // player's own pieces is a wrong move: error sound below.
            if (boardState[square] <= 0) {
                GameAudio.play(context, "wrong")
                return
            }
        }
        val picked = if (boardState[square] > 0) square else null
        if (picked != null) {
            GameAudio.play(context, "select")
        } else if (current == null) {
            GameAudio.play(context, "wrong")
        }
        selected = picked
    }

    LaunchedEffect(resultKind) {
        when (resultKind) {
            RESULT_WIN -> {
                finalScore = 1000
                recordScore(1000)
                completionShown = true
                GameAudio.play(context, "complete")
            }
            RESULT_DRAW -> {
                finalScore = 400
                recordScore(400)
                completionShown = true
                GameAudio.play(context, "correct")
            }
            RESULT_LOSE -> {
                finalScore = 150
                recordScore(150)
                completionShown = true
                GameAudio.play(context, "lose")
            }
        }
    }

    val statusText = when {
        resultKind == RESULT_WIN -> t("অভিনন্দন! আপনি জিতেছেন।")
        resultKind == RESULT_LOSE -> t("কম্পিউটার জিতেছে। আবার চেষ্টা করুন।")
        resultKind == RESULT_DRAW -> t("খেলা ড্র হয়েছে।")
        thinking -> t("কম্পিউটার ভাবছে…")
        inCheckNow -> t("আপনার চাল") + " · " + t("চেক!")
        else -> t("আপনার চাল")
    }

    val glyphPaint = remember {
        Paint().apply {
            isAntiAlias = true
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
    }
    val coordPaint = remember {
        Paint().apply {
            isAntiAlias = true
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
    }
    val lightSquare = Color(0xFFF0D9B5)
    val darkSquare = Color(0xFFB58863)
    val accent = MaterialTheme.colorScheme.primary

    Scaffold(
        topBar = {
            GameTopBar(
                title = t("দাবা"),
                userName = userName,
                userId = userId,
                gameKey = GameScoreStore.GAME_CHESS,
                backTag = "chess_back_button",
                onBack = onBackClick
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    1 to t("সহজ"),
                    2 to t("মাঝারি"),
                    3 to t("কঠিন")
                ).forEach { (option, label) ->
                    val active = option == depth
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                GameAudio.play(context, "select")
                                depth = option
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .testTag("chess_depth_$option"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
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

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = capturedGlyphs(boardState, ofWhite = false) +
                        materialLead(boardState, playerWhite = true),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(17),
                    lineHeight = leading(17),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("chess_captured_by_player")
                )
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("chess_score")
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
                Text(
                    text = t("আপনি সাদা"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12),
                    lineHeight = leading(12),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = capturedGlyphs(boardState, ofWhite = true) +
                        materialLead(boardState, playerWhite = false),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(17),
                    lineHeight = leading(17),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("chess_captured_by_engine")
                )
            }

            Spacer(Modifier.height(8.dp))

            // The board spans the full width edge to edge and takes the
            // spare height too: this weighted box hands it every dp the
            // chips, captured rows and buttons leave behind, and the
            // square is sized to the smaller side so it always fits
            // whole, centered, on any screen height.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val boardSide = minOf(maxWidth, maxHeight)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(boardSide)
                    ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .testTag("chess_board")
                        .pointerInput(boardState, flipped, thinking, resultKind) {
                            detectTapGestures { offset ->
                                val boardPx = minOf(this.size.width, this.size.height).toFloat()
                                val framePad = boardPx * 0.045f
                                val cell = (boardPx - framePad * 2) / 8f
                                var col = ((offset.x - framePad) / cell).toInt()
                                var row = ((offset.y - framePad) / cell).toInt()
                                if (flipped) {
                                    col = 7 - col
                                    row = 7 - row
                                }
                                if (row in 0..7 && col in 0..7) tapSquare(row * 8 + col)
                            }
                        }
                ) {
                    val boardPx = this.size.minDimension
                    val framePad = boardPx * 0.045f
                    val cell = (boardPx - framePad * 2) / 8f
                    val ox = framePad
                    val oy = framePad

                    fun dispRowOf(sq: Int): Int {
                        val r = sq / 8
                        return if (flipped) 7 - r else r
                    }
                    fun dispColOf(sq: Int): Int {
                        val c = sq % 8
                        return if (flipped) 7 - c else c
                    }
                    fun topLeftOf(sq: Int) =
                        Offset(ox + dispColOf(sq) * cell, oy + dispRowOf(sq) * cell)
                    fun centerOf(sq: Int) =
                        Offset(ox + (dispColOf(sq) + 0.5f) * cell, oy + (dispRowOf(sq) + 0.5f) * cell)

                    // Wooden frame around the board, then beveled
                    // squares: a pale sheen strip along each top
                    // edge, a shade strip along the bottom and a
                    // hairline grout — flat rects only, so the
                    // repaint stays as cheap as before.
                    drawRoundRect(
                        color = Color(0xFF6B4A2F),
                        topLeft = Offset(ox - framePad * 0.55f, oy - framePad * 0.55f),
                        size = Size(cell * 8 + framePad * 1.1f, cell * 8 + framePad * 1.1f),
                        cornerRadius = CornerRadius(cell * 0.18f, cell * 0.18f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.16f),
                        topLeft = Offset(ox - framePad * 0.55f, oy - framePad * 0.55f),
                        size = Size(cell * 8 + framePad * 1.1f, cell * 0.10f),
                        cornerRadius = CornerRadius(cell * 0.05f, cell * 0.05f)
                    )
                    for (dr in 0..7) {
                        for (dc in 0..7) {
                            val sqRow = if (flipped) 7 - dr else dr
                            val sqCol = if (flipped) 7 - dc else dc
                            val isLight = (sqRow + sqCol) % 2 == 0
                            val tl = Offset(ox + dc * cell, oy + dr * cell)
                            drawRect(
                                color = if (isLight) lightSquare else darkSquare,
                                topLeft = tl,
                                size = Size(cell, cell)
                            )
                            drawRect(
                                color = Color.White.copy(alpha = if (isLight) 0.30f else 0.15f),
                                topLeft = tl,
                                size = Size(cell, cell * 0.16f)
                            )
                            drawRect(
                                color = Color.Black.copy(alpha = if (isLight) 0.10f else 0.20f),
                                topLeft = Offset(tl.x, tl.y + cell * 0.86f),
                                size = Size(cell, cell * 0.14f)
                            )
                            drawRect(
                                color = Color.Black.copy(alpha = 0.08f),
                                topLeft = tl,
                                size = Size(cell * 0.022f, cell)
                            )
                        }
                    }

                    lastMove?.let { move ->
                        val tint = accent.copy(alpha = 0.38f)
                        drawRect(tint, topLeftOf(move.from), Size(cell, cell))
                        drawRect(tint, topLeftOf(move.to), Size(cell, cell))
                    }

                    val legalForSelected = legalAll.filter { it.from == selected }
                    selected?.let { sq ->
                        drawCircle(
                            color = accent.copy(alpha = 0.16f),
                            radius = cell * 0.46f,
                            center = centerOf(sq)
                        )
                        drawRoundRect(
                            color = accent,
                            topLeft = topLeftOf(sq),
                            size = Size(cell, cell),
                            cornerRadius = CornerRadius(cell * 0.08f, cell * 0.08f),
                            style = Stroke(width = cell * 0.09f)
                        )
                    }
                    for (move in legalForSelected) {
                        val center = centerOf(move.to)
                        if (boardState[move.to] == ChessEngine.EMPTY) {
                            drawCircle(
                                color = accent.copy(alpha = 0.85f),
                                radius = cell * 0.13f,
                                center = center
                            )
                        } else {
                            drawCircle(
                                color = accent,
                                radius = cell * 0.44f,
                                center = center,
                                style = Stroke(width = cell * 0.07f)
                            )
                        }
                    }

                    // Coordinates: files along the bottom rank, ranks down the left.
                    coordPaint.textSize = cell * 0.25f
                    for (sqCol in 0..7) {
                        val sq = (if (flipped) 0 else 7) * 8 + sqCol
                        val light = ((sq / 8) + sqCol) % 2 == 0
                        coordPaint.color = android.graphics.Color.argb(
                            220,
                            if (light) 181 else 240,
                            if (light) 136 else 217,
                            if (light) 99 else 181
                        )
                        val file = ('a' + sqCol).toString()
                        drawContext.canvas.nativeCanvas.drawText(
                            file,
                            ox + (dispColOf(sq) + 0.82f) * cell,
                            oy + (dispRowOf(sq) + 0.92f) * cell,
                            coordPaint
                        )
                    }
                    for (sqRow in 0..7) {
                        val sq = sqRow * 8 + (if (flipped) 7 else 0)
                        val light = (sqRow + sq % 8) % 2 == 0
                        coordPaint.color = android.graphics.Color.argb(
                            220,
                            if (light) 181 else 240,
                            if (light) 136 else 217,
                            if (light) 99 else 181
                        )
                        val rank = ('8' - sqRow).toString()
                        drawContext.canvas.nativeCanvas.drawText(
                            rank,
                            ox + (dispColOf(sq) + 0.18f) * cell,
                            oy + (dispRowOf(sq) + 0.30f) * cell,
                            coordPaint
                        )
                    }

                    // Pieces: shadow pass, face pass, keyline on White.
                    glyphPaint.textSize = cell * 0.86f
                    for (sq in 0..63) {
                        val piece = boardState[sq]
                        if (piece == ChessEngine.EMPTY) continue
                        val type = abs(piece)
                        val glyph = if (piece > 0) WHITE_GLYPHS[type] else BLACK_GLYPHS[type]
                        val center = centerOf(sq)
                        val baseline = center.y - (glyphPaint.descent() + glyphPaint.ascent()) / 2f
                        // Soft contact shadow pooling under the piece.
                        drawOval(
                            color = Color.Black.copy(alpha = 0.28f),
                            topLeft = Offset(center.x - cell * 0.30f, center.y + cell * 0.16f),
                            size = Size(cell * 0.60f, cell * 0.22f)
                        )
                        glyphPaint.style = Paint.Style.FILL
                        glyphPaint.color = android.graphics.Color.argb(95, 43, 24, 12)
                        drawContext.canvas.nativeCanvas.drawText(
                            glyph, center.x + cell * 0.035f, baseline + cell * 0.05f, glyphPaint
                        )
                        // Rim light: a pale copy nudged up-left reads as gloss.
                        glyphPaint.color = if (piece > 0) {
                            android.graphics.Color.argb(90, 255, 255, 255)
                        } else {
                            android.graphics.Color.argb(70, 255, 240, 210)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            glyph, center.x - cell * 0.018f, baseline - cell * 0.022f, glyphPaint
                        )
                        glyphPaint.color = if (piece > 0) {
                            android.graphics.Color.rgb(250, 246, 239)
                        } else {
                            android.graphics.Color.rgb(36, 29, 24)
                        }
                        drawContext.canvas.nativeCanvas.drawText(glyph, center.x, baseline, glyphPaint)
                        if (piece > 0) {
                            glyphPaint.style = Paint.Style.STROKE
                            glyphPaint.strokeWidth = cell * 0.035f
                            glyphPaint.color = android.graphics.Color.argb(210, 58, 40, 28)
                            drawContext.canvas.nativeCanvas.drawText(glyph, center.x, baseline, glyphPaint)
                            glyphPaint.style = Paint.Style.FILL
                        }
                    }
                }
            }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = statusText,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(17),
                lineHeight = leading(17),
                color = if (resultKind == RESULT_WIN) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("chess_status")
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        GameAudio.play(context, "select")
                        newGame()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("chess_new_button")
                ) {
                    Text(
                        text = if (resultKind != RESULT_NONE) t("আবার খেলুন") else t("নতুন খেলা"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(15),
                        lineHeight = leading(15)
                    )
                }
                OutlinedButton(
                    onClick = {
                        GameAudio.play(context, "tap")
                        flipped = !flipped
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("chess_flip_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = t("বোর্ড উল্টান"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(15),
                        lineHeight = leading(15)
                    )
                }
            }
        }
        GameCelebration(show = resultKind == RESULT_WIN)
        GameCompletionModal(
            show = resultKind != RESULT_NONE && completionShown,
            celebrate = resultKind == RESULT_WIN,
            title = when (resultKind) {
                RESULT_WIN -> t("অভিনন্দন!")
                RESULT_DRAW -> t("খেলা শেষ!")
                else -> t("খেলা শেষ!")
            },
            message = when (resultKind) {
                RESULT_WIN -> t("আপনি জিতেছেন।")
                RESULT_LOSE -> t("কম্পিউটার জিতেছে। আবার চেষ্টা করুন।")
                else -> t("খেলা ড্র হয়েছে।")
            },
            score = finalScore,
            bestScore = rememberGameBestScore(userId, GameScoreStore.GAME_CHESS),
            onPlayAgain = { newGame() },
            onClose = { completionShown = false }
        )
        }
    }
}

/** Material captured so far, in pawn units ×10 — the live chess score
 * while the game is still running (the result scores take over at the
 * end of the game). */
private fun materialScore(board: IntArray): Int {
    val values = intArrayOf(0, 1, 3, 3, 5, 9, 0)
    var taken = 0
    for (p in board) {
        if (p < 0) taken += values[abs(p)]
    }
    return taken * 10
}

/** The glyphs of [ofWhite]'s pieces that are no longer on the board, strongest first. */
private fun capturedGlyphs(board: IntArray, ofWhite: Boolean): String {
    val initial = intArrayOf(0, 8, 2, 2, 2, 1, 0)
    val glyphs = if (ofWhite) WHITE_GLYPHS else BLACK_GLYPHS
    val sb = StringBuilder()
    for (type in 5 downTo 1) {
        var present = 0
        for (p in board) {
            if (p == if (ofWhite) type else -type) present++
        }
        repeat(maxOf(0, initial[type] - present)) { sb.append(glyphs[type]) }
    }
    return sb.toString()
}

/** Material lead in pawn units, shown only for the side that is ahead. */
private fun materialLead(board: IntArray, playerWhite: Boolean): String {
    val values = intArrayOf(0, 1, 3, 3, 5, 9, 0)
    var score = 0
    for (p in board) {
        if (p == ChessEngine.EMPTY) continue
        score += values[abs(p)] * (if (p > 0) 1 else -1)
    }
    val lead = if (playerWhite) score else -score
    return if (lead > 0) " +${toBengaliNumeral(lead)}" else ""
}
