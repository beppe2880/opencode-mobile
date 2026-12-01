package com.selios.reend.components.data

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndCollectionAxis
import com.selios.reend.components.core.ReEndSlotTextStyle
import com.selios.reend.components.core.reEndCollection
import com.selios.reend.components.core.reEndCollectionContainer
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndLinkOnClickLabel
import com.selios.reend.components.core.reEndLinkSemantics
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** Lista con viñeta de diamante (`ul`). */
@Composable
fun ReEndList(
    modifier: Modifier = Modifier,
    count: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.then(
            if (count != null) {
                Modifier.reEndCollectionContainer(count, ReEndCollectionAxis.Vertical)
            } else {
                Modifier
            },
        ),
        verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
    ) {
        content()
    }
}

/**
 * Elemento de lista con viñeta `◆` decorativa (`pl-5`, bullet a 0.45em del top).
 *
 * Estático por defecto. Con [onClick] el ítem completo se vuelve táctil: semántica de
 * botón, foco visible, hover/pressed con tinte primario tenue y área mínima de 44 dp,
 * sin ripple. Los ítems sin handler conservan el layout y la semántica de colección.
 *
 * @param index/count posición 0-based y total de la lista para anunciar “elemento X de N”.
 *   Ambos deben pasarse para publicar la semántica de colección.
 * @param onClick handler opcional que hace el ítem clickable.
 */
@Composable
fun ReEndListItem(
    modifier: Modifier = Modifier,
    index: Int? = null,
    count: Int? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val clickHandler = onClick
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = when {
            clickHandler != null && pressed -> colors.primary.copy(alpha = 0.08f)
            clickHandler != null && hovered -> colors.primary.copy(alpha = 0.04f)
            else -> Color.Transparent
        },
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "listItemBg",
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
            .then(
                if (clickHandler != null) {
                    Modifier.defaultMinSize(minHeight = 44.dp)
                } else {
                    Modifier
                },
            )
            .background(background)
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
            ),
    ) {
        Text(
            text = "\u25C6",
            color = colors.primary,
            fontSize = 8.sp,
            lineHeight = 8.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                // `top-[0.45em]` sobre `text-sm` (14px) = 6.3px.
                .offset(y = 6.3.dp)
                .semantics { hideFromAccessibility() },
        )
        Box(Modifier.padding(start = 20.dp).fillMaxWidth()) {
            ProvideTextStyle(
                TextStyle(
                    fontFamily = Inter,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.foreground,
                ),
            ) {
                content()
            }
        }
    }
}

/** Lista numerada (`ol`) con numeración `01`/`02` inyectada automáticamente. */
@Composable
fun ReEndNumberedList(
    modifier: Modifier = Modifier,
    count: Int,
    itemContent: @Composable (index: Int) -> Unit,
) {
    Column(
        modifier = modifier.reEndCollectionContainer(count, ReEndCollectionAxis.Vertical),
        verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
    ) {
        repeat(count) { index ->
            ReEndNumberedListItem(index = index, count = count) { itemContent(index) }
        }
    }
}

/**
 * Elemento de lista numerada con prefijo `01`/`02` (gap 12dp, sin ancho fijo).
 *
 * @param count total de elementos; si se pasa, el ítem anuncia “elemento X de N”.
 */
@Composable
fun ReEndNumberedListItem(
    modifier: Modifier = Modifier,
    index: Int,
    count: Int? = null,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (count != null) {
                    Modifier.reEndCollection(index, count, ReEndCollectionAxis.Vertical)
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = (index + 1).toString().padStart(2, '0'),
            color = colors.primary,
            fontFamily = Orbitron,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 16.5.sp,
        )
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            ProvideTextStyle(
                TextStyle(
                    fontFamily = Inter,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.foreground,
                ),
            ) {
                content()
            }
        }
    }
}

/** Lista de descripción (`dl`). */
@Composable
fun ReEndDescriptionList(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
    ) {
        content()
    }
}

/**
 * Término de descripción (`dt`).
 *
 * @param uppercase replica `text-transform: uppercase`; usa `ReEndSlotText` en el slot.
 * @param textStyle mezcla el estilo heredado (Orbitron 11/16.5 por defecto).
 */
@Composable
fun ReEndDescriptionTerm(
    modifier: Modifier = Modifier,
    uppercase: Boolean = true,
    textStyle: TextStyle? = null,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    ReEndSlotTextStyle(
        baseStyle = TextStyle(
            fontFamily = Orbitron,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 16.5.sp,
            letterSpacing = 0.1.em,
            color = colors.mutedForeground,
        ),
        textStyle = textStyle,
        uppercase = uppercase,
    ) {
        Box(modifier.fillMaxWidth()) { content() }
    }
}

/** Detalle de descripción (`dd`). */
@Composable
fun ReEndDescriptionDetail(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    ProvideTextStyle(
        TextStyle(
            fontFamily = Inter,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.foreground,
        ),
    ) {
        Box(modifier.fillMaxWidth()) { content() }
    }
}

