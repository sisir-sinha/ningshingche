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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.games.GameScoreStore
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.Kalpurush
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
        GameAudio.startMusic(context)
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
                fontFamily = Kalpurush,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(18),
                lineHeight = leading(18),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = t("স্বাগতম, {1}!", userName),
                fontFamily = Kalpurush,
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
                    fontFamily = Kalpurush,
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
                if (musicOn) GameAudio.startMusic(context)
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
        List(90) { i ->
            ConfettiPiece(
                x = rnd.nextFloat(),
                delay = rnd.nextFloat() * 0.45f,
                speed = 0.55f + rnd.nextFloat() * 0.6f,
                color = palette[i % palette.size],
                size = 5f + rnd.nextFloat() * 8f,
                spin = (rnd.nextFloat() - 0.5f) * 720f,
                sway = 10f + rnd.nextFloat() * 24f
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
            fontFamily = Kalpurush,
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
            fontFamily = Kalpurush,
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
                fontFamily = Kalpurush,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(16),
                lineHeight = leading(16)
            )
        }
    }
}
