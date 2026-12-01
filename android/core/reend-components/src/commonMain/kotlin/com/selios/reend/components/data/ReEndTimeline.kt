package com.selios.reend.components.data

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndCollectionAxis
import com.selios.reend.components.core.reEndCollection
import com.selios.reend.components.core.reEndCollectionContainer
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme

/** Estado de un evento de la línea de tiempo (`complete`/`current`/`upcoming`). */
enum class ReEndTimelineStatus { Complete, Current, Upcoming }

/** Marcador del nodo (◆ para activo, ◇ para pendiente). */
val ReEndTimelineStatus.marker: String
    get() = when (this) {
        ReEndTimelineStatus.Complete, ReEndTimelineStatus.Current -> "\u25C6"
        ReEndTimelineStatus.Upcoming -> "\u25C7"
    }

/** `true` para los estados que pintan el nodo en primario. */
private val ReEndTimelineStatus.isActive: Boolean
    get() = this == ReEndTimelineStatus.Complete || this == ReEndTimelineStatus.Current

/** Especificación de un evento de [ReEndTimeline]. */
data class ReEndTimelineItemSpec(
    val date: String? = null,
    val title: String,
    val description: String? = null,
    val status: ReEndTimelineStatus = ReEndTimelineStatus.Upcoming,
    /** Handler opcional: convierte el evento en un ítem táctil/clicable. */
    val onClick: (() -> Unit)? = null,
)

/**
 * Línea de tiempo vertical (`Timeline`) a partir de una lista de eventos.
 *
 * La línea conectora es única (`before:left-[9px] top-2 bottom-2 w-px`) y los nodos
 * se posicionan a `-left-[15px]` del contenido, igual que el TSX.
 */
@Composable
fun ReEndTimeline(
    modifier: Modifier = Modifier,
    items: List<ReEndTimelineItemSpec>,
) {
    ReEndTimelineContainer(modifier, count = items.size) {
        items.forEachIndexed { index, item ->
            ReEndTimelineItem(
                date = item.date,
                title = item.title,
                description = item.description,
                status = item.status,
                onClick = item.onClick,
                isLast = index == items.lastIndex,
                index = index,
                count = items.size,
            )
        }
    }
}

/**
 * Variante con slot de contenido (`Timeline` con `children`): cada hijo debe ser un
 * [ReEndTimelineItem] para mantener la línea y los espaciados correctos.
 *
 * @param count total de eventos; publica la semántica de colección del contenedor.
 */
@Composable
fun ReEndTimeline(
    modifier: Modifier = Modifier,
    count: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ReEndTimelineContainer(modifier, count, content)
}

