package com.selios.reend.components.core

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndMotionDuration

/** Tamaños del glifo de favorito. El área táctil se mantiene en 48 dp. */
enum class ReEndFavoriteSize(val glyphSize: androidx.compose.ui.unit.TextUnit) {
    Sm(18.sp),
    Md(24.sp),
    Lg(32.sp),
}

/**
 * Toggle de favorito/like — corazón `♡ → ♥` con `aria-pressed` equivalente.
 *
 * **Controlado:** pasa [selected] y actualiza el estado en [onSelectedChange].
 * **No controlado:** omite [selected] y usa [defaultSelected] como estado inicial.
 *
 * El glifo no cambia de tamaño entre estados (evita saltos de layout) y la
 * escala de entrada (0.92 → 1, 300 ms `ease-default`) solo se reproduce al
 * marcar. Con `reduceMotion` el cambio es inmediato.
 *
 * La persistencia (favoritos del usuario, API, almacenamiento local) es
 * responsabilidad del host: este composable solo posee el estado visual.
 *
 * ```kotlin
 * // Controlado
 * var favorite by remember { mutableStateOf(false) }
 * ReEndFavoriteToggle(
 *     selected = favorite,
 *     onSelectedChange = { favorite = it },
 * )
 *
 * // No controlado
 * ReEndFavoriteToggle(defaultSelected = true, onSelectedChange = { save(it) })
 * ```
 *
 * @param selected estado controlado; `null` habilita el modo no controlado.
 * @param onSelectedChange recibe el nuevo estado (se invoca en ambos modos).
 * @param modifier modifier del control.
 * @param defaultSelected estado inicial no controlado.
 * @param size tamaño del glifo.
 * @param enabled deshabilita la interacción y reduce la opacidad.
 * @param selectedLabel etiqueta accesible cuando está marcado.
 * @param unselectedLabel etiqueta accesible cuando no está marcado.
 * @param reduceMotion desactiva la escala de entrada.
 */
@Composable
fun ReEndFavoriteToggle(
    onSelectedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    defaultSelected: Boolean = false,
    size: ReEndFavoriteSize = ReEndFavoriteSize.Md,
    enabled: Boolean = true,
    selectedLabel: String = "Unlike",
    unselectedLabel: String = "Like",
    reduceMotion: Boolean = ReEndTheme.reduceMotion,
) {
    val colors = ReEndTheme.colors
    var internalSelected by remember { mutableStateOf(defaultSelected) }
    val resolved = selected ?: internalSelected

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focusVisible by rememberReEndFocusVisibleState(interaction, enabled)
    val shape = RoundedCornerShape(0.dp)

    val glyphColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.mutedForeground.copy(alpha = 0.4f)
            resolved -> colors.destructive
            hovered -> colors.destructive
            else -> colors.mutedForeground
        },
        animationSpec = tween(
            durationMillis = reEndMotionDuration(ReEndDuration.fast),
            easing = ReEndEasing.default,
        ),
        label = "favoriteGlyph",
    )

    // Escala de entrada tipo `animate-scale-in` al marcar (300 ms, ease-default).
    val scale = remember { Animatable(1f) }
    var firstSelection by remember { mutableStateOf(true) }
    LaunchedEffect(resolved) {
        if (!firstSelection && resolved && !reduceMotion) {
            scale.snapTo(ReEndMotionSpecs.scaleInInitialScale)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ReEndKeyframe.ScaleIn.durationMillis,
                    easing = ReEndEasing.default,
                ),
            )
        } else {
            scale.snapTo(1f)
        }
        firstSelection = false
    }

    val label = if (resolved) selectedLabel else unselectedLabel

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .hoverable(interactionSource = interaction)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
                onClickLabel = label,
            ) {
                val next = !resolved
                if (selected == null) internalSelected = next
                onSelectedChange(next)
            }
            .semantics {
                role = Role.Button
                contentDescription = label
                stateDescription = if (resolved) "Selected" else "Not selected"
            }
            .then(
                if (focusVisible) {
                    Modifier.reEndFocusRing(shape, colors.primary, offset = 2.dp, width = 2.dp)
                } else {
                    Modifier
                },
            )
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (resolved) "\u2665" else "\u2661",
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clearAndSetSemantics {},
            style = TextStyle(
                fontSize = size.glyphSize,
                lineHeight = size.glyphSize,
                color = glyphColor,
            ),
            textAlign = TextAlign.Center,
        )
    }
}
