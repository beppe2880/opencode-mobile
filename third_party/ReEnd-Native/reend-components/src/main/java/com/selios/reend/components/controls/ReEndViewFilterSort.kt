package com.selios.reend.components.controls

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.reEndMotionDuration
import com.selios.reend.foundation.theme.ReEndTheme

/* ═══════════════════════════════ ViewToggle ═══════════════════════════════ */

/** Modo de vista (portado de `ViewToggle`). */
enum class ReEndViewMode { Grid, List }

private const val VIEW_PREFS = "reend_view_prefs"

/**
 * View toggle ReEnd — portado de `ViewToggle`. Conmuta entre vista grid/list
 * con persistencia opcional vía [storageKey] (SharedPreferences).
 */
@Composable
fun ReEndViewToggle(
    value: ReEndViewMode? = null,
    onChange: (ReEndViewMode) -> Unit = {},
    modifier: Modifier = Modifier,
    defaultValue: ReEndViewMode = ReEndViewMode.Grid,
    storageKey: String? = null,
) {
    val colors = ReEndTheme.colors
    val context = LocalContext.current

    var internalValue by remember {
        val stored = storageKey?.let { key ->
            context.getSharedPreferences(VIEW_PREFS, Context.MODE_PRIVATE)
                .getString(key, null)
        }?.let { raw -> ReEndViewMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
        mutableStateOf(stored ?: defaultValue)
    }
    val resolved = value ?: internalValue

    fun handleChange(next: ReEndViewMode) {
        if (value == null) internalValue = next
        if (storageKey != null) {
            // Mismos valores que `localStorage` de la web: "grid" / "list".
            context.getSharedPreferences(VIEW_PREFS, Context.MODE_PRIVATE)
                .edit().putString(storageKey, next.name.lowercase()).apply()
        }
        onChange(next)
    }

    Row(
        modifier = modifier
            .border(1.dp, colors.border)
            // La web: contenedor `border` + botones `h-9` → 38px de alto total.
            .padding(1.dp)
            .semantics { contentDescription = "View toggle" },
    ) {
        ToggleButton(
            selected = resolved == ReEndViewMode.Grid,
            contentDescription = "Grid view",
            onClick = { handleChange(ReEndViewMode.Grid) },
        ) { color -> GridIcon(color = color) }
        Box(Modifier.fillMaxHeight().width(1.dp).background(colors.border))
        ToggleButton(
            selected = resolved == ReEndViewMode.List,
            contentDescription = "List view",
            onClick = { handleChange(ReEndViewMode.List) },
        ) { color -> ListIcon(color = color) }
    }
}

@Composable
private fun ToggleButton(
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val targetColor = when {
        selected -> colors.primary
        hovered -> colors.foreground
        else -> colors.mutedForeground
    }
    val targetBg = when {
        selected -> colors.primary.copy(alpha = 0.08f)
        hovered -> colors.surface2
        else -> Color.Transparent
    }
    // `transition-colors duration-150`.
    val color by androidx.compose.animation.animateColorAsState(
        targetColor,
        androidx.compose.animation.core.tween(reEndMotionDuration(ReEndDuration.fast)),
        label = "viewToggleColor",
    )
    val bg by androidx.compose.animation.animateColorAsState(
        targetBg,
        androidx.compose.animation.core.tween(reEndMotionDuration(ReEndDuration.fast)),
        label = "viewToggleBg",
    )
    Box(
        modifier = Modifier
            .size(36.dp)
            .semantics {
                role = Role.Button
                this.selected = selected
                this.contentDescription = contentDescription
            }
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content(color)
    }
}

@Composable
private fun GridIcon(color: Color) {
    Canvas(Modifier.size(14.dp)) {
        val s = 6.dp.toPx()
        val gap = 8.dp.toPx()
        drawRect(color, topLeft = Offset(0f, 0f), size = Size(s, s))
        drawRect(color, topLeft = Offset(gap, 0f), size = Size(s, s))
        drawRect(color, topLeft = Offset(0f, gap), size = Size(s, s))
        drawRect(color, topLeft = Offset(gap, gap), size = Size(s, s))
    }
}

@Composable
private fun ListIcon(color: Color) {
    Canvas(Modifier.size(14.dp)) {
        val h = 2.dp.toPx()
        val w = 14.dp.toPx()
        drawRect(color, topLeft = Offset(0f, 2.dp.toPx()), size = Size(w, h))
        drawRect(color, topLeft = Offset(0f, 6.dp.toPx()), size = Size(w, h))
        drawRect(color, topLeft = Offset(0f, 10.dp.toPx()), size = Size(w, h))
    }
}

/* ═══════════════════════════════ FilterBar ═══════════════════════════════ */

data class ReEndFilterOption(val label: String, val value: String)
data class ReEndFilter(val id: String, val label: String, val options: List<ReEndFilterOption>)
data class ReEndFilterChip(val filterId: String, val value: String, val label: String)

/**
 * Filter bar ReEnd — portado de `FilterBar`. Chips descartables, búsqueda integrada
 * y desplegables de filtro con selección múltiple.
 */
@Composable
fun ReEndFilterBar(
    filters: List<ReEndFilter>,
    modifier: Modifier = Modifier,
    activeFilters: Map<String, List<String>> = emptyMap(),
    onFilterChange: (String, List<String>) -> Unit = { _, _ -> },
    onClearAll: (() -> Unit)? = null,
    chips: List<ReEndFilterChip> = emptyList(),
    searchValue: String? = null,
    onSearchChange: ((String) -> Unit)? = null,
    searchPlaceholder: String = "SEARCH...",
) {
    val colors = ReEndTheme.colors
    var openFilterId by remember { mutableStateOf<String?>(null) }

    val hasActive = chips.isNotEmpty() || activeFilters.values.any { it.isNotEmpty() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface0)
            .border(1.dp, colors.border)
            .horizontalScroll(rememberScrollState())
            .padding(ReEndSpace.s3),
    ) {
        if (onSearchChange != null || searchValue != null) {
            SearchField(
                value = searchValue.orEmpty(),
                placeholder = searchPlaceholder,
                onValueChange = { onSearchChange?.invoke(it) },
            )
        }

        filters.forEach { filter ->
            val activeValues = activeFilters[filter.id].orEmpty()
            FilterButton(
                filter = filter,
                activeCount = activeValues.size,
                open = openFilterId == filter.id,
                onToggle = { openFilterId = if (openFilterId == filter.id) null else filter.id },
                onDismiss = { openFilterId = null },
                isOptionSelected = { value -> value in activeValues },
                onToggleOption = { value ->
                    val next = if (value in activeValues) activeValues - value else activeValues + value
                    onFilterChange(filter.id, next)
                },
            )
        }

        if (chips.isNotEmpty()) {
            Box(Modifier.height(16.dp).width(1.dp).background(colors.border))
            chips.forEach { chip ->
                FilterChipView(
                    chip = chip,
                    onRemove = {
                        val current = activeFilters[chip.filterId].orEmpty()
                        onFilterChange(chip.filterId, current - chip.value)
                    },
                )
            }
        }

        if (hasActive && onClearAll != null) {
            val clearInteraction = remember { MutableInteractionSource() }
            val clearHovered by clearInteraction.collectIsHoveredAsState()
            val clearColor by animateColorAsState(
                if (clearHovered) colors.destructive else colors.mutedForeground,
                tween(reEndMotionDuration(ReEndDuration.fast)),
                label = "filterClearColor",
            )
            Text(
                text = "CLEAR ALL",
                color = clearColor,
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                modifier = Modifier
                    .clickable(
                        interactionSource = clearInteraction,
                        indication = null,
                        onClick = onClearAll,
                    )
                    .padding(horizontal = ReEndSpace.s1, vertical = ReEndSpace.s2),
            )
        }
    }
}

