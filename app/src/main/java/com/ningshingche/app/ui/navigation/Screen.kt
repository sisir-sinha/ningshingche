package com.ningshingche.app.ui.navigation
import com.ningshingche.app.ui.i18n.tNow


/**
 * Tabs of the "অন্বেষণ ও সংগ্রহ" (Explore) screen. The `key` is what goes into
 * the navigation route, so it must stay URL-safe and stable.
 */
enum class ExploreTab(val key: String, val title: String) {
    Categories("categories", tNow("বিভাগসমূহ")),
    Authors("authors", tNow("লেখকবৃন্দ")),
    Issues("issues", tNow("বার্ষিক সংখ্যা")),
    Popular("popular", tNow("জনপ্রিয় ও নির্বাচিত"));

    companion object {
        fun fromKey(key: String?): ExploreTab = entries.firstOrNull { it.key == key } ?: Categories
    }
}

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Search : Screen("search")
    data object Bookmarks : Screen("bookmarks")
    data object Settings : Screen("settings")
    data object Login : Screen("login")
    data object UserDashboard : Screen("user_dashboard")
    data object UserProfile : Screen("user_profile")
    data object NewArticle : Screen("new_article")
    data object NewMusic : Screen("new_music")
    data object PdfArchive : Screen("pdf_archive")
    data object Music : Screen("music")
    data object Videos : Screen("videos")
    data object MusicGenre : Screen("music_genre/{name}") {
    }
    data object MusicArtist : Screen("music_artist/{name}") {
    }
    data object MusicAlbum : Screen("music_album/{name}") {
    }
    data object Featured : Screen("featured")
    data object About : Screen("about")
    /** The reader forum: rooms, threads and replies (migration 029). */
    data object Forum : Screen("forum")
    data object Contributors : Screen("contributors")
    /** Offline Canvas mini-games: hub, sliding puzzle, chess. */
    data object Games : Screen("games")
    data object PuzzleGame : Screen("games/puzzle")
    data object ChessGame : Screen("games/chess")
    data object WordGame : Screen("games/word")
    data object MemoryGame : Screen("games/memory")
    data object NumberGame : Screen("games/numbers")
    data object QuizGame : Screen("games/quiz")
    data object AuthorsDirectory : Screen("authors_directory")

    /** `explore?tab=<key>`; `route` (no argument) opens the first tab. */
    data object Explore : Screen("explore") {
        const val pattern = "explore?tab={tab}"
    }

    data object PdfViewer : Screen("pdf_viewer/{pdfId}") {
    }

    data object ArticleDetail : Screen("article/{articleId}") {
    }
}
