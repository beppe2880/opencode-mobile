package com.selios.reend.components.data

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndTheme
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Gráfico de sectores (`pie`).
 *
 * - Sectores en orden de [values], con la paleta fija de charts.
 * - Leyenda con porcentajes opcionales.
 * - Tooltip por hover/tap, navegación con flechas y acciones de TalkBack.
 * - Estado vacío cuando no hay valores positivos.
 *
 * @param values magnitudes; los valores negativos o no finitos se tratan como 0.
 * @param labels etiqueta por sector (`#1`, `#2`… si faltan).
 * @param palette colores por sector; `null` usa `ReEndTheme.chartColors`.
 * @param showLegend muestra la leyenda bajo el gráfico.
 * @param legendOrientation horizontal (por defecto) o vertical.
 * @param showPercentages usa porcentajes en leyenda y tooltip.
 * @param showTooltip activa hover/tap + teclado/TalkBack.
 * @param valueFormatter formato del valor absoluto (no del porcentaje).
 * @param size diámetro del gráfico.
 * @param startAngle ángulo inicial; `-90` empieza arriba (12 en punto).
 * @param emptyContent contenido alternativo para el estado vacío.
 */
@Composable
fun ReEndPieChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    labels: List<String> = emptyList(),
    palette: List<Color>? = null,
    showLegend: Boolean = true,
    legendOrientation: ReEndChartLegendOrientation = ReEndChartLegendOrientation.Horizontal,
    showPercentages: Boolean = true,
    showTooltip: Boolean = true,
    valueFormatter: ReEndChartValueFormatter = ReEndChartValueFormatter.Default,
    size: Dp = 220.dp,
    startAngle: Float = -90f,
    emptyContent: (@Composable () -> Unit)? = null,
) {
    ReEndPieChartImpl(
        values = values,
        modifier = modifier,
        labels = labels,
        palette = palette,
        showLegend = showLegend,
        legendOrientation = legendOrientation,
        showPercentages = showPercentages,
        showTooltip = showTooltip,
        valueFormatter = valueFormatter,
        size = size,
        startAngle = startAngle,
        innerRadiusFraction = 0f,
        chartName = "Pie chart",
        emptyContent = emptyContent,
    )
}

/**
 * Gráfico de anillo (`donut`): igual que [ReEndPieChart] con un radio interior.
 *
 * @param legendOrientation horizontal (por defecto) o vertical.
 * @param innerRadiusFraction radio interior respecto al exterior (`0.62` por
 *   defecto); se limita a `0..0.95`.
 */
@Composable
fun ReEndDonutChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    labels: List<String> = emptyList(),
    palette: List<Color>? = null,
    showLegend: Boolean = true,
    legendOrientation: ReEndChartLegendOrientation = ReEndChartLegendOrientation.Horizontal,
    showPercentages: Boolean = true,
    showTooltip: Boolean = true,
    valueFormatter: ReEndChartValueFormatter = ReEndChartValueFormatter.Default,
    size: Dp = 220.dp,
    startAngle: Float = -90f,
    innerRadiusFraction: Float = 0.62f,
    emptyContent: (@Composable () -> Unit)? = null,
) {
    ReEndPieChartImpl(
        values = values,
        modifier = modifier,
        labels = labels,
        palette = palette,
        showLegend = showLegend,
        legendOrientation = legendOrientation,
        showPercentages = showPercentages,
        showTooltip = showTooltip,
        valueFormatter = valueFormatter,
        size = size,
        startAngle = startAngle,
        innerRadiusFraction = innerRadiusFraction,
        chartName = "Donut chart",
        emptyContent = emptyContent,
    )
}

