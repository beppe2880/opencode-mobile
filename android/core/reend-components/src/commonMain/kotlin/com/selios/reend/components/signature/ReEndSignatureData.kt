package com.selios.reend.components.signature

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndInfiniteFloat
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Instant

/* ── CommandOutput ────────────────────────────────────────────────────────── */

enum class ReEndLogLevel { System, Info, Success, Warning, Error }

data class ReEndLogEntry(
    val level: ReEndLogLevel,
    val message: String,
    val timestamp: String? = null,
    /** Equivalente al `id` opcional de React; si es null se usa el índice. */
    val id: Any? = null,
)

private data class LogConfig(val prefix: String, val color: Color)

private fun logConfig(colors: ReEndColors, level: ReEndLogLevel): LogConfig = when (level) {
    ReEndLogLevel.System -> LogConfig("[SYS] ", colors.mutedForeground)
    ReEndLogLevel.Info -> LogConfig("[INFO]", colors.blue)
    ReEndLogLevel.Success -> LogConfig("[OK]  ", colors.green)
    ReEndLogLevel.Warning -> LogConfig("[WARN]", colors.orange)
    ReEndLogLevel.Error -> LogConfig("[ERR] ", colors.destructive)
}

private fun currentIsoStamp(): String {
    val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
    return "${now.year.toString().padStart(4, '0')}.${pad2(now.monthNumber)}.${pad2(now.dayOfMonth)}/${pad2(now.hour)}:${pad2(now.minute)}:${pad2(now.second)}"
}

/**
 * Consola de salida tipo terminal portada de `CommandOutput`.
 * Cabecera opcional, cursor con `animate-pulse` (2 s), hover por fila y auto-scroll.
 */
