package com.ningshingche.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.Kalpurush
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize

/**
 * The games shelf: offline mini-games drawn entirely with Android's core
 * Canvas APIs (compose's Canvas + android.graphics) — no engine, no image
 * assets. Each game keeps its rules in a plain-Kotlin engine under
 * `games/` and its board here; the drawing is faked pseudo-3D (sheen,
 * shade, offset shadows) so a frame costs a handful of rects.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamesScreen(
    onBackClick: () -> Unit,
    onOpenPuzzle: () -> Unit,
    onOpenChess: () -> Unit
) {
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("games_hub"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GameCard(
                title = t("স্লাইডিং পাজল"),
                subtitle = t("টাইল সরিয়ে ক্রমে সাজান"),
                testTag = "games_puzzle_card",
                onClick = onOpenPuzzle
            ) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    val cell = size.minDimension / 3f
                    val gap = cell * 0.08f
                    val hues = listOf(14f, 38f, 96f, 168f, 205f, 262f, 322f, 44f)
                    for (i in 0..7) {
                        val r = i / 3
                        val c = i % 3
                        drawRoundRect(
                            color = Color.hsl(hues[i], 55f, 52f),
                            topLeft = Offset(c * cell + gap, r * cell + gap),
                            size = Size(cell - gap * 2, cell - gap * 2),
                            cornerRadius = CornerRadius(cell * 0.18f, cell * 0.18f)
                        )
                    }
                }
            }
            GameCard(
                title = t("দাবা"),
                subtitle = t("কম্পিউটারের বিপক্ষে দাবা খেলুন"),
                testTag = "games_chess_card",
                onClick = onOpenChess
            ) {
                Canvas(modifier = Modifier.size(64.dp)) {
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
            }
        }
    }
}

@Composable
private fun GameCard(
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    preview: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        1.5.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                preview()
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = Kalpurush,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(19),
                    lineHeight = leading(19),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    fontFamily = Kalpurush,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(2.dp))
        }
    }
}
