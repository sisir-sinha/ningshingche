package com.ningshingche.app.ui.reader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** How long the reader has to press Back again for the app to actually exit. */
internal const val DOUBLE_BACK_EXIT_WINDOW_MS = 2_500L

/**
 * The visible screen's "scroll back to the top" action, if it has one.
 *
 * The app-level Back handler asks this before it pops or exits: a screen that
 * can still scroll up consumes the first Back press by scrolling to its top
 * (and returns true), so Back behaves as "up" first and only leaves (or exits)
 * once the reader is already at the top.
 */
class ScrollToTopRegistry {
    var action: (() -> Boolean)? by mutableStateOf(null)
        private set

    fun register(action: () -> Boolean): () -> Unit {
        this.action = action
        return { if (this.action === action) this.action = null }
    }
}

val LocalScrollToTopRegistry = staticCompositionLocalOf<ScrollToTopRegistry> { ScrollToTopRegistry() }

/**
 * Registers [action] for as long as this screen is composed. The action
 * returns true when it consumed the Back press (it scrolled to the top).
 */
@Composable
internal fun RegisterScrollToTop(action: () -> Boolean) {
    val registry = LocalScrollToTopRegistry.current
    val latest by rememberUpdatedState(action)
    DisposableEffect(Unit) {
        val unregister = registry.register { latest() }
        onDispose { unregister() }
    }
}

/**
 * Occasional Play Store review prompt on the way out.
 *
 * Shown only on every [SHOW_EVERY]-th exit and at most once per
 * [COOLDOWN_MS], so leaving the app does not suddenly throw a store page at
 * the reader every time. Qualifying exits open the store listing (the
 * `market://` intent where the Play Store app exists, the web URL otherwise).
 */
object ExitReviewPrompt {
    private const val PREFS = "exit_review_prompt"
    private const val KEY_EXIT_COUNT = "exit_count"
    private const val KEY_LAST_SHOWN_MS = "last_shown_ms"

    const val SHOW_EVERY = 3
    const val COOLDOWN_MS = 3L * 24 * 60 * 60 * 1000

    fun shouldShow(exitCount: Int, lastShownMs: Long, nowMs: Long): Boolean =
        exitCount > 0 && exitCount % SHOW_EVERY == 0 &&
            (lastShownMs == 0L || nowMs - lastShownMs >= COOLDOWN_MS)

    fun maybeOpenPlayStore(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val exitCount = prefs.getInt(KEY_EXIT_COUNT, 0) + 1
        prefs.edit().putInt(KEY_EXIT_COUNT, exitCount).apply()
        if (!shouldShow(exitCount, prefs.getLong(KEY_LAST_SHOWN_MS, 0L), nowMs)) return
        prefs.edit().putLong(KEY_LAST_SHOWN_MS, nowMs).apply()

        val pkg = context.packageName
        val newTask = context !is Activity
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(market) }.isSuccess
        if (!opened) {
            val web = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            ).apply { if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(web) }
        }
    }
}
