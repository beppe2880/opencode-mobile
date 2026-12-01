package com.selios.reend.foundation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ReEndThemeOverrideTest {

    @Test
    fun `colors override wins over dark light accent and high contrast`() {
        val branded = ReEndColors.Dark.copy(
            primary = Color(0xFF00FF88),
            primaryForeground = Color.Black,
        )

        val resolved = reEndThemeColors(
            darkTheme = false,
            accentMode = ReEndAccentMode.Lime,
            highContrast = true,
            colors = branded,
        )

        assertSame(branded, resolved)
        assertEquals(Color(0xFF00FF88), resolved.primary)
        assertEquals(Color.Black, resolved.primaryForeground)
    }

    @Test
    fun `colors override keeps untouched tokens from the base palette`() {
        val branded = ReEndColors.Light.copy(primary = Color(0xFF112233))

        val resolved = reEndThemeColors(colors = branded)

        assertEquals(branded.background, resolved.background)
        assertEquals(branded.textPrimary, resolved.textPrimary)
        assertEquals(branded.chartColors, resolved.chartColors)
    }

    @Test
    fun `null override preserves the original resolution`() {
        assertEquals(ReEndColors.Dark, reEndThemeColors(darkTheme = true, colors = null))
        assertEquals(ReEndColors.Light, reEndThemeColors(darkTheme = false, colors = null))
        assertEquals(
            reEndThemeColors(darkTheme = true, accentMode = ReEndAccentMode.Lime),
            reEndThemeColors(darkTheme = true, accentMode = ReEndAccentMode.Lime, colors = null),
        )
    }

    @Test
    fun `typography override is a full ReEndTypography instance`() {
        val branded = ReEndTypography(
            body = TextStyle(fontSize = 18.sp),
            caption = TextStyle(fontSize = 13.sp),
        )

        assertEquals(18.sp, branded.body.fontSize)
        assertEquals(13.sp, branded.caption.fontSize)
        // El override no obliga a redefinir toda la escala: los campos no tocados
        // conservan los defaults del data class.
        assertEquals(ReEndTypographyDefaults.displayXl, branded.displayXl)
    }
}
