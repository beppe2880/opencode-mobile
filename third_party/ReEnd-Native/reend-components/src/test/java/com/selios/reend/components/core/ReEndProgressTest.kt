package com.selios.reend.components.core

import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReEndProgressTest {

    @Test
    fun `clamps value to the 0-100 range`() {
        assertEquals(42, clampProgress(42))
        assertEquals(0, clampProgress(-5))
        assertEquals(100, clampProgress(150))
    }

    @Test
    fun `null value stays indeterminate`() {
        assertNull(clampProgress(null))
    }

    @Test
    fun `decimal progress keeps precision and clamps`() {
        assertEquals(42.5f, clampProgressPercent(42.5f)!!, 0.0001f)
        assertEquals(0f, clampProgressPercent(-5.5f)!!, 0.0001f)
        assertEquals(100f, clampProgressPercent(150.5f)!!, 0.0001f)
        assertNull(clampProgressPercent(null))
    }

    @Test
    fun `progress label formats like JavaScript numbers`() {
        assertEquals("42%", formatProgressLabel(42f))
        assertEquals("42.5%", formatProgressLabel(42.5f))
        assertEquals("0%", formatProgressLabel(0f))
        assertEquals("100%", formatProgressLabel(100f))
    }

    @Test
    fun `fill colors map to semantic tokens`() {
        val colors = ReEndColors.Dark
        assertEquals(colors.primary, reEndProgressFillColor(colors, ReEndProgressVariant.Default))
        assertEquals(colors.green, reEndProgressFillColor(colors, ReEndProgressVariant.Success))
        assertEquals(colors.destructive, reEndProgressFillColor(colors, ReEndProgressVariant.Danger))
        assertEquals(colors.blue, reEndProgressFillColor(colors, ReEndProgressVariant.Info))
    }

    @Test
    fun `track heights match the three sizes`() {
        assertEquals(4f, reEndProgressTrackHeight(ReEndProgressSize.Sm).value, 0f)
        assertEquals(6f, reEndProgressTrackHeight(ReEndProgressSize.Md).value, 0f)
        assertEquals(10f, reEndProgressTrackHeight(ReEndProgressSize.Lg).value, 0f)
    }
}