@Composable
fun ReEndCommandOutput(
    entries: List<ReEndLogEntry>,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
    headerText: String = "TERMINAL",
    showCursor: Boolean = true,
    autoScroll: Boolean = true,
    maxHeight: Dp = 320.dp,
    showTimestamp: Boolean = false,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val scrollState = rememberScrollState()

    LaunchedEffect(entries, autoScroll) {
        if (autoScroll) {
            // El `useEffect` de la web corre tras el pintado. En Compose el primer frame
            // compone+mide las entradas nuevas y el segundo ya ve el maxValue real.
            withFrameNanos { }
            withFrameNanos { }
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    // `animate-pulse`: opacity 1 → .5 → 1 en 2 s.
    val pulseAlpha = reEndInfiniteFloat(
        spec = ReEndMotionSpecs.pulseAlphaLoop(),
        initialValue = 1f,
        targetValue = 0.5f,
        label = "cursorAlpha",
        reduceMotion = reduceMotion,
        frozenValue = 1f,
    )

    Column(
        modifier = modifier
            .background(colors.background)
            .border(1.dp, colors.border, RoundedCornerShape(0.dp)),
    ) {
        if (showHeader) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(3) { Box(Modifier.size(10.dp).background(colors.surface2)) }
                }
                Text(
                    text = headerText.uppercase(),
                    color = colors.mutedForeground.copy(alpha = 0.6f),
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp, letterSpacing = 0.15.em),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(scrollState)
                .padding(vertical = ReEndSpace.s2)
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = headerText
                },
        ) {
            if (entries.isEmpty()) {
                Text(
                    text = "No output.",
                    color = colors.mutedForeground.copy(alpha = 0.4f),
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, lineHeight = 18.sp),
                    modifier = Modifier.padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2),
                )
            }
            entries.forEachIndexed { index, entry ->
                key(entry.id ?: index) {
                    CommandOutputRow(
                        entry = entry,
                        showTimestamp = showTimestamp,
                    )
                }
            }
            if (showCursor) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        // `py-0.5 mt-0.5`: 4 dp arriba y 2 dp abajo.
                        .padding(start = ReEndSpace.s4, end = ReEndSpace.s4, top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
                ) {
                    Spacer(Modifier.width(54.dp))
                    Box(
                        Modifier
                            .size(8.dp, 16.dp)
                            .graphicsLayer { alpha = if (reduceMotion) 1f else pulseAlpha }
                            .background(colors.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun CommandOutputRow(
    entry: ReEndLogEntry,
    showTimestamp: Boolean,
) {
    val colors = ReEndTheme.colors
    val cfg = logConfig(colors, entry.level)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val background by animateColorAsState(
        targetValue = if (hovered) colors.surface1 else Color.Transparent,
        animationSpec = tween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "log-row-hover",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(background)
            .hoverable(interaction)
            .padding(horizontal = ReEndSpace.s4, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
    ) {
        Text(
            text = cfg.prefix,
            color = cfg.color,
            style = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.5.sp),
            modifier = Modifier.width(54.dp),
        )
        if (showTimestamp) {
            Text(
                text = entry.timestamp ?: currentIsoStamp(),
                color = colors.mutedForeground.copy(alpha = 0.4f),
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 16.5.sp),
            )
        }
        Text(
            text = entry.message,
            color = colors.foreground,
            // `text-[13px]` hereda line-height 1.5 del body (19.5 px).
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 13.sp, lineHeight = 19.5.sp),
        )
    }
}

/* ── CountdownTimer ───────────────────────────────────────────────────────── */

enum class ReEndCountdownSize { Sm, Md, Lg }

internal data class CountdownParts(
    val days: Int,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
    val total: Long,
)

internal fun computeCountdownParts(totalMs: Long): CountdownParts {
    val total = if (totalMs < 0) 0L else totalMs
    return CountdownParts(
        days = (total / 86_400_000L).toInt(),
        hours = ((total / 3_600_000L) % 24L).toInt(),
        minutes = ((total / 60_000L) % 60L).toInt(),
        seconds = ((total / 1_000L) % 60L).toInt(),
        total = total,
    )
}

internal fun pad2(n: Int): String = n.toString().padStart(2, '0')

/**
 * Acepta ISO-8601 con instante/zona y también fechas locales (`yyyy-MM-dd'T'HH:mm`,
 * `yyyy-MM-dd`), como `new Date(targetDate)` en la web.
 */
private fun parseTargetDate(value: String): Long? {
    val parsers = listOf<() -> Long>(
        { Instant.parse(value).toEpochMilliseconds() },
        { LocalDateTime.parse(value).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds() },
        { LocalDate.parse(value).atStartOfDayIn(TimeZone.currentSystemDefault()).toEpochMilliseconds() },
    )
    for (parser in parsers) {
        val result = runCatching { parser() }
        if (result.isSuccess) return result.getOrNull()
    }
    return null
}

@Composable
private fun UnitCell(value: String, unit: String, digitSize: TextUnit, unitSize: TextUnit) {
    val colors = ReEndTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = value,
            color = colors.primary,
            style = TextStyle(
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = digitSize,
                // `leading-none` + sin padding de fuente extra.
                lineHeight = digitSize,
                fontFeatureSettings = "tnum",
            ),
        )
        Text(
            text = unit,
            color = colors.mutedForeground.copy(alpha = 0.6f),
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = unitSize, lineHeight = unitSize * 1.5f, letterSpacing = 0.1.em),
        )
    }
}

@Composable
private fun Colon(size: TextUnit, colors: ReEndColors) {
    Text(
        text = ":",
        color = colors.primary.copy(alpha = 0.3f),
        style = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = size),
        modifier = Modifier.padding(bottom = 16.dp),
    )
}

/**
 * Cuenta regresiva portada de `CountdownTimer`.
 * Acepta una fecha ([targetDate]) o una duración en segundos ([seconds]).
 */
