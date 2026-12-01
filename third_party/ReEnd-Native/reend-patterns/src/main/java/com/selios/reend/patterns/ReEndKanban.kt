package com.selios.reend.patterns

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndCollectionAxis
import com.selios.reend.components.core.reEndCollection
import com.selios.reend.components.core.reEndCollectionContainer
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndBreakpoint
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

// ─── Modelo ──────────────────────────────────────────────────────────────────

/** Tono de la cabecera de una columna, mapeado a tokens del tema. */
enum class ReEndKanbanTone { Default, Primary, Warning, Success }

/** Tarjeta de un tablero Kanban. */
@Immutable
data class ReEndKanbanCard(
    val id: String,
    val text: String,
    val description: String? = null,
)

/** Columna de un tablero Kanban. El orden de [cards] es el orden visible. */
@Immutable
data class ReEndKanbanColumn(
    val id: String,
    val label: String,
    val cards: List<ReEndKanbanCard> = emptyList(),
    val tone: ReEndKanbanTone = ReEndKanbanTone.Default,
)

/** Dirección de movimiento usada por la alternativa de teclado al arrastre. */
internal enum class ReEndKanbanDirection { Previous, Next }

// ─── Lógica pura (testable) ──────────────────────────────────────────────────

/** Resuelve el color de la cabecera a partir de los tokens semánticos. */
internal fun reEndKanbanToneColor(colors: ReEndColors, tone: ReEndKanbanTone): Color = when (tone) {
    ReEndKanbanTone.Default -> colors.mutedForeground
    ReEndKanbanTone.Primary -> colors.primary
    ReEndKanbanTone.Warning -> colors.orange
    ReEndKanbanTone.Success -> colors.green
}

/** Descripción accesible de una columna (`aria-label` de la web). */
internal fun reEndKanbanColumnDescription(label: String, cardCount: Int): String {
    val cards = cardCount.coerceAtLeast(0)
    val suffix = if (cards == 1) "card" else "cards"
    return "${label.uppercase()} column, $cards $suffix"
}

/**
 * Mueve una tarjeta sin mutar [columns].
 *
 * - Si la tarjeta o la columna destino no existen devuelve la misma lista.
 * - Entre columnas, [targetIndex] inserta en esa posición (recortada al rango); `null`
 *   la añade al final, igual que la demo web.
 * - Dentro de la misma columna, [targetIndex] reordena; `null` es un no-op.
 */
internal fun reEndKanbanMoveCard(
    columns: List<ReEndKanbanColumn>,
    cardId: String,
    toColumnId: String,
    targetIndex: Int? = null,
): List<ReEndKanbanColumn> {
    val fromIndex = columns.indexOfFirst { column -> column.cards.any { it.id == cardId } }
    val toIndex = columns.indexOfFirst { it.id == toColumnId }
    if (fromIndex < 0 || toIndex < 0) return columns

    val card = columns[fromIndex].cards.first { it.id == cardId }
    if (fromIndex == toIndex && targetIndex == null) return columns

    val next = columns.toMutableList()
    val sourceCards = columns[fromIndex].cards.toMutableList()
    sourceCards.removeAll { it.id == cardId }

    if (fromIndex == toIndex) {
        val destination = (targetIndex ?: return columns).coerceIn(0, sourceCards.size)
        sourceCards.add(destination, card)
        next[fromIndex] = columns[fromIndex].copy(cards = sourceCards)
    } else {
        next[fromIndex] = columns[fromIndex].copy(cards = sourceCards)
        val targetCards = columns[toIndex].cards.toMutableList()
        val destination = (targetIndex ?: targetCards.size).coerceIn(0, targetCards.size)
        targetCards.add(destination, card)
        next[toIndex] = columns[toIndex].copy(cards = targetCards)
    }
    return next.toList()
}

/** Id de la columna anterior/siguiente, o `null` si ya está en un extremo. */
internal fun reEndKanbanAdjacentColumnId(
    columns: List<ReEndKanbanColumn>,
    currentColumnId: String,
    direction: ReEndKanbanDirection,
): String? {
    val index = columns.indexOfFirst { it.id == currentColumnId }
    if (index < 0) return null
    val target = when (direction) {
        ReEndKanbanDirection.Previous -> index - 1
        ReEndKanbanDirection.Next -> index + 1
    }
    return columns.getOrNull(target)?.id
}

/** Mueve una tarjeta a la columna anterior/siguiente (alternativa de teclado). */
internal fun reEndKanbanMoveCardToAdjacentColumn(
    columns: List<ReEndKanbanColumn>,
    cardId: String,
    fromColumnId: String,
    direction: ReEndKanbanDirection,
): List<ReEndKanbanColumn> {
    val target = reEndKanbanAdjacentColumnId(columns, fromColumnId, direction) ?: return columns
    return reEndKanbanMoveCard(columns, cardId, target)
}

