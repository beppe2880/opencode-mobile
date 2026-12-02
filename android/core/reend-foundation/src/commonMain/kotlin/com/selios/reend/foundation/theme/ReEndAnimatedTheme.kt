package com.selios.reend.foundation.theme

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Cross-fade global de tokens al cambiar entre dark y light.
 *
 * La web añade `.theme-transitioning` al root y aplica:
 * `background-color 0.6s`, `color 0.4s`, `border-color 0.5s` (todas con
 * `--ease-default`). Este composable reproduce esa idea: mantiene la misma API que
 * [ReEndTheme] (más los tiempos por categoría) y anima **todos** los campos de
 * [ReEndColors] con `updateTransition`, de modo que cualquier componente que lea
 * `ReEndTheme.colors` hace cross-fade sin cambios.
 *
 * No sustituye a [ReEndTheme]: se puede usar en la raíz de la app cuando se cambia
 * de tema en caliente. `reduceMotion = true` reduce las tres duraciones a 0 (salto
 * inmediato), respetando `prefers-reduced-motion`.
 *
 * ```kotlin
 * ReEndAnimatedTheme(darkTheme = dark, reduceMotion = systemReduceMotion) {
 *     App()
 * }
 * ```
 *
 * @param darkTheme `true` para oscuro, `false` para claro.
 * @param accentMode amarillo o lima.
 * @param reduceMotion desactiva el cross-fade (duración 0).
 * @param highContrast refuerza bordes/textos (ver [reEndHighContrastColors]).
 * @param colors override de marca first-class; si no es `null`, se anima hacia esa
 *   paleta (mismo contrato que [ReEndTheme]). [reduceMotion] sigue desactivando el
 *   cross-fade.
 * @param typography override opcional de la escala tipográfica.
 * @param shapes override opcional de las formas.
 * @param backgroundColorMillis duración de fondos y superficies (web: 600 ms).
 * @param contentColorMillis duración de textos/foreground (web: 400 ms).
 * @param borderColorMillis duración de bordes, inputs y ring (web: 500 ms).
 */
@Composable
fun ReEndAnimatedTheme(
    darkTheme: Boolean = true,
    accentMode: ReEndAccentMode = ReEndAccentMode.Ice,
    reduceMotion: Boolean = false,
    highContrast: Boolean = false,
    colors: ReEndColors? = null,
    typography: ReEndTypography? = null,
    shapes: Shapes? = null,
    backgroundColorMillis: Int = 600,
    contentColorMillis: Int = 400,
    borderColorMillis: Int = 500,
    content: @Composable () -> Unit,
) {
    val target = reEndThemeColors(darkTheme, accentMode, highContrast, colors)
    val backgroundSpec = tween<Color>(
        durationMillis = if (reduceMotion) 0 else backgroundColorMillis.coerceAtLeast(0),
        easing = ReEndEasing.default,
    )
    val contentSpec = tween<Color>(
        durationMillis = if (reduceMotion) 0 else contentColorMillis.coerceAtLeast(0),
        easing = ReEndEasing.default,
    )
    val borderSpec = tween<Color>(
        durationMillis = if (reduceMotion) 0 else borderColorMillis.coerceAtLeast(0),
        easing = ReEndEasing.default,
    )
    val animatedColors = rememberReEndAnimatedColors(target, backgroundSpec, contentSpec, borderSpec)

    ReEndThemeProvider(
        colors = animatedColors,
        reduceMotion = reduceMotion,
        highContrast = highContrast,
        typography = typography ?: ReEndTypographyDefaults,
        shapes = shapes ?: ReEndShapesDefaults,
        content = content,
    )
}

/**
 * Alias de [ReEndAnimatedTheme] con el nombre que usa la documentación de theming
 * (`Theme transition`). Mantiene los mismos parámetros para no duplicar contratos.
 */
