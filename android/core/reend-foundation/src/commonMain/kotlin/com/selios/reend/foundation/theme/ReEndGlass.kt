package com.selios.reend.foundation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Variantes de glassmorphism de `ReEnd-components/src/styles/utilities.css`.
 *
 * | Variante | Clase web | Dark | Light |
 * |---|---|---|---|
 * | [Standard] | `.panel-glass` | `rgba(20,20,20,0.55)` · blur 16 px | `rgba(255,255,255,0.75)` |
 * | [Strong] | `.panel-glass-dark` | `rgba(10,10,10,0.65)` · blur 12 px | siempre oscuro |
 * | [Subtle] | `.panel-glass-light` | `rgba(20,20,20,0.35)` · blur 12 px | `rgba(255,255,255,0.55)` |
 *
 * [Strong] replica el panel “siempre oscuro” de la web: en modo claro conserva el fondo
 * negro translúcido y el texto `#F0F0F0`.
 */
enum class ReEndGlassVariant {
    /** `.panel-glass` — panel estándar, blur 16 px y sombra `0 4px 24px`. */
    Standard,

    /** `.panel-glass-dark` — overlay oscuro de alto contraste, siempre oscuro. */
    Strong,

    /** `.panel-glass-light` — variante ligera, blur 12 px y sin sombra. */
    Subtle,
}

/**
 * Estilo resuelto de un panel glass, listo para dibujar en Compose.
 *
 * Los valores son los reales de `utilities.css`; no se redondean ni se reinterpretan.
 * Cuando [reducedTransparency] es `true` la clase web usa `hsl(var(--surface-2))` y
 * `backdrop-filter: none`: aquí se traduce a [background] = `colors.surface2` y
 * [blurRadius] = `0.dp`, conservando borde y sombra como el CSS.
 */
@Immutable
data class ReEndGlassStyle(
    val variant: ReEndGlassVariant,
    /** Color de relleno translúcido (o `surface-2` con transparencia reducida). */
    val background: Color,
    /** Color del borde de 1 px. */
    val borderColor: Color,
    val borderWidth: Dp = 1.dp,
    /** Radio de `backdrop-filter: blur(...)`; `0.dp` si no hay que desenfocar. */
    val blurRadius: Dp,
    /** Color de contenido por defecto (`color:` de la clase). */
    val contentColor: Color,
    /** `box-shadow` de la clase, o `null` si no declara sombra. */
    val shadow: ReEndShadowSpec?,
    /** `true` si se aplicó el fallback de `prefers-reduced-transparency`. */
    val reducedTransparency: Boolean = false,
) {
    /** `true` cuando hay que desenfocar el fondo (API 31+ y transparencia permitida). */
    val hasBackdropBlur: Boolean get() = blurRadius > 0.dp && !reducedTransparency
}

private val StrongContentColor = rgb(240, 240, 240)

/**
 * Resuelve el estilo de [variant] para la paleta [colors].
 *
 * Es una función pura (sin `@Composable`) para poder testear dark/light y el fallback de
 * transparencia sin composición.
 *
 * ```kotlin
 * val style = reEndGlassStyle(ReEndGlassVariant.Standard, ReEndColors.Light)
 * // style.background == rgba(255,255,255,0.75)
 * // style.blurRadius == 16.dp
 * ```
 *
 * @param variant variante CSS a resolver.
 * @param colors paleta activa (`ReEndColors.Dark` por defecto).
 * @param reducedTransparency equivale a `prefers-reduced-transparency: reduce`.
 */
fun reEndGlassStyle(
    variant: ReEndGlassVariant,
    colors: ReEndColors = ReEndColors.Dark,
    reducedTransparency: Boolean = false,
): ReEndGlassStyle {
    val dark = colors.isDark

    if (reducedTransparency) {
        return ReEndGlassStyle(
            variant = variant,
            background = colors.surface2,
            borderColor = when (variant) {
                ReEndGlassVariant.Standard ->
                    if (dark) rgb(255, 255, 255, 0.1f) else rgb(0, 0, 0, 0.08f)
                ReEndGlassVariant.Strong -> rgb(255, 255, 255, 0.08f)
                ReEndGlassVariant.Subtle ->
                    if (dark) rgb(255, 255, 255, 0.08f) else rgb(0, 0, 0, 0.06f)
            },
            blurRadius = 0.dp,
            // La web deja `#f0f0f0` sobre `surface-2` en modo claro para `.panel-glass-dark`
            // (contraste insuficiente). Se corrige usando el foreground del tema.
            contentColor = when {
                variant != ReEndGlassVariant.Strong -> colors.foreground
                dark -> StrongContentColor
                else -> colors.foreground
            },
            shadow = if (variant == ReEndGlassVariant.Standard) {
                ReEndShadowSpec(
                    color = rgb(0, 0, 0, if (dark) 0.4f else 0.08f),
                    offsetY = 4.dp,
                    blur = 24.dp,
                )
            } else {
                null
            },
            reducedTransparency = true,
        )
    }

    return when (variant) {
        ReEndGlassVariant.Standard -> ReEndGlassStyle(
            variant = variant,
            background = if (dark) rgb(20, 20, 20, 0.55f) else rgb(255, 255, 255, 0.75f),
            borderColor = if (dark) rgb(255, 255, 255, 0.1f) else rgb(0, 0, 0, 0.08f),
            blurRadius = 16.dp,
            contentColor = colors.foreground,
            shadow = ReEndShadowSpec(
                color = rgb(0, 0, 0, if (dark) 0.4f else 0.08f),
                offsetY = 4.dp,
                blur = 24.dp,
            ),
        )

        ReEndGlassVariant.Strong -> ReEndGlassStyle(
            variant = variant,
            // `.panel-glass-dark` no se sobreescribe en `.light`: siempre oscuro.
            background = rgb(10, 10, 10, 0.65f),
            borderColor = rgb(255, 255, 255, 0.08f),
            blurRadius = 12.dp,
            contentColor = StrongContentColor,
            shadow = null,
        )

        ReEndGlassVariant.Subtle -> ReEndGlassStyle(
            variant = variant,
            background = if (dark) rgb(20, 20, 20, 0.35f) else rgb(255, 255, 255, 0.55f),
            borderColor = if (dark) rgb(255, 255, 255, 0.08f) else rgb(0, 0, 0, 0.06f),
            blurRadius = 12.dp,
            contentColor = colors.foreground,
            shadow = null,
        )
    }
}
