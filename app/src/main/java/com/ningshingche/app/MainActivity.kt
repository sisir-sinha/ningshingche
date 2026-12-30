package com.ningshingche.app

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningshingche.app.data.model.AppThemeMode
import com.ningshingche.app.ui.editorial.EditorialPalettes
import com.ningshingche.app.data.model.ReaderPreferences
import com.ningshingche.app.games.GameAudio
import com.ningshingche.app.notifications.PushMessagingService
import com.ningshingche.app.notifications.routeFromLaunchIntent
import com.ningshingche.app.ui.editorial.EditorialTheme
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.family
import com.ningshingche.app.ui.i18n.LocalTranslations
import com.ningshingche.app.ui.i18n.Translations
import com.ningshingche.app.ui.i18n.TranslationTable
import com.ningshingche.app.ui.reader.EditorialReaderApp
import com.ningshingche.app.ui.reader.KeyboardHold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Host activity for the public reader.
 *
 * All navigation lives in [EditorialReaderApp]; this class owns the theme
 * (system / light / dark, read from DataStore) and the edge-to-edge window.
 *
 * The first-install steps are not decided here: they are a destination of the
 * reader's navigation (`ReaderRoute.FirstRun`), so the splash leads into them
 * rather than appearing after them.
 *
 * Keyboard: [enableEdgeToEdge] opts out of decor fitting, so `adjustResize`
 * does not shrink the window. The root [imePadding] lifts the entire app by
 * the software-keyboard height so every focused field stays visible.
 */
class MainActivity : ComponentActivity() {

    private val pendingRoute = MutableStateFlow<String?>(null)

    /**
     * Back is two-stage everywhere a keyboard can be up: the first press puts
     * the keyboard away and does nothing else; the next press does whatever
     * Back normally does on that screen. Screens compose their own Back
     * handlers, and the last one composed wins, so no screen-level handler
     * can promise this app-wide — intercepting the key here can, for the
     * button (gesture Back arrives through the dispatcher instead, where the
     * navigation host's own handler covers the handler-less screens).
     *
     * The forum reply box opts out while it is open ([KeyboardHold]): its
     * screen stages Back itself — keyboard first, through its WebView
     * editor, the only handle that can blur it, then the box, then the
     * screen — and its keyboard must survive taps elsewhere as well.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!KeyboardHold.active && event.action == KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0 && event.keyCode == KeyEvent.KEYCODE_BACK
        ) {
            val insets = ViewCompat.getRootWindowInsets(window.decorView)
            if (insets?.isVisible(WindowInsetsCompat.Type.ime()) == true) {
                WindowInsetsControllerCompat(window, window.decorView)
                    .hide(WindowInsetsCompat.Type.ime())
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRoute.value = routeFromLaunchIntent(intent)

        val app = (application as? NinghsingCheApp) ?: NinghsingCheApp.instance

        setContent {
            // Null until DataStore answers, so the language screen cannot flash
            // for a reader who answered that question long ago.
            val stored by app.preferencesRepository.readerPreferences
                .collectAsStateWithLifecycle(initialValue = null)
            val preferences = stored ?: ReaderPreferences()
            val coroutineScope = rememberCoroutineScope()

            val darkTheme = when (preferences.appThemeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            // The palette the reader picked in Settings, resolved once here and handed
            // to every screen through EditorialTheme. A preset is looked up by name; the
            // custom one is built from the wheel's hue and strength, which is why those
            // two numbers travel with the choice.
            val palette = EditorialPalettes.of(
                preferences.appPalette,
                preferences.customHue,
                preferences.customSaturation
            )

            // Interface language: the table shows immediately — the copy that
            // came with the app on a first run, the published one after that —
            // and a refresh runs whenever the reader switches language, so a
            // language file edited in the dashboard arrives without an app
            // update. Swapping is therefore instant and works offline.
            val language = preferences.contentLanguage
            val strings by app.translations.strings(language)
                .collectAsStateWithLifecycle()
            val table = TranslationTable(language = language, strings = strings)

            // Two ways to the same table. The composition local is for screens —
            // reading it is what makes them redraw when the reader swaps the
            // language. The static install is for the code a composable cannot
            // reach: click handlers, coroutines and the view models that build
            // the message a screen shows later. Both carry the same object.
            Translations.install(table)

            // The table reaches every screen from here, so no screen has to read
            // preferences or the repository itself.
            CompositionLocalProvider(
                LocalTranslations provides table,
                // The reader's chosen text face (Settings; Mekholi by default),
                // read by every Text that names its family.
                LocalAppFont provides preferences.appFont.family()
            ) {
                EditorialTheme(palette = palette, darkTheme = darkTheme) {
                    if (stored == null) return@EditorialTheme // first frame only
                    // The reader opens on the splash; a first install goes from
                    // there into the three-step flow (language, sign-in,
                    // notifications) inside the reader's own navigation, so the
                    // steps, their dots and the finish share one screen instead
                    // of being separate destinations reached from here.
                    Box(Modifier.fillMaxSize().imePadding()) {
                        EditorialReaderApp(
                            app = app,
                            isDark = darkTheme,
                            themeMode = preferences.appThemeMode,
                            pendingRoute = pendingRoute,
                            onPendingRouteConsumed = { pendingRoute.value = null },
                            onCycleTheme = {
                                // System (default) → Light → Dark → System …
                                coroutineScope.launch {
                                    val nextMode = when (preferences.appThemeMode) {
                                        AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                                        AppThemeMode.LIGHT -> AppThemeMode.DARK
                                        AppThemeMode.DARK -> AppThemeMode.SYSTEM
                                    }
                                    app.preferencesRepository.updateAppThemeMode(nextMode)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    /**
     * Foreground time is contributor points (migration 026), so the clock starts
     * and stops with the activity rather than with a screen: moving between
     * screens is one session, and leaving the app is the end of it.
     */
    override fun onStart() {
        super.onStart()
        (application as? NinghsingCheApp)?.appTimeTracker?.onForeground()
    }

    override fun onResume() {
        super.onResume()
        PushMessagingService.appResumed = true
        // Back in the foreground: a game bed paused while away carries on.
        GameAudio.resumeMusic()
    }

    override fun onPause() {
        PushMessagingService.appResumed = false
        // Not active any more (home, switcher, lock...): the game music
        // pauses with the app instead of playing on behind it.
        GameAudio.pauseMusic()
        super.onPause()
    }

    override fun onStop() {
        (application as? NinghsingCheApp)?.appTimeTracker?.onBackground()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRoute.value = routeFromLaunchIntent(intent)
    }
}
