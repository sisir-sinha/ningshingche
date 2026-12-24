package com.ningshingche.app.ui.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExitReviewPromptTest {

    private val dayMs = 24L * 60 * 60 * 1000
    private val now = 10 * dayMs

    @Test fun `only every third exit qualifies`() {
        assertFalse(ExitReviewPrompt.shouldShow(1, 0L, now))
        assertFalse(ExitReviewPrompt.shouldShow(2, 0L, now))
        assertTrue(ExitReviewPrompt.shouldShow(3, 0L, now))
        assertFalse(ExitReviewPrompt.shouldShow(4, 0L, now))
        assertFalse(ExitReviewPrompt.shouldShow(5, 0L, now))
        assertTrue(ExitReviewPrompt.shouldShow(6, 0L, now))
    }

    @Test fun `a recent prompt blocks the next one until the cooldown passes`() {
        assertFalse(ExitReviewPrompt.shouldShow(3, now - dayMs, now))
        assertFalse(ExitReviewPrompt.shouldShow(3, now - 2 * dayMs, now))
        assertTrue(ExitReviewPrompt.shouldShow(3, now - 3 * dayMs, now))
        assertTrue(ExitReviewPrompt.shouldShow(6, now - 7 * dayMs, now))
    }

    @Test fun `never shown is allowed, and zero exits never qualify`() {
        assertTrue(ExitReviewPrompt.shouldShow(3, 0L, now))
        assertFalse(ExitReviewPrompt.shouldShow(0, 0L, now))
    }
}