@Composable
fun ReEndCountdownTimer(
    modifier: Modifier = Modifier,
    targetDate: String? = null,
    seconds: Long? = null,
    onComplete: (() -> Unit)? = null,
    label: String? = null,
    autoHideZero: Boolean = false,
    showDays: Boolean = true,
    size: ReEndCountdownSize = ReEndCountdownSize.Md,
) {
    val targetEpochMs = remember(targetDate, seconds) {
        when {
            targetDate != null -> parseTargetDate(targetDate) ?: Clock.System.now().toEpochMilliseconds()
            seconds != null -> Clock.System.now().toEpochMilliseconds() + seconds * 1000L
            else -> Clock.System.now().toEpochMilliseconds()
        }
    }

    var parts by remember { mutableStateOf(computeCountdownParts(targetEpochMs - Clock.System.now().toEpochMilliseconds())) }

    LaunchedEffect(targetEpochMs, onComplete) {
        var completed = false
        while (true) {
            val p = computeCountdownParts(targetEpochMs - Clock.System.now().toEpochMilliseconds())
            parts = p
            if (p.total <= 0L) {
                if (!completed) {
                    completed = true
                    onComplete?.invoke()
                }
                break
            }
            delay(1000L)
        }
    }

    val displayDays = showDays && !(autoHideZero && parts.days == 0)

    val digitSize = when (size) {
        ReEndCountdownSize.Sm -> 24.sp
        ReEndCountdownSize.Md -> 48.sp
        ReEndCountdownSize.Lg -> 72.sp
    }
    val unitSize = when (size) {
        ReEndCountdownSize.Sm -> 9.sp
        ReEndCountdownSize.Md -> 10.sp
        ReEndCountdownSize.Lg -> 11.sp
    }
    val colonSize = when (size) {
        ReEndCountdownSize.Sm -> 20.sp
        ReEndCountdownSize.Md -> 30.sp
        ReEndCountdownSize.Lg -> 48.sp
    }
    val colors = ReEndTheme.colors
    val ariaLabel = "Countdown: ${parts.days} days ${parts.hours} hours ${parts.minutes} minutes ${parts.seconds} seconds"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
        modifier = modifier.semantics { contentDescription = ariaLabel },
    ) {
        if (label != null) {
            Text(
                text = label.uppercase(),
                color = colors.mutedForeground,
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 16.5.sp, letterSpacing = 0.1.em),
            )
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
        ) {
            if (displayDays) {
                UnitCell(parts.days.toString(), "DAYS", digitSize, unitSize)
                Colon(colonSize, colors)
            }
            UnitCell(pad2(parts.hours), "HRS", digitSize, unitSize)
            Colon(colonSize, colors)
            UnitCell(pad2(parts.minutes), "MIN", digitSize, unitSize)
            Colon(colonSize, colors)
            UnitCell(pad2(parts.seconds), "SEC", digitSize, unitSize)
        }
    }
}

/* ── TacticalTable ────────────────────────────────────────────────────────── */

enum class ReEndTableCellAlign { Left, Center, Right }
enum class ReEndSortDirection { Asc, Desc }

class ReEndTacticalColumn<T>(
    val key: String,
    val header: String,
    val sortable: Boolean = false,
    val align: ReEndTableCellAlign = ReEndTableCellAlign.Left,
    val width: Dp? = null,
    val text: ((T) -> String)? = null,
    /** Si se define, tiene prioridad sobre [text] (igual que `col.cell` en la web). */
    val cell: (@Composable (T, Int) -> Unit)? = null,
)

private fun alignFor(a: ReEndTableCellAlign): TextAlign = when (a) {
    ReEndTableCellAlign.Left -> TextAlign.Left
    ReEndTableCellAlign.Center -> TextAlign.Center
    ReEndTableCellAlign.Right -> TextAlign.Right
}

private fun boxAlignmentFor(a: ReEndTableCellAlign): Alignment = when (a) {
    ReEndTableCellAlign.Left -> Alignment.CenterStart
    ReEndTableCellAlign.Center -> Alignment.Center
    ReEndTableCellAlign.Right -> Alignment.CenterEnd
}

/**
 * Anchos resueltos para las columnas de [ReEndTacticalTable] y ancho del lienzo.
 * [tableWidth] es siempre ≥ `viewportWidth` y ≥ la suma de [widths].
 */
internal data class ReEndTacticalColumnWidths(
    val widths: List<Dp>,
    val tableWidth: Dp,
)

