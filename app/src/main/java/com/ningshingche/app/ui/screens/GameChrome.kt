package com.ningshingche.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.games.GameScoreStore
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlin.math.sin
import kotlin.random.Random

// Shared chrome for every mini-game: a welcome header naming the signed-in
// player, their locally saved best score, music/sound toggles, and (via
// [GameCelebration]) a confetti burst when a game is completed. The looping
// music starts when the bar appears and stops when it leaves composition.

@Composable
fun GameTopBar(
    title: String,
    userName: String,
    userId: String,
    gameKey: String,
    backTag: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val store = remember { GameScoreStore(context) }
    var soundOn by remember { mutableStateOf(GameAudio.soundEnabled) }
    var musicOn by remember { mutableStateOf(GameAudio.musicEnabled) }
    // Read straight from the local store so a freshly recorded best shows
    // as soon as the owning screen recomposes on finish.
    val best = store.best(userId, gameKey)

    DisposableEffect(Unit) {
        GameAudio.startMusic(context, gameKey)
        onDispose { GameAudio.stopMusic() }
    }
    LaunchedEffect(Unit) { GameAudio.play(context, "intro") }

    // The back button, the game name and the sound controls sit 32dp
    // below the top of every gameplay page.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 32.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                GameAudio.play(context, "tap")
                onBack()
            },
            modifier = Modifier.testTag(backTag)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("ফিরুন"))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(18),
                lineHeight = leading(18),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = t("স্বাগতম, {1}!", userName),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(13),
                lineHeight = leading(13),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
        if (best > 0) {
            Row(
                modifier = Modifier
                    .testTag("games_score_chip")
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = t("সেরা স্কোর {1}", toBengaliNumeral(best)),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        IconButton(
            onClick = {
                musicOn = !musicOn
                GameAudio.setMusicEnabled(context, musicOn)
                if (musicOn) GameAudio.startMusic(context, gameKey)
                GameAudio.play(context, "tap")
            },
            modifier = Modifier.testTag("games_music_toggle")
        ) {
            Icon(
                if (musicOn) Icons.Filled.MusicNote else Icons.Filled.VolumeOff,
                contentDescription = t("সঙ্গীত")
            )
        }
        IconButton(
            onClick = {
                soundOn = !soundOn
                GameAudio.setSoundEnabled(context, soundOn)
                GameAudio.play(context, "tap")
            },
            modifier = Modifier.testTag("games_sound_toggle")
        ) {
            Icon(
                if (soundOn) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                contentDescription = t("শব্দ")
            )
        }
    }
}

/**
 * Full-screen congratulation modal shown when a game is completed: big
 * confetti covers the whole screen behind a centered score card carrying
 * the score just earned (already stored locally by the owning screen) and
 * the player's best for this game. The card offers an immediate replay;
 * dismissing it (close button, back press or outside tap) returns to the
 * board, whose own result banner and buttons stay underneath.
 */
@Composable
fun GameCompletionModal(
    show: Boolean,
    celebrate: Boolean = true,
    title: String,
    message: String? = null,
    score: Int,
    bestScore: Int,
    onPlayAgain: () -> Unit,
    onClose: () -> Unit
) {
    if (!show) return
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            GameCelebration(show = celebrate, modifier = Modifier.fillMaxSize())
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .testTag("games_completion_modal")
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = title,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(26),
                        lineHeight = leading(26),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (message != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = message,
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(15),
                            lineHeight = leading(15),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = t("স্কোর"),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(14),
                        lineHeight = leading(14),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = toBengaliNumeral(score),
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(44),
                        lineHeight = leading(44),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("games_completion_score")
                    )
                    if (bestScore > 0) {
                        Text(
                            text = t("সেরা স্কোর {1}", toBengaliNumeral(bestScore)),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(15),
                            lineHeight = leading(15),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("games_completion_best")
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                GameAudio.play(context, "select")
                                onPlayAgain()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("games_completion_again_button")
                        ) {
                            Text(
                                text = t("আবার খেলুন"),
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(16),
                                lineHeight = leading(16)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                GameAudio.play(context, "tap")
                                onClose()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("games_completion_close_button")
                        ) {
                            Text(
                                text = t("বন্ধ করুন"),
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(16),
                                lineHeight = leading(16)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Confetti burst drawn over the game while [show] is true. */
@Composable
fun GameCelebration(show: Boolean, modifier: Modifier = Modifier) {
    if (!show) return
    val palette = listOf(
        Color(0xFFE91E63), Color(0xFF2196F3), Color(0xFFFFC107),
        Color(0xFF4CAF50), Color(0xFF9C27B0), Color(0xFFFF5722)
    )
    val pieces = remember(show) {
        val rnd = Random(20261228)
        List(170) { i ->
            ConfettiPiece(
                x = rnd.nextFloat(),
                delay = rnd.nextFloat() * 0.45f,
                speed = 0.55f + rnd.nextFloat() * 0.6f,
                color = palette[i % palette.size],
                size = 10f + rnd.nextFloat() * 18f,
                spin = (rnd.nextFloat() - 0.5f) * 720f,
                sway = 14f + rnd.nextFloat() * 36f
            )
        }
    }
    val transition = rememberInfiniteTransition(label = "confetti")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800), RepeatMode.Restart),
        label = "confettiFall"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        for (piece in pieces) {
            val local = ((progress - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) continue
            val y = -24f + (h + 48f) * local
            val x = piece.x * w + sin(local * 9f + piece.x * 40f) * piece.sway
            val fadeStart = 0.78f
            val alpha = if (local < fadeStart) 1f else 1f - (local - fadeStart) / (1f - fadeStart)
            rotate(piece.spin * local, pivot = Offset(x, y)) {
                drawRoundRect(
                    color = piece.color.copy(alpha = alpha.coerceIn(0f, 1f)),
                    topLeft = Offset(x - piece.size / 2, y - piece.size * 0.35f),
                    size = Size(piece.size, piece.size * 0.7f),
                    cornerRadius = CornerRadius(piece.size * 0.3f, piece.size * 0.3f)
                )
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val color: Color,
    val size: Float,
    val spin: Float,
    val sway: Float
)

/** Reads a game's stored best score locally for the completion score card. */
@Composable
fun rememberGameBestScore(userId: String, gameKey: String): Int {
    val context = LocalContext.current
    val store = remember { GameScoreStore(context) }
    return store.best(userId, gameKey)
}

/** Returns a recorder that saves a finished score locally for this user. */
@Composable
fun rememberGameScore(userId: String, gameKey: String): (Int) -> Int {
    val context = LocalContext.current
    val store = remember { GameScoreStore(context) }
    return remember(userId, gameKey, store) {
        { score: Int -> store.record(userId, gameKey, score) }
    }
}

/** Shown instead of a game when nobody is signed in: games are for
 * registered users only, so the gate offers the login screen. */
@Composable
fun GameLoginGate(onLoginClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.size(16.dp))
        Text(
            text = t("খেলা খেলতে লগইন করুন"),
            fontFamily = LocalAppFont.current,
            fontWeight = FontWeight.Bold,
            fontSize = textSize(20),
            lineHeight = leading(20),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.testTag("games_login_gate")
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = t("শুধু নিবন্ধিত ব্যবহারকারীরা খেলা খেলতে পারবেন।"),
            fontFamily = LocalAppFont.current,
            fontSize = textSize(15),
            lineHeight = leading(15),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.size(20.dp))
        Button(
            onClick = onLoginClick,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("games_login_button")
        ) {
            Text(
                text = t("লগইন করুন"),
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(16),
                lineHeight = leading(16)
            )
        }
    }
}
