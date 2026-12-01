package com.selios.reend.components.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndType

/**
 * Estado (no controlado) de un [ReEndAccordion]. Mantiene el conjunto de items
 * expandidos; en modo `single` solo hay uno a la vez y puede colapsarse.
 */
@Stable
class ReEndAccordionState internal constructor() {
    internal val expandedItems = mutableStateListOf<Int>()
    internal var multiple = false
    internal var itemIndexCounter = 0

    internal fun claimItemIndex(): Int = itemIndexCounter++

    internal fun toggle(index: Int) {
        if (multiple) {
            if (index in expandedItems) expandedItems.remove(index) else expandedItems.add(index)
        } else {
            if (index in expandedItems) expandedItems.clear() else {
                expandedItems.clear()
                expandedItems.add(index)
            }
        }
    }

    internal fun isExpanded(index: Int): Boolean = index in expandedItems
}

private val LocalReEndAccordionState = staticCompositionLocalOf<ReEndAccordionState?> { null }
private val LocalReEndAccordionItemIndex = staticCompositionLocalOf<Int> { -1 }

/**
 * Accordion ReEnd — portado de `Accordion` (Radix). Contenedor raíz que orquesta
 * la expansión de [ReEndAccordionItem], [ReEndAccordionTrigger] y [ReEndAccordionContent].
 *
 * @param multiple `true` permite varios items abiertos a la vez (equivale a `type="multiple"`).
 */
@Composable
fun ReEndAccordion(
    modifier: Modifier = Modifier,
    multiple: Boolean = false,
    content: @Composable () -> Unit,
) {
    val state = remember { ReEndAccordionState() }
    state.multiple = multiple
    state.itemIndexCounter = 0
    CompositionLocalProvider(LocalReEndAccordionState provides state) {
        Column(modifier = modifier) { content() }
    }
}

/** Item con borde (`border border-border`). Agrupa un trigger y su contenido. */
@Composable
fun ReEndAccordionItem(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = LocalReEndAccordionState.current
        ?: error("ReEndAccordionItem debe usarse dentro de ReEndAccordion")
    val colors = ReEndTheme.colors
    val index = remember { state.claimItemIndex() }
    CompositionLocalProvider(LocalReEndAccordionItemIndex provides index) {
        Column(
            modifier = modifier.border(1.dp, colors.border, RoundedCornerShape(0.dp)),
            content = content,
        )
    }
}

/**
 * Encabezado clicable con indicador `+` que rota 45° (→ ×) al expandirse.
 * Expone semántica `expanded`.
 */
@Composable
fun ReEndAccordionTrigger(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val state = LocalReEndAccordionState.current
        ?: error("ReEndAccordionTrigger debe usarse dentro de ReEndAccordion")
    val index = LocalReEndAccordionItemIndex.current
    if (index < 0) error("ReEndAccordionTrigger debe usarse dentro de ReEndAccordionItem")
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val isExpanded = state.isExpanded(index)

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }

    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 45f else 0f,
        animationSpec = tween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "accordionSign",
    )

    val fg = if (hovered || isExpanded) colors.primary else colors.foreground
    val bg = if (hovered) colors.surfaceHover else Color.Transparent

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .background(bg)
            .then(if (focused) Modifier.border(2.dp, colors.ring, RoundedCornerShape(0.dp)) else Modifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = { state.toggle(index) },
                    )
                } else {
                    Modifier
                },
            )
            .semantics { stateDescription = if (isExpanded) "Expanded" else "Collapsed" }
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s3),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.weight(1f),
        ) {
            ProvideTextStyle(
                TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.05.em,
                    color = fg,
                ),
            ) {
                content()
            }
        }
        Text(
            text = "+",
            modifier = Modifier.graphicsLayer {
                rotationZ = if (reduceMotion) (if (isExpanded) 45f else 0f) else rotation
            },
            style = TextStyle(fontFamily = Orbitron, fontSize = 16.sp, color = colors.primary),
        )
    }
}

/** Cuerpo colapsable con animación de deslizamiento vertical (`accordion-down/up`). */
@Composable
fun ReEndAccordionContent(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = LocalReEndAccordionState.current
        ?: error("ReEndAccordionContent debe usarse dentro de ReEndAccordion")
    val index = LocalReEndAccordionItemIndex.current
    if (index < 0) error("ReEndAccordionContent debe usarse dentro de ReEndAccordionItem")
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val isExpanded = state.isExpanded(index)

    val inner: @Composable () -> Unit = {
        Box(
            modifier = modifier.padding(
                start = ReEndSpace.s4,
                end = ReEndSpace.s4,
                top = ReEndSpace.s1,
                bottom = ReEndSpace.s4,
            ),
        ) {
            ProvideTextStyle(
                TextStyle(fontFamily = Inter, fontSize = ReEndType.bodySm, color = colors.mutedForeground),
            ) {
                content()
            }
        }
    }

    if (reduceMotion) {
        if (isExpanded) inner()
    } else {
        // Catálogo `accordion-down` (250 ms) / `accordion-up` (200 ms).
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(ReEndMotionSpecs.accordionDown<IntSize>()) +
                fadeIn(ReEndMotionSpecs.fadeIn<Float>()),
            exit = shrinkVertically(ReEndMotionSpecs.accordionUp<IntSize>()) +
                fadeOut(ReEndMotionSpecs.fadeOut<Float>()),
        ) {
            inner()
        }
    }
}
