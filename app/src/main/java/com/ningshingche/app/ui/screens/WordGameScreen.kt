package com.ningshingche.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ningshingche.app.NinghsingCheApp
import com.ningshingche.app.games.WordEntry
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.games.GameDatasetStore
import com.ningshingche.app.games.GameScoreStore
import com.ningshingche.app.games.WordLogic
import com.ningshingche.app.ui.editorial.toBengaliNumeral
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.delay

/**
 * শব্দজট: a Bengali word arrives shuffled onto letter tiles; tap the
 * tiles into the slots above to rebuild it from the hint. Tiles are
 * letter-clusters (see [WordLogic.clustersOf]) so conjuncts like ক্ষ
 * stay in one piece. A wrong spelling clears the slots, a right one
 * scores and deals the next word. Words are dealt from
 * `assets/games/word_bank.csv` without repeating until the level's
 * bank is exhausted (seen words are remembered per user and level).
 * All state changes are taps — the only timer is the steady clock.
 *
 * The bank comes from Supabase when it can (migration 075, editable in
 * the web dashboard): the last good copy is cached on the device, the
 * shipped CSV is the first-install fallback, and a fresh fetch only
 * changes what future deals draw from — the word on screen stays dealt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordGameScreen(
    userName: String,
    userId: String,
    onBackClick: () -> Unit
) {
    var level by remember { mutableIntStateOf(1) }
    val context = LocalContext.current
    val recordScore = rememberGameScore(userId, GameScoreStore.GAME_WORD)
    var wordBank by remember {
        mutableStateOf(
            GameDatasetStore.loadWords(context)
                ?: loadWordBank(context).ifEmpty { WordLogic.FALLBACK_WORDS }
        )
    }
    LaunchedEffect(Unit) {
        val client = runCatching { NinghsingCheApp.instance.supabaseClient }.getOrNull()
            ?: return@LaunchedEffect
        val fresh = client.getWordTangleWords().getOrNull()
        if (!fresh.isNullOrEmpty()) {
            GameDatasetStore.saveWords(context, fresh)
            if (fresh != wordBank) wordBank = fresh
        }
    }
    val opening = remember(userId) {
        val seenAtOpen = loadSeenWordIds(context, userId, 1)
        val dealt = WordLogic.nextWord(wordBank, seenAtOpen, 1)
        saveSeenWordIds(context, userId, 1, dealt.second)
        dealt
    }
    var seenIds by remember { mutableStateOf(opening.second) }
    var entry by remember { mutableStateOf(opening.first) }
    var tiles by remember { mutableStateOf(WordLogic.shuffledClusters(entry)) }
    var slots by remember { mutableStateOf<List<Int?>>(List(WordLogic.clustersOf(entry.word).size) { null }) }
    var score by remember { mutableIntStateOf(0) }
    var mistakes by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(0) }
    // 0 playing, 1 just spelled right, 2 just spelled wrong.
    var feedback by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            seconds++
        }
    }

    fun startRound(next: WordEntry) {
        entry = next
        tiles = WordLogic.shuffledClusters(next)
        slots = List(WordLogic.clustersOf(next.word).size) { null }
        feedback = 0
    }

    /** Deals the next unseen word of [forLevel] and remembers it, so no
     *  word repeats until the level's bank is exhausted. */
    fun dealNext(forLevel: Int, seen: Set<Int>) {
        val dealt = WordLogic.nextWord(wordBank, seen, forLevel)
        seenIds = dealt.second
        saveSeenWordIds(context, userId, forLevel, dealt.second)
        startRound(dealt.first)
    }

    LaunchedEffect(feedback) {
        if (feedback == 1) {
            delay(1000)
            dealNext(level, seenIds)
        } else if (feedback == 2) {
            delay(900)
            slots = List(slots.size) { null }
            feedback = 0
        }
    }

    fun tapTile(tileIndex: Int) {
        if (feedback != 0) return
        if (slots.contains(tileIndex)) {
            GameAudio.play(context, "wrong")
            return
        }
        val emptySlot = slots.indexOfFirst { it == null }
        if (emptySlot < 0) {
            GameAudio.play(context, "wrong")
            return
        }
        val nextSlots = slots.mapIndexed { i, value -> if (i == emptySlot) tileIndex else value }
        slots = nextSlots
        GameAudio.play(context, "tap")
        if (nextSlots.none { it == null }) {
            val placed = nextSlots.mapNotNull { slot -> slot?.let { tiles[it] } }
            if (WordLogic.isCorrect(entry, placed)) {
                feedback = 1
                score++
                GameAudio.play(context, "correct")
            } else {
                feedback = 2
                mistakes++
                GameAudio.play(context, "wrong")
            }
        }
    }

    fun tapSlot(slotIndex: Int) {
        if (feedback != 0) return
        if (slots[slotIndex] == null) {
            GameAudio.play(context, "wrong")
            return
        }
        slots = slots.mapIndexed { i, value -> if (i == slotIndex) null else value }
        GameAudio.play(context, "select")
    }

    val slotTextSize = if (slots.size <= 4) 26 else 20

    Scaffold(
        topBar = {
            GameTopBar(
                title = t("শব্দজট"),
                userName = userName,
                userId = userId,
                gameKey = GameScoreStore.GAME_WORD,
                backTag = "word_back_button",
                onBack = {
                    if (score > 0) recordScore(score)
                    onBackClick()
                }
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (option in listOf(1, 2, 3)) {
                    val active = option == level
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                GameAudio.play(context, "select")
                                if (option != level) {
                                    level = option
                                    dealNext(option, loadSeenWordIds(context, userId, option))
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .testTag("word_level_$option"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (option) {
                                1 -> t("সহজ")
                                2 -> t("মাঝারি")
                                else -> t("কঠিন")
                            },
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

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WordStatChip(
                    label = t("সময়"),
                    value = formatClock(seconds),
                    tag = "word_clock",
                    modifier = Modifier.weight(1f)
                )
                WordStatChip(
                    label = t("স্কোর"),
                    value = toBengaliNumeral(score),
                    tag = "word_score",
                    modifier = Modifier.weight(1f)
                )
                WordStatChip(
                    label = t("ভুল"),
                    value = toBengaliNumeral(mistakes),
                    tag = "word_mistakes",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(16.dp))

            // The answer slots: filled ones give their tile back on tap.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("word_board"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slots.forEachIndexed { slotIndex, tileIndex ->
                    val filled = tileIndex != null
                    val slotColor = when {
                        feedback == 1 -> MaterialTheme.colorScheme.primaryContainer
                        feedback == 2 -> MaterialTheme.colorScheme.errorContainer
                        filled -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.surface
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(slotColor)
                            .border(
                                1.5.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { tapSlot(slotIndex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (filled) {
                            Text(
                                text = tiles[tileIndex!!],
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Bold,
                                fontSize = textSize(slotTextSize),
                                lineHeight = leading(slotTextSize),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = entry.category,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = textSize(12),
                        lineHeight = leading(12),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = entry.hint,
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(15),
                    lineHeight = leading(15),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("word_hint")
                )
            }

            Spacer(Modifier.height(18.dp))

            // The shuffled tiles; a placed tile stays in its row, dimmed.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("word_tiles"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tiles.forEachIndexed { tileIndex, cluster ->
                    val used = slots.contains(tileIndex)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (used) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.primary
                            )
                            .clickable { tapTile(tileIndex) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cluster,
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = textSize(slotTextSize),
                            lineHeight = leading(slotTextSize),
                            color = if (used) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = when (feedback) {
                    1 -> t("ঠিক হয়েছে!")
                    2 -> t("ভুল হলো, আবার চেষ্টা করুন")
                    else -> t("অক্ষর সাজিয়ে শব্দ বানান")
                },
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Bold,
                fontSize = textSize(16),
                lineHeight = leading(16),
                color = when (feedback) {
                    1 -> MaterialTheme.colorScheme.primary
                    2 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("word_status")
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    GameAudio.play(context, "select")
                    dealNext(level, seenIds)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("word_new_button")
            ) {
                Text(
                    text = t("নতুন শব্দ"),
                    fontFamily = LocalAppFont.current,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize(15),
                    lineHeight = leading(15)
                )
            }
        }
        GameCelebration(show = feedback == 1)
        }
    }
}

@Composable
private fun WordStatChip(label: String, value: String, tag: String, modifier: Modifier = Modifier) {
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

private fun loadWordBank(context: android.content.Context): List<WordEntry> {
    return try {
        val text = context.assets.open("games/word_bank.csv")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        WordLogic.parseCsv(text)
    } catch (_: Exception) {
        emptyList()
    }
}

private fun loadSeenWordIds(context: android.content.Context, userId: String, level: Int): Set<Int> {
    val raw = context.applicationContext
        .getSharedPreferences(GameScoreStore.PREFS, android.content.Context.MODE_PRIVATE)
        .getString("word_seen_${userId}_$level", "") ?: ""
    if (raw.isBlank()) return emptySet()
    return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
}

private fun saveSeenWordIds(context: android.content.Context, userId: String, level: Int, seen: Set<Int>) {
    context.applicationContext
        .getSharedPreferences(GameScoreStore.PREFS, android.content.Context.MODE_PRIVATE)
        .edit()
        .putString("word_seen_${userId}_$level", seen.joinToString(","))
        .apply()
}

private fun formatClock(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val secondsPart = totalSeconds % 60
    fun two(n: Int): String {
        val s = toBengaliNumeral(n)
        return if (s.length < 2) toBengaliNumeral(0) + s else s
    }
    return "${two(minutes)}:${two(secondsPart)}"
}

