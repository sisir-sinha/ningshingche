package com.ningshingche.app.data.model

import androidx.compose.runtime.Immutable

/**
 * A published article.
 *
 * `@Immutable` because it is: every field is a `val`, the app never mutates the
 * lists it is given, and anything that changes about an article arrives as a new
 * instance from the server. The promise matters for scrolling — `tags` and
 * `relatedArticleIds` are `List`, which Compose cannot prove is unchanging, and
 * without this the card for every visible row is re-drawn whenever anything on the
 * screen changes, because a row that cannot be skipped is re-executed.
 */
@Immutable
data class Article(
    val id: String,
    val title: String,
    val slug: String,
    val excerpt: String,
    val content: String,
    val featuredImageUrl: String,
    val authorId: String,
    val authorName: String,
    val authorAvatarUrl: String = "",
    val category: String,
    val categorySlug: String,
    val tags: List<String> = emptyList(),
    val publishedDate: String,
    val year: Int,
    val readingTimeMinutes: Int = 5,
    val isFeatured: Boolean = false,
    val isEditorialPick: Boolean = false,
    val viewCount: Int = 120,
    val sourceUrl: String = "https://ningshingche.com",
    val relatedArticleIds: List<String> = emptyList()
)

data class Category(
    val id: String,
    val name: String,
    val slug: String,
    val description: String,
    val articleCount: Int,
    val iconName: String = "article",
    val imageUrl: String = ""
)

data class Author(
    val id: String,
    val name: String,
    val designation: String,
    val bio: String,
    val avatarUrl: String,
    val articleCount: Int,
    val location: String = "বাংলাদেশ / ভারত",
    val topics: List<String> = emptyList(),
    val isVerified: Boolean = false
)

data class YearArchive(
    val year: Int,
    val bengaliYearText: String,
    val title: String,
    val description: String,
    val issueCount: Int,
    val articleCount: Int,
    val coverImageUrl: String = ""
)

data class PdfCategory(
    val id: String,
    val name: String,
    val description: String,
    val count: Int
)

data class PdfDocument(
    val id: String,
    val title: String,
    val edition: String,
    val category: String,
    val categorySlug: String,
    val year: Int,
    val authorOrEditor: String,
    val pageCount: Int,
    val fileSizeMb: Float,
    val pdfUrl: String,
    val coverImageUrl: String,
    val description: String,
    val tags: List<String> = emptyList(),
    val downloadUrl: String = pdfUrl
)

data class Bookmark(
    val articleId: String,
    val savedAtTimestamp: Long = System.currentTimeMillis(),
    val folder: String = "সব সংরক্ষিত",
    val note: String = ""
)

data class ReadingHistory(
    val articleId: String,
    val readAtTimestamp: Long = System.currentTimeMillis(),
    val scrollPosition: Int = 0,
    val progressPercent: Float = 0f
)

enum class ReaderThemeMode {
    PAPER, SEPIA, NIGHT, CRISP
}

enum class AppThemeMode {
    SYSTEM, LIGHT, DARK
}

/**
 * The palette the reader paints the app with.
 *
 * Five presets and one they build themselves: [CUSTOM] takes a position on the
 * colour wheel — a hue and a strength — and derives a whole palette from it. The
 * values live in `ui/editorial/EditorialPalettes.kt`; this is the name that gets
 * stored and read back.
 */
enum class AppPalette {
    INDIGO, EYE_WARM, NIGHT, FOREST, ROSE, CUSTOM;

    companion object {
        /** Where the wheel opens: the indigo accent, so the reader's own palette starts on something familiar. */
        const val DEFAULT_CUSTOM_HUE = 222
        const val DEFAULT_CUSTOM_SATURATION = 62
    }
}

/**
 * The reader's chosen text face, picked in Settings. Mekholi is the default —
 * the face the app opens with on a first install; the other two are the
 * bundled alternatives. The families themselves live in `ui/theme/Type.kt`;
 * this is only the name that gets stored and read back.
 */
enum class AppFontChoice {
    MEKHOLI, HIND_SILIGURI, NOTO_SANS_BENGALI
}

/**
 * Interface language. Bengali is the language the strings are written in, so it
 * always works and needs no download; English and Bishnupriya Manipuri come
 * from the dashboard's Languages page (`app_language_files`) and fall back to
 * the Bengali original for any string they do not translate yet.
 */
