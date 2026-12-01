package com.selios.reend.foundation.theme

import androidx.compose.ui.unit.dp

/**
 * Tokens de las decoraciones de fondo y firma ReEnd.
 *
 * Portados de `ReEnd-components/src/index.css`:
 * - Topographic: `ai/02-foundations.md` §7.3 (`.topo-pattern`, líneas cada 20 px).
 * - Radial glow: `--bg-glow-primary` / `--bg-glow-lime` (elipse 80 % × 50 % arriba).
 * - Diagonal lines: `--bg-diagonal` (rayas de 4 px cada 8 px a -45°).
 * - Corner brackets: `--bracket-size`, `--bracket-width`, `--bracket-color`.
 *
 * Son valores de referencia para los helpers [`reEndTopographic`], [`reEndRadialGlow`],
 * [`reEndDiagonalLines`] y [`reEndCornerBrackets`]. No sustituyen a
 * [ReEndTheme.colors]: el color siempre se resuelve desde el tema activo.
 */
object ReEndDecorativeTokens {
    /** `--bracket-size: 24px`. */
    val bracketSize = 24.dp

    /** `--bracket-width: 2px`. */
    val bracketWidth = 2.dp

    /** `--bracket-color: hsl(var(--primary) / 0.4)` (0.35 en light). */
    const val bracketAlpha = 0.4f

    /** `generateTopoContours`: paso de la rejilla de muestreo (`step = 6`). */
    val topographicSpacing = 6.dp

    /** `TopoPatternDemo`: grosor de una curva menor (`strokeWidth` 0.5). */
    val topographicStroke = 0.5.dp

    /** `TopoPatternDemo`: grosor de una curva índice (`strokeWidth` 1.2). */
    val topographicMajorStroke = 1.2.dp

    /** Número de niveles de elevación del demo (`generateTopoContours(w, h, 16)`). */
    const val topographicLevels = 16

    /** `TopoPatternDemo`: `hsl(var(--foreground) / 0.18)` sin proximidad. */
    const val topographicAlpha = 0.18f

    /** `TopoPatternDemo`: radio de proximidad del puntero (`radius = 120`). */
    val topographicHoverRadius = 120.dp

    /** `TopoPatternDemo`: alpha mínimo del resaltado (`0.15 + intensity * 0.55`). */
    const val topographicHoverAlpha = 0.15f

    /** `TopoPatternDemo`: rango de alpha del resaltado (`0.15 + intensity * 0.55`). */
    const val topographicHoverAlphaRange = 0.55f

    /** `TopoPatternDemo`: radio del `drop-shadow` (`intensity * 6px`). */
    val topographicGlowBlur = 6.dp

    /** `--bg-diagonal`: periodo de la repetición. */
    val diagonalSpacing = 8.dp

    /** `--bg-diagonal`: ancho de la raya. */
    val diagonalStroke = 1.dp

    /** `--bg-diagonal`: `rgba(255,255,255,0.02)` / `rgba(0,0,0,0.015)` en light. */
    const val diagonalAlpha = 0.02f

    /** `--bg-diagonal` / `.topo-pattern`: ángulo de las rayas. */
    const val diagonalAngleDegrees = -45f

    /** `--bg-glow-primary`: `hsl(var(--primary) / 0.12)`. */
    const val radialGlowAlpha = 0.12f

    /** `--bg-glow-*`: `background-size: 100% 600px`. */
    val radialGlowHeight = 600.dp

    /** `radial-gradient(ellipse 80% 50% …)`: radio horizontal = 40 % del ancho. */
    const val radialGlowHorizontalRadius = 0.4f

    /** `radial-gradient(ellipse 80% 50% …)`: radio vertical = 25 % del alto. */
    const val radialGlowVerticalRadius = 0.25f
}