@Composable
private fun SearchField(value: String, placeholder: String, onValueChange: (String) -> Unit) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        if (focused) colors.primary else colors.border,
        tween(reEndMotionDuration(ReEndDuration.fast)),
        label = "filterSearchBorder",
    )
    Box(
        modifier = Modifier
            .width(200.dp)
            .height(36.dp)
            .background(colors.surface1)
            .border(1.dp, borderColor),
    ) {
        Text(
            text = "◆",
            color = colors.mutedForeground.copy(alpha = 0.5f),
            fontSize = 14.sp,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = ReEndSpace.s3),
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = Orbitron,
                fontSize = 14.sp,
                letterSpacing = 0.025.em, // tracking-wide
                color = colors.foreground,
            ),
            // `uppercase` del TSX es visual; el valor subyacente no cambia.
            visualTransformation = VisualTransformation { text ->
                TransformedText(AnnotatedString(text.text.uppercase()), OffsetMapping.Identity)
            },
            interactionSource = interaction,
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 32.dp, end = ReEndSpace.s3)
                .semantics { contentDescription = "Search" },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder.uppercase(),
                            color = colors.mutedForeground.copy(alpha = 0.4f),
                            style = TextStyle(fontFamily = Orbitron, fontSize = 14.sp, letterSpacing = 0.025.em),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun FilterButton(
    filter: ReEndFilter,
    activeCount: Int,
    open: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    isOptionSelected: (String) -> Boolean,
    onToggleOption: (String) -> Unit,
) {
    val colors = ReEndTheme.colors
    val active = activeCount > 0
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val borderColor by animateColorAsState(
        when {
            open -> colors.primary.copy(alpha = 0.6f)
            active -> colors.primary
            hovered -> colors.borderStrong
            else -> colors.border
        },
        tween(reEndMotionDuration(ReEndDuration.fast)),
        label = "filterButtonBorder",
    )
    val bgColor by animateColorAsState(
        if (active) colors.primary.copy(alpha = 0.06f) else Color.Transparent,
        tween(reEndMotionDuration(ReEndDuration.fast)),
        label = "filterButtonBg",
    )
    val textColor by animateColorAsState(
        when {
            active -> colors.primary
            hovered -> colors.foreground
            else -> colors.mutedForeground
        },
        tween(reEndMotionDuration(ReEndDuration.fast)),
        label = "filterButtonText",
    )

    Box {
        Box(
            modifier = Modifier
                .height(36.dp)
                .semantics {
                    role = Role.DropdownList
                    stateDescription = if (open) "Expanded" else "Collapsed"
                }
                .border(1.dp, borderColor)
                .background(bgColor)
                .clickable(interactionSource = interaction, indication = null, onClick = onToggle)
                .padding(horizontal = ReEndSpace.s3),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (active) "${filter.label.uppercase()} ($activeCount)" else filter.label.uppercase(),
                color = textColor,
                style = TextStyle(fontFamily = Orbitron, fontSize = 12.sp),
            )
        }

        DropdownMenu(
            expanded = open,
            onDismissRequest = onDismiss,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
            containerColor = colors.surface2,
            border = BorderStroke(1.dp, colors.border),
            offset = DpOffset(0.dp, 4.dp),
        ) {
            filter.options.forEach { option ->
                val selected = isOptionSelected(option.value)
                val optionInteraction = remember(option.value) { MutableInteractionSource() }
                val optionHovered by optionInteraction.collectIsHoveredAsState()
                val optionBg by animateColorAsState(
                    if (optionHovered) colors.surface3 else Color.Transparent,
                    tween(reEndMotionDuration(ReEndDuration.fast)),
                    label = "filterOptionBg",
                )
                val optionColor by animateColorAsState(
                    if (selected) colors.primary else colors.foreground,
                    tween(reEndMotionDuration(ReEndDuration.fast)),
                    label = "filterOptionColor",
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .widthIn(min = 160.dp)
                        .semantics {
                            role = Role.Button
                            this.selected = selected
                        }
                        .background(optionBg)
                        .clickable(interactionSource = optionInteraction, indication = null) {
                            onToggleOption(option.value)
                        }
                        .padding(horizontal = ReEndSpace.s3, vertical = ReEndSpace.s2),
                ) {
                    Text(
                        text = if (selected) "◆" else "◇",
                        color = if (selected) colors.primary else colors.mutedForeground,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.width(ReEndSpace.s2))
                    Text(
                        text = option.label,
                        color = optionColor,
                        style = TextStyle(fontFamily = Orbitron, fontSize = 12.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipView(chip: ReEndFilterChip, onRemove: () -> Unit) {
    val colors = ReEndTheme.colors
    val removeInteraction = remember { MutableInteractionSource() }
    val removeHovered by removeInteraction.collectIsHoveredAsState()
    val removeAlpha by animateFloatAsState(
        if (removeHovered) 1f else 0.5f,
        tween(reEndMotionDuration(ReEndDuration.fast)),
        label = "filterChipRemoveAlpha",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .border(1.dp, colors.primary.copy(alpha = 0.2f))
            .background(colors.primary.copy(alpha = 0.08f))
            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Text(
            text = chip.label,
            color = colors.primary,
            style = TextStyle(fontFamily = Orbitron, fontSize = 12.sp),
        )
        Box(
            modifier = Modifier
                .size(24.dp)
                .semantics { role = Role.Button; contentDescription = "Remove ${chip.label} filter" }
                .clickable(interactionSource = removeInteraction, indication = null, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "✕",
                color = colors.primary.copy(alpha = removeAlpha),
                fontFamily = Orbitron,
                fontSize = 12.sp,
            )
        }
    }
}

/* ═══════════════════════════════ SortControl ═══════════════════════════════ */

/** Dirección de ordenación (portada de `SortDirection`). */
enum class ReEndSortDirection { Asc, Desc, None }

/** Ciclo `asc → desc → none → asc` (comportamiento de `SortControl`). */
internal fun cycleSortDirection(direction: ReEndSortDirection): ReEndSortDirection = when (direction) {
    ReEndSortDirection.Asc -> ReEndSortDirection.Desc
    ReEndSortDirection.Desc -> ReEndSortDirection.None
    ReEndSortDirection.None -> ReEndSortDirection.Asc
}

data class ReEndSortOption(val id: String, val label: String)

/**
 * Sort control ReEnd — portado de `SortControl`. Ciclo asc/desc/none por opción
 * con indicador ▲/▼.
 */
@Composable
fun ReEndSortControl(
    options: List<ReEndSortOption>,
    modifier: Modifier = Modifier,
    activeId: String? = null,
    direction: ReEndSortDirection = ReEndSortDirection.None,
    onSortChange: (String, ReEndSortDirection) -> Unit = { _, _ -> },
) {
    val colors = ReEndTheme.colors

    fun handleClick(id: String) {
        if (id == activeId) {
            onSortChange(id, cycleSortDirection(direction))
        } else {
            onSortChange(id, ReEndSortDirection.Asc)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s1),
        // La web usa `flex-wrap`; en Compose se evita el desbordamiento con scroll
        // horizontal (misma estrategia que FilterBar).
        modifier = modifier.horizontalScroll(rememberScrollState()),
    ) {
        Text(
            text = "SORT",
            color = colors.mutedForeground.copy(alpha = 0.5f),
            style = TextStyle(fontFamily = Orbitron, fontSize = 10.sp, letterSpacing = 0.1.em),
            modifier = Modifier.padding(end = ReEndSpace.s1),
        )

        options.forEach { option ->
            val active = option.id == activeId && direction != ReEndSortDirection.None
            val interaction = remember(option.id) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val borderColor by animateColorAsState(
                when {
                    active -> colors.primary.copy(alpha = 0.4f)
                    hovered -> colors.border
                    else -> Color.Transparent
                },
                tween(reEndMotionDuration(ReEndDuration.fast)),
                label = "sortBorder",
            )
            val bgColor by animateColorAsState(
                if (active) colors.primary.copy(alpha = 0.05f) else Color.Transparent,
                tween(reEndMotionDuration(ReEndDuration.fast)),
                label = "sortBg",
            )
            val textColor by animateColorAsState(
                when {
                    active -> colors.primary
                    hovered -> colors.foreground
                    else -> colors.mutedForeground
                },
                tween(reEndMotionDuration(ReEndDuration.fast)),
                label = "sortText",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .semantics { role = Role.Button; this.selected = active }
                    .border(1.dp, borderColor)
                    .background(bgColor)
                    .clickable(interactionSource = interaction, indication = null) { handleClick(option.id) }
                    .padding(horizontal = ReEndSpace.s3, vertical = 6.dp),
            ) {
                Text(
                    text = option.label.uppercase(),
                    color = textColor,
                    style = TextStyle(fontFamily = Orbitron, fontSize = 11.sp, letterSpacing = 0.05.em),
                )
                if (active) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (direction == ReEndSortDirection.Asc) "▲" else "▼",
                        color = colors.primary,
                        style = TextStyle(fontFamily = Orbitron, fontSize = 9.sp),
                    )
                }
            }
        }
    }
}