@Composable
fun ReEndThemeTransition(
    darkTheme: Boolean = true,
    accentMode: ReEndAccentMode = ReEndAccentMode.Ice,
    reduceMotion: Boolean = false,
    highContrast: Boolean = false,
    colors: ReEndColors? = null,
    typography: ReEndTypography? = null,
    shapes: Shapes? = null,
    backgroundColorMillis: Int = 600,
    contentColorMillis: Int = 400,
    borderColorMillis: Int = 500,
    content: @Composable () -> Unit,
) {
    ReEndAnimatedTheme(
        darkTheme = darkTheme,
        accentMode = accentMode,
        reduceMotion = reduceMotion,
        highContrast = highContrast,
        colors = colors,
        typography = typography,
        shapes = shapes,
        backgroundColorMillis = backgroundColorMillis,
        contentColorMillis = contentColorMillis,
        borderColorMillis = borderColorMillis,
        content = content,
    )
}

@Composable
private fun rememberReEndAnimatedColors(
    target: ReEndColors,
    backgroundSpec: FiniteAnimationSpec<Color>,
    contentSpec: FiniteAnimationSpec<Color>,
    borderSpec: FiniteAnimationSpec<Color>,
): ReEndColors {
    val transition = updateTransition(targetState = target, label = "reEndThemeColors")
    return ReEndColors(
        // ── Base (grays) ──
        black = transition.animateToken(backgroundSpec, "black") { it.black },
        blackSoft = transition.animateToken(backgroundSpec, "blackSoft") { it.blackSoft },
        blackMuted = transition.animateToken(backgroundSpec, "blackMuted") { it.blackMuted },
        darkGray = transition.animateToken(backgroundSpec, "darkGray") { it.darkGray },
        gray = transition.animateToken(backgroundSpec, "gray") { it.gray },
        grayMid = transition.animateToken(contentSpec, "grayMid") { it.grayMid },
        grayLight = transition.animateToken(contentSpec, "grayLight") { it.grayLight },
        whiteMuted = transition.animateToken(contentSpec, "whiteMuted") { it.whiteMuted },
        whiteSoft = transition.animateToken(contentSpec, "whiteSoft") { it.whiteSoft },
        white = transition.animateToken(contentSpec, "white") { it.white },
        pureWhite = transition.animateToken(contentSpec, "pureWhite") { it.pureWhite },
        // ── Accents ──
        yellow = transition.animateToken(contentSpec, "yellow") { it.yellow },
        yellowDark = transition.animateToken(contentSpec, "yellowDark") { it.yellowDark },
        blue = transition.animateToken(contentSpec, "blue") { it.blue },
        blueLight = transition.animateToken(contentSpec, "blueLight") { it.blueLight },
        blueDark = transition.animateToken(contentSpec, "blueDark") { it.blueDark },
        cyan = transition.animateToken(contentSpec, "cyan") { it.cyan },
        red = transition.animateToken(contentSpec, "red") { it.red },
        green = transition.animateToken(contentSpec, "green") { it.green },
        orange = transition.animateToken(contentSpec, "orange") { it.orange },
        purple = transition.animateToken(contentSpec, "purple") { it.purple },
        // ── Dual accent (lime) ──
        lime = transition.animateToken(contentSpec, "lime") { it.lime },
        limeDark = transition.animateToken(contentSpec, "limeDark") { it.limeDark },
        limeGlow = transition.animateToken(contentSpec, "limeGlow") { it.limeGlow },
        accentActive = transition.animateToken(contentSpec, "accentActive") { it.accentActive },
        ice = transition.animateToken(contentSpec, "ice") { it.ice },
        iceDark = transition.animateToken(contentSpec, "iceDark") { it.iceDark },
        iceGlow = transition.animateToken(contentSpec, "iceGlow") { it.iceGlow },
        // ── Semantic ──
        background = transition.animateToken(backgroundSpec, "background") { it.background },
        foreground = transition.animateToken(contentSpec, "foreground") { it.foreground },
        card = transition.animateToken(backgroundSpec, "card") { it.card },
        cardForeground = transition.animateToken(contentSpec, "cardForeground") { it.cardForeground },
        popover = transition.animateToken(backgroundSpec, "popover") { it.popover },
        popoverForeground = transition.animateToken(contentSpec, "popoverForeground") { it.popoverForeground },
        primary = transition.animateToken(contentSpec, "primary") { it.primary },
        primaryForeground = transition.animateToken(contentSpec, "primaryForeground") { it.primaryForeground },
        secondary = transition.animateToken(backgroundSpec, "secondary") { it.secondary },
        secondaryForeground = transition.animateToken(contentSpec, "secondaryForeground") { it.secondaryForeground },
        muted = transition.animateToken(backgroundSpec, "muted") { it.muted },
        mutedForeground = transition.animateToken(contentSpec, "mutedForeground") { it.mutedForeground },
        accent = transition.animateToken(backgroundSpec, "accent") { it.accent },
        accentForeground = transition.animateToken(contentSpec, "accentForeground") { it.accentForeground },
        destructive = transition.animateToken(contentSpec, "destructive") { it.destructive },
        destructiveForeground = transition.animateToken(contentSpec, "destructiveForeground") { it.destructiveForeground },
        border = transition.animateToken(borderSpec, "border") { it.border },
        borderStrong = transition.animateToken(borderSpec, "borderStrong") { it.borderStrong },
        borderAccent = transition.animateToken(borderSpec, "borderAccent") { it.borderAccent },
        input = transition.animateToken(borderSpec, "input") { it.input },
        ring = transition.animateToken(borderSpec, "ring") { it.ring },
        // ── Surfaces ──
        surfaceCanvas = transition.animateToken(backgroundSpec, "surfaceCanvas") { it.surfaceCanvas },
        surface0 = transition.animateToken(backgroundSpec, "surface0") { it.surface0 },
        surface1 = transition.animateToken(backgroundSpec, "surface1") { it.surface1 },
        surface2 = transition.animateToken(backgroundSpec, "surface2") { it.surface2 },
        surface3 = transition.animateToken(backgroundSpec, "surface3") { it.surface3 },
        surfaceHover = transition.animateToken(backgroundSpec, "surfaceHover") { it.surfaceHover },
        surfaceActive = transition.animateToken(backgroundSpec, "surfaceActive") { it.surfaceActive },
        // ── Text ──
        textPrimary = transition.animateToken(contentSpec, "textPrimary") { it.textPrimary },
        textSecondary = transition.animateToken(contentSpec, "textSecondary") { it.textSecondary },
        textTertiary = transition.animateToken(contentSpec, "textTertiary") { it.textTertiary },
        textMuted = transition.animateToken(contentSpec, "textMuted") { it.textMuted },
        textPlaceholder = transition.animateToken(contentSpec, "textPlaceholder") { it.textPlaceholder },
        textDisabled = transition.animateToken(contentSpec, "textDisabled") { it.textDisabled },
        textLink = transition.animateToken(contentSpec, "textLink") { it.textLink },
        textAccent = transition.animateToken(contentSpec, "textAccent") { it.textAccent },
        textError = transition.animateToken(contentSpec, "textError") { it.textError },
        textSuccess = transition.animateToken(contentSpec, "textSuccess") { it.textSuccess },
        // ── Soft ──
        redSoft = transition.animateToken(contentSpec, "redSoft") { it.redSoft },
        greenSoft = transition.animateToken(contentSpec, "greenSoft") { it.greenSoft },
        orangeSoft = transition.animateToken(contentSpec, "orangeSoft") { it.orangeSoft },
        // ── Glow ──
        yellowGlow = transition.animateToken(contentSpec, "yellowGlow") { it.yellowGlow },
        // ── Chart ──
        chart1 = transition.animateToken(contentSpec, "chart1") { it.chart1 },
        chart2 = transition.animateToken(contentSpec, "chart2") { it.chart2 },
        chart3 = transition.animateToken(contentSpec, "chart3") { it.chart3 },
        chart4 = transition.animateToken(contentSpec, "chart4") { it.chart4 },
        chart5 = transition.animateToken(contentSpec, "chart5") { it.chart5 },
        chart6 = transition.animateToken(contentSpec, "chart6") { it.chart6 },
        chart7 = transition.animateToken(contentSpec, "chart7") { it.chart7 },
        chart8 = transition.animateToken(contentSpec, "chart8") { it.chart8 },
    )
}

@Composable
private fun Transition<ReEndColors>.animateToken(
    spec: FiniteAnimationSpec<Color>,
    label: String,
    selector: @Composable (ReEndColors) -> Color,
): Color = animateColor(
    transitionSpec = { spec },
    label = label,
    targetValueByState = selector,
).value