/**
 * Resuelve los anchos de columna imitando `table-layout: auto`:
 *
 * - Un ancho explícito (`ReEndTacticalColumn.width`) manda.
 * - Las columnas automáticas usan el ancho medido, acotado por `minAutoWidth` y
 *   `maxAutoWidth`.
 * - Si sobra espacio hasta el viewport, se reparte entre las columnas
 *   automáticas (o entre todas si no hay ninguna automática), como `w-full`.
 * - Si la suma supera el viewport, el lienzo crece y la tabla hace scroll.
 *
 * Función pura para poder probarla sin composición.
 */
internal fun resolveReEndTacticalColumnWidths(
    requestedWidths: List<Dp?>,
    measuredAutoWidths: List<Dp>,
    viewportWidth: Dp,
    minAutoWidth: Dp = 96.dp,
    maxAutoWidth: Dp? = 360.dp,
): ReEndTacticalColumnWidths {
    if (requestedWidths.isEmpty()) {
        return ReEndTacticalColumnWidths(emptyList(), viewportWidth.coerceAtLeast(0.dp))
    }
    val viewport = viewportWidth.coerceAtLeast(0.dp)
    val minAuto = minAutoWidth.coerceAtLeast(0.dp)
    val maxAuto = maxAutoWidth?.coerceAtLeast(minAuto)

    val base = requestedWidths.mapIndexed { index, requested ->
        if (requested != null) {
            requested.coerceAtLeast(0.dp)
        } else {
            val measured = measuredAutoWidths.getOrElse(index) { 0.dp }
            val floored = measured.coerceAtLeast(minAuto)
            if (maxAuto != null) floored.coerceAtMost(maxAuto) else floored
        }
    }

    val total = base.fold(0.dp) { acc, width -> acc + width }
    if (total >= viewport) {
        return ReEndTacticalColumnWidths(base, total)
    }

    val extra = viewport - total
    val autoIndices = requestedWidths.indices.filter { requestedWidths[it] == null }
    val targets = autoIndices.ifEmpty { requestedWidths.indices.toList() }
    if (targets.isEmpty()) {
        return ReEndTacticalColumnWidths(base, viewport)
    }

    val expanded = base.toMutableList()
    val share = extra / targets.size.toFloat()
    targets.forEach { index -> expanded[index] = expanded[index] + share }

    // Ajuste final para que la suma sea exactamente el viewport (redondeo de Dp).
    val expandedTotal = expanded.fold(0.dp) { acc, width -> acc + width }
    val last = targets.last()
    expanded[last] = (expanded[last] + (viewport - expandedTotal)).coerceAtLeast(0.dp)
    return ReEndTacticalColumnWidths(expanded, viewport)
}

