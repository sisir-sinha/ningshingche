package com.ningshingche.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ningshingche.app.data.remote.UserNotificationRecord
import com.ningshingche.app.notifications.LiveSeenStore
import com.ningshingche.app.notifications.liveNotificationText
import com.ningshingche.app.ui.editorial.EditorialShape
import com.ningshingche.app.ui.editorial.EditorialSpace
import com.ningshingche.app.ui.i18n.tNow
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.textSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val LIVE_POLL_MS = 8_000L
private const val LIVE_BACKGROUND_MS = 45_000L
private const val LIVE_TOAST_MS = 5_000L
private const val LIVE_TOAST_VISIBLE = 3

/**
 * The app's live channel for one reader's notices (060–062).
 *
 * The server writes a row the moment something happens; this center reads
 * the unread ones back — at once on entering, then every few seconds while
 * the app is in front of the reader, and again the moment the app returns
 * to the front. Seen/unseen is kept on this device as well (LiveSeenStore):
 * whatever was already waiting at the first look is recorded as history, so
 * a fresh install never resurrects old notices as unread. Everything
 * arriving after that raises a toast, and a toast that has spent its
 * seconds (or was crossed away, or tapped) — like a bell row tapped — is
 * declared seen here and marked read on the server: seen is seen.
 */
class LiveNotificationCenter(
    private val fetchUnread: suspend () -> List<UserNotificationRecord>,
    private val markRead: suspend (String) -> Unit,
    private val scope: CoroutineScope,
    /** Every arrival also becomes an Android tray notice at once (063+). */
    private val announceTray: (List<UserNotificationRecord>) -> Unit = {},
    /** This device's seen memory (063+): what the bell may still badge. */
    private val seenStore: LiveSeenStore
) {
    /** Toasts on screen or waiting their turn, oldest first. */
    var toasts by mutableStateOf<List<UserNotificationRecord>>(emptyList())
        private set

    /** Everything still unread, for the home bell's list and badge. */
    var unseen by mutableStateOf<List<UserNotificationRecord>>(emptyList())
        private set

    private val knownIds = mutableSetOf<String>()
    private var localSeen: Set<String> = seenStore.seenIds()
    // This session's first read primes knownIds without toasting, so a
    // process restart never re-toasts what was already waiting.
    private var sessionBaselined = false
    private val gate = Mutex()

    suspend fun refresh(inForeground: Boolean) = gate.withLock {
        val fresh = runCatching { fetchUnread() }.getOrDefault(emptyList())
        // What this device has already declared seen never badges again,
        // whatever the server still holds unread.
        val visible = fresh.filter { it.id.isNotBlank() && it.id !in localSeen }
        if (!seenStore.isBaselined()) {
            // First look on this install: everything waiting is history.
            // Record it seen on this device, so a reinstall (or a first
            // sign-in) starts from a clean bell, and toast nothing.
            val ids = fresh.map { it.id }
            localSeen = localSeen + ids
            seenStore.markSeen(ids)
            seenStore.setBaselined()
            unseen = emptyList()
            knownIds.clear()
        } else {
            unseen = visible
            val arrivals = if (sessionBaselined) {
                visible.filter { it.id !in knownIds }
            } else {
                emptyList()
            }
            knownIds.clear()
            knownIds.addAll(visible.map { it.id })
            if (arrivals.isNotEmpty()) {
                val live = arrivals.filter {
                    it.isForumLive || it.isArticleLive || it.isFollowedArticle || it.isNewFollower
                }
                if (live.isNotEmpty()) {
                    // The tray sees every arrival at once, in front or away;
                    // the in-app toast joins only while the reader is looking.
                    announceTray(live)
                    if (inForeground) {
                        toasts = toasts + live
                    }
                }
            }
        }
        sessionBaselined = true
    }

    /**
     * Declared seen — on this device at once, and on the server behind it.
     * A toast that spent its seconds, was crossed away or tapped, and a
     * bell row that was tapped, all land here exactly once.
     */
    fun declareSeen(id: String) {
        if (id.isBlank()) return
        if (id !in localSeen) {
            localSeen = localSeen + id
            seenStore.markSeen(listOf(id))
        }
        toasts = toasts.filterNot { it.id == id }
        unseen = unseen.filterNot { it.id == id }
        knownIds.remove(id)
        scope.launch { runCatching { markRead(id) } }
    }

    /** A toast spent its seconds, was crossed away, or was tapped: seen. */
    fun onToastFinished(id: String) = declareSeen(id)

    /** Tapped: the same, right now, and the record for the jump. */
    fun open(id: String): UserNotificationRecord? {
        val record = toasts.firstOrNull { it.id == id }
            ?: unseen.firstOrNull { it.id == id }
        if (record != null) onToastFinished(id)
        return record
    }

    /** Signed out (or the account changed): nothing of theirs stays lit,
     *  and this device's seen memory starts clean for the next reader. */
    fun reset() {
        toasts = emptyList()
        unseen = emptyList()
        knownIds.clear()
        localSeen = emptySet()
        sessionBaselined = false
        seenStore.clear()
    }
}

