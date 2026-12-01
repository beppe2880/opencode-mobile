package com.selios.reend.foundation.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndHighContrastTest {

    private fun assertColor(expected: Color, actual: Color) {
        assertEquals(expected.red, actual.red, 0.002f)
        assertEquals(expected.green, actual.green, 0.002f)
        assertEquals(expected.blue, actual.blue, 0.002f)
        assertEquals(expected.alpha, actual.alpha, 1f / 255f)
    }

    @Test
    fun `disabled high contrast returns the exact same palette`() {
        assertSame(ReEndColors.Dark, reEndHighContrastColors(ReEndColors.Dark, enabled = false))
        assertSame(ReEndColors.Light, reEndHighContrastColors(ReEndColors.Light, enabled = false))
    }

    @Test
    fun `dark high contrast reinforces borders and muted text only`() {
        val base = ReEndColors.Dark
        val high = reEndHighContrastColors(base, enabled = true)

        assertEquals(0.2f, high.border.alpha, 1f / 255f)
        assertEquals(0.4f, high.borderStrong.alpha, 1f / 255f)
        assertEquals(0.32f, high.input.alpha, 1f / 255f)
        assertEquals(0.7f, high.borderAccent.alpha, 1f / 255f)
        assertEquals(Color.White.red, high.border.red, 0.002f)

        assertColor(hsl(0f, 0f, 73.3f), high.mutedForeground)
        assertColor(hsl(0f, 0f, 73.3f), high.textMuted)
        assertColor(hsl(0f, 0f, 55f), high.textPlaceholder)

        // Acentos, fondos y superficies no se tocan.
        assertColor(base.primary, high.primary)
        assertColor(base.background, high.background)
        assertColor(base.surface1, high.surface1)
        assertColor(base.green, high.green)
        assertColor(base.chart1, high.chart1)
    }

    @Test
    fun `light high contrast darkens borders and muted text`() {
        val base = ReEndColors.Light
        val high = reEndHighContrastColors(base, enabled = true)

        assertEquals(0.3f, high.border.alpha, 1f / 255f)
        assertEquals(0.55f, high.borderStrong.alpha, 1f / 255f)
        assertEquals(0.5f, high.input.alpha, 1f / 255f)
        assertEquals(0.75f, high.borderAccent.alpha, 1f / 255f)
        assertEquals(Color.Black.red, high.border.red, 0.002f)

        assertColor(hsl(0f, 0f, 28f), high.mutedForeground)
        assertColor(hsl(0f, 0f, 28f), high.textMuted)
        assertColor(hsl(0f, 0f, 35f), high.textPlaceholder)

        assertColor(base.primary, high.primary)
        assertColor(base.background, high.background)
        assertColor(base.surface1, high.surface1)
    }

    @Test
    fun `theme colors apply accent before high contrast`() {
        val yellow = reEndThemeColors(darkTheme = true, highContrast = false)
        assertColor(ReEndColors.Dark.primary, yellow.primary)
        assertEquals(0.06f, yellow.border.alpha, 1f / 255f)

        val limeHigh = reEndThemeColors(
            darkTheme = true,
            accentMode = ReEndAccentMode.Lime,
            highContrast = true,
        )
        assertColor(ReEndColors.Dark.lime, limeHigh.primary)
        assertColor(ReEndColors.Dark.lime.copy(alpha = 0.7f), limeHigh.borderAccent)
        assertEquals(0.7f, limeHigh.borderAccent.alpha, 1f / 255f)
    }

    @Test
    fun `contrast palette still reports the right mode`() {
        assertTrue(reEndHighContrastColors(ReEndColors.Dark).isDark)
        assertFalse(reEndHighContrastColors(ReEndColors.Light).isDark)
    }
}
