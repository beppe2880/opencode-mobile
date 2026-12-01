package com.selios.reend.components.data

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndCollection
import com.selios.reend.components.core.reEndCollectionContainer
import com.selios.reend.components.core.reEndFocusRing
import com.selios.reend.components.core.rememberReEndFocusVisibleState
import com.selios.reend.components.inputs.ReEndCheckbox
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** Modo de selección del [ReEndSelectionGroup]. */
enum class ReEndSelectionMode { Single, Multiple }

/**
 * Ítem seleccionable de [ReEndSelectionGroup].
 *
 * @property id identificador estable; es la fuente de verdad de la selección.
 * @property label texto visible y nombre accesible del ítem.
 * @property enabled permite deshabilitar un ítem individual.
 * @property secondaryLabel texto secundario opcional.
 */
@Immutable
data class ReEndSelectionItem(
    val id: String,
    val label: String,
    val enabled: Boolean = true,
    val secondaryLabel: String? = null,
)

/**
 * Modelo puro de selección (testeable sin composición).
 *
 * Mantiene ids seleccionados, el modo ([ReEndSelectionMode.Single] o
 * [ReEndSelectionMode.Multiple]) y el ancla usada por los rangos con Shift.
 *
 * Reglas:
 * - **Single:** marcar reemplaza la selección y no se puede desmarcar con
 *   click (semántica de radio).
 * - **Multiple:** click alterna; `Shift+click` extiende desde el ancla en el
 *   orden visible de [orderedIds].
 * - El ancla se conserva durante los rangos para que Shift pueda reajustar la
 *   selección desde el punto original.
 */
@Immutable
data class ReEndSelectionState(
    val selectedIds: Set<String> = emptySet(),
    val mode: ReEndSelectionMode = ReEndSelectionMode.Multiple,
    val anchorId: String? = null,
) {
    /** Cantidad de ítems seleccionados. */
    val count: Int get() = selectedIds.size

    fun isSelected(id: String): Boolean = id in selectedIds

    /** `true` si todos los [ids] no vacíos están seleccionados. */
    fun allSelected(ids: Iterable<String>): Boolean {
        val list = ids.toList()
        return list.isNotEmpty() && list.all { it in selectedIds }
    }

    /** `true` si hay al menos un id seleccionado y no están todos. */
    fun someSelected(ids: Iterable<String>): Boolean {
        val list = ids.toList()
        if (list.isEmpty()) return false
        val selectedCount = list.count { it in selectedIds }
        return selectedCount in 1 until list.size
    }

    /** Ids seleccionados respetando el orden visible de [orderedIds]. */
    fun selectedInOrder(orderedIds: List<String>): List<String> =
        orderedIds.filter { it in selectedIds }

    /** Cambia el modo y normaliza la selección si pasa a [ReEndSelectionMode.Single]. */
    fun withMode(mode: ReEndSelectionMode): ReEndSelectionState {
        val normalized = if (mode == ReEndSelectionMode.Single) {
            selectedIds.take(1).toSet()
        } else {
            selectedIds
        }
        return copy(mode = mode, selectedIds = normalized, anchorId = anchorId?.takeIf { it in normalized } ?: normalized.firstOrNull())
    }

    /**
     * Reemplaza la selección con [ids].
     *
     * En modo single conserva como máximo el primer id. El ancla se conserva
     * si sigue seleccionada; si no, pasa al último id seleccionado.
     */
    fun withSelectedIds(ids: Iterable<String>): ReEndSelectionState {
        val requestedList = ids.toList()
        val requested = requestedList.toSet()
        val normalized = if (mode == ReEndSelectionMode.Single) requestedList.take(1).toSet() else requested
        val nextAnchor = anchorId?.takeIf { it in normalized }
            ?: requestedList.lastOrNull { it in normalized }
            ?: normalized.lastOrNull()
        return copy(selectedIds = normalized, anchorId = nextAnchor)
    }

    /**
     * Alterna [id], opcionalmente extendiendo un rango desde el ancla.
     *
     * @param orderedIds orden visible de los ítems (necesario para rangos).
     * @param extendRange `true` cuando Shift está activo.
     */
    fun withToggle(
        id: String,
        orderedIds: List<String> = emptyList(),
        extendRange: Boolean = false,
    ): ReEndSelectionState {
        if (mode == ReEndSelectionMode.Single) {
            return copy(selectedIds = setOf(id), anchorId = id)
        }
        val anchor = anchorId
        if (extendRange && anchor != null && anchor != id) {
            return withRange(anchor, id, orderedIds)
        }
        val next = if (id in selectedIds) selectedIds - id else selectedIds + id
        return copy(selectedIds = next, anchorId = id)
    }

    /**
     * Selecciona todos los ids entre [fromId] y [toId] (incluidos), en el orden
     * de [orderedIds]. En modo single selecciona solo [toId].
     *
     * Si alguno de los ids no existe en [orderedIds], cae a [withToggle] sobre
     * [toId] para no inventar un rango vacío.
     */
    fun withRange(
        fromId: String,
        toId: String,
        orderedIds: List<String>,
    ): ReEndSelectionState {
        if (mode == ReEndSelectionMode.Single) {
            return copy(selectedIds = setOf(toId), anchorId = fromId)
        }
        val fromIndex = orderedIds.indexOf(fromId)
        val toIndex = orderedIds.indexOf(toId)
        if (fromIndex < 0 || toIndex < 0) {
            return withToggle(toId)
        }
        val range = orderedIds
            .subList(minOf(fromIndex, toIndex), maxOf(fromIndex, toIndex) + 1)
            .toSet()
        return copy(selectedIds = selectedIds + range, anchorId = fromId)
    }

    /**
     * Selecciona todos los [orderedIds]. En modo single selecciona el primero.
     */
    fun withSelectAll(orderedIds: List<String>): ReEndSelectionState = when (mode) {
        ReEndSelectionMode.Single -> copy(
            selectedIds = orderedIds.firstOrNull()?.let(::setOf) ?: emptySet(),
            anchorId = orderedIds.firstOrNull(),
        )
        ReEndSelectionMode.Multiple -> {
            val next = orderedIds.toSet()
            copy(
                selectedIds = next,
                anchorId = anchorId?.takeIf { it in next } ?: orderedIds.firstOrNull(),
            )
        }
    }

    /** Limpia la selección y el ancla. */
    fun withClear(): ReEndSelectionState = copy(selectedIds = emptySet(), anchorId = null)
}