@Composable
private fun ReEndPieChartImpl(
    values: List<Float>,
    modifier: Modifier,
    labels: List<String>,
    palette: List<Color>?,
    showLegend: Boolean,
    legendOrientation: ReEndChartLegendOrientation,
    showPercentages: Boolean,
    showTooltip: Boolean,
    valueFormatter: ReEndChartValueFormatter,
    size: Dp,
    startAngle: Float,
    innerRadiusFraction: Float,
    chartName: String,
    emptyContent: (@Composable () -> Unit)?,
) {
    val themeColors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val density = LocalDensity.current
    val resolvedPalette = (palette ?: themeColors.chartColors).ifEmpty { listOf(themeColors.primary) }
    val slices = remember(values, startAngle) { pieChartSlices(values, startAngle) }

    if (slices.isEmpty() || values.size != slices.size) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            if (emptyContent != null) {
                emptyContent()
            } else {
                ReEndEmptyState(
                    preset = ReEndEmptyStatePreset.Empty,
                    size = ReEndEmptyStateSize.Sm,
                    title = "NO DATA",
                    description = "No data to visualize.",
                )
            }
        }
        return
    }

    val tooltipState = rememberReEndChartTooltipState()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val selectedIndex = tooltipState.selectedIndex?.takeIf { it in values.indices }
    val selectedSlice = selectedIndex?.let { slices.getOrNull(it) }
    val selectedLabel = selectedIndex?.let { labels.getOrNull(it) ?: "#${it + 1}" }
    val selectedColor = selectedIndex?.let { resolvedPalette[it % resolvedPalette.size] }
        ?: resolvedPalette.first()
    val tooltipData = if (selectedSlice != null && selectedLabel != null) {
        val absolute = valueFormatter.format(values.getOrElse(selectedSlice.index) { 0f })
        val percent = formatChartPercent(selectedSlice.fraction)
        ReEndChartTooltipData(
            label = selectedLabel,
            value = if (showPercentages) "$absolute \u00B7 $percent" else absolute,
            color = selectedColor,
        )
    } else {
        null
    }

    var lastTooltip by remember { mutableStateOf<ReEndChartTooltipData?>(null) }
    var lastSelectedIndex by remember { mutableStateOf<Int?>(null) }
    SideEffect {
        if (tooltipData != null) lastTooltip = tooltipData
        if (selectedIndex != null) lastSelectedIndex = selectedIndex
    }

    val legendItems = if (showLegend) {
        slices.map { slice ->
            val label = labels.getOrNull(slice.index) ?: "#${slice.index + 1}"
            ReEndChartLegendItem(
                label = label,
                color = resolvedPalette[slice.index % resolvedPalette.size],
                value = if (showPercentages) {
                    formatChartPercent(slice.fraction)
                } else {
                    valueFormatter.format(values.getOrElse(slice.index) { 0f })
                },
            )
        }
    } else {
        emptyList()
    }

    val summary = chartSummary(
        chartType = chartName,
        labels = labels.ifEmpty { values.indices.map { "#${it + 1}" } },
        values = values,
        formatter = valueFormatter,
    )
    val selectedDescription = tooltipData?.let { "${it.label}, ${it.value}" }
    val interactionModifier = if (showTooltip && values.isNotEmpty()) {
        Modifier
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionRight, Key.DirectionDown -> {
                        tooltipState.moveBy(1, values.size)
                        true
                    }
                    Key.DirectionLeft, Key.DirectionUp -> {
                        tooltipState.moveBy(-1, values.size)
                        true
                    }
                    Key.Escape -> {
                        tooltipState.clear()
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            .semantics {
                stateDescription = selectedDescription ?: "No sector selected"
                customActions = listOf(
                    CustomAccessibilityAction("Next sector") {
                        tooltipState.moveBy(1, values.size)
                        true
                    },
                    CustomAccessibilityAction("Previous sector") {
                        tooltipState.moveBy(-1, values.size)
                        true
                    },
                    CustomAccessibilityAction("Clear selection") {
                        tooltipState.clear()
                        true
                    },
                )
            }
    } else {
        Modifier
    }

    fun hitIndex(offset: Offset): Int? {
        if (canvasSize.width == 0 || canvasSize.height == 0) return null
        val outerRadius = min(canvasSize.width, canvasSize.height) / 2f -
            with(density) { 4.dp.toPx() }
        val innerRadius = outerRadius * innerRadiusFraction.coerceIn(0f, 0.95f)
        return pieChartIndexAt(
            x = offset.x,
            y = offset.y,
            centerX = canvasSize.width / 2f,
            centerY = canvasSize.height / 2f,
            outerRadius = outerRadius,
            innerRadius = innerRadius,
            slices = slices,
        )
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .onSizeChanged { canvasSize = it }
                .semantics { contentDescription = summary }
                .then(interactionModifier)
                .then(
                    if (showTooltip && values.isNotEmpty()) {
                        Modifier.pointerInput(slices) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val position = event.changes.firstOrNull()?.position
                                    when (event.type) {
                                        PointerEventType.Press,
                                        PointerEventType.Move,
                                        -> tooltipState.select(position?.let(::hitIndex))
                                        PointerEventType.Release ->
                                            tooltipState.select(position?.let(::hitIndex))
                                        PointerEventType.Exit -> tooltipState.clear()
                                        else -> Unit
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val width = this.size.width
                val height = this.size.height
                if (width <= 0f || height <= 0f) return@Canvas
                val center = Offset(width / 2f, height / 2f)
                val outerRadius = min(width, height) / 2f - 4.dp.toPx()
                if (outerRadius <= 0f) return@Canvas
                val innerRadius = outerRadius * innerRadiusFraction.coerceIn(0f, 0.95f)
                val ringWidth = outerRadius - innerRadius
                val arcRadius = if (innerRadius > 0f) (innerRadius + outerRadius) / 2f else outerRadius
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

                slices.forEach { slice ->
                    val color = resolvedPalette[slice.index % resolvedPalette.size]
                    if (slice.sweepAngle <= 0f) return@forEach
                    if (innerRadius > 0f) {
                        drawArc(
                            color = color,
                            startAngle = slice.startAngle,
                            sweepAngle = slice.sweepAngle,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = ringWidth),
                        )
                    } else {
                        drawArc(
                            color = color,
                            startAngle = slice.startAngle,
                            sweepAngle = slice.sweepAngle,
                            useCenter = true,
                            topLeft = arcTopLeft,
                            size = arcSize,
                        )
                    }
                }

                selectedSlice?.let { slice ->
                    if (slice.sweepAngle > 0f) {
                        drawArc(
                            color = themeColors.foreground.copy(alpha = 0.7f),
                            startAngle = slice.startAngle,
                            sweepAngle = slice.sweepAngle,
                            useCenter = innerRadius <= 0f,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
            }

            val anchorIndex = selectedIndex ?: lastSelectedIndex
            val anchorSlice = anchorIndex?.let { slices.getOrNull(it) }
            if (anchorSlice != null) {
                val outerRadius = min(canvasSize.width, canvasSize.height) / 2f -
                    with(density) { 4.dp.toPx() }
                val innerRadius = outerRadius * innerRadiusFraction.coerceIn(0f, 0.95f)
                val anchor = pieChartSliceAnchor(
                    slice = anchorSlice,
                    centerX = canvasSize.width / 2f,
                    centerY = canvasSize.height / 2f,
                    outerRadius = outerRadius,
                    innerRadius = innerRadius,
                )
                val tooltipWidth = with(density) { 180.dp.toPx() }
                val tooltipHeight = with(density) { 62.dp.toPx() }
                val offset = clampChartTooltipOffset(
                    anchorX = anchor.x,
                    anchorY = anchor.y,
                    tooltipWidth = tooltipWidth,
                    tooltipHeight = tooltipHeight,
                    chartWidth = canvasSize.width.toFloat(),
                    chartHeight = canvasSize.height.toFloat(),
                )
                ReEndChartTooltipOverlay(
                    visible = tooltipData != null,
                    data = tooltipData ?: lastTooltip,
                    offset = IntOffset(offset.x.roundToInt(), offset.y.roundToInt()),
                    reduceMotion = reduceMotion,
                )
            }
        }

        if (legendItems.isNotEmpty()) {
            ReEndChartLegend(
                items = legendItems,
                modifier = Modifier.padding(top = 8.dp),
                orientation = legendOrientation,
            )
        }
    }
}
