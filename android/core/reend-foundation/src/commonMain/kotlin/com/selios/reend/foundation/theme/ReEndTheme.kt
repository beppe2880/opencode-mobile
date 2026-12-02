package com.selios.reend.foundation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Modo de acento triple (ice-console): amarillo clásico, lima alternativo, ice aeroespacial. */
enum class ReEndAccentMode { Yellow, Lime, Ice }

val LocalReEndColors = staticCompositionLocalOf { ReEndColors.Dark }
val LocalReEndTypography = staticCompositionLocalOf { ReEndTypographyDefaults }
val LocalReEndShapes = staticCompositionLocalOf { ReEndShapesDefaults }
val LocalReEndReduceMotion = staticCompositionLocalOf { false }

object ReEndTheme {
    val colors: ReEndColors
        @Composable @ReadOnlyComposable
        get() = LocalReEndColors.current
    val typography: ReEndTypography
        @Composable @ReadOnlyComposable
        get() = LocalReEndTypography.current
    val shapes: Shapes
        @Composable @ReadOnlyComposable
        get() = LocalReEndShapes.current

    /** Reduce-motion activo (accesibilidad). */
    val reduceMotion: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalReEndReduceMotion.current

    /** Alto contraste activo (`ReEndTheme(highContrast = true)` o [ReEndHighContrast]). */
    val highContrast: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalReEndHighContrast.current

    val chartColors: List<Color>
        @Composable @ReadOnlyComposable
        get() = colors.chartColors
}

/**
 * Resuelve la paleta final para [darkTheme] / [accentMode] / [highContrast].
 *
 * - `Yellow`: paleta intacta.
 * - `Lime`: sustituye `primary`, `primaryForeground`, `ring`, `textAccent` y
 *   `accentForeground`, igual que la regla documentada de `ReEndAccentMode.Lime`.
 * - `highContrast`: aplica [reEndHighContrastColors] **después** del acento, para
 *   que el borde de acento use el color de marca activo.
 * - `colors`: override de marca first-class. Si no es `null`, se devuelve tal cual y
 *   se ignoran [darkTheme], [accentMode] y [highContrast]; usa `ReEndColors.Dark.copy(…)`
 *   (o `Light.copy(…)`) para cambiar solo unos tokens.
 *
 * Función pura reutilizada por [ReEndTheme] y [ReEndAnimatedTheme].
 */
fun reEndThemeColors(
    darkTheme: Boolean = true,
    accentMode: ReEndAccentMode = ReEndAccentMode.Ice,
    highContrast: Boolean = false,
    colors: ReEndColors? = null,
): ReEndColors {
    if (colors != null) return colors
    val base = if (darkTheme) ReEndColors.Dark else ReEndColors.Light
    val accented = when (accentMode) {
        ReEndAccentMode.Yellow -> base
        ReEndAccentMode.Lime -> base.copy(
            primary = base.lime,
            primaryForeground = base.black,
            ring = base.lime,
            textAccent = base.lime,
            accentForeground = base.lime,
        )
        ReEndAccentMode.Ice -> if (base.isDark) {
            base.copy(
                primary = base.ice,
                primaryForeground = base.black,
                ring = base.ice,
                textAccent = base.ice,
                accentForeground = base.ice,
                borderAccent = base.ice.copy(alpha = 0.4f),
                accentActive = base.ice,
                yellowGlow = base.iceGlow,
                chart1 = base.ice,
            )
        } else {
            base.copy(
                primary = base.ice,
                primaryForeground = base.black,
                ring = base.black,
                textAccent = base.iceDark,
                accentForeground = base.iceDark,
                borderAccent = base.black,
                accentActive = base.iceDark,
                chart1 = base.black,
                chart2 = base.iceDark,
            )
        }
    }
    return reEndHighContrastColors(accented, enabled = highContrast)
}

/**
 * Provee una paleta ya resuelta al árbol ReEnd.
 *
 * Se extrajo para que [ReEndTheme] y [ReEndAnimatedTheme] compartan exactamente la
 * misma composición de locales, tipografía, formas y seña de alto contraste.
 *
 * @param typography tipografía publicada en [LocalReEndTypography]; por defecto
 *   [ReEndTypographyDefaults].
 * @param shapes formas publicadas en [LocalReEndShapes]; por defecto
 *   [ReEndShapesDefaults].
 */