/**
 * Grupo de selección — lista de ítems seleccionables con single/multi, “select
 * all”, indicador checkbox/radio, rangos con Shift y navegación por teclado.
 *
 * **Estado controlado:** pasa [selection] y actualiza con [onSelectionChange].
 * **Estado no controlado:** omite [selection] y usa [defaultSelection].
 *
 * Comportamiento:
 * - Click/Enter/Space alternan el ítem.
 * - `Shift+Space`/`Shift+Enter` extiende el rango desde el ancla (solo multi).
 * - `Ctrl+A` selecciona todos los ítems habilitados.
 * - Flechas, `Home` y `End` mueven el foco con roving focus.
 * - El checkbox “select all” es indeterminado cuando la selección es parcial.
 *
 * Accesibilidad: el contenedor publica `CollectionInfo` (`role="list"`), cada
 * ítem publica posición/estado (`aria-posinset`, `aria-selected`) y el rol es
 * `Checkbox` (multi) o `RadioButton` (single). El resumen opcional se anuncia
 * con `aria-live="polite"`.
 *
 * ```kotlin
 * val state = remember {
 *     ReEndSelectionState(mode = ReEndSelectionMode.Multiple)
 * }
 * ReEndSelectionGroup(
 *     items = files.map { ReEndSelectionItem(it.id, it.name) },
 *     selection = state,
 *     onSelectionChange = { state = it },
 * )
 * ```
 *
 * @param items ítems visibles; su orden define los rangos.
 * @param modifier modifier del contenedor.
 * @param selection estado controlado; `null` habilita el modo no controlado.
 * @param defaultSelection estado inicial no controlado.
 * @param onSelectionChange recibe el estado completo tras cada cambio.
 * @param enabled habilita/deshabilita todo el grupo.
 * @param showSelectAll muestra el checkbox “select all” en modo multiple.
 * @param selectAllLabel etiqueta del “select all”.
 * @param selectionSummary texto opcional del resumen; recibe la cantidad.
 * @param itemContent contenido personalizado; `null` usa label + secondary.
 * @param indicator indicador personalizado; recibe el estado de selección.
 */
