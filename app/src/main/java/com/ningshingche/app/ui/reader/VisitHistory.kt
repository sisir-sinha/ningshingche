package com.ningshingche.app.ui.reader

import android.content.Context
import android.content.SharedPreferences
import androidx.navigation.NavBackStackEntry

/**
 * The last few pages this reader actually visited, kept on the device so
 * the hardware Back button can walk back through them — newest first —
 * before falling home (and only then, on Home, a second press exits).
 *
 * Only this reader's own device memory is involved: a capped list of
 * filled routes ("article/<uuid>"), newest last, three at most. Patterns
 * whose arguments were never set are skipped rather than stored broken,
 * and the transient gates (splash, first-run, sign-in) are never pages
 * Back should land on.
 */
object VisitHistory {
    private const val PREFS = "visit_history"
    private const val KEY = "routes"
    private const val SEP = "\n"
    private const val MAX = 3

    /** Gates, not pages: Back never walks onto these. */
    private val EXCLUDED = setOf(ReaderRoute.Splash, ReaderRoute.FirstRun, ReaderRoute.Login)

    /** Remember the page an entry has just become, unless it repeats the last. */
    fun record(context: Context, entry: NavBackStackEntry) {
        val filled = filledRoute(entry) ?: return
        if (entry.destination.route in EXCLUDED || filled in EXCLUDED) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = read(prefs)
        if (current.lastOrNull() == filled) return
        persist(prefs, (current + filled).takeLast(MAX))
    }

    /**
     * Consume the newest remembered page that is not [currentFilled] and
     * return it — the page Back should reopen next. The current page's own
     * entry (recorded when it opened) is consumed first, so the next press
     * continues down the list instead of re-landing where the reader stands.
     */
    fun popPrevious(context: Context, currentFilled: String?): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val routes = read(prefs).toMutableList()
        if (routes.lastOrNull() == currentFilled) routes.removeAt(routes.lastIndex)
        val target = routes.lastOrNull()
        if (target == null) {
            persist(prefs, routes)
            return null
        }
        routes.removeAt(routes.lastIndex)
        // The reopened page re-records itself on arrival; drop any older
        // copy so the walk stays a simple stack, newest on top.
        routes.remove(target)
        persist(prefs, routes)
        return target
    }

    /**
     * The route [entry] can be navigated back to by name: its pattern with
     * every argument filled in, or null when an argument is missing (an
     * unset optional leaves a hole no navigation could honour).
     */
    fun filledRoute(entry: NavBackStackEntry): String? {
        val pattern = entry.destination.route ?: return null
        val args = entry.arguments
        var filled = pattern
        for (match in Regex("\\{([^}]+)\\}").findAll(pattern)) {
            val value = args?.get(match.groupValues[1])?.toString().orEmpty()
            if (value.isEmpty()) return null
            filled = filled.replace(match.value, value)
        }
        if (filled.contains("{")) {
            // Optional query arguments that were never set: the bare path
            // is still a page worth remembering.
            filled = filled.substringBefore("?")
            if (filled.contains("{")) return null
        }
        return filled
    }

    private fun read(prefs: SharedPreferences): List<String> =
        prefs.getString(KEY, "").orEmpty().split(SEP).filter { it.isNotBlank() }

    private fun persist(prefs: SharedPreferences, routes: List<String>) {
        prefs.edit().putString(KEY, routes.joinToString(SEP)).apply()
    }
}
