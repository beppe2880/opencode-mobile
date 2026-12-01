package com.selios.reend.components.core

import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndBadgeTest {

    @Test
    fun `exposes all seven variants`() {
        assertEquals(7, ReEndBadgeVariant.entries.size)
    }

    @Test
    fun `remove touch target is 48dp without changing badge metrics`() {
        assertEquals(48.dp, ReEndBadgeRemoveTouchTarget)
    }

    @Test
    fun `default palette uses muted surface tokens`() {
        val colors = ReEndColors.Dark
        val p = reEndBadgePalette(colors, ReEndBadgeVariant.Default)
        assertEquals(colors.border, p.border)
        assertEquals(colors.mutedForeground, p.foreground)
        assertEquals(colors.surface2, p.background)
    }

    @Test
    fun `accent palettes derive from the corresponding tokens`() {
        val colors = ReEndColors.Dark

        val info = reEndBadgePalette(colors, ReEndBadgeVariant.Info)
        assertEquals(colors.blue.copy(alpha = 0.4f), info.border)
        assertEquals(colors.blue, info.foreground)
        assertEquals(colors.blue.copy(alpha = 0.1f), info.background)

        val danger = reEndBadgePalette(colors, ReEndBadgeVariant.Danger)
        assertEquals(colors.destructive, danger.foreground)

        val purple = reEndBadgePalette(colors, ReEndBadgeVariant.Purple)
        assertEquals(colors.purple, purple.foreground)
    }
}