enum class ContentLanguage {
    BENGALI, ENGLISH, BISHNUPRIYA
}

enum class PdfFitMode { WIDTH, HEIGHT, BOTH }

data class PdfReaderSettings(
    val bookView: Boolean = true,
    val nightMode: Boolean = false,
    val snapPages: Boolean = true,
    val doubleTapZoom: Boolean = true,
    val annotations: Boolean = true,
    val keepScreenOn: Boolean = true,
    val scrollHandle: Boolean = true,
    val spacingDp: Int = 8,
    val fitMode: PdfFitMode = PdfFitMode.BOTH
)

data class ReaderPreferences(
    /**
     * How large an article's body is drawn, in sp. The reader's own setting — the
     * slider names the number — so it is not run through `textSize`; the default
     * moved with the rest of the app (18 → 20) and the slider's range widened
     * (14–28 → 16–34), because the owner's note was that the app reads small.
     */
    val fontSizeSp: Float = 20f,
    // Matches APP_LEADING in ui/theme/TextScale.kt: the reader's own spacing
    // dial starts where the rest of the app sets its text, not looser.
    val lineSpacingMultiplier: Float = 1.45f,
    val themeMode: ReaderThemeMode = ReaderThemeMode.PAPER,
    /**
     * Light, dark, or whatever the phone is set to. Dark by default: this app is
     * read at night, and the night side of every palette is the one that was tuned
     * hardest — the reader can still choose SYSTEM or LIGHT in Settings.
     */
    val appThemeMode: AppThemeMode = AppThemeMode.DARK,
    /** The palette in use. [AppPalette.INDIGO], the app's own, until the reader says otherwise. */
    val appPalette: AppPalette = AppPalette.INDIGO,
    /** The text face the whole app is drawn in. [AppFontChoice.MEKHOLI] until the reader picks another in Settings. */
    val appFont: AppFontChoice = AppFontChoice.MEKHOLI,
    /** The custom palette's wheel position: hue in degrees, strength in percent. */
    val customHue: Int = AppPalette.DEFAULT_CUSTOM_HUE,
    val customSaturation: Int = AppPalette.DEFAULT_CUSTOM_SATURATION,
    val contentLanguage: ContentLanguage = ContentLanguage.BENGALI,
    /**
     * False until the reader has answered the language question the first launch
     * asks. The app shows that screen instead of the reader while it is false.
     */
    val languageChosen: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    val notificationsEnabled: Boolean = true,
    val notificationNewArticles: Boolean = true,
    val notificationFeatured: Boolean = true,
    val notificationVideos: Boolean = true,
    val notificationPdfs: Boolean = true,
    val notificationSystem: Boolean = true,
    val notificationOther: Boolean = true,
    val onboardingComplete: Boolean = false,
    /**
     * True once the reader has accepted the terms of use (backend/terms.html).
     *
     * Play's User Generated Content policy asks that the terms be accepted *before*
     * anyone can create or upload content, so this gates the composer rather than
     * the app: reading never needs it, posting always does.
     */
    val termsAccepted: Boolean = false,
    /** The terms version that was accepted, so a rewrite can be asked about again. */
    val termsAcceptedVersion: String = "",
    /**
     * True once the first-time music player tutorial has been finished or
     * skipped. Reset from Settings to replay it.
     */
    val musicTutorialComplete: Boolean = false,
    /**
     * True once the first-time forum guide has been finished or skipped.
     * Shown only when the forum page itself is opened; reset from Settings
     * to replay it.
     */
    val forumTutorialComplete: Boolean = false,
    /**
     * True once the first-time dashboard guide has been finished or skipped.
     * Shown only when the dashboard itself is opened; reset from Settings
     * to replay it.
     */
    val dashboardTutorialComplete: Boolean = false,
    /**
     * True once the first-time home guide has been finished or skipped.
     * Shown only when the home page itself is opened; reset from Settings
     * to replay it.
     */
    val homeTutorialComplete: Boolean = false,
    /** The policy bundle version accepted on the onboarding consent screen. */
    val policiesAcceptedVersion: String = ""
)

data class ArticleComment(
    val name: String,
    val content: String,
    val meta: String = ""
)
