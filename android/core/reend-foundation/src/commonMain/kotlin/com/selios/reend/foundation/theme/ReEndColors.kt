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
     * Color de la línea que marca la posición actual (elemento actual de lista, progreso
     * de lectura, color bar de filas): tinta en el tema claro, acento en el oscuro.
     *
     * El acento puro (#FFFA00) nunca se usa como línea en el tema claro (1.1:1 sobre
     * papel): todo código que señale "la línea actual" debe leer este token, nunca
     * `primary` directamente.
     */
    val trace: Color
        get() = if (isDark) primary else foreground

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
            yellow = rgb(255, 250, 0), yellowDark = rgb(230, 224, 0),
            blue = rgb(90, 140, 200), blueLight = rgb(125, 180, 230), blueDark = rgb(70, 110, 160),
            cyan = rgb(125, 230, 255), red = rgb(255, 138, 122), green = rgb(140, 200, 120),
            orange = rgb(255, 179, 31), purple = rgb(180, 150, 240),
            lime = rgb(184, 255, 61), limeDark = rgb(150, 210, 40),
            limeGlow = rgb(184, 255, 61, 0.2f), accentActive = rgb(184, 255, 61),
            background = rgb(25, 25, 25), foreground = rgb(237, 237, 237),
            card = rgb(34, 34, 34), cardForeground = rgb(237, 237, 237),
            popover = rgb(34, 34, 34), popoverForeground = rgb(237, 237, 237),
            primary = rgb(255, 250, 0), primaryForeground = rgb(22, 22, 22),
            secondary = rgb(46, 46, 46), secondaryForeground = rgb(237, 237, 237),
            muted = rgb(46, 46, 46), mutedForeground = rgb(163, 163, 163),
            accent = rgb(46, 46, 46), accentForeground = rgb(255, 250, 0),
            destructive = rgb(255, 138, 122), destructiveForeground = rgb(25, 25, 25),
            border = rgb(53, 53, 53), borderStrong = rgb(74, 74, 74),
            borderAccent = rgb(255, 250, 0, 0.4f), input = rgb(53, 53, 53),
            ring = rgb(255, 250, 0),
            surfaceCanvas = rgb(25, 25, 25), surface0 = rgb(30, 30, 30), surface1 = rgb(34, 34, 34),
            surface2 = rgb(38, 38, 38), surface3 = rgb(46, 46, 46), surfaceHover = rgb(42, 42, 42),
            surfaceActive = rgb(50, 50, 50),
            textPrimary = rgb(237, 237, 237), textSecondary = rgb(163, 163, 163), textTertiary = rgb(163, 163, 163),
            textMuted = rgb(163, 163, 163), textPlaceholder = rgb(115, 115, 115), textDisabled = rgb(90, 90, 90),
            textLink = rgb(130, 180, 220), textAccent = rgb(255, 250, 0),
            textError = rgb(255, 138, 122), textSuccess = rgb(140, 200, 120),
            redSoft = rgb(255, 138, 122, 0.12f), greenSoft = rgb(140, 200, 120, 0.12f), orangeSoft = rgb(255, 179, 31, 0.12f),
            yellowGlow = rgb(255, 250, 0, 0.12f),
            // Charts: sin rojo ni verde; la serie 1 es el acento (amarillo visible en oscuro).
            chart1 = rgb(255, 250, 0), chart2 = rgb(125, 230, 255), chart3 = rgb(180, 150, 240),
            chart4 = rgb(163, 163, 163), chart5 = rgb(255, 179, 31), chart6 = rgb(140, 180, 230),
            chart7 = rgb(237, 237, 237), chart8 = rgb(120, 140, 160),
        )

        val Light = ReEndColors(
            black = hsl(0f, 0f, 96f), blackSoft = hsl(0f, 0f, 93f), blackMuted = hsl(0f, 0f, 90f),
            darkGray = hsl(0f, 0f, 87f), gray = hsl(0f, 0f, 80f), grayMid = hsl(0f, 0f, 50f),
            grayLight = hsl(0f, 0f, 35f), whiteMuted = hsl(0f, 0f, 25f), whiteSoft = hsl(0f, 0f, 15f),
            white = hsl(0f, 0f, 8f), pureWhite = hsl(0f, 0f, 0f),
            yellow = rgb(255, 250, 0), yellowDark = rgb(230, 224, 0),
            blue = rgb(53, 104, 168), blueLight = rgb(80, 130, 195), blueDark = rgb(40, 80, 135),
            cyan = rgb(50, 150, 180), red = rgb(179, 38, 30), green = rgb(90, 130, 70),
            orange = rgb(196, 106, 26), purple = rgb(107, 79, 168),
            lime = rgb(120, 170, 30), limeDark = rgb(100, 140, 20),
            limeGlow = rgb(100, 160, 0, 0.2f), accentActive = rgb(120, 170, 30),
            background = rgb(244, 244, 242), foreground = rgb(22, 22, 22),
            card = rgb(255, 255, 255), cardForeground = rgb(22, 22, 22),
            popover = rgb(255, 255, 255), popoverForeground = rgb(22, 22, 22),
            primary = rgb(255, 250, 0), primaryForeground = rgb(22, 22, 22),
            secondary = rgb(228, 228, 224), secondaryForeground = rgb(22, 22, 22),
            muted = rgb(228, 228, 224), mutedForeground = rgb(92, 92, 92),
            accent = rgb(228, 228, 224), accentForeground = rgb(255, 250, 0),
            destructive = rgb(179, 38, 30), destructiveForeground = rgb(255, 255, 255),
            border = rgb(217, 217, 214), borderStrong = rgb(22, 22, 22, 0.35f),
            borderAccent = rgb(22, 22, 22), input = rgb(217, 217, 214),
            ring = rgb(22, 22, 22),
            surfaceCanvas = rgb(244, 244, 242), surface0 = rgb(244, 244, 242), surface1 = rgb(255, 255, 255),
            surface2 = rgb(240, 240, 238), surface3 = rgb(228, 228, 224), surfaceHover = rgb(235, 235, 232),
            surfaceActive = rgb(217, 217, 214),
            textPrimary = rgb(22, 22, 22), textSecondary = rgb(92, 92, 92), textTertiary = rgb(92, 92, 92),
            textMuted = rgb(92, 92, 92), textPlaceholder = rgb(138, 138, 138), textDisabled = rgb(160, 160, 160),
            textLink = rgb(53, 104, 168), textAccent = rgb(122, 91, 0),
            textError = rgb(179, 38, 30), textSuccess = rgb(70, 110, 55),
            redSoft = rgb(179, 38, 30, 0.1f), greenSoft = rgb(90, 130, 70, 0.1f), orangeSoft = rgb(196, 106, 26, 0.1f),
            yellowGlow = rgb(255, 250, 0, 0.25f),
            // Charts en claro: tinta como serie principal (el acento puro es invisible como línea).
            chart1 = rgb(22, 22, 22), chart2 = rgb(53, 104, 168), chart3 = rgb(107, 79, 168),
            chart4 = rgb(92, 92, 92), chart5 = rgb(196, 106, 26), chart6 = rgb(80, 130, 195),
            chart7 = rgb(217, 217, 214), chart8 = rgb(138, 138, 138),
        )
    }
}
