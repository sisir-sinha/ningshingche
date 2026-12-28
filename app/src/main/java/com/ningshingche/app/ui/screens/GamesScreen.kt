package com.ningshingche.app.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.Kalpurush
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val GAMES_PAGE_SIZE = 4

private data class GameEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val onOpen: () -> Unit
)

/**
 * The games shelf, as a page that loads a page at a time: the grid
 * shows the first [GAMES_PAGE_SIZE] games, and reaching the end (or
 * tapping the footer) appends the next page behind a brief spinner.
 * Every game is offline and drawn with Android's core Canvas APIs —
 * no engine, no image assets — each keeping its rules in a plain-
 * Kotlin engine under `games/`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamesScreen(
    userName: String,
    onBackClick: () -> Unit,
    onOpenWord: () -> Unit,
    onOpenPuzzle: () -> Unit,
    onOpenChess: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenNumbers: () -> Unit,
    onOpenQuiz: () -> Unit
) {
    val games = listOf(
        GameEntry("word", t("শব্দজট"), t("অক্ষর সাজিয়ে শব্দ বানান"), "games_word_card", onOpenWord),
        GameEntry("puzzle", t("স্লাইডিং পাজল"), t("টাইল সরিয়ে ক্রমে সাজান"), "games_puzzle_card", onOpenPuzzle),
        GameEntry("chess", t("দাবা"), t("কম্পিউটারের বিপক্ষে দাবা খেলুন"), "games_chess_card", onOpenChess),
        GameEntry("memory", t("স্মৃতি জোড়া"), t("কার্ড উল্টে একই ছবি মিলান"), "games_memory_card", onOpenMemory),
        GameEntry("numbers", t("সংখ্যা খোঁজ"), t("ছোট থেকে বড় ক্রমে টিপুন"), "games_numbers_card", onOpenNumbers),
        GameEntry("quiz", t("মণিপুরী কুইজ"), t("মণিপুরি জ্ঞান যাচাই করুন"), "games_quiz_card", onOpenQuiz)
    )

    var loadedCount by remember { mutableIntStateOf(GAMES_PAGE_SIZE) }
    var loadingMore by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val visibleGames = games.take(loadedCount)
    val hasMore = loadedCount < games.size

    fun loadMore() {
        if (loadingMore || !hasMore) return
        scope.launch {
            loadingMore = true
            delay(450)
            loadedCount = (loadedCount + GAMES_PAGE_SIZE).coerceAtMost(games.size)
            loadingMore = false
        }
    }

    // Reaching the last visible item asks for the next page. This must
    // observe layoutInfo through snapshotFlow in an effect: reading it
    // from derivedStateOf during composition crashes the screen open
    // ("Unsupported concurrent change during composition").
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { lastVisible ->
                if (!loadingMore && loadedCount < games.size && lastVisible >= loadedCount - 1) {
                    loadMore()
                }
            }
    }

    val primary = MaterialTheme.colorScheme.primary
    val primaryInk = MaterialTheme.colorScheme.onPrimary
    val previewPaint = remember {
        Paint().apply {
            isAntiAlias = true
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t("খেলা"), fontFamily = Kalpurush, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick, modifier = Modifier.testTag("games_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("ফিরুন"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .testTag("games_hub"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
        ) {
            item(span = { GridItemSpan(2) }, key = "games_welcome") {
                Text(
                    text = t("স্বাগতম, {1}!", userName),
                    fontFamily = Kalpurush,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(18),
                    lineHeight = leading(18),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp)
                        .testTag("games_welcome")
                )
            }
            itemsIndexed(visibleGames, key = { _, game -> game.id }) { _, game ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            GameAudio.play(context, "select")
                            game.onOpen()
                        }
                        .testTag(game.tag)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.45f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            when (game.id) {
                                "word" -> Canvas(modifier = Modifier.size(64.dp)) {
                                    val cell = size.minDimension / 3f
                                    val gap = cell * 0.10f
                                    val letters = listOf("বি", "তা", "ক")
                                    val hues = listOf(150f, 262f, 24f)
                                    for (i in letters.indices) {
                                        val left = i * cell + gap
                                        val top = gap
                                        val w = cell - gap * 2
                                        val h = cell - gap * 2
                                        drawRoundRect(
                                            color = Color.hsl(hues[i], 0.55f, 0.52f),
                                            topLeft = Offset(left, top + h * 0.05f),
                                            size = Size(w, h),
                                            cornerRadius = CornerRadius(cell * 0.18f, cell * 0.18f)
                                        )
                                        previewPaint.textSize = cell * 0.52f
                                        previewPaint.color = android.graphics.Color.WHITE
                                        val cy = top + h / 2f -
                                            (previewPaint.descent() + previewPaint.ascent()) / 2f
                                        drawContext.canvas.nativeCanvas.drawText(
                                            letters[i], left + w / 2f, cy + h * 0.03f, previewPaint
                                        )
                                    }
                                }
                                "puzzle" -> Canvas(modifier = Modifier.size(64.dp)) {
                                    val cell = size.minDimension / 3f
                                    val gap = cell * 0.08f
                                    val hues = listOf(14f, 38f, 96f, 168f, 205f, 262f, 322f, 44f)
                                    for (i in 0..7) {
                                        val r = i / 3
                                        val c = i % 3
                                        drawRoundRect(
                                            color = Color.hsl(hues[i], 0.55f, 0.52f),
                                            topLeft = Offset(c * cell + gap, r * cell + gap),
                                            size = Size(cell - gap * 2, cell - gap * 2),
                                            cornerRadius = CornerRadius(cell * 0.18f, cell * 0.18f)
                                        )
                                    }
                                }
                                "chess" -> Canvas(modifier = Modifier.size(64.dp)) {
                                    val cell = size.minDimension / 8f
                                    val light = Color(0xFFF0D9B5)
                                    val dark = Color(0xFFB58863)
                                    for (r in 0..7) {
                                        for (c in 0..7) {
                                            drawRect(
                                                color = if ((r + c) % 2 == 0) light else dark,
                                                topLeft = Offset(c * cell, r * cell),
                                                size = Size(cell, cell)
                                            )
                                        }
                                    }
                                }
                                "memory" -> Canvas(modifier = Modifier.size(64.dp)) {
                                    val cellW = size.width / 3f
                                    val cellH = size.height / 2f
                                    val gapX = cellW * 0.07f
                                    val gapY = cellH * 0.09f
                                    for (i in 0..5) {
                                        val r = i / 3
                                        val c = i % 3
                                        val left = c * cellW + gapX
                                        val top = r * cellH + gapY
                                        val w = cellW - gapX * 2
                                        val h = cellH - gapY * 2
                                        drawRoundRect(
                                            color = Color.Black.copy(alpha = 0.18f),
                                            topLeft = Offset(left, top + h * 0.05f),
                                            size = Size(w, h),
                                            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                                        )
                                        drawRoundRect(
                                            color = primary,
                                            topLeft = Offset(left, top),
                                            size = Size(w, h),
                                            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                                        )
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.85f),
                                            radius = minOf(w, h) * 0.14f,
                                            center = Offset(left + w / 2f, top + h / 2f)
                                        )
                                    }
                                }
                                "numbers" -> Canvas(modifier = Modifier.size(64.dp)) {
                                    val cell = size.minDimension / 3f
                                    for (i in 1..9) {
                                        val idx = i - 1
                                        val r = idx / 3
                                        val c = idx % 3
                                        val center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                                        drawCircle(
                                            color = Color.hsl((i * 47) % 360f, 0.52f, 0.54f),
                                            radius = cell * 0.40f,
                                            center = center
                                        )
                                        previewPaint.textSize = cell * 0.40f
                                        previewPaint.color = android.graphics.Color.WHITE
                                        val cy = center.y -
                                            (previewPaint.descent() + previewPaint.ascent()) / 2f
                                        drawContext.canvas.nativeCanvas.drawText(
                                            toBengaliNumeral(i), center.x, cy, previewPaint
                                        )
                                    }
                                }
                                else -> Canvas(modifier = Modifier.size(64.dp)) {
                                    val w = size.width * 0.82f
                                    val h = size.height * 0.82f
                                    val left = (size.width - w) / 2f
                                    val top = (size.height - h) / 2f
                                    drawRoundRect(
                                        color = primary,
                                        topLeft = Offset(left, top + h * 0.05f),
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
                                    )
                                    previewPaint.textSize = h * 0.62f
                                    previewPaint.color = android.graphics.Color.argb(
                                        255,
                                        (primaryInk.red * 255).toInt(),
                                        (primaryInk.green * 255).toInt(),
                                        (primaryInk.blue * 255).toInt()
                                    )
                                    val cy = top + h / 2f -
                                        (previewPaint.descent() + previewPaint.ascent()) / 2f
                                    drawContext.canvas.nativeCanvas.drawText(
                                        "?", left + w / 2f, cy, previewPaint
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = game.title,
                            fontFamily = Kalpurush,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(16),
                            lineHeight = leading(16),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = game.subtitle,
                            fontFamily = Kalpurush,
                            fontSize = textSize(12),
                            lineHeight = leading(12),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
            if (loadingMore || hasMore) {
                item(span = { GridItemSpan(2) }, key = "games_footer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp)
                            .testTag("games_load_more"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (loadingMore) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp))
                        } else {
                            TextButton(onClick = { loadMore() }) {
                                Text(
                                    text = t("আরও খেলা লোড করুন"),
                                    fontFamily = Kalpurush,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = textSize(14),
                                    lineHeight = leading(14)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
