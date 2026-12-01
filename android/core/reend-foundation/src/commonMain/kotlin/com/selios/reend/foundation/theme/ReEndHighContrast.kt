package com.selios.reend.foundation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Indica si el usuario pidió alto contraste mediante [ReEndHighContrast] o
 * `ReEndTheme(highContrast = true)`.
 *
 * Es un `staticCompositionLocalOf` porque el valor cambia rara vez (preferencia de
 * tema) y no queremos invalidar cada lectura en cada frame. Los componentes pueden
 * leerlo para reforzar decoraciones que no dependen de [ReEndColors].
 */
val LocalReEndHighContrast = staticCompositionLocalOf { false }

/**
 * Provee alto contraste sin crear un tema completo.
 *
 * Útil para probar la capa dentro de un subárbol o para un selector de preferencias:
 *
 * ```kotlin
 * ReEndHighContrast {
 *     ReEndTheme(highContrast = ReEndTheme.highContrast) { App() }
 * }
 * ```
 *
 * El proveedor no modifica [ReEndTheme.colors] por sí solo: eso lo hace
 * `ReEndTheme(highContrast = true)` (o `ReEndAnimatedTheme`). Este composable solo
 * publica la señal para componentes que quieran adaptar detalles extra.
 */
@Composable
fun ReEndHighContrast(
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalReEndHighContrast provides enabled, content = content)
}

/**
 * Ajusta una paleta para `prefers-contrast: more`.
 *
 * La web solo redefine tres tokens:
 *
 * ```css
 * --border-subtle: rgba(255,255,255,0.2);
 * --border-default: rgba(255,255,255,0.4);
 * --text-muted: #BBBBBB;
 * ```
 *
 * El port nativo refuerza además todos los bordes, inputs, textos atenuados y
 * placeholders porque no existe `forced-colors` en Android y la única palanca
 * equivalente es la preferencia de alto contraste. **No cambia** acentos, fondos,
 * superficies ni colores semánticos (error/éxito): así los componentes actuales
 * conservan su identidad y solo aumentan legibilidad y separación.
 *
 * Función pura para testear sin composición. Si [enabled] es `false` devuelve
 * [colors] sin copiar.
 *
 * @param colors paleta base (dark o light).
 * @param enabled aplica la capa de alto contraste.
 */
fun reEndHighContrastColors(
    colors: ReEndColors,
    enabled: Boolean = true,
): ReEndColors {
    if (!enabled) return colors
    val dark = colors.background.luminance() <= 0.5f
    return if (dark) {
        colors.copy(
            border = Color.White.copy(alpha = 0.2f),
            borderStrong = Color.White.copy(alpha = 0.4f),
            borderAccent = colors.primary.copy(alpha = 0.7f),
            input = Color.White.copy(alpha = 0.32f),
            mutedForeground = hsl(0f, 0f, 73.3f),
            textMuted = hsl(0f, 0f, 73.3f),
            textPlaceholder = hsl(0f, 0f, 55f),
            textDisabled = hsl(0f, 0f, 50f),
        )
    } else {
        colors.copy(
            border = Color.Black.copy(alpha = 0.3f),
            borderStrong = Color.Black.copy(alpha = 0.55f),
            borderAccent = colors.primary.copy(alpha = 0.75f),
            input = Color.Black.copy(alpha = 0.5f),
            mutedForeground = hsl(0f, 0f, 28f),
            textMuted = hsl(0f, 0f, 28f),
            textPlaceholder = hsl(0f, 0f, 35f),
            textDisabled = hsl(0f, 0f, 50f),
        )
    }
}

/**
 * Fallback documentado: Android no expone `forced-colors`, por lo que la preferencia
 * es **opt-in** explícita (`ReEndTheme(highContrast = true)` o el proveedor
 * [ReEndHighContrast]). Cuando no se activa, la paleta es exactamente la actual;
 * cuando se activa, se refuerzan bordes/textos como arriba. El anillo de foco sigue
 * usando `ring` (primario a alpha completo) y los componentes lo dibujan a 2 dp,
 * suficiente en ambos modos.
 */
