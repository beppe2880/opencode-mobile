package com.selios.reend.components.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndLinkOnClickLabel
import com.selios.reend.components.core.reEndLinkSemantics
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Un elemento del breadcrumb. `href` se conserva por paridad; `onClick` dispara la acción. */
data class ReEndBreadcrumbItem(
    val label: String,
    val href: String? = null,
    val onClick: (() -> Unit)? = null,
)

/** Clave de semántica que aproxima `aria-current` (p. ej. `"page"`). */
val ReEndAriaCurrent = SemanticsPropertyKey<String>("ReEndAriaCurrent")

/**
 * Breadcrumb ReEnd — portado de `Breadcrumb`. Navegación con separador `›` entre
 * migas; la última miga se marca como página actual (`aria-current="page"`).
 *
 * Las etiquetas deben proveerse en MAYÚSCULAS.
 */
@Composable
fun ReEndBreadcrumb(
    modifier: Modifier = Modifier,
    items: List<ReEndBreadcrumbItem>,
    separator: @Composable () -> Unit = { ReEndBreadcrumbSeparator() },
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
        modifier = modifier,
    ) {
        items.forEachIndexed { index, item ->
            val isCurrent = index == items.lastIndex
            when {
                isCurrent -> ReEndBreadcrumbCurrent(item.label)
                item.onClick != null -> {
                    ReEndBreadcrumbLink(item)
                    separator()
                }
                else -> {
                    ReEndBreadcrumbStatic(item.label)
                    separator()
                }
            }
        }
    }
}

@Composable
private fun ReEndBreadcrumbLink(item: ReEndBreadcrumbItem) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val color by animateColorAsState(
        targetValue = if (hovered) colors.primary else colors.mutedForeground,
        animationSpec = tween(
            durationMillis = if (ReEndTheme.reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.cssEase,
        ),
        label = "breadcrumbLinkColor",
    )
    Text(
        text = item.label,
        color = color,
        style = TextStyle(fontFamily = Orbitron, fontSize = 12.sp, letterSpacing = 0.05.em),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .reEndLinkSemantics(item.label)
            .reEndHandCursor()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = reEndLinkOnClickLabel(item.label),
                role = Role.Button,
                onClick = { item.onClick?.invoke() },
            ),
    )
}

@Composable
private fun ReEndBreadcrumbStatic(label: String) {
    val colors = ReEndTheme.colors
    Text(
        text = label,
        color = colors.mutedForeground,
        style = TextStyle(fontFamily = Orbitron, fontSize = 12.sp, letterSpacing = 0.05.em),
    )
}

@Composable
private fun ReEndBreadcrumbCurrent(label: String) {
    val colors = ReEndTheme.colors
    Text(
        text = label,
        color = colors.foreground,
        style = TextStyle(
            fontFamily = Orbitron,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.05.em,
        ),
        modifier = Modifier.semantics { this[ReEndAriaCurrent] = "page" },
    )
}

@Composable
private fun ReEndBreadcrumbSeparator() {
    val colors = ReEndTheme.colors
    Text(
        text = "›",
        style = TextStyle(
            fontFamily = Orbitron,
            fontSize = 10.sp,
            color = colors.mutedForeground.copy(alpha = 0.4f),
        ),
    )
}
