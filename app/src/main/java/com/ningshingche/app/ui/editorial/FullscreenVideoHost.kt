package com.ningshingche.app.ui.editorial

import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Owns the custom view WebView uses for a video site's fullscreen control. */
internal class FullscreenVideoHost {
    var view: View? by mutableStateOf(null)
        private set
    private var callback: WebChromeClient.CustomViewCallback? = null

    fun show(newView: View?, newCallback: WebChromeClient.CustomViewCallback?) {
        if (newView == null || newCallback == null || view != null) {
            newCallback?.onCustomViewHidden()
            return
        }
        callback = newCallback
        view = newView
    }

    fun attach(container: FrameLayout) {
        val current = view ?: return
        if (current.parent === container) return
        (current.parent as? ViewGroup)?.removeView(current)
        container.addView(current, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
    }

    /** Called for browser exit, Android Back, or disposal; notify WebView once. */
    fun hide() {
        val current = view ?: return
        view = null
        (current.parent as? ViewGroup)?.removeView(current)
        val previous = callback
        callback = null
        previous?.onCustomViewHidden()
    }
}