@Composable
private fun ReEndTimelineContainer(
    modifier: Modifier = Modifier,
    count: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    Column(
        modifier = modifier
            .then(
                if (count != null) {
                    Modifier.reEndCollectionContainer(count, ReEndCollectionAxis.Vertical)
                } else {
                    Modifier
                },
            )
            // `before:absolute before:left-[9px] before:top-2 before:bottom-2 before:w-px before:bg-border`
            .drawBehind {
                val x = 9.dp.toPx()
                val top = 8.dp.toPx()
                val bottom = size.height - 8.dp.toPx()
                if (bottom > top) {
                    drawLine(
                        color = colors.border,
                        start = Offset(x, top),
                        end = Offset(x, bottom),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
            // `relative pl-6`
            .padding(start = 24.dp),
        content = content,
    )
}

/**
 * Evento de la línea de tiempo (`TimelineItem`): nodo ◆/◇, fecha, título y descripción.
 * El nodo escala 1.25× y gana glow al hacer hover (150ms).
 *
 * Con [onClick] el evento completo se vuelve táctil: semántica de botón, foco visible,
 * hover/pressed con un tinte primario muy tenue y sin ripple. Sin handler conserva el
 * comportamiento estático y el hover limitado al marcador como en la web.
 *
 * @param index/count posición 0-based y total de eventos para “elemento X de N”.
 * @param onClick handler opcional que hace el evento clickable.
 */
@Composable
fun ReEndTimelineItem(
    modifier: Modifier = Modifier,
    title: String,
    date: String? = null,
    description: String? = null,
    status: ReEndTimelineStatus = ReEndTimelineStatus.Upcoming,
    isLast: Boolean = false,
    index: Int? = null,
    count: Int? = null,
    onClick: (() -> Unit)? = null,
    /** Equivalente al `children` del `TimelineItem` web (slot tras la descripción). */
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val clickHandler = onClick
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val itemBackground by animateColorAsState(
        targetValue = when {
            clickHandler != null && pressed -> colors.primary.copy(alpha = 0.07f)
            clickHandler != null && hovered -> colors.primary.copy(alpha = 0.03f)
            else -> Color.Transparent
        },
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.default,
        ),
        label = "timelineItemBg",
    )
    val spec = tween<Float>(
        durationMillis = if (reduceMotion) 0 else ReEndDuration.fast,
        easing = ReEndEasing.default,
    )
    // `transition-all 150ms` también anima el color de la variante.
    val markerColor by animateColorAsState(
        targetValue = when {
            status.isActive -> colors.primary
            else -> colors.mutedForeground.copy(alpha = 0.4f)
        },
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.default,
        ),
        label = "timelineMarkerColor",
    )
    val markerScale by animateFloatAsState(
        // prefers-reduced-motion recorta la duración, no el estado final.
        targetValue = if (hovered) 1.25f else 1f,
        animationSpec = spec,
        label = "timelineMarkerScale",
    )
    // `current` tiene drop-shadow 6px/0.6 en reposo; hover sube a 8px/0.8 (solo activos).
    val density = LocalDensity.current
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            hovered && status.isActive -> 0.8f
            status == ReEndTimelineStatus.Current -> 0.6f
            else -> 0f
        },
        animationSpec = spec,
        label = "timelineMarkerGlow",
    )
    val glowBlur by animateFloatAsState(
        targetValue = with(density) {
            when {
                hovered && status.isActive -> 8.dp.toPx()
                status == ReEndTimelineStatus.Current -> 6.dp.toPx()
                else -> 0f
            }
        },
        animationSpec = spec,
        label = "timelineMarkerBlur",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (index != null && count != null) {
                    Modifier.reEndCollection(index, count, ReEndCollectionAxis.Vertical)
                } else {
                    Modifier
                },
            )
            .background(itemBackground)
            .then(
                if (clickHandler != null) {
                    Modifier
                        .reEndFocusVisible(
                            interactionSource = interaction,
                            color = colors.primary,
                            width = 2.dp,
                            inset = true,
                        )
                        .reEndHandCursor()
                        .hoverable(interactionSource = interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClick = clickHandler,
                        )
                } else {
                    Modifier
                },
            )
            .semantics {
                if (status == ReEndTimelineStatus.Current) stateDescription = "Current"
            },
    ) {
        Column(
            modifier = Modifier.padding(bottom = if (isLast) 0.dp else 32.dp),
        ) {
            if (date != null) {
                Text(
                    text = date,
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 11.sp,
                        lineHeight = 11.sp * 1.5f,
                        color = colors.mutedForeground.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Text(
                text = title.uppercase(),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    // `text-[14px]` hereda 1.5 de Tailwind (21px).
                    lineHeight = 21.sp,
                    color = colors.foreground,
                ),
            )
            if (description != null) {
                Text(
                    text = description,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = 13.sp,
                        // `text-[13px]` hereda 1.5 de Tailwind (19.5px).
                        lineHeight = 19.5.sp,
                        color = colors.mutedForeground,
                    ),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (content != null) {
                content()
            }
        }
        Text(
            text = status.marker,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                lineHeight = 11.sp,
                color = markerColor,
                shadow = Shadow(
                    color = colors.primary.copy(alpha = glowAlpha),
                    offset = Offset.Zero,
                    blurRadius = glowBlur,
                ),
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                // `absolute -left-[15px] top-0.5`
                .offset(x = (-15).dp, y = 2.dp)
                .graphicsLayer {
                    scaleX = markerScale
                    scaleY = markerScale
                }
                // Con el evento clickable, el hover lo emite la raíz (toda la superficie).
                .then(
                    if (clickHandler == null) {
                        Modifier.hoverable(interactionSource = interaction)
                    } else {
                        Modifier
                    },
                )
                .semantics { hideFromAccessibility() },
        )
    }
}
