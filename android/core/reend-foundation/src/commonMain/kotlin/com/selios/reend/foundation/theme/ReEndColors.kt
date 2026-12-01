package com.selios.reend.foundation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Paleta de color de ReEnd, portada 1:1 desde `ReEnd-components/src/styles/variables.css`.
 *
 * Los valores están expresados en HSL tal como el CSS para garantizar paridad exacta.
 * `Dark` corresponde al bloque `:root` y `Light` al bloque `.light`.
 */
@Immutable
data class ReEndColors(
    // ── Base (grays) ──
    val black: Color,
    val blackSoft: Color,
    val blackMuted: Color,
    val darkGray: Color,
    val gray: Color,
    val grayMid: Color,
    val grayLight: Color,
    val whiteMuted: Color,
    val whiteSoft: Color,
    val white: Color,
    val pureWhite: Color,
    // ── Accents ──
    val yellow: Color,
    val yellowDark: Color,
    val blue: Color,
    val blueLight: Color,
    val blueDark: Color,
    val cyan: Color,
    val red: Color,
    val green: Color,
    val orange: Color,
    val purple: Color,
    // ── Dual accent (lime) ──
    val lime: Color,
    val limeDark: Color,
    val limeGlow: Color,
    val accentActive: Color,
    // ── Semantic ──
    val background: Color,
    val foreground: Color,
    val card: Color,
    val cardForeground: Color,
    val popover: Color,
    val popoverForeground: Color,
    val primary: Color,
    val primaryForeground: Color,
    val secondary: Color,
    val secondaryForeground: Color,
    val muted: Color,
    val mutedForeground: Color,
    val accent: Color,
    val accentForeground: Color,
    val destructive: Color,
    val destructiveForeground: Color,
    val border: Color,
    val borderStrong: Color,
    val borderAccent: Color,
    val input: Color,
    val ring: Color,
    // ── Surfaces ──
    val surfaceCanvas: Color,
    val surface0: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val surfaceHover: Color,
    val surfaceActive: Color,
    // ── Text ──
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textMuted: Color,
    val textPlaceholder: Color,
    val textDisabled: Color,
    val textLink: Color,
    val textAccent: Color,
    val textError: Color,
    val textSuccess: Color,
    // ── Soft ──
    val redSoft: Color,
    val greenSoft: Color,
    val orangeSoft: Color,
    // ── Glow ──
    val yellowGlow: Color,
    // ── Chart ──
    val chart1: Color,
    val chart2: Color,
    val chart3: Color,
    val chart4: Color,
    val chart5: Color,
    val chart6: Color,
    val chart7: Color,
    val chart8: Color,
) {
    val chartColors: List<Color> get() = listOf(chart1, chart2, chart3, chart4, chart5, chart6, chart7, chart8)

    /**
     * `true` para la paleta oscura (`:root`) y `false` para la clara (`.light`).
     *
     * Se deriva del luminancia del fondo (`0 0% 4%` vs `0 0% 97%`) para que también
     * funcione con paletas derivadas, como la de acento lima.
     */
    val isDark: Boolean get() = background.luminance() <= 0.5f

    companion object {
        val Dark = ReEndColors(
            black = hsl(0f, 0f, 4f), blackSoft = hsl(0f, 0f, 6.7f), blackMuted = hsl(0f, 0f, 10f),
            darkGray = hsl(0f, 0f, 13.3f), gray = hsl(0f, 0f, 20f), grayMid = hsl(0f, 0f, 40f),
            grayLight = hsl(0f, 0f, 60f), whiteMuted = hsl(0f, 0f, 80f), whiteSoft = hsl(0f, 0f, 87.8f),
            white = hsl(0f, 0f, 94.1f), pureWhite = hsl(0f, 0f, 100f),
            yellow = hsl(48f, 100f, 58f), yellowDark = hsl(48f, 85f, 39f),
            blue = hsl(201f, 66f, 58f), blueLight = hsl(196f, 64f, 69f), blueDark = hsl(202f, 56f, 38f),
            cyan = hsl(186f, 100f, 50f), red = hsl(355f, 100f, 64f), green = hsl(145f, 67f, 51f),
            orange = hsl(39f, 100f, 50f), purple = hsl(270f, 77f, 64f),
            lime = hsl(84f, 100f, 63f), limeDark = hsl(84f, 80f, 42f),
            limeGlow = rgb(203, 255, 64, 0.25f), accentActive = hsl(84f, 100f, 63f),
            background = hsl(0f, 0f, 4f), foreground = hsl(0f, 0f, 94.1f),
            card = hsl(0f, 0f, 7.8f), cardForeground = hsl(0f, 0f, 87.8f),
            popover = hsl(0f, 0f, 10f), popoverForeground = hsl(0f, 0f, 87.8f),
            primary = hsl(48f, 100f, 58f), primaryForeground = hsl(0f, 0f, 4f),
            secondary = hsl(0f, 0f, 10f), secondaryForeground = hsl(0f, 0f, 87.8f),
            muted = hsl(0f, 0f, 13.3f), mutedForeground = hsl(0f, 0f, 60f),
            accent = hsl(0f, 0f, 10f), accentForeground = hsl(48f, 100f, 58f),
            destructive = hsl(355f, 100f, 64f), destructiveForeground = hsl(0f, 0f, 100f),
            border = hsl(0f, 0f, 100f, 0.06f), borderStrong = hsl(0f, 0f, 100f, 0.12f),
            borderAccent = hsl(48f, 100f, 58f, 0.4f), input = hsl(0f, 0f, 100f, 0.1f),
            ring = hsl(48f, 100f, 58f),
            surfaceCanvas = hsl(0f, 0f, 4f), surface0 = hsl(0f, 0f, 5.9f), surface1 = hsl(0f, 0f, 7.8f),
            surface2 = hsl(0f, 0f, 10f), surface3 = hsl(0f, 0f, 13.3f), surfaceHover = hsl(0f, 0f, 11.8f),
            surfaceActive = hsl(0f, 0f, 14.5f),
            textPrimary = hsl(0f, 0f, 94.1f), textSecondary = hsl(0f, 0f, 87.8f), textTertiary = hsl(0f, 0f, 80f),
            textMuted = hsl(0f, 0f, 60f), textPlaceholder = hsl(0f, 0f, 40f), textDisabled = hsl(0f, 0f, 26.7f),
            textLink = hsl(201f, 66f, 58f), textAccent = hsl(48f, 100f, 58f),
            textError = hsl(355f, 100f, 64f), textSuccess = hsl(145f, 67f, 51f),
            redSoft = rgb(255, 71, 87, 0.1f), greenSoft = rgb(46, 213, 115, 0.1f), orangeSoft = rgb(255, 165, 2, 0.1f),
            yellowGlow = rgb(255, 212, 41, 0.15f),
            chart1 = rgb(255, 212, 41), chart2 = rgb(0, 229, 255), chart3 = rgb(165, 94, 234), chart4 = rgb(46, 213, 115),
            chart5 = rgb(255, 165, 2), chart6 = rgb(77, 168, 218), chart7 = rgb(255, 71, 87), chart8 = rgb(126, 200, 227),
        )

        val Light = ReEndColors(
            black = hsl(0f, 0f, 96f), blackSoft = hsl(0f, 0f, 93f), blackMuted = hsl(0f, 0f, 90f),
            darkGray = hsl(0f, 0f, 87f), gray = hsl(0f, 0f, 80f), grayMid = hsl(0f, 0f, 50f),
            grayLight = hsl(0f, 0f, 35f), whiteMuted = hsl(0f, 0f, 25f), whiteSoft = hsl(0f, 0f, 15f),
            white = hsl(0f, 0f, 8f), pureWhite = hsl(0f, 0f, 0f),
            yellow = hsl(42f, 90f, 42f), yellowDark = hsl(42f, 85f, 30f),
            blue = hsl(201f, 66f, 58f), blueLight = hsl(196f, 50f, 55f), blueDark = hsl(202f, 56f, 30f),
            cyan = hsl(186f, 80f, 35f), red = hsl(355f, 85f, 48f), green = hsl(145f, 60f, 38f),
            orange = hsl(39f, 90f, 38f), purple = hsl(270f, 65f, 50f),
            lime = hsl(84f, 90f, 38f), limeDark = hsl(84f, 80f, 28f),
            limeGlow = rgb(100, 160, 0, 0.2f), accentActive = hsl(84f, 90f, 38f),
            background = hsl(0f, 0f, 97f), foreground = hsl(0f, 0f, 8f),
            card = hsl(0f, 0f, 100f), cardForeground = hsl(0f, 0f, 15f),
            popover = hsl(0f, 0f, 100f), popoverForeground = hsl(0f, 0f, 15f),
            primary = hsl(42f, 90f, 28f), primaryForeground = hsl(0f, 0f, 100f),
            secondary = hsl(0f, 0f, 93f), secondaryForeground = hsl(0f, 0f, 15f),
            muted = hsl(0f, 0f, 93f), mutedForeground = hsl(0f, 0f, 40f),
            accent = hsl(0f, 0f, 93f), accentForeground = hsl(42f, 90f, 28f),
            destructive = hsl(355f, 80f, 50f), destructiveForeground = hsl(0f, 0f, 100f),
            border = hsl(0f, 0f, 0f, 0.1f), borderStrong = hsl(0f, 0f, 0f, 0.18f),
            borderAccent = hsl(42f, 90f, 29f, 0.4f), input = hsl(0f, 0f, 0f, 0.12f),
            ring = hsl(42f, 90f, 28f),
            surfaceCanvas = hsl(0f, 0f, 97f), surface0 = hsl(0f, 0f, 95f), surface1 = hsl(0f, 0f, 100f),
            surface2 = hsl(0f, 0f, 97f), surface3 = hsl(0f, 0f, 93f), surfaceHover = hsl(0f, 0f, 92f),
            surfaceActive = hsl(0f, 0f, 88f),
            textPrimary = hsl(0f, 0f, 8f), textSecondary = hsl(0f, 0f, 20f), textTertiary = hsl(0f, 0f, 35f),
            textMuted = hsl(0f, 0f, 40f), textPlaceholder = hsl(0f, 0f, 45f), textDisabled = hsl(0f, 0f, 65f),
            textLink = hsl(202f, 56f, 35f), textAccent = hsl(42f, 90f, 28f),
            textError = hsl(355f, 85f, 48f), textSuccess = hsl(145f, 60f, 30f),
            redSoft = rgb(255, 71, 87, 0.1f), greenSoft = rgb(46, 213, 115, 0.1f), orangeSoft = rgb(255, 165, 2, 0.1f),
            yellowGlow = rgb(255, 212, 41, 0.15f),
            chart1 = rgb(255, 212, 41), chart2 = rgb(0, 229, 255), chart3 = rgb(165, 94, 234), chart4 = rgb(46, 213, 115),
            chart5 = rgb(255, 165, 2), chart6 = rgb(77, 168, 218), chart7 = rgb(255, 71, 87), chart8 = rgb(126, 200, 227),
        )
    }
}