@Composable
fun ReEndSelectionGroup(
    items: List<ReEndSelectionItem>,
    modifier: Modifier = Modifier,
    selection: ReEndSelectionState? = null,
    defaultSelection: ReEndSelectionState = ReEndSelectionState(),
    onSelectionChange: (ReEndSelectionState) -> Unit = {},
    enabled: Boolean = true,
    showSelectAll: Boolean = true,
    selectAllLabel: String = "Select all",
    selectionSummary: ((Int) -> String)? = null,
    itemContent: (@Composable (ReEndSelectionItem, Boolean) -> Unit)? = null,
    indicator: (@Composable (Boolean) -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    var internalSelection by remember { mutableStateOf(defaultSelection) }
    val current = selection ?: internalSelection
    val enabledIds = remember(items, enabled) {
        if (enabled) items.filter { it.enabled }.map { it.id } else emptyList()
    }
    val focusRequesters = remember(items.size) { List(items.size) { FocusRequester() } }
    var focusedIndex by remember { mutableIntStateOf(-1) }
    var shiftDown by remember { mutableStateOf(false) }

    fun commit(next: ReEndSelectionState) {
        if (selection == null) internalSelection = next
        onSelectionChange(next)
    }

    fun moveFocus(step: Int) {
        val candidates = items.indices.filter { enabled && items[it].enabled }
        if (candidates.isEmpty()) return
        val next = when {
            focusedIndex !in candidates -> if (step >= 0) candidates.first() else candidates.last()
            step >= 0 -> candidates.firstOrNull { it > focusedIndex } ?: candidates.first()
            else -> candidates.lastOrNull { it < focusedIndex } ?: candidates.last()
        }
        focusedIndex = next
        focusRequesters[next].requestFocus()
    }

    Column(
        modifier = modifier
            .onPreviewKeyEvent { event ->
                when {
                    (event.key == Key.ShiftLeft || event.key == Key.ShiftRight) -> {
                        shiftDown = event.type == KeyEventType.KeyDown
                        false
                    }
                    event.type != KeyEventType.KeyDown -> false
                    event.isCtrlPressed && event.key == Key.A -> {
                        commit(current.withSelectAll(enabledIds))
                        true
                    }
                    event.key == Key.DirectionDown || event.key == Key.DirectionRight -> {
                        moveFocus(1)
                        true
                    }
                    event.key == Key.DirectionUp || event.key == Key.DirectionLeft -> {
                        moveFocus(-1)
                        true
                    }
                    event.key == Key.MoveHome -> {
                        val candidates = items.indices.filter { enabled && items[it].enabled }
                        candidates.firstOrNull()?.let {
                            focusedIndex = it
                            focusRequesters[it].requestFocus()
                        }
                        true
                    }
                    event.key == Key.MoveEnd -> {
                        val candidates = items.indices.filter { enabled && items[it].enabled }
                        candidates.lastOrNull()?.let {
                            focusedIndex = it
                            focusRequesters[it].requestFocus()
                        }
                        true
                    }
                    else -> false
                }
            }
            .selectableGroup()
            .reEndCollectionContainer(items.size),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showSelectAll && current.mode == ReEndSelectionMode.Multiple) {
            ReEndCheckbox(
                checked = current.allSelected(enabledIds),
                onCheckedChange = { checked ->
                    commit(
                        if (checked) {
                            current.withSelectAll(enabledIds)
                        } else {
                            current.withClear()
                        },
                    )
                },
                enabled = enabled && enabledIds.isNotEmpty(),
                indeterminate = current.someSelected(enabledIds),
                label = selectAllLabel,
            )
        }

        if (selectionSummary != null) {
            Text(
                text = selectionSummary(current.count),
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                },
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.mutedForeground,
                ),
            )
        }

        items.forEachIndexed { index, item ->
            val selected = current.isSelected(item.id)
            val itemEnabled = enabled && item.enabled
            val interaction = remember(item.id) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val focusVisible by rememberReEndFocusVisibleState(interaction, itemEnabled)
            val rowShape = RoundedCornerShape(0.dp)

            val background by animateColorAsState(
                targetValue = when {
                    selected -> colors.primary.copy(alpha = 0.06f)
                    hovered -> colors.primary.copy(alpha = 0.03f)
                    else -> Color.Transparent
                },
                animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
                label = "selectionItemBg",
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    selected -> colors.primary
                    hovered -> colors.primary.copy(alpha = 0.3f)
                    else -> colors.border
                },
                animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
                label = "selectionItemBorder",
            )
            val labelColor by animateColorAsState(
                targetValue = when {
                    selected -> colors.primary
                    hovered -> colors.foreground
                    else -> colors.mutedForeground
                },
                animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
                label = "selectionItemLabel",
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequesters[index])
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            focusedIndex = index
                        } else if (focusedIndex == index) {
                            focusedIndex = -1
                        }
                    }
                    .onPreviewKeyEvent { event ->
                        val isRangeKey = event.type == KeyEventType.KeyDown &&
                            event.isShiftPressed &&
                            (
                                event.key == Key.Spacebar ||
                                    event.key == Key.Enter ||
                                    event.key == Key.NumPadEnter
                                )
                        if (isRangeKey && current.mode == ReEndSelectionMode.Multiple) {
                            commit(
                                current.withToggle(
                                    id = item.id,
                                    orderedIds = enabledIds,
                                    extendRange = true,
                                ),
                            )
                            true
                        } else {
                            false
                        }
                    }
                    .selectable(
                        selected = selected,
                        enabled = itemEnabled,
                        role = if (current.mode == ReEndSelectionMode.Single) {
                            Role.RadioButton
                        } else {
                            Role.Checkbox
                        },
                        interactionSource = interaction,
                        indication = null,
                    ) {
                        commit(
                            current.withToggle(
                                id = item.id,
                                orderedIds = enabledIds,
                                extendRange = shiftDown &&
                                    current.mode == ReEndSelectionMode.Multiple,
                            ),
                        )
                    }
                    .reEndCollection(index, items.size, selected = selected)
                    .then(
                        if (focusVisible) {
                            Modifier.reEndFocusRing(rowShape, colors.primary, offset = 2.dp, width = 2.dp)
                        } else {
                            Modifier
                        },
                    )
                    .background(background)
                    .border(1.dp, borderColor, rowShape)
                    .defaultMinSize(minHeight = 48.dp)
                    .graphicsLayer { alpha = if (itemEnabled) 1f else 0.4f }
                    .hoverable(interactionSource = interaction)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (indicator != null) {
                    indicator(selected)
                } else {
                    ReEndSelectionIndicator(
                        selected = selected,
                        mode = current.mode,
                    )
                }

                Column(Modifier.weight(1f)) {
                    if (itemContent != null) {
                        itemContent(item, selected)
                    } else {
                        Text(
                            text = item.label,
                            style = TextStyle(
                                fontFamily = Inter,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = labelColor,
                            ),
                        )
                        if (item.secondaryLabel != null) {
                            Text(
                                text = item.secondaryLabel,
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = colors.mutedForeground,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Indicador por defecto: checkbox `◆` (multi) o rombo `◇/◆` (single). */
@Composable
private fun ReEndSelectionIndicator(
    selected: Boolean,
    mode: ReEndSelectionMode,
) {
    val colors = ReEndTheme.colors
    if (mode == ReEndSelectionMode.Single) {
        Text(
            text = if (selected) "\u25C6" else "\u25C7",
            modifier = Modifier
                .size(20.dp)
                .clearAndSetSemantics {},
            style = TextStyle(
                fontSize = 18.sp,
                lineHeight = 20.sp,
                color = if (selected) colors.primary else colors.mutedForeground.copy(alpha = 0.5f),
            ),
            textAlign = TextAlign.Center,
        )
    } else {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clearAndSetSemantics {}
                .clip(RoundedCornerShape(0.dp))
                .background(if (selected) colors.primary else Color.Transparent)
                .border(
                    width = 2.dp,
                    color = if (selected) colors.primary else colors.input,
                    shape = RoundedCornerShape(0.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Text(
                    text = "\u25C6",
                    style = TextStyle(
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryForeground,
                    ),
                )
            }
        }
    }
}