@Composable
private fun SkeletonRow(widths: List<Dp>) {
    val colors = ReEndTheme.colors
    Row(Modifier.fillMaxWidth()) {
        repeat(widths.size) { i ->
            val fraction = when {
                i == 0 -> 0.75f
                i % 3 == 0 -> 0.5f
                else -> 1f
            }
            Box(Modifier.width(widths[i]).padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s3)) {
                Box(Modifier.fillMaxWidth(fraction).height(12.dp).background(colors.surface2))
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
}

@Composable
private fun <T> TacticalHeaderRow(
    columns: List<ReEndTacticalColumn<T>>,
    widths: List<Dp>,
    sortKey: String?,
    sortDirection: ReEndSortDirection?,
    onSort: ((String) -> Unit)?,
) {
    val colors = ReEndTheme.colors
    Column(Modifier.fillMaxWidth().background(colors.surface0)) {
        Row(Modifier.fillMaxWidth()) {
            columns.forEachIndexed { index, col ->
                val isActiveSort = sortKey == col.key
                val interaction = remember(col.key) { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val headerColor by animateColorAsState(
                    targetValue = if (col.sortable && hovered) colors.foreground else colors.mutedForeground,
                    animationSpec = tween(ReEndDuration.fast, easing = ReEndEasing.sharp),
                    label = "th-color",
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .width(widths.getOrElse(index) { 0.dp })
                        .then(
                            if (col.sortable) {
                                Modifier
                                    .hoverable(interaction)
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                        onClick = { onSort?.invoke(col.key) },
                                    )
                                    .semantics {
                                        // La web solo expone `aria-sort` en la columna activa.
                                        if (isActiveSort) {
                                            stateDescription =
                                                if (sortDirection == ReEndSortDirection.Asc) "ascending" else "descending"
                                        }
                                    }
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s3),
                ) {
                    Box(Modifier.weight(1f), contentAlignment = boxAlignmentFor(col.align)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = col.header.uppercase(),
                                color = headerColor,
                                style = TextStyle(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    lineHeight = 16.5.sp,
                                    letterSpacing = 0.12.em,
                                ),
                                textAlign = alignFor(col.align),
                            )
                            if (col.sortable) {
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (!isActiveSort) "↕" else if (sortDirection == ReEndSortDirection.Asc) "▲" else "▼",
                                    color = if (isActiveSort) colors.primary else colors.mutedForeground.copy(alpha = 0.2f),
                                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
    }
}

@Composable
private fun TacticalEmptyRow(emptyState: (@Composable () -> Unit)?) {
    val colors = ReEndTheme.colors
    Box(
        Modifier.fillMaxWidth().padding(vertical = ReEndSpace.s12),
        contentAlignment = Alignment.Center,
    ) {
        if (emptyState != null) {
            emptyState.invoke()
        } else {
            Text(
                text = "NO DATA",
                color = colors.mutedForeground.copy(alpha = 0.4f),
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, lineHeight = 18.sp, letterSpacing = 0.05.em),
            )
        }
    }
}

@Composable
private fun <T> TacticalDataRow(
    columns: List<ReEndTacticalColumn<T>>,
    widths: List<Dp>,
    row: T,
    index: Int,
    selectable: Boolean,
    selected: Boolean,
    onRowClick: ((T, Int) -> Unit)?,
) {
    val colors = ReEndTheme.colors
    val interaction = remember(index) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var rowFocused by remember(index) { mutableStateOf(false) }
    val isEven = index % 2 == 1

    val bg by animateColorAsState(
        targetValue = when {
            selected -> colors.primary.copy(alpha = 0.06f)
            hovered -> colors.primary.copy(alpha = 0.03f)
            isEven -> colors.surface1
            else -> Color.Transparent
        },
        animationSpec = tween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "tr-bg",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            // La web aplica hover a todas las filas, aunque solo las
            // seleccionables sean clicables.
            .hoverable(interaction)
            .onFocusChanged { if (selectable) rowFocused = it.isFocused }
            .then(
                if (selectable) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onRowClick?.invoke(row, index) },
                    )
                } else {
                    Modifier
                },
            )
            .then(
                // `focus-visible:ring-1 ring-primary`
                if (selectable && rowFocused) Modifier.border(1.dp, colors.primary) else Modifier,
            )
            .semantics { if (selectable) this.selected = selected },
    ) {
        columns.forEachIndexed { columnIndex, col ->
            Box(
                Modifier
                    .width(widths.getOrElse(columnIndex) { 0.dp })
                    .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s3),
            ) {
                val customCell = col.cell
                val cellText = col.text
                if (customCell != null) {
                    customCell(row, index)
                } else if (cellText != null) {
                    Text(
                        text = cellText(row),
                        color = colors.foreground,
                        style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 21.sp),
                        textAlign = alignFor(col.align),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
}

/**
 * Tabla táctica genérica portada de `TacticalTable`.
 * Columnas ordenables (con hover), filas seleccionables (hover `primary/3 %`, selección
 * `primary/6 %`), skeleton de carga y estado vacío.
 *
 * Mejoras de layout:
 * - Cabecera sticky cuando la tabla tiene altura acotada (se usa un `LazyColumn`
 *   con `stickyHeader`). Si el ancestro ofrece altura infinita (p. ej. dentro de
 *   otro scroll vertical), se degrada a una columna normal y la cabecera queda
 *   arriba de la tabla; pasa `maxTableHeight` para forzar el modo sticky.
 * - Anchos automáticos por columna medidos con [TextMeasurer] (cabecera + muestra
 *   del cuerpo) y acotados por [minAutoColumnWidth]/[maxAutoColumnWidth].
 * - Scroll horizontal real cuando la suma de anchos supera el viewport.
 *
 * @param minAutoColumnWidth ancho mínimo de una columna sin `width` explícito.
 * @param maxAutoColumnWidth tope del ancho automático; `null` = sin tope.
 * @param autoWidthSampleSize número de filas que se miden para estimar el ancho.
 * @param stickyHeader mantiene la cabecera visible durante el scroll vertical.
 * @param horizontalScrollState estado del scroll horizontal.
 * @param maxTableHeight altura máxima de la tabla cuando el padre no la acota.
 */
@Composable
fun <T> ReEndTacticalTable(
    columns: List<ReEndTacticalColumn<T>>,
    data: List<T>,
    modifier: Modifier = Modifier,
    sortKey: String? = null,
    sortDirection: ReEndSortDirection? = null,
    onSort: ((String) -> Unit)? = null,
    selectable: Boolean = false,
    selectedIndices: Set<Int> = emptySet(),
    onRowClick: ((T, Int) -> Unit)? = null,
    loading: Boolean = false,
    skeletonRows: Int = 4,
    emptyState: (@Composable () -> Unit)? = null,
    caption: String? = null,
    minAutoColumnWidth: Dp = 96.dp,
    maxAutoColumnWidth: Dp? = 360.dp,
    autoWidthSampleSize: Int = 50,
    stickyHeader: Boolean = true,
    horizontalScrollState: ScrollState = rememberScrollState(),
    maxTableHeight: Dp? = null,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val headerStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 16.5.sp,
            letterSpacing = 0.12.em,
        )
    }
    val bodyStyle = remember {
        TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 21.sp)
    }

    // Medición de anchos automáticos: cabecera + muestra del cuerpo (la web mide
    // todo el contenido; aquí se acota para no recorrer listas enormes).
    val measuredAutoWidths = remember(columns, data, autoWidthSampleSize, density, textMeasurer) {
        val horizontalPadding = ReEndSpace.s4 * 2
        val sortIndicator = with(density) { 14.dp.toPx() }
        columns.map { col ->
            val headerWidth = textMeasurer.measure(
                text = col.header.uppercase(),
                style = headerStyle,
            ).size.width.toFloat()
            val sortWidth = if (col.sortable) sortIndicator else 0f
            val text = col.text
            val bodyWidth = if (text != null && autoWidthSampleSize > 0) {
                data.asSequence()
                    .take(autoWidthSampleSize)
                    .maxOfOrNull { row ->
                        textMeasurer.measure(text = text(row), style = bodyStyle).size.width.toFloat()
                    } ?: 0f
            } else {
                0f
            }
            with(density) { maxOf(headerWidth + sortWidth, bodyWidth).toDp() } + horizontalPadding
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (caption != null) contentDescription = caption },
    ) {
        val resolved = resolveReEndTacticalColumnWidths(
            requestedWidths = columns.map { it.width },
            measuredAutoWidths = measuredAutoWidths,
            viewportWidth = maxWidth,
            minAutoWidth = minAutoColumnWidth,
            maxAutoWidth = maxAutoColumnWidth,
        )
        val widths = resolved.widths

        // `LazyColumn` necesita altura acotada. Si el padre es infinito y no se
        // pidió `maxTableHeight`, se usa el render no-lazy (página scrollea).
        val boundedHeight = maxHeight != Dp.Infinity
        val heightLimit = maxTableHeight
        val useLazyColumn = boundedHeight || heightLimit != null

        Box(Modifier.fillMaxWidth().horizontalScroll(horizontalScrollState)) {
            if (useLazyColumn) {
                LazyColumn(
                    modifier = Modifier
                        .width(resolved.tableWidth)
                        .then(if (heightLimit != null) Modifier.heightIn(max = heightLimit) else Modifier),
                ) {
                    if (stickyHeader) {
                        this.stickyHeader {
                            TacticalHeaderRow(columns, widths, sortKey, sortDirection, onSort)
                        }
                    } else {
                        this.item {
                            TacticalHeaderRow(columns, widths, sortKey, sortDirection, onSort)
                        }
                    }
                    when {
                        loading -> items(skeletonRows) { SkeletonRow(widths) }
                        data.isEmpty() -> item { TacticalEmptyRow(emptyState) }
                        else -> itemsIndexed(data) { index, row ->
                            TacticalDataRow(
                                columns = columns,
                                widths = widths,
                                row = row,
                                index = index,
                                selectable = selectable,
                                selected = selectable && index in selectedIndices,
                                onRowClick = onRowClick,
                            )
                        }
                    }
                }
            } else {
                Column(Modifier.width(resolved.tableWidth)) {
                    TacticalHeaderRow(columns, widths, sortKey, sortDirection, onSort)
                    when {
                        loading -> repeat(skeletonRows) { SkeletonRow(widths) }
                        data.isEmpty() -> TacticalEmptyRow(emptyState)
                        else -> data.forEachIndexed { index, row ->
                            TacticalDataRow(
                                columns = columns,
                                widths = widths,
                                row = row,
                                index = index,
                                selectable = selectable,
                                selected = selectable && index in selectedIndices,
                                onRowClick = onRowClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ── MatrixGrid ───────────────────────────────────────────────────────────── */

internal fun normalizeProbability(p: Float): Float = p.coerceIn(0f, 1f)

/**
 * Rejilla de "puntos" animada estilo matrix portada de `MatrixGrid`.
 * Cada punto transiciona su opacidad en 500 ms; el bucle se detiene con `static = true`
 * o `reduceMotion`.
 */
@Composable
fun ReEndMatrixGrid(
    modifier: Modifier = Modifier,
    cols: Int = 20,
    rows: Int = 10,
    dotSize: Dp = 4.dp,
    gap: Dp = 8.dp,
    activeColor: Color = Color.Unspecified,
    activeProbability: Float = 0.05f,
    intervalMs: Long = 300L,
    isStatic: Boolean = false,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val resolvedActive = if (activeColor == Color.Unspecified) colors.primary else activeColor
    val safeCols = cols.coerceAtLeast(0)
    val safeRows = rows.coerceAtLeast(0)
    val total = safeCols * safeRows
    val animated = !isStatic && !reduceMotion

    var activeDots by remember { mutableStateOf(setOf<Int>()) }

    LaunchedEffect(isStatic, reduceMotion, total, activeProbability, intervalMs) {
        if (!animated) return@LaunchedEffect
        val p = normalizeProbability(activeProbability)
        while (true) {
            activeDots = activeDots.toMutableSet().apply {
                for (i in 0 until total) if (Random.nextFloat() < p) add(i)
                toList().forEach { if (Random.nextFloat() < 0.3f) remove(it) }
            }
            delay(intervalMs)
        }
    }

    val gridWidth = if (safeCols == 0) 0.dp else dotSize * safeCols + gap * (safeCols - 1)
    val gridHeight = if (safeRows == 0) 0.dp else dotSize * safeRows + gap * (safeRows - 1)

    Column(
        modifier = modifier
            .size(gridWidth, gridHeight)
            .clipToBounds()
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(safeRows) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(safeCols) { col ->
                    val index = row * safeCols + col
                    val isActive = index in activeDots
                    val alpha by animateFloatAsState(
                        targetValue = if (isActive) 1f else 0.1f,
                        // `transition-opacity` usa la timing-function por defecto de
                        // Tailwind: cubic-bezier(0.4, 0, 0.2, 1).
                        animationSpec = if (animated) {
                            tween<Float>(ReEndDuration.slow, easing = ReEndEasing.sharp)
                        } else {
                            snap<Float>()
                        },
                        label = "matrix-dot-$index",
                    )
                    Box(
                        Modifier
                            .size(dotSize)
                            .graphicsLayer { this.alpha = alpha }
                            .background(if (isActive) resolvedActive else colors.foreground),
                    )
                }
            }
        }
    }
}

/* ── FrequencyBars ────────────────────────────────────────────────────────── */

enum class ReEndFrequencyBarsColor { Primary, Success, Danger, Info, Muted }
enum class ReEndFrequencyBarsSpeed { Slow, Medium, Fast }

internal fun frequencyBarDurationMillis(speed: ReEndFrequencyBarsSpeed): Int = when (speed) {
    ReEndFrequencyBarsSpeed.Slow -> ReEndMotionSpecs.frequencyBarSlowMillis
    ReEndFrequencyBarsSpeed.Medium -> ReEndMotionSpecs.frequencyBarMediumMillis
    ReEndFrequencyBarsSpeed.Fast -> ReEndMotionSpecs.frequencyBarFastMillis
}

/**
 * Barras de frecuencia animadas portadas de `FrequencyBars`.
 *
 * Reproduce los keyframes `frequency-bar` (scaleY 0.15 → 1, ease-in-out, alternate) y el
 * `animation-delay` escalonado de `((i * 0.13) % 0.9) s`. El bucle se congela con
 * `paused = true` o `reduceMotion`.
 */
@Composable
fun ReEndFrequencyBars(
    modifier: Modifier = Modifier,
    barCount: Int = 12,
    barWidth: Dp = 3.dp,
    height: Dp = 32.dp,
    speed: ReEndFrequencyBarsSpeed = ReEndFrequencyBarsSpeed.Medium,
    paused: Boolean = false,
    color: ReEndFrequencyBarsColor = ReEndFrequencyBarsColor.Primary,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val resolvedColor = when (color) {
        ReEndFrequencyBarsColor.Primary -> colors.primary
        ReEndFrequencyBarsColor.Success -> colors.green
        ReEndFrequencyBarsColor.Danger -> colors.destructive
        ReEndFrequencyBarsColor.Info -> colors.blue
        ReEndFrequencyBarsColor.Muted -> colors.mutedForeground.copy(alpha = 0.4f)
    }
    val animated = !paused && !reduceMotion
    val durationMs = frequencyBarDurationMillis(speed).toFloat()

    // Cambiar `speed` reinicia la animación en la web; pausar/reanudar conserva el
    // instante congelado. Keyar el estado por `speed` reproduce ambas cosas.
    var elapsedMs by remember(speed) { mutableStateOf(0L) }
    LaunchedEffect(animated, speed) {
        if (!animated) return@LaunchedEffect
        // Continúa desde el frame congelado al reanudar.
        val start = withFrameMillis { it } - elapsedMs
        while (true) {
            withFrameMillis { now -> elapsedMs = now - start }
        }
    }

    val barGap = 1.dp
    val safeCount = barCount.coerceAtLeast(0)
    val totalWidth = if (safeCount == 0) 0.dp else barWidth * safeCount + barGap * (safeCount - 1)

    Canvas(
        modifier = modifier
            .size(width = totalWidth, height = height)
            .clearAndSetSemantics {},
    ) {
        val barPx = barWidth.toPx()
        val gapPx = barGap.toPx()
        for (i in 0 until safeCount) {
            val delayMs = ((i * 0.13f) % 0.9f) * 1000f
            val fraction = if (!animated && elapsedMs == 0L) {
                // Estado inicial congelado (reduced motion/paused): como CSS sin delay cumplido.
                1f
            } else {
                barFractionAt(elapsedMs.toFloat(), delayMs, durationMs)
            }
            val h = size.height * fraction
            val x = i * (barPx + gapPx)
            drawRect(
                color = resolvedColor,
                topLeft = Offset(x, size.height - h),
                size = Size(barPx, h),
            )
        }
    }
}

/**
 * Progreso de una barra en el instante [timeMs] para `frequency-bar ... infinite alternate`.
 * Antes de que termine su `animation-delay` la barra está a escala 1 (CSS sin fill-mode).
 */
private fun barFractionAt(timeMs: Float, delayMs: Float, durationMs: Float): Float {
    if (timeMs < delayMs) return 1f
    val raw = (timeMs - delayMs) / durationMs
    val cycle = raw % 2f
    val half = cycle % 1f
    // `ease-in-out` de CSS = cubic-bezier(0.42, 0, 0.58, 1).
    val eased = ReEndEasing.inOut.transform(half)
    val scale = if (cycle < 1f) eased else 1f - eased
    return 0.15f + 0.85f * scale
}
