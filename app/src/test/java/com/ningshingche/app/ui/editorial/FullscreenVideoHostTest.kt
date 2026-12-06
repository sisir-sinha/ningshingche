package com.ningshingche.app.ui.editorial

import android.view.View
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FullscreenVideoHostTest {
    private class Callback : WebChromeClient.CustomViewCallback {
        var calls = 0
        override fun onCustomViewHidden() { calls++ }
    }

    @Test fun `fullscreen view is attached and back or hide removes it exactly once`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val host = FullscreenVideoHost()
        val container = FrameLayout(context)
        val player = View(context)
        val callback = Callback()
        host.show(player, callback)
        host.attach(container)
        host.attach(container)
        assertSame(player, host.view)
        assertSame(container, player.parent)
        assertEquals(1, container.childCount)
        host.hide()
        host.hide()
        assertNull(player.parent)
        assertNull(host.view)
        assertEquals(1, callback.calls)
    }

    @Test fun `a second fullscreen request cannot replace the first`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val host = FullscreenVideoHost()
        val original = View(context)
        val first = Callback()
        val rejected = Callback()
        host.show(original, first)
        host.show(View(context), rejected)
        assertSame(original, host.view)
        assertEquals(1, rejected.calls)
        assertEquals(0, first.calls)
        host.hide()
        assertEquals(1, first.calls)
    }

    @Test fun `changing containers detaches the old parent`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val host = FullscreenVideoHost()
        val first = FrameLayout(context)
        val second = FrameLayout(context)
        val player = View(context)
        host.show(player, Callback())
        host.attach(first)
        host.attach(second)
        assertEquals(0, first.childCount)
        assertSame(second, player.parent)
        host.hide()
    }

    @Test fun `youtube embed keeps inline and fullscreen controls enabled`() {
        val url = embedUrlFor("https://www.youtube.com/watch?v=abcdefghijk")
        assertTrue(url.startsWith("https://www.youtube.com/embed/abcdefghijk?"))
        assertTrue(url.contains("playsinline=1"))
        assertTrue(url.contains("fs=1"))
    }
}
