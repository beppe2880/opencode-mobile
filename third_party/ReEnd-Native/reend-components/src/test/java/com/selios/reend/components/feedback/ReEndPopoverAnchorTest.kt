package com.selios.reend.components.feedback

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndPopoverAnchorTest {

    private val trigger = IntRect(left = 10, top = 20, right = 60, bottom = 60)

    @Test
    fun `explicit anchor overrides the trigger and rounds to int rect`() {
        val anchor = Rect(left = 100.4f, top = 200.6f, right = 180.2f, bottom = 240.9f)

        assertEquals(
            IntRect(left = 100, top = 201, right = 180, bottom = 241),
            reEndPopoverAnchor(anchorBounds = anchor, triggerBounds = trigger),
        )
    }

    @Test
    fun `null anchor falls back to the trigger`() {
        assertEquals(
            trigger,
            reEndPopoverAnchor(anchorBounds = null, triggerBounds = trigger),
        )
    }

    @Test
    fun `unmeasured zero anchor falls back to the trigger`() {
        assertEquals(
            trigger,
            reEndPopoverAnchor(anchorBounds = Rect.Zero, triggerBounds = trigger),
        )
    }

    @Test
    fun `point-sized anchor is preserved`() {
        val point = Rect(left = 120f, top = 140f, right = 120f, bottom = 140f)

        assertEquals(
            IntRect(left = 120, top = 140, right = 120, bottom = 140),
            reEndPopoverAnchor(anchorBounds = point, triggerBounds = trigger),
        )
    }
}