@Composable
internal fun ReEndThemeProvider(
    colors: ReEndColors,
    reduceMotion: Boolean,
    highContrast: Boolean,
    typography: ReEndTypography = ReEndTypographyDefaults,
    shapes: Shapes = ReEndShapesDefaults,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalReEndColors provides colors,
        LocalReEndTypography provides typography,
        LocalReEndShapes provides shapes,
        LocalReEndReduceMotion provides reduceMotion,
        LocalReEndHighContrast provides highContrast,
    ) {
        MaterialTheme(
            colorScheme = reEndColorScheme(colors),
            typography = reEndMaterialTypography(typography),
            shapes = shapes,
            content = content,
        )
    }
}

/**
 * Tema raíz de ReEnd.
 *
 * Esta sobrecarga mantiene la firma original (sin `highContrast`) y añade parámetros
 * opcionales al final, antes del `content` trailing, para no romper llamadas por
 * nombre ni lambdas trailing existentes. Para alto contraste usa la sobrecarga con
 * `highContrast`.
 *
 * @param darkTheme `true` para el modo oscuro (por defecto), `false` para el claro.
 * @param accentMode amarillo clásico, lima o ice (default).
 * @param reduceMotion suprime bucles decorativos y transiciones para accesibilidad.
 * @param colors override de marca first-class. Si no es `null`, sustituye la paleta
 *   resuelta y se ignoran [darkTheme]/[accentMode]; los componentes que leen
 *   `ReEndTheme.colors` reciben exactamente esta instancia.
 * @param typography override opcional de la escala tipográfica (`LocalReEndTypography`).
 * @param shapes override opcional de las formas (`LocalReEndShapes`).
 */
@Composable
fun ReEndTheme(
    darkTheme: Boolean = true,
    accentMode: ReEndAccentMode = ReEndAccentMode.Ice,
    reduceMotion: Boolean = false,
    colors: ReEndColors? = null,
    typography: ReEndTypography? = null,
    shapes: Shapes? = null,
    content: @Composable () -> Unit,
) {
    ReEndTheme(
        darkTheme = darkTheme,
        accentMode = accentMode,
        reduceMotion = reduceMotion,
        highContrast = false,
        colors = colors,
        typography = typography,
        shapes = shapes,
        content = content,
    )
}

/**
 * Tema raíz de ReEnd con capa de alto contraste aditiva.
 *
 * @param darkTheme `true` para el modo oscuro (por defecto), `false` para el claro.
 * @param accentMode amarillo clásico, lima o ice (default).
 * @param reduceMotion suprime bucles decorativos y transiciones para accesibilidad.
 * @param highContrast refuerza bordes y textos atenuados sin cambiar acentos ni
 *   superficies. Android no expone `forced-colors`, así que la preferencia es
 *   explícita (ver [ReEndHighContrast] y [reEndHighContrastColors]).
 * @param colors override de marca first-class. Si no es `null`, sustituye la paleta
 *   resuelta; [highContrast] se sigue publicando en [LocalReEndHighContrast] pero no
 *   se reaplica sobre el override (el llamador controla la paleta completa).
 * @param typography override opcional de la escala tipográfica (`LocalReEndTypography`).
 * @param shapes override opcional de las formas (`LocalReEndShapes`).
 */
@Composable
fun ReEndTheme(
    darkTheme: Boolean = true,
    accentMode: ReEndAccentMode = ReEndAccentMode.Ice,
    reduceMotion: Boolean = false,
    highContrast: Boolean,
    colors: ReEndColors? = null,
    typography: ReEndTypography? = null,
    shapes: Shapes? = null,
    content: @Composable () -> Unit,
) {
    ReEndThemeProvider(
        colors = reEndThemeColors(darkTheme, accentMode, highContrast, colors),
        reduceMotion = reduceMotion,
        highContrast = highContrast,
        typography = typography ?: ReEndTypographyDefaults,
        shapes = shapes ?: ReEndShapesDefaults,
        content = content,
    )
}
