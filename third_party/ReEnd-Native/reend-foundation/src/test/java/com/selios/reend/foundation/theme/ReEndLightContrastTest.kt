package com.selios.reend.foundation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndLightContrastTest {

    private fun ratio(a: Color, b: Color): Float {
        val (l1, l2) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (l1 + 0.05f) / (l2 + 0.05f)
    }

    @Test
    fun lightTextPairsMeetWcagAa() {
        val c = ReEndColors.Light
        val pairs = listOf(
            "textPrimary on background" to (c.textPrimary to c.background),
            "textPrimary on surface1" to (c.textPrimary to c.surface1),
            "textPrimary on surface2" to (c.textPrimary to c.surface2),
            "textPrimary on surface3" to (c.textPrimary to c.surface3),
            "textSecondary on background" to (c.textSecondary to c.background),
            "textTertiary on surface1" to (c.textTertiary to c.surface1),
            "textMuted on background" to (c.textMuted to c.background),
            "textMuted on surface1" to (c.textMuted to c.surface1),
            "placeholder on surface1" to (c.textPlaceholder to c.surface1),
            "textLink on surface1" to (c.textLink to c.surface1),
            "textAccent on surface1" to (c.textAccent to c.surface1),
            "textAccent on surface3" to (c.textAccent to c.surface3),
            "textError on surface1" to (c.textError to c.surface1),
            "textSuccess on surface1" to (c.textSuccess to c.surface1),
            "primary on surface1" to (c.primary to c.surface1),
            "primary on surface3" to (c.primary to c.surface3),
            "primaryForeground on primary" to (c.primaryForeground to c.primary),
            "destructiveForeground on destructive" to (c.destructiveForeground to c.destructive),
            "mutedForeground on background" to (c.mutedForeground to c.background),
            "mutedForeground on surface2" to (c.mutedForeground to c.surface2),
            "cardForeground on card" to (c.cardForeground to c.card),
            "popoverForeground on popover" to (c.popoverForeground to c.popover),
        )
        pairs.forEach { (name, pair) ->
            val value = ratio(pair.first, pair.second)
            assertTrue("$name: contraste $value < 4.5", value >= 4.5f)
        }
    }
}