/**
 * The toasts themselves, at the top of whatever the reader is doing: 90%
 * wide, one small text line, a cross to wave it away. Each stays five
 * seconds — counted only while the app is actually in front of the
 * reader, so a toast that is waiting when the app goes away is still
 * whole when the reader comes back. Up to [LIVE_TOAST_VISIBLE] at a
 * time; the rest queue behind them, each with its own five seconds.
 */
@Composable
fun LiveNotificationHost(
    center: LiveNotificationCenter,
    onOpen: (UserNotificationRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val resumedNow = rememberUpdatedState(resumed)

    LaunchedEffect(center) {
        center.refresh(resumedNow.value)
        while (true) {
            // In front: a few seconds. Away but still alive: a slower read,
            // so the tray still lands promptly without a constant vigil;
            // the periodic worker backstops a process the system has gone.
            delay(if (resumedNow.value) LIVE_POLL_MS else LIVE_BACKGROUND_MS)
            center.refresh(resumedNow.value)
        }
    }
    // Back in front: read at once, so nothing that arrived while away
    // waits for the next tick to be noticed.
    LaunchedEffect(resumed) {
        if (resumed) center.refresh(true)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(EditorialSpace.xs)
    ) {
        center.toasts.take(LIVE_TOAST_VISIBLE).forEach { record ->
            key(record.id) {
                LiveToastCard(
                    record = record,
                    resumedNow = resumedNow,
                    onOpen = {
                        val opened = center.open(record.id)
                        if (opened != null) onOpen(opened)
                    },
                    onFinished = { center.onToastFinished(record.id) }
                )
            }
        }
    }
}

@Composable
private fun LiveToastCard(
    record: UserNotificationRecord,
    resumedNow: State<Boolean>,
    onOpen: () -> Unit,
    onFinished: () -> Unit
) {
    val density = LocalDensity.current
    val hiddenPx = remember(record.id) { with(density) { -178.dp.toPx() } }
    val drop = remember(record.id) { Animatable(hiddenPx) }
    val fade = remember(record.id) { Animatable(0f) }
    var leaving by remember(record.id) { mutableStateOf(false) }

    // In from the top, out to the top: the same short slide both ways.
    LaunchedEffect(record.id) {
        drop.animateTo(0f, tween(320))
    }
    LaunchedEffect(record.id) {
        fade.animateTo(1f, tween(220))
    }
    LaunchedEffect(record.id) {
        var waitedMs = 0L
        while (waitedMs < LIVE_TOAST_MS) {
            delay(100)
            if (resumedNow.value) waitedMs += 100
        }
        leaving = true
    }
    LaunchedEffect(leaving) {
        if (leaving) {
            drop.animateTo(hiddenPx, tween(280))
            fade.animateTo(0f, tween(200))
            onFinished()
        }
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(EditorialShape.thumb),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .graphicsLayer { translationY = drop.value; alpha = fade.value }
            .testTag("live_toast")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = EditorialSpace.md,
                end = EditorialSpace.xs,
                top = EditorialSpace.sm,
                bottom = EditorialSpace.sm
            )
        ) {
            Text(
                text = liveNotificationText(record),
                fontFamily = LocalAppFont.current,
                fontSize = textSize(13.5),
                lineHeight = leading(13.5),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onOpen,
                contentPadding = PaddingValues(
                    horizontal = EditorialSpace.sm,
                    vertical = EditorialSpace.xxs
                ),
                modifier = Modifier.testTag("live_toast_see")
            ) {
                Text(
                    text = tNow("দেখুন"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(13),
                    lineHeight = leading(13),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = { leaving = true },
                modifier = Modifier
                    .size(28.dp)
                    .testTag("live_toast_close")
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = tNow("বন্ধ করুন"),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
