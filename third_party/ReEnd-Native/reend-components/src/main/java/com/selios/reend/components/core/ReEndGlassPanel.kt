package com.selios.reend.components.core

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import android.os.Build
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.selios.reend.components.overlay.reEndBackdropBlur
import com.selios.reend.foundation.theme.ReEndGlassStyle
import com.selios.reend.foundation.theme.ReEndGlassVariant
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow
import com.selios.reend.foundation.theme.reEndGlassStyle

/**
 * Señal de composición equivalente a `@media (prefers-reduced-transparency: reduce)`.
 *
 * Android no expone esta preferencia del sistema, así que la app (o una pantalla de
 * ajustes propia) puede proveerla:
 *
 * ```kotlin
 * ReEndReducedTransparency(enabled = accessibility.reduceTransparency) {
 *     ReEndTheme { AppContent() }
 * }
 * ```
 *
 * También se puede pasar por panel con `ReEndGlassPanel(reducedTransparency = true)`.
 */
val LocalReEndReducedTransparency = staticCompositionLocalOf { false }

/** Provee [LocalReEndReducedTransparency] a todo el subárbol. */
@Composable
fun ReEndReducedTransparency(
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalReEndReducedTransparency provides enabled, content = content)
}

/**
 * Aplica el blur de `backdrop-filter` de un [ReEndGlassStyle] a **la capa que queda
 * detrás** del panel.
 *
 * Compose no puede muestrear el framebuffer que hay debajo de un composable, igual que
 * ocurre con los overlays (ver `LIMITS-blur-overlay.md`). El patrón correcto es envolver
 * el fondo rico (imagen, grid, glow) con este modifier y colocar el panel encima:
 *
 * ```kotlin
 * val glass = reEndGlassStyle(ReEndGlassVariant.Standard, ReEndTheme.colors)
 * Box {
 *     Box(Modifier.fillMaxSize().reEndGlassBackdropBlur(glass)) {
 *         HeroBackground()
 *     }
 *     ReEndGlassPanel(variant = ReEndGlassVariant.Standard) {
 *         Text("MISSION CONTROL")
 *     }
 * }
 * ```
 *
 * Es un no-op en Android < 12, con `reducedTransparency` o con `blurRadius = 0`.
 */
fun Modifier.reEndGlassBackdropBlur(
    style: ReEndGlassStyle,
    visible: Boolean = true,
): Modifier = reEndBackdropBlur(
    radius = style.blurRadius,
    visible = visible && style.hasBackdropBlur,
)

/**
 * Panel glassmorphism ReEnd — portado de `.panel-glass`, `.panel-glass-light` y
 * `.panel-glass-dark` (`utilities.css`).
 *
 * Reproduce los valores reales del CSS en dark y light:
 *
 * | [variant] | Dark | Light |
 * |---|---|---|
 * | [ReEndGlassVariant.Standard] | `rgba(20,20,20,0.55)`, blur 16 px, borde blanco 10 %, sombra `0 4px 24px rgba(0,0,0,0.4)` | `rgba(255,255,255,0.75)`, borde negro 8 %, sombra 8 % |
 * | [ReEndGlassVariant.Strong] | `rgba(10,10,10,0.65)`, blur 12 px, borde blanco 8 % | igual (siempre oscuro) |
 * | [ReEndGlassVariant.Subtle] | `rgba(20,20,20,0.35)`, blur 12 px, borde blanco 8 % | `rgba(255,255,255,0.55)`, borde negro 6 % |
 *
 * Con [reducedTransparency] (o [LocalReEndReducedTransparency]) el relleno pasa a
 * `surface-2` y el blur a `0.dp`, como el media query del CSS; borde y sombra se
 * conservan. En el panel [ReEndGlassVariant.Strong] sobre tema claro se corrige el texto
 * `#F0F0F0` del CSS para que mantenga contraste sobre `surface-2`.
 *
 * El desenfoque real del fondo se aplica con [reEndGlassBackdropBlur] sobre una copia
 * del fondo recortada al área del panel (Android 12+); este composable dibuja alpha,
 * borde y sombra. Si se desenfoca toda la capa, el resultado se aleja de
 * `backdrop-filter`, que solo afecta el área detrás del panel.
 *
 * ```kotlin
 * ReEndGlassPanel(
 *     variant = ReEndGlassVariant.Standard,
 *     contentPadding = PaddingValues(16.dp),
 * ) {
 *     Text("GLASS PANEL", style = ReEndTheme.typography.h4)
 * }
 * ```
 *
 * @param variant variante CSS a usar.
 * @param reducedTransparency fuerza el fallback de transparencia reducida; por defecto
 *   hereda [LocalReEndReducedTransparency].
 * @param shape forma del recorte (rectangular por defecto, `--radius: 0px`).
 * @param contentPadding padding interno; `p-4` (16 dp) como la demo de Foundations.
 * @param contentColor color de contenido; [Color.Unspecified] usa el definido por la clase.
 */
