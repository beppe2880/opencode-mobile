package com.selios.reend.components.data

import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndCountChipStatusDotTest {

    @Test
    fun countChipShowsOverflowAtMax() {
        assertEquals("0", reEndCountChipLabel(0))
        assertEquals("5", reEndCountChipLabel(5))
        assertEquals("99", reEndCountChipLabel(99))
        assertEquals("99+", reEndCountChipLabel(100))
        assertEquals("9+", reEndCountChipLabel(count = 10, max = 9))
        assertEquals("9!", reEndCountChipLabel(count = 10, max = 9, overflowSuffix = "!"))
    }

    @Test
    fun countChipAccessibilityAvoidsPlusGlyph() {
        assertEquals("5", reEndCountChipContentDescription(5))
        assertEquals("More than 99", reEndCountChipContentDescription(100))
        assertEquals("More than 9", reEndCountChipContentDescription(count = 10, max = 9))
    }

    @Test
    fun countChipPaletteUsesSemanticTokens() {
        val dark = ReEndColors.Dark
        assertEquals(
            dark.destructive,
            reEndCountChipPalette(dark, ReEndCountChipVariant.Danger).background,
        )
        assertEquals(
            dark.primary,
            reEndCountChipPalette(dark, ReEndCountChipVariant.Primary).background,
        )
        assertEquals(
            dark.surface3,
            reEndCountChipPalette(dark, ReEndCountChipVariant.Neutral).background,
        )
    }

    @Test
    fun statusLabelsAreCanonical() {
        assertEquals("Online", ReEndStatusDotStatus.Online.label)
        assertEquals("Offline", ReEndStatusDotStatus.Offline.label)
        assertEquals("Busy", ReEndStatusDotStatus.Busy.label)
    }

    @Test
    fun statusColorsAndGlowMatchSpec() {
        val dark = ReEndColors.Dark
        assertEquals(dark.green, reEndStatusDotColor(dark, ReEndStatusDotStatus.Online))
        assertEquals(dark.grayMid, reEndStatusDotColor(dark, ReEndStatusDotStatus.Offline))
        assertEquals(dark.destructive, reEndStatusDotColor(dark, ReEndStatusDotStatus.Busy))

        assertTrue(reEndStatusDotHasGlow(ReEndStatusDotStatus.Online))
        assertTrue(reEndStatusDotHasGlow(ReEndStatusDotStatus.Busy))
        assertFalse(reEndStatusDotHasGlow(ReEndStatusDotStatus.Offline))
    }
}
