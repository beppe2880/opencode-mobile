package com.selios.reend.components.feedback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndFeedbackTest {

    @Test
    fun `toast variants expose sonner default durations`() {
        assertEquals(5_000L, ReEndToastVariant.Info.defaultDurationMillis)
        assertEquals(4_000L, ReEndToastVariant.Success.defaultDurationMillis)
        assertEquals(8_000L, ReEndToastVariant.Warning.defaultDurationMillis)
        assertEquals(0L, ReEndToastVariant.Error.defaultDurationMillis)
    }

    @Test
    fun `toast state shows and dismisses`() {
        val state = ReEndToastState()
        val id = state.show(title = "Saved", variant = ReEndToastVariant.Success)

        assertEquals(1, state.toasts.size)
        assertEquals("Saved", state.toasts.single().title)
        assertEquals(ReEndToastVariant.Success, state.toasts.single().variant)

        state.dismiss(id)
        assertTrue(state.toasts.isEmpty())
    }

    @Test
    fun `toast state enforces visible limit dropping oldest`() {
        val state = ReEndToastState(limit = 3)
        val first = state.show(title = "first")
        state.show(title = "second")
        state.show(title = "third")
        state.show(title = "fourth")

        assertEquals(3, state.toasts.size)
        assertFalse(state.toasts.any { it.id == first })
        assertEquals(listOf("second", "third", "fourth"), state.toasts.map { it.title })
    }

    @Test
    fun `session countdown formats mm ss`() {
        assertEquals("00:00", formatSessionCountdown(0))
        assertEquals("01:05", formatSessionCountdown(65))
        assertEquals("12:34", formatSessionCountdown(754))
        assertEquals("00:00", formatSessionCountdown(-5))
    }
}
