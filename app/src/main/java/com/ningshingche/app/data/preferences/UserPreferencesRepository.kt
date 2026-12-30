package com.ningshingche.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ningshingche.app.data.model.AppFontChoice
import com.ningshingche.app.data.model.AppPalette
import com.ningshingche.app.data.model.AppThemeMode
import com.ningshingche.app.data.model.ContentLanguage
import com.ningshingche.app.data.model.PdfFitMode
import com.ningshingche.app.data.model.PdfReaderSettings
import com.ningshingche.app.data.model.ReaderPreferences
import com.ningshingche.app.data.model.ReaderThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.catch
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ningshingche_settings")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val FONT_SIZE = floatPreferencesKey("font_size")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val APP_PALETTE = stringPreferencesKey("app_palette")
        val APP_FONT = stringPreferencesKey("app_font")
        val CUSTOM_HUE = intPreferencesKey("custom_hue")
        val CUSTOM_SATURATION = intPreferencesKey("custom_saturation")
        val CONTENT_LANGUAGE = stringPreferencesKey("content_language")
        val LANGUAGE_CHOSEN = booleanPreferencesKey("language_chosen")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val NOTIF_NEW_ARTICLES = booleanPreferencesKey("notif_new_articles")
        val NOTIF_FEATURED = booleanPreferencesKey("notif_featured")
        val NOTIF_VIDEOS = booleanPreferencesKey("notif_videos")
        val NOTIF_PDFS = booleanPreferencesKey("notif_pdfs")
        val NOTIF_SYSTEM = booleanPreferencesKey("notif_system")
        val NOTIF_OTHER = booleanPreferencesKey("notif_other")
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val TERMS_ACCEPTED = booleanPreferencesKey("terms_accepted")
        val TERMS_VERSION = stringPreferencesKey("terms_version")
        val MUSIC_TUTORIAL_COMPLETE = booleanPreferencesKey("music_tutorial_complete")
        val FORUM_TUTORIAL_COMPLETE = booleanPreferencesKey("forum_tutorial_complete")
        val DASHBOARD_TUTORIAL_COMPLETE = booleanPreferencesKey("dashboard_tutorial_complete")
        val HOME_TUTORIAL_COMPLETE = booleanPreferencesKey("home_tutorial_complete")
        val POLICIES_VERSION = stringPreferencesKey("policies_version")
        val PDF_BOOK_VIEW = booleanPreferencesKey("pdf_book_view")
        val PDF_NIGHT = booleanPreferencesKey("pdf_night")
        val PDF_SNAP = booleanPreferencesKey("pdf_snap")
        val PDF_DOUBLE_TAP = booleanPreferencesKey("pdf_double_tap")
        val PDF_ANNOTATIONS = booleanPreferencesKey("pdf_annotations")
        val PDF_KEEP_SCREEN = booleanPreferencesKey("pdf_keep_screen")
        val PDF_SCROLL_HANDLE = booleanPreferencesKey("pdf_scroll_handle")
        val PDF_SPACING = intPreferencesKey("pdf_spacing")
        val PDF_FIT = stringPreferencesKey("pdf_fit")
    }

    val readerPreferences: Flow<ReaderPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                emit(emptyPreferences())
            }
        }
        .map { preferences ->
        val fontSize = preferences[Keys.FONT_SIZE] ?: 18f
        val lineSpacing = preferences[Keys.LINE_SPACING] ?: 1.6f
        val themeModeStr = preferences[Keys.THEME_MODE] ?: ReaderThemeMode.PAPER.name
        val themeMode = try {
            ReaderThemeMode.valueOf(themeModeStr)
        } catch (_: Exception) {
            ReaderThemeMode.PAPER
        }
        // Default is Dark. A reader who wants the phone's own setting, or daylight,
        // asks for it in Settings; DARK is what this app is designed around.
        val appThemeModeStr = preferences[Keys.APP_THEME_MODE] ?: AppThemeMode.DARK.name
        val appThemeMode = try {
            AppThemeMode.valueOf(appThemeModeStr)
        } catch (_: Exception) {
            AppThemeMode.DARK
        }
        // Default is the app's own palette, নীলা-কালি.
        val appPaletteStr = preferences[Keys.APP_PALETTE] ?: AppPalette.INDIGO.name
        val appPalette = try {
            AppPalette.valueOf(appPaletteStr)
        } catch (_: Exception) {
            AppPalette.INDIGO
        }
        // Default is Mekholi, the face the app ships drawing with.
        val appFontStr = preferences[Keys.APP_FONT] ?: AppFontChoice.MEKHOLI.name
        val appFont = try {
            AppFontChoice.valueOf(appFontStr)
        } catch (_: Exception) {
            AppFontChoice.MEKHOLI
        }
        val customHue = preferences[Keys.CUSTOM_HUE] ?: AppPalette.DEFAULT_CUSTOM_HUE
        val customSaturation = preferences[Keys.CUSTOM_SATURATION] ?: AppPalette.DEFAULT_CUSTOM_SATURATION
        // Default is Bengali: the interface as originally written.
        val languageChosen = preferences[Keys.LANGUAGE_CHOSEN] ?: false
        val contentLanguageStr = preferences[Keys.CONTENT_LANGUAGE] ?: ContentLanguage.BENGALI.name
        val contentLanguage = try {
            ContentLanguage.valueOf(contentLanguageStr)
        } catch (_: Exception) {
            ContentLanguage.BENGALI
        }
        val ttsSpeed = preferences[Keys.TTS_SPEED] ?: 1.0f
        val notifEnabled = preferences[Keys.NOTIF_ENABLED] ?: true
        val notifNew = preferences[Keys.NOTIF_NEW_ARTICLES] ?: true
        val notifFeatured = preferences[Keys.NOTIF_FEATURED] ?: true
        val notifVideos = preferences[Keys.NOTIF_VIDEOS] ?: true
        val notifPdfs = preferences[Keys.NOTIF_PDFS] ?: true
        val notifSystem = preferences[Keys.NOTIF_SYSTEM] ?: true
        val notifOther = preferences[Keys.NOTIF_OTHER] ?: true
        val onboardingComplete = preferences[Keys.ONBOARDING_COMPLETE] ?: false
        val termsAccepted = preferences[Keys.TERMS_ACCEPTED] ?: false
        val termsVersion = preferences[Keys.TERMS_VERSION] ?: ""
        val musicTutorialComplete = preferences[Keys.MUSIC_TUTORIAL_COMPLETE] ?: false
        val forumTutorialComplete = preferences[Keys.FORUM_TUTORIAL_COMPLETE] ?: false
        val dashboardTutorialComplete = preferences[Keys.DASHBOARD_TUTORIAL_COMPLETE] ?: false
        val homeTutorialComplete = preferences[Keys.HOME_TUTORIAL_COMPLETE] ?: false
        val policiesVersion = preferences[Keys.POLICIES_VERSION] ?: ""

        ReaderPreferences(
            fontSizeSp = fontSize,
            lineSpacingMultiplier = lineSpacing,
            themeMode = themeMode,
            appThemeMode = appThemeMode,
            appPalette = appPalette,
            appFont = appFont,
            customHue = customHue,
            customSaturation = customSaturation,
            contentLanguage = contentLanguage,
            languageChosen = languageChosen,
            ttsSpeed = ttsSpeed,
            notificationsEnabled = notifEnabled,
            notificationNewArticles = notifNew,
            notificationFeatured = notifFeatured,
            notificationVideos = notifVideos,
            notificationPdfs = notifPdfs,
            notificationSystem = notifSystem,
            notificationOther = notifOther,
            onboardingComplete = onboardingComplete,
            termsAccepted = termsAccepted,
            termsAcceptedVersion = termsVersion,
            musicTutorialComplete = musicTutorialComplete,
            forumTutorialComplete = forumTutorialComplete,
            dashboardTutorialComplete = dashboardTutorialComplete,
            homeTutorialComplete = homeTutorialComplete,
            policiesAcceptedVersion = policiesVersion
        )
    }




    suspend fun updateAppThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[Keys.APP_THEME_MODE] = mode.name
        }
    }

    /** The palette the whole app paints with, from the Settings picker. */
    suspend fun updateAppPalette(palette: AppPalette) {
        context.dataStore.edit { preferences ->
            preferences[Keys.APP_PALETTE] = palette.name
        }
    }

    /** The text face the whole app is drawn in, from the Settings picker. */
    suspend fun updateAppFont(choice: AppFontChoice) {
        context.dataStore.edit { preferences ->
            preferences[Keys.APP_FONT] = choice.name
        }
    }

    /**
     * The custom palette's position on the wheel: hue in degrees, strength in percent.
     * Written together because they are one answer — a hue with the old strength is
     * not a state the reader ever asked for.
     */
    suspend fun updateCustomWheel(hue: Int, saturation: Int) {
        context.dataStore.edit { preferences ->
            preferences[Keys.CUSTOM_HUE] = hue
            preferences[Keys.CUSTOM_SATURATION] = saturation
        }
    }

    suspend fun updateContentLanguage(language: ContentLanguage) {
        context.dataStore.edit { preferences ->
            preferences[Keys.CONTENT_LANGUAGE] = language.name
        }
    }


    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIF_ENABLED] = enabled
        }
    }

    suspend fun updateNotificationNew(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIF_NEW_ARTICLES] = enabled
        }
    }

    suspend fun updateNotificationFeatured(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIF_FEATURED] = enabled
        }
    }

    suspend fun updateNotificationVideos(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIF_VIDEOS] = enabled
        }
    }

    suspend fun updateNotificationPdfs(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIF_PDFS] = enabled
        }
    }

    suspend fun updateNotificationSystem(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIF_SYSTEM] = enabled
        }
    }

    suspend fun updateNotificationOther(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIF_OTHER] = enabled
        }
    }

    /** Called from the first-launch language screen, once a language is picked. */
    suspend fun markLanguageChosen(chosen: Boolean = true) {
        context.dataStore.edit { preferences ->
            preferences[Keys.LANGUAGE_CHOSEN] = chosen
        }
    }

    suspend fun markOnboardingComplete() {
        context.dataStore.edit { preferences ->
            preferences[Keys.ONBOARDING_COMPLETE] = true
        }
    }

    /** The player tutorial has been walked through (or skipped) once. */
    suspend fun markMusicTutorialComplete() {
        context.dataStore.edit { preferences ->
            preferences[Keys.MUSIC_TUTORIAL_COMPLETE] = true
        }
    }

    /** Settings replay: the next time the player opens, the tutorial runs again. */
    suspend fun resetMusicTutorial() {
        context.dataStore.edit { preferences ->
            preferences[Keys.MUSIC_TUTORIAL_COMPLETE] = false
        }
    }

    /** The forum guide has been walked through (or skipped) once. */
    suspend fun markForumTutorialComplete() {
        context.dataStore.edit { preferences ->
            preferences[Keys.FORUM_TUTORIAL_COMPLETE] = true
        }
    }

    /** Settings replay: the next time the forum opens, its guide runs again. */
    suspend fun resetForumTutorial() {
        context.dataStore.edit { preferences ->
            preferences[Keys.FORUM_TUTORIAL_COMPLETE] = false
        }
    }

    /** The dashboard guide has been walked through (or skipped) once. */
    suspend fun markDashboardTutorialComplete() {
        context.dataStore.edit { preferences ->
            preferences[Keys.DASHBOARD_TUTORIAL_COMPLETE] = true
        }
    }

    /** Settings replay: the next time the dashboard opens, its guide runs again. */
    suspend fun resetDashboardTutorial() {
        context.dataStore.edit { preferences ->
            preferences[Keys.DASHBOARD_TUTORIAL_COMPLETE] = false
        }
    }

    /** The home guide has been walked through (or skipped) once. */
    suspend fun markHomeTutorialComplete() {
        context.dataStore.edit { preferences ->
            preferences[Keys.HOME_TUTORIAL_COMPLETE] = true
        }
    }

    /** Settings replay: the next time the home page opens, its guide runs again. */
    suspend fun resetHomeTutorial() {
        context.dataStore.edit { preferences ->
            preferences[Keys.HOME_TUTORIAL_COMPLETE] = false
        }
    }

    /** The onboarding consent screen's policy bundle, accepted explicitly. */
    suspend fun markPoliciesAccepted(version: String) {
        require(version.isNotBlank())
        context.dataStore.edit { preferences ->
            preferences[Keys.POLICIES_VERSION] = version
        }
    }

    // Consent is stored in settings, never in the public-content cache. Scope it
    // to this installation and account so another user cannot inherit it.
    fun termsAcceptedFor(accountId: String?, version: String): Flow<Boolean> =
        context.dataStore.data.catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { preferences ->
            if (accountId.isNullOrBlank()) {
                preferences[Keys.TERMS_ACCEPTED] == true &&
                    localTermsVersionAccepted(preferences[Keys.TERMS_VERSION], version)
            } else {
                localTermsVersionAccepted(preferences[stringPreferencesKey(localTermsAccountKey(accountId))], version)
            }
        }

    /** Only called after the reader explicitly checks and accepts the dialog. */
    suspend fun acceptTerms(version: String, accountId: String? = null) {
        require(version.isNotBlank())
        context.dataStore.edit { preferences ->
            if (accountId.isNullOrBlank()) {
                preferences[Keys.TERMS_ACCEPTED] = true
                preferences[Keys.TERMS_VERSION] = version
            } else {
                preferences[stringPreferencesKey(localTermsAccountKey(accountId))] = version
            }
        }
    }

    val pdfReaderSettings: Flow<PdfReaderSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else emit(emptyPreferences())
        }
        .map { preferences ->
            val fit = try {
                PdfFitMode.valueOf(preferences[Keys.PDF_FIT] ?: PdfFitMode.BOTH.name)
            } catch (_: Exception) {
                PdfFitMode.BOTH
            }
            PdfReaderSettings(
                bookView = preferences[Keys.PDF_BOOK_VIEW] ?: true,
                nightMode = preferences[Keys.PDF_NIGHT] ?: false,
                snapPages = preferences[Keys.PDF_SNAP] ?: true,
                doubleTapZoom = preferences[Keys.PDF_DOUBLE_TAP] ?: true,
                annotations = preferences[Keys.PDF_ANNOTATIONS] ?: true,
                keepScreenOn = preferences[Keys.PDF_KEEP_SCREEN] ?: true,
                scrollHandle = preferences[Keys.PDF_SCROLL_HANDLE] ?: true,
                spacingDp = (preferences[Keys.PDF_SPACING] ?: 8).coerceIn(0, 32),
                fitMode = fit
            )
        }

    suspend fun updatePdfReaderSettings(settings: PdfReaderSettings) {
        context.dataStore.edit { preferences ->
            preferences[Keys.PDF_BOOK_VIEW] = settings.bookView
            preferences[Keys.PDF_NIGHT] = settings.nightMode
            preferences[Keys.PDF_SNAP] = settings.snapPages
            preferences[Keys.PDF_DOUBLE_TAP] = settings.doubleTapZoom
            preferences[Keys.PDF_ANNOTATIONS] = settings.annotations
            preferences[Keys.PDF_KEEP_SCREEN] = settings.keepScreenOn
            preferences[Keys.PDF_SCROLL_HANDLE] = settings.scrollHandle
            preferences[Keys.PDF_SPACING] = settings.spacingDp.coerceIn(0, 32)
            preferences[Keys.PDF_FIT] = settings.fitMode.name
        }
    }

    suspend fun pdfLastPage(pdfId: String): Int {
        if (pdfId.isBlank()) return 0
        val key = intPreferencesKey("pdf_last_page_$pdfId")
        return try {
            context.dataStore.data
                .catch { emit(emptyPreferences()) }
                .map { it[key] ?: 0 }
                .first()
        } catch (_: Exception) {
            0
        }
    }

    suspend fun savePdfLastPage(pdfId: String, page: Int) {
        if (pdfId.isBlank()) return
        val key = intPreferencesKey("pdf_last_page_$pdfId")
        context.dataStore.edit { it[key] = page.coerceAtLeast(0) }
    }
}
