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
    // ── Ice console accent (aeroespacial #7DE6FF) ──
    val ice: Color,
    val iceDark: Color,
    val iceGlow: Color,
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
            limeGlow = rgb(184, 255, 61, 0.2f), accentActive = rgb(125, 230, 255),
            ice = rgb(125, 230, 255), iceDark = rgb(15, 110, 145),
            iceGlow = rgb(125, 230, 255, 0.18f),
            background = rgb(23, 26, 28), foreground = rgb(237, 237, 237),
            card = rgb(31, 35, 38), cardForeground = rgb(237, 237, 237),
            popover = rgb(31, 35, 38), popoverForeground = rgb(237, 237, 237),
            primary = rgb(125, 230, 255), primaryForeground = rgb(22, 22, 22),
            secondary = rgb(42, 48, 52), secondaryForeground = rgb(237, 237, 237),
            muted = rgb(42, 48, 52), mutedForeground = rgb(163, 163, 163),
            accent = rgb(42, 48, 52), accentForeground = rgb(125, 230, 255),
            destructive = rgb(255, 138, 122), destructiveForeground = rgb(25, 25, 25),
            border = rgb(50, 58, 63), borderStrong = rgb(74, 88, 96),
            borderAccent = rgb(125, 230, 255, 0.4f), input = rgb(50, 58, 63),
            ring = rgb(125, 230, 255),
            surfaceCanvas = rgb(23, 26, 28), surface0 = rgb(27, 30, 32), surface1 = rgb(31, 35, 38),
            surface2 = rgb(38, 44, 48), surface3 = rgb(42, 48, 52), surfaceHover = rgb(40, 47, 52),
            surfaceActive = rgb(48, 56, 62),
            textPrimary = rgb(237, 237, 237), textSecondary = rgb(163, 163, 163), textTertiary = rgb(163, 163, 163),
            textMuted = rgb(163, 163, 163), textPlaceholder = rgb(115, 115, 115), textDisabled = rgb(90, 90, 90),
            textLink = rgb(125, 230, 255), textAccent = rgb(125, 230, 255),
            textError = rgb(255, 138, 122), textSuccess = rgb(140, 200, 120),
            redSoft = rgb(255, 138, 122, 0.12f), greenSoft = rgb(140, 200, 120, 0.12f), orangeSoft = rgb(255, 179, 31, 0.12f),
            yellowGlow = rgb(125, 230, 255, 0.12f),
            // Charts: serie 1 ice visible en oscuro, sin rojo/verde.
            chart1 = rgb(125, 230, 255), chart2 = rgb(180, 150, 240), chart3 = rgb(163, 163, 163),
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
            limeGlow = rgb(100, 160, 0, 0.2f), accentActive = rgb(15, 110, 145),
            ice = rgb(125, 230, 255), iceDark = rgb(15, 110, 145),
            iceGlow = rgb(15, 110, 145, 0.14f),
            background = rgb(240, 243, 245), foreground = rgb(22, 22, 22),
            card = rgb(255, 255, 255), cardForeground = rgb(22, 22, 22),
            popover = rgb(255, 255, 255), popoverForeground = rgb(22, 22, 22),
            primary = rgb(125, 230, 255), primaryForeground = rgb(22, 22, 22),
            secondary = rgb(224, 230, 234), secondaryForeground = rgb(22, 22, 22),
            muted = rgb(224, 230, 234), mutedForeground = rgb(92, 92, 92),
            accent = rgb(224, 230, 234), accentForeground = rgb(15, 110, 145),
            destructive = rgb(179, 38, 30), destructiveForeground = rgb(255, 255, 255),
            border = rgb(211, 218, 223), borderStrong = rgb(22, 22, 22, 0.35f),
            borderAccent = rgb(22, 22, 22), input = rgb(211, 218, 223),
            ring = rgb(22, 22, 22),
            surfaceCanvas = rgb(240, 243, 245), surface0 = rgb(240, 243, 245), surface1 = rgb(255, 255, 255),
            surface2 = rgb(236, 240, 243), surface3 = rgb(224, 230, 234), surfaceHover = rgb(230, 235, 239),
            surfaceActive = rgb(211, 218, 223),
            textPrimary = rgb(22, 22, 22), textSecondary = rgb(92, 92, 92), textTertiary = rgb(92, 92, 92),
            textMuted = rgb(92, 92, 92), textPlaceholder = rgb(138, 138, 138), textDisabled = rgb(160, 160, 160),
            textLink = rgb(15, 110, 145), textAccent = rgb(15, 110, 145),
            textError = rgb(179, 38, 30), textSuccess = rgb(70, 110, 55),
            redSoft = rgb(179, 38, 30, 0.1f), greenSoft = rgb(90, 130, 70, 0.1f), orangeSoft = rgb(196, 106, 26, 0.1f),
            yellowGlow = rgb(125, 230, 255, 0.25f),
            // Charts en claro: tinta como serie principal (el acento puro es invisible como línea).
            chart1 = rgb(22, 22, 22), chart2 = rgb(53, 104, 168), chart3 = rgb(107, 79, 168),
            chart4 = rgb(92, 92, 92), chart5 = rgb(196, 106, 26), chart6 = rgb(80, 130, 195),
            chart7 = rgb(217, 217, 214), chart8 = rgb(138, 138, 138),
        )
    }
}