/** Columna cuyo rectángulo contiene [position]; usada al soltar un arrastre. */
internal fun reEndKanbanColumnAt(
    columnBounds: Map<String, Rect>,
    position: Offset,
): String? = columnBounds.entries.firstOrNull { it.value.contains(position) }?.key

// ─── Componente ──────────────────────────────────────────────────────────────

private data class ReEndKanbanDrag(
    val cardId: String,
    val fromColumnId: String,
    val position: Offset,
)

/**
 * Tablero Kanban portado de `PatternsSection` (`#kanban`).
 *
 * ## Estado
 *
 * El tablero es controlado si se pasa [onColumnsChange]; en ese caso el llamador debe
 * actualizar [columns] con la nueva lista. Sin callback, el componente mantiene una copia
 * interna y mueve las tarjetas por sí mismo (modo no controlado).
 *
 * ## Interacción
 *
 * - **Arrastre:** con [dragEnabled], mantener pulsada una tarjeta y soltarla sobre otra
 *   columna la mueve al final. El arrastre usa long-press para no competir con el scroll
 *   horizontal de las columnas.
 * - **Teclado:** con una tarjeta enfocada, `Ctrl/Alt + ←/→` la mueve a la columna
 *   anterior/siguiente. TalkBack expone acciones “Move to …” por cada columna destino.
 * - **Añadir tarea:** [onAddTask] pinta el botón `+ ADD TASK` al pie de cada columna.
 *
 * ## Accesibilidad
 *
 * Columnas y tarjetas publican información de colección; la tarjeta arrastrada anuncia
 * `Grabbed` y la columna destino `Drop target`. Todas las acciones tienen targets de 44 dp
 * y foco visible.
 *
 * ## Estilo y movimiento
 *
 * Solo se usan tokens de [ReEndTheme] (`surface0/1/2`, `border`, `primary`, `orange`,
 * `green`, `mutedForeground`). Las transiciones de color respetan
 * [ReEndTheme.reduceMotion].
 *
 * @param columns columnas en orden.
 * @param onColumnsChange petición de cambio (controlado); `null` activa el estado interno.
 * @param dragEnabled habilita el arrastre por long-press.
 * @param onAddTask acción del botón de añadir tarea; `null` oculta el botón.
 * @param addTaskLabel texto del botón de añadir.
 * @param onCardClick acción opcional al pulsar una tarjeta.
 * @param emptyLabel texto cuando no hay columnas.
 */
