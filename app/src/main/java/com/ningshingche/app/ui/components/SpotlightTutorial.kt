package com.ningshingche.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.BrandGoldLight
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.PanelDeep
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize

/**
 * Records where a control sits, in root coordinates, so a tutorial
 * spotlight can cut a hole around the real control instead of guessing.
 * [active] mutes copies that must not claim the anchor (lazy-list neighbours,
 * pager pages that are not showing).
 */
fun Modifier.spotlightAnchor(
    key: String,
    targets: MutableMap<String, Rect>,
    active: Boolean = true
): Modifier =
    if (!active) this else onGloballyPositioned { targets[key] = it.boundsInRoot() }

/** One step of a guided-page tutorial: an optional anchor key plus copy. */
data class SpotlightTutorialStep(
    val targetKey: String?,
    val title: String,
    val body: String
)

/**
 * The shared spotlight walkthrough used by guided pages (the music player
 * keeps its own, older copy): a dim scrim with a gold-ringed hole over the
 * step's control and the explanation card parked beside it. Shown only
 * while its host page is on screen — these guides never appear at app
 * start. Tapping outside the card advances, the card's buttons do the same
 * explicitly, and Back skips the rest; finishing always persists, wherever
 * it exits, because the host owns the completion flag.
 */
@Composable
fun SpotlightTutorialOverlay(
    step: SpotlightTutorialStep,
    stepIndex: Int,
    stepCount: Int,
    targets: Map<String, Rect>,
    testTag: String,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    BackHandler { onSkip() }
    val rect = step.targetKey?.let { targets[it] }
    var cardHeightPx by remember { mutableFloatStateOf(0f) }
    var cardRect by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag(testTag)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(stepIndex) {
                    detectTapGestures(onTap = { offset ->
                        val insideCard = cardRect?.let {
                            offset.x >= it.left && offset.x <= it.right &&
                                offset.y >= it.top && offset.y <= it.bottom
                        } ?: false
                        if (!insideCard) onNext()
                    })
                }
        ) {
            val hole = rect?.let {
                Rect(it.left - 26f, it.top - 26f, it.right + 26f, it.bottom + 26f)
            }
            val path = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                if (hole != null) {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            hole,
                            CornerRadius(20f, 20f)
                        )
                    )
                }
            }
            drawPath(path, Color.Black.copy(alpha = 0.74f))
            if (hole != null) {
                drawRoundRect(
                    color = BrandGoldLight,
                    topLeft = hole.topLeft,
                    size = hole.size,
                    cornerRadius = CornerRadius(20f, 20f),
                    style = Stroke(width = 2.5f)
                )
            }
        }

        val cardWidth = (maxWidth - 32.dp).coerceAtMost(330.dp)
        val measuredHeight = with(density) { cardHeightPx.toDp() }
        val estimatedHeight = if (measuredHeight > 0.dp) measuredHeight else 210.dp
        val xDp = if (rect == null) {
            (maxWidth - cardWidth) / 2
        } else {
            with(density) { rect.left.toDp() }
                .coerceIn(16.dp, (maxWidth - cardWidth - 16.dp).coerceAtLeast(16.dp))
        }
        val belowY = if (rect == null) {
            (maxHeight - estimatedHeight) / 2
        } else {
            with(density) { rect.bottom.toDp() } + 34.dp
        }
        val yDp = if (rect != null && belowY + estimatedHeight > maxHeight - 16.dp) {
            (with(density) { rect.top.toDp() } - estimatedHeight - 34.dp).coerceAtLeast(16.dp)
        } else {
            belowY.coerceIn(16.dp, (maxHeight - estimatedHeight - 16.dp).coerceAtLeast(16.dp))
        }

        Surface(
            modifier = Modifier
                .width(cardWidth)
                .offset {
                    IntOffset(
                        with(density) { xDp.toPx() }.toInt(),
                        with(density) { yDp.toPx() }.toInt()
                    )
                }
                .onGloballyPositioned {
                    cardRect = it.boundsInRoot()
                    cardHeightPx = it.size.height.toFloat()
                },
            shape = RoundedCornerShape(20.dp),
            color = PanelDeep,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                BrandGoldLight.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = t("ধাপ {1} / {2}", (stepIndex + 1).toString(), stepCount.toString()),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(11.5),
                    lineHeight = leading(11.5),
                    color = BrandGoldLight
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = step.title,
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(17),
                    lineHeight = leading(17),
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = step.body,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(13.5),
                    lineHeight = leading(20),
                    color = Color.White.copy(alpha = 0.82f)
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onSkip) {
                        Text(
                            text = t("এড়িয়ে যান"),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(13.5),
                            lineHeight = leading(13.5),
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onNext) {
                        Text(
                            text = if (stepIndex >= stepCount - 1) t("শেষ করুন") else t("পরবর্তী"),
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(13.5),
                            lineHeight = leading(13.5)
                        )
                    }
                }
            }
        }
    }
}