/** Especificación de un elemento de [ReEndLinkList]. */
data class ReEndLinkListItemSpec(
    val title: String,
    val description: String? = null,
)

/** Lista de enlaces (`ul` con separadores) con flecha de hover. */
@Composable
fun ReEndLinkList(
    modifier: Modifier = Modifier,
    items: List<ReEndLinkListItemSpec>,
    onItemClick: (index: Int) -> Unit,
) {
    Column(
        modifier = modifier.reEndCollectionContainer(items.size, ReEndCollectionAxis.Vertical),
    ) {
        items.forEachIndexed { index, item ->
            ReEndLinkListItem(
                title = item.title,
                description = item.description,
                showDivider = index > 0,
                index = index,
                count = items.size,
                onClick = { onItemClick(index) },
            )
        }
    }
}

/**
 * Variante con slot para el `children` arbitrario de `LinkList` (cada hijo debería
 * ser un [ReEndLinkListItem] con `showDivider` a partir del segundo).
 *
 * @param count total de enlaces cuando se conoce; publica la semántica de colección.
 */
@Composable
fun ReEndLinkList(
    modifier: Modifier = Modifier,
    count: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.then(
            if (count != null) {
                Modifier.reEndCollectionContainer(count, ReEndCollectionAxis.Vertical)
            } else {
                Modifier
            },
        ),
        content = content,
    )
}

/**
 * Elemento de lista de enlaces (`a`) con flecha `→` que se desplaza en hover.
 *
 * Compose no tiene `Role.Link`; se usa `Role.Button` + `onClickLabel` para que el
 * lector anuncie la acción como apertura de enlace.
 *
 * @param index/count posición 0-based y total para “elemento X de N”.
 * @param onClickLabel etiqueta de acción accesible (`aria-label` de la acción).
 */
@Composable
fun ReEndLinkListItem(
    modifier: Modifier = Modifier,
    title: String,
    onClick: () -> Unit,
    description: String? = null,
    showDivider: Boolean = false,
    index: Int? = null,
    count: Int? = null,
    onClickLabel: String = reEndLinkOnClickLabel(title),
    /** Equivalente al `children` del `LinkListItem` web; sustituye a [title]. */
    titleContent: (@Composable () -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()

    // `transition-colors` (150ms) para bg/título + `transition-all duration-200`
    // para la flecha: la web usa 200ms en el `span` de la flecha.
    // reduced-motion ⇒ duración 0, conservando el estado final.
    // `pressed` es la contraparte táctil de hover.
    val colorSpec = reEndTween<Color>(ReEndDuration.fast, easing = ReEndEasing.default)
    val arrowSpec = reEndTween<Color>(200, easing = ReEndEasing.default)
    val active = hovered || pressed
    val bg by animateColorAsState(
        targetValue = if (active) colors.surfaceHover else Color.Transparent,
        animationSpec = colorSpec,
        label = "linkItemBg",
    )
    val titleColor by animateColorAsState(
        targetValue = if (active) colors.primary else colors.foreground,
        animationSpec = colorSpec,
        label = "linkItemTitle",
    )
    val arrowColor by animateColorAsState(
        targetValue = if (active) colors.primary else colors.mutedForeground.copy(alpha = 0.4f),
        animationSpec = arrowSpec,
        label = "linkItemArrow",
    )
    // `group-hover:translate-x-0.5` (2px) con `transition-all duration-200`.
    val arrowShift by animateDpAsState(
        // prefers-reduced-motion recorta la duración, no el desplazamiento final.
        targetValue = if (active) 2.dp else 0.dp,
        animationSpec = reEndTween(200, easing = ReEndEasing.default),
        label = "linkItemArrowShift",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .then(
                if (showDivider) {
                    Modifier.drawBehind {
                        drawLine(
                            color = colors.border,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                } else Modifier,
            )
            // `focus-visible:ring-2 ring-primary ring-inset`
            .reEndFocusVisible(
                interactionSource = interaction,
                color = colors.primary,
                width = 2.dp,
                inset = true,
            )
            .then(
                if (index != null && count != null) {
                    Modifier.reEndCollection(index, count, ReEndCollectionAxis.Vertical)
                } else {
                    Modifier
                },
            )
            .reEndLinkSemantics(label = title)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
            )
            // `py-3` + `text-sm` = 44px exactos en la web.
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                ProvideTextStyle(
                    TextStyle(
                        fontFamily = Inter,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = titleColor,
                    ),
                ) {
                    if (titleContent != null) titleContent() else Text(title)
                }
                if (description != null) {
                    Text(
                        text = description,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 12.sp,
                            // `text-[12px]` hereda 1.5 de Tailwind (18px).
                            lineHeight = 18.sp,
                            color = colors.mutedForeground,
                        ),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Text(
                text = "\u2192",
                style = TextStyle(
                    fontFamily = Inter,
                    // El span hereda `text-sm` (14/20) del enlace.
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = arrowColor,
                ),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .graphicsLayer { translationX = arrowShift.toPx() }
                    .semantics { hideFromAccessibility() },
            )
        }
    }
}