@Composable
fun ReEndKanban(
    modifier: Modifier = Modifier,
    columns: List<ReEndKanbanColumn>,
    onColumnsChange: ((List<ReEndKanbanColumn>) -> Unit)? = null,
    dragEnabled: Boolean = true,
    onAddTask: ((columnId: String) -> Unit)? = null,
    addTaskLabel: String = "+ ADD TASK",
    onCardClick: ((ReEndKanbanCard) -> Unit)? = null,
    emptyLabel: String = "No tasks",
) {
    val colors = ReEndTheme.colors

    var internalColumns by remember { mutableStateOf(columns) }
    val currentColumns = if (onColumnsChange != null) columns else internalColumns
    val commit: (List<ReEndKanbanColumn>) -> Unit = { next ->
        if (onColumnsChange != null) onColumnsChange(next) else internalColumns = next
    }

    var columnBounds by remember { mutableStateOf<Map<String, Rect>>(emptyMap()) }
    var drag by remember { mutableStateOf<ReEndKanbanDrag?>(null) }
    val activeDrag = drag
    val dropTargetId = activeDrag?.let { reEndKanbanColumnAt(columnBounds, it.position) }

    if (currentColumns.isEmpty()) {
        Text(
            text = emptyLabel,
            style = ReEndTheme.typography.bodySm,
            color = colors.mutedForeground,
            modifier = modifier
                .fillMaxWidth()
                .padding(ReEndSpace.s6),
        )
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compact = maxWidth < ReEndBreakpoint.tablet
        val columnWidth = if (compact) {
            (maxWidth - ReEndSpace.s4).coerceAtLeast(200.dp)
        } else {
            240.dp
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = ReEndSpace.s2)
                .reEndCollectionContainer(
                    count = currentColumns.size,
                    axis = ReEndCollectionAxis.Horizontal,
                ),
            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
        ) {
            currentColumns.forEachIndexed { columnIndex, column ->
                ReEndKanbanColumnView(
                    modifier = Modifier
                        .width(columnWidth)
                        .onGloballyPositioned { coordinates ->
                            val bounds = coordinates.boundsInRoot()
                            if (columnBounds[column.id] != bounds) {
                                columnBounds = columnBounds + (column.id to bounds)
                            }
                        },
                    column = column,
                    index = columnIndex,
                    total = currentColumns.size,
                    isDropTarget = drag != null && dropTargetId == column.id,
                    draggingCardId = activeDrag?.cardId,
                    dragEnabled = dragEnabled,
                    moveTargets = currentColumns.filter { it.id != column.id },
                    onAddTask = onAddTask?.let { callback -> { callback(column.id) } },
                    addTaskLabel = addTaskLabel,
                    onCardClick = onCardClick,
                    onCardDragStart = { cardId, position ->
                        drag = ReEndKanbanDrag(cardId, column.id, position)
                    },
                    onCardDrag = { amount ->
                        drag = drag?.let { state -> state.copy(position = state.position + amount) }
                    },
                    onCardDragEnd = {
                        val state = drag
                        if (state != null) {
                            val target = reEndKanbanColumnAt(columnBounds, state.position)
                            if (target != null && target != state.fromColumnId) {
                                commit(reEndKanbanMoveCard(currentColumns, state.cardId, target))
                            }
                        }
                        drag = null
                    },
                    onCardDragCancel = { drag = null },
                    onMoveCardToColumn = { cardId, target ->
                        commit(reEndKanbanMoveCard(currentColumns, cardId, target))
                    },
                    onMoveCardAdjacent = { cardId, direction ->
                        commit(
                            reEndKanbanMoveCardToAdjacentColumn(
                                columns = currentColumns,
                                cardId = cardId,
                                fromColumnId = column.id,
                                direction = direction,
                            ),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun ReEndKanbanColumnView(
    modifier: Modifier,
    column: ReEndKanbanColumn,
    index: Int,
    total: Int,
    isDropTarget: Boolean,
    draggingCardId: String?,
    dragEnabled: Boolean,
    moveTargets: List<ReEndKanbanColumn>,
    onAddTask: (() -> Unit)?,
    addTaskLabel: String,
    onCardClick: ((ReEndKanbanCard) -> Unit)?,
    onCardDragStart: (cardId: String, position: Offset) -> Unit,
    onCardDrag: (Offset) -> Unit,
    onCardDragEnd: () -> Unit,
    onCardDragCancel: () -> Unit,
    onMoveCardToColumn: (cardId: String, columnId: String) -> Unit,
    onMoveCardAdjacent: (cardId: String, direction: ReEndKanbanDirection) -> Unit,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val background by animateColorAsState(
        targetValue = if (isDropTarget) {
            colors.primary.copy(alpha = 0.03f)
        } else {
            colors.surface1
        },
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "kanbanColumnBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isDropTarget) {
            colors.primary.copy(alpha = 0.2f)
        } else {
            colors.border
        },
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "kanbanColumnBorder",
    )

    Column(
        modifier = modifier
            .background(background)
            .border(1.dp, borderColor)
            .padding(ReEndSpace.s3)
            .reEndCollection(index = index, count = total, axis = ReEndCollectionAxis.Horizontal)
            .semantics {
                contentDescription = reEndKanbanColumnDescription(column.label, column.cards.size)
                if (isDropTarget) stateDescription = "Drop target"
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = column.label.uppercase(),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.1f.em,
                ),
                color = reEndKanbanToneColor(colors, column.tone),
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(ReEndSpace.s2))
            Box(
                modifier = Modifier
                    .background(colors.surface2)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = column.cards.size.toString(),
                    style = typography.label.copy(fontFamily = JetBrainsMono),
                    color = colors.mutedForeground,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = ReEndSpace.s3)
                .reEndCollectionContainer(
                    count = column.cards.size,
                    axis = ReEndCollectionAxis.Vertical,
                ),
            verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
        ) {
            column.cards.forEachIndexed { cardIndex, card ->
                ReEndKanbanCardView(
                    card = card,
                    columnId = column.id,
                    index = cardIndex,
                    total = column.cards.size,
                    dragging = draggingCardId == card.id,
                    dragEnabled = dragEnabled,
                    moveTargets = moveTargets,
                    onClick = onCardClick?.let { callback -> { callback(card) } },
                    onDragStart = { position -> onCardDragStart(card.id, position) },
                    onDrag = onCardDrag,
                    onDragEnd = onCardDragEnd,
                    onDragCancel = onCardDragCancel,
                    onMoveToColumn = { target -> onMoveCardToColumn(card.id, target) },
                    onMoveAdjacent = { direction -> onMoveCardAdjacent(card.id, direction) },
                )
            }
        }

        if (onAddTask != null) {
            Spacer(Modifier.height(ReEndSpace.s2))
            ReEndKanbanAddTask(label = addTaskLabel, onClick = onAddTask)
        }
    }
}

@Composable
private fun ReEndKanbanCardView(
    card: ReEndKanbanCard,
    columnId: String,
    index: Int,
    total: Int,
    dragging: Boolean,
    dragEnabled: Boolean,
    moveTargets: List<ReEndKanbanColumn>,
    onClick: (() -> Unit)?,
    onDragStart: (position: Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onMoveToColumn: (columnId: String) -> Unit,
    onMoveAdjacent: (direction: ReEndKanbanDirection) -> Unit,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var originInRoot by remember { mutableStateOf(Offset.Zero) }

    val borderColor by animateColorAsState(
        targetValue = when {
            dragging -> colors.primary.copy(alpha = 0.4f)
            hovered -> colors.primary.copy(alpha = 0.4f)
            // `border-border/50` en la card normal de la web.
            else -> colors.border.copy(alpha = 0.5f)
        },
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "kanbanCardBorder",
    )

    val moveActions = remember(moveTargets) {
        moveTargets.map { target ->
            CustomAccessibilityAction(label = "Move to ${target.label.uppercase()}") {
                onMoveToColumn(target.id)
                true
            }
        }
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClickLabel = "Open ${card.text}",
            onClick = onClick,
        )
    } else {
        Modifier.focusable(interactionSource = interaction)
    }

    val borderModifier = if (dragging) {
        Modifier.reEndDashedBorder(colors.primary.copy(alpha = 0.4f))
    } else {
        Modifier.border(1.dp, borderColor)
    }

    val dragModifier = if (dragEnabled) {
        Modifier
            .onGloballyPositioned { originInRoot = it.positionInRoot() }
            .pointerInput(card.id, columnId, dragEnabled) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { local -> onDragStart(originInRoot + local) },
                    onDrag = { change, amount ->
                        change.consume()
                        onDrag(amount)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                )
            }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dragging) 0.5f else 1f)
            .background(colors.surface0)
            .then(borderModifier)
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
                color = colors.primary,
                inset = true,
                enabled = dragEnabled || onClick != null,
            )
            .hoverable(interaction, enabled = dragEnabled || onClick != null)
            .reEndHandCursor()
            .then(clickModifier)
            .then(dragModifier)
            .onPreviewKeyEvent { event ->
                if (!dragEnabled || event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                if (!event.isCtrlPressed && !event.isAltPressed) {
                    return@onPreviewKeyEvent false
                }
                val direction = when (event.key) {
                    Key.DirectionLeft -> ReEndKanbanDirection.Previous
                    Key.DirectionRight -> ReEndKanbanDirection.Next
                    else -> return@onPreviewKeyEvent false
                }
                onMoveAdjacent(direction)
                true
            }
            .semantics {
                if (dragging) stateDescription = "Grabbed"
                if (moveActions.isNotEmpty()) customActions = moveActions
            }
            .padding(10.dp)
            .reEndCollection(
                index = index,
                count = total,
                axis = ReEndCollectionAxis.Vertical,
            ),
    ) {
        Column {
            Text(
                text = card.text,
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                ),
                color = colors.foreground,
            )
            if (!card.description.isNullOrBlank()) {
                Spacer(Modifier.height(ReEndSpace.s1))
                Text(
                    text = card.description,
                    style = typography.caption,
                    color = colors.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun ReEndKanbanAddTask(label: String, onClick: () -> Unit) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val borderColor by animateColorAsState(
        targetValue = if (hovered) colors.primary.copy(alpha = 0.4f) else colors.border,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "kanbanAddTaskBorder",
    )
    val foreground by animateColorAsState(
        targetValue = if (hovered) colors.primary else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "kanbanAddTaskForeground",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .reEndDashedBorder(borderColor)
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
                color = colors.primary,
                inset = true,
            )
            .hoverable(interaction)
            .reEndHandCursor()
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.05f.em,
            ),
            color = foreground,
            modifier = Modifier.padding(ReEndSpace.s2),
        )
    }
}

/** Borde discontinuo de 1 dp, equivalente a `border-dashed`. */
private fun Modifier.reEndDashedBorder(
    color: Color,
    width: Dp = 1.dp,
    dash: Dp = 4.dp,
    gap: Dp = 3.dp,
): Modifier = drawBehind {
    val stroke = width.toPx()
    drawRect(
        color = color,
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(
            width = (size.width - stroke).coerceAtLeast(0f),
            height = (size.height - stroke).coerceAtLeast(0f),
        ),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx())),
        ),
    )
}
