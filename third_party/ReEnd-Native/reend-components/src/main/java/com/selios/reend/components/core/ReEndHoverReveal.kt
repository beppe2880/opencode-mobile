package com.selios.reend.components.core

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** `transition-opacity duration-200` del patrón hover reveal de la web. */
internal const val ReEndHoverRevealDurationMillis = 200

/**
 * Regla de visibilidad del overlay de [ReEndHoverReveal]. Separada de la composición
 * para poder probar la combinación hover/focus-within/slots sin un dispositivo.
 */
internal fun reEndHoverRevealVisible(
    hovered: Boolean,
    focusWithin: Boolean,
    enabled: Boolean = true,
    revealOnHover: Boolean = true,
    revealOnFocus: Boolean = true,
    tapped: Boolean = false,
    revealOnTap: Boolean = true,
): Boolean = enabled && (
    (revealOnHover && hovered) ||
        (revealOnFocus && focusWithin) ||
        (revealOnTap && tapped)
    )

/**
 * Primitiva “hover reveal” — portada de la micro-interacción de la web
 * (`group-hover:opacity-100` + `focus-within:opacity-100`).
 *
 * Muestra [content] siempre y superpone [revealContent] con un fundido de 200 ms cuando
 * el puntero entra en el contenedor **o** algún descendiente recibe foco. Así la acción
 * revelada sigue siendo alcanzable con teclado y lectores de pantalla, no solo con ratón
 * (en táctil no existe hover). El contenedor no cambia de tamaño al revelar: el overlay
 * ocupa el área completa con `matchParentSize`.
 *
 * El estado oculto es solo visual: el contenido revelado permanece compuesto para poder
 * recibir foco/Tab, y al enfocarse dispara `focus-within` y se hace visible. Si necesita
 * ocultarlo también a accesibilidad, envuélvalo condicionalmente en el slot.
 *
 * @param modifier modificador del contenedor (tamaño, borde, recorte…).
 * @param enabled `false` desactiva hover y focus-within (el overlay se queda oculto).
 * @param revealOnHover revela al pasar el puntero; `false` para revelar solo con foco.
 * @param revealOnFocus revela cuando el contenedor o un descendiente tiene foco.
 * @param revealOnTap contraparte táctil: un tap alterna el overlay (por defecto activo).
 * @param contentDescription etiqueta opcional del contenedor para lectores de pantalla.
 * @param content contenido base siempre visible.
 * @param revealContent contenido superpuesto que se revela; puede incluir controles.
 */
@Composable
fun ReEndHoverReveal(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    revealOnHover: Boolean = true,
    revealOnFocus: Boolean = true,
    revealOnTap: Boolean = true,
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit,
    revealContent: @Composable BoxScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focusWithin by remember { mutableStateOf(false) }
    var tapped by remember { mutableStateOf(false) }

    val visible = reEndHoverRevealVisible(
        hovered = hovered,
        focusWithin = focusWithin,
        enabled = enabled,
        revealOnHover = revealOnHover,
        revealOnFocus = revealOnFocus,
        tapped = tapped,
        revealOnTap = revealOnTap,
    )
    // `transition-opacity duration-200 ease`; `reEndTween` lo reduce a 0 con
    // `ReEndTheme.reduceMotion`, conservando el estado final (opacity 1 / 0).
    val overlayAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = reEndTween(
            durationMillis = ReEndHoverRevealDurationMillis,
            easing = ReEndEasing.cssEase,
        ),
        label = "hoverRevealAlpha",
    )

    Box(
        modifier = modifier
            .hoverable(interactionSource = interaction, enabled = enabled)
            // Contraparte táctil de `group-hover`: un tap alterna el overlay.
            .then(
                if (enabled && revealOnTap) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                    ) { tapped = !tapped }
                } else {
                    Modifier
                },
            )
            // `hasFocus` incluye a los descendientes: replica `:focus-within`.
            .onFocusChanged { focusWithin = it.hasFocus }
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            },
    ) {
        content()
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = overlayAlpha }
                // `bg-surface-3/90` del patrón original.
                .background(colors.surface3.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center,
        ) {
            revealContent()
        }
    }
}
