package com.selios.reend.components.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndRadius
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/**
 * Rango de páginas con elipsis (`null` representa `…`), portado de `getPageRange`.
 *
 * - `total <= 7` → todas las páginas.
 * - En caso contrario: primera, bloque central (según `siblings`) y última,
 *   con elipsis donde haya huecos.
 */
internal fun reEndPageRange(current: Int, total: Int, siblings: Int): List<Int?> {
    if (total <= 7) return (1..total).toList()
    val left = maxOf(2, current - siblings)
    val right = minOf(total - 1, current + siblings)
    val pages = mutableListOf<Int?>(1)
    if (left > 2) pages.add(null)
    for (i in left..right) pages.add(i)
    if (right < total - 1) pages.add(null)
    pages.add(total)
    return pages
}

/**
 * Pagination ReEnd — portado de `Pagination`. Botones `◆ PREV` / `NEXT ◆` y números
 * de página con elipsis. El número activo se marca con semántica `selected`.
 */
@Composable
fun ReEndPagination(
    modifier: Modifier = Modifier,
    totalPages: Int,
    currentPage: Int,
    onPageChange: (Int) -> Unit,
    siblingCount: Int = 1,
) {
    val colors = ReEndTheme.colors
    val pages = reEndPageRange(currentPage, totalPages, siblingCount)
    val prevDisabled = currentPage <= 1
    val nextDisabled = currentPage >= totalPages

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s1),
        modifier = modifier,
    ) {
        ReEndPaginationButton(
            label = "◆ PREV",
            small = true,
            enabled = !prevDisabled,
            contentDescription = "Previous page",
            onClick = { onPageChange(currentPage - 1) },
        )
        pages.forEach { page ->
            if (page == null) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "…",
                        style = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            color = colors.mutedForeground.copy(alpha = 0.4f),
                        ),
                    )
                }
            } else {
                val active = page == currentPage
                ReEndPaginationButton(
                    label = page.toString(),
                    active = active,
                    contentDescription = "Page $page",
                    current = active,
                    onClick = { onPageChange(page) },
                )
            }
        }
        ReEndPaginationButton(
            label = "NEXT ◆",
            small = true,
            enabled = !nextDisabled,
            contentDescription = "Next page",
            onClick = { onPageChange(currentPage + 1) },
        )
    }
}

@Composable
private fun ReEndPaginationButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    small: Boolean = false,
    current: Boolean = false,
    contentDescription: String? = null,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(ReEndRadius.md)
    val bg = if (active) colors.primary else Color.Transparent
    val fg = when {
        !enabled -> colors.mutedForeground
        active -> colors.primaryForeground
        hovered -> colors.foreground
        else -> colors.mutedForeground
    }
    val borderColor = when {
        active -> colors.primary
        hovered -> colors.primary.copy(alpha = 0.4f)
        else -> colors.border
    }
    val colorSpec = tween<Color>(
        durationMillis = if (ReEndTheme.reduceMotion) 0 else ReEndDuration.fast,
        easing = ReEndEasing.cssEase,
    )
    val animatedBg by animateColorAsState(bg, colorSpec, label = "paginationBg")
    val animatedFg by animateColorAsState(fg, colorSpec, label = "paginationFg")
    val animatedBorder by animateColorAsState(borderColor, colorSpec, label = "paginationBorder")

    // El área táctil de 48dp se mantiene fuera del dibujo visual (36dp).
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .minimumInteractiveComponentSize()
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
                if (current) selected = true
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
                .clip(shape)
                .background(animatedBg)
                .border(1.dp, animatedBorder, shape)
                .then(if (focused) Modifier.border(2.dp, colors.ring, shape) else Modifier)
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
                .padding(horizontal = ReEndSpace.s2),
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = if (small) 11.sp else 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    letterSpacing = 0.05.em,
                    color = animatedFg,
                ),
            )
        }
    }
}