@Composable
fun ReEndGlassPanel(
    modifier: Modifier = Modifier,
    variant: ReEndGlassVariant = ReEndGlassVariant.Standard,
    reducedTransparency: Boolean = LocalReEndReducedTransparency.current,
    shape: Shape = RectangleShape,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    contentColor: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = reEndGlassStyle(
        variant = variant,
        colors = ReEndTheme.colors,
        reducedTransparency = reducedTransparency,
    )
    val resolvedContentColor =
        if (contentColor == Color.Unspecified) style.contentColor else contentColor
    val shadow = style.shadow

    Column(
        modifier = modifier
            .then(
                if (shadow != null) {
                    Modifier.reEndBoxShadow(shadow, shape)
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(style.background)
            .border(style.borderWidth, style.borderColor, shape)
            .padding(contentPadding),
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
            content()
        }
    }
}

/**
 * Panel glass con **backdrop real**: fondo nítido, copia del mismo fondo recortada
 * al área del panel y desenfocada, y [ReEndGlassPanel] encima.
 *
 * Es el equivalente práctico de `backdrop-filter: blur(...)`: Compose no puede
 * muestrear el framebuffer detrás de un composable, así que el fondo se compone dos
 * veces (nítido y desenfocado). [backdrop] debe ser estable y sin efectos laterales.
 *
 * En Android < 31 el blur no está disponible; se mantiene el panel translúcido.
 *
 * ```kotlin
 * ReEndGlassSurface(
 *     variant = ReEndGlassVariant.Standard,
 *     backdrop = { Image(painter, null, Modifier.fillMaxSize(), contentScale = Crop) },
 * ) {
 *     Text("MISSION CONTROL")
 * }
 * ```
 */
@Composable
fun ReEndGlassSurface(
    modifier: Modifier = Modifier,
    variant: ReEndGlassVariant = ReEndGlassVariant.Standard,
    shape: Shape = RectangleShape,
    panelAlignment: Alignment = Alignment.Center,
    reducedTransparency: Boolean = LocalReEndReducedTransparency.current,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    backdrop: @Composable BoxScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = reEndGlassStyle(
        variant = variant,
        colors = ReEndTheme.colors,
        reducedTransparency = reducedTransparency,
    )
    val density = LocalDensity.current
    var panelOffset by remember { mutableStateOf(IntOffset.Zero) }
    var panelSize by remember { mutableStateOf(IntSize.Zero) }

    BoxWithConstraints(modifier = modifier) {
        val parentWidth = maxWidth
        val parentHeight = maxHeight

        // Fondo nítido.
        Box(Modifier.matchParentSize()) { backdrop() }

        // Copia desenfocada recortada exactamente al área del panel.
        if (
            style.hasBackdropBlur &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            panelSize.width > 0 &&
            panelSize.height > 0
        ) {
            Box(
                modifier = Modifier
                    .offset { panelOffset }
                    .size(
                        with(density) { panelSize.width.toDp() },
                        with(density) { panelSize.height.toDp() },
                    )
                    .clip(shape)
                    .graphicsLayer {
                        val radiusPx = style.blurRadius.toPx()
                        renderEffect = BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
                    },
            ) {
                Box(
                    Modifier
                        .size(parentWidth, parentHeight)
                        .graphicsLayer {
                            translationX = -panelOffset.x.toFloat()
                            translationY = -panelOffset.y.toFloat()
                        },
                ) { backdrop() }
            }
        }

        ReEndGlassPanel(
            modifier = Modifier
                .align(panelAlignment)
                .onGloballyPositioned { coordinates ->
                    panelOffset = coordinates.positionInParent().let {
                        IntOffset(it.x.toInt(), it.y.toInt())
                    }
                    panelSize = coordinates.size
                },
            variant = variant,
            reducedTransparency = reducedTransparency,
            shape = shape,
            contentPadding = contentPadding,
            content = content,
        )
    }
}
