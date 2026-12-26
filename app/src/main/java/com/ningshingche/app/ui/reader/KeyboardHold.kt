package com.ningshingche.app.ui.reader

/**
 * The forum reply box holding the keyboard.
 *
 * While a reply is being written, the keyboard belongs to the box: no tap
 * elsewhere on the thread may put it away — only the box's own Cancel, a
 * posted reply, or Back may. Two readers of this flag:
 *
 *  * the app-wide tap observer in [ReaderNavHost], which otherwise hides
 *    the keyboard on every press landing anywhere; and
 *  * [com.ningshingche.app.MainActivity]'s Back intercept, which otherwise
 *    makes the first Back press hide the keyboard on every screen — the
 *    thread screen already stages its own Back (keyboard, then box, then
 *    screen) and must blur its WebView editor to do it.
 *
 * A plain flag, not Compose state: both readers are event-time checks, and
 * the thread screen re-asserts it on every recomposition while its box is
 * open (and clears it on dispose), so it can never outlive the box.
 */
object KeyboardHold {
    var active: Boolean = false
}
