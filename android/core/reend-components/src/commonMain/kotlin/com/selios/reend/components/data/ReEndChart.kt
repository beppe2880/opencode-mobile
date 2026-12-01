package com.selios.reend.components.data

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Paleta de colores de gráficos (equivalente a `CHART_COLORS`).
 *
 * Se resuelve desde el tema para respetar acento y modo claro/oscuro.
 */
val ReEndChartColors: List<Color>
    @Composable @ReadOnlyComposable
    get() = ReEndTheme.chartColors

/** Tema del gráfico (equivalente a `endfieldChartTheme`). */
@Immutable
data class ReEndChartTheme(
    val gridColor: Color,
    val tickColor: Color,
    val fontFamily: FontFamily = JetBrainsMono,
    val fontSize: TextUnit = 11.sp,
    /** `backgroundColor: "transparent"` — el gráfico hereda la superficie contenedora. */
    val backgroundColor: Color = Color.Transparent,
) {
    companion object {
        @Composable
        fun current(): ReEndChartTheme {
            val colors = ReEndTheme.colors
            return ReEndChartTheme(
                gridColor = colors.border,
                tickColor = colors.mutedForeground,
            )
        }
    }
}

/**
 * Gráfico de líneas dibujado con `Canvas` (sin librería externa de gráficos).
 *
 * Los parámetros nuevos son opcionales y sus defaults conservan el resultado
 * histórico: sin ejes con texto, sin leyenda y sin tooltip.
 *
 * @param values valores de la serie en orden.
 * @param color color de la línea/área; `Color.Unspecified` usa `chart-1`.
 * @param showArea rellena el área bajo la línea con un degradado.
 * @param showPoints dibuja un punto por valor.
 * @param gridLines líneas de grid horizontales cuando [axes] es `null`.
 * @param labels etiquetas X; si se omiten se usan `axes.x.labels` o `#1`, `#2`…
 * @param seriesLabel nombre de la serie para el tooltip.
 * @param axes ejes opcionales con ticks «nice», etiquetas y grid configurable.
 * @param legend leyenda opcional bajo el chart.
 * @param showTooltip activa hover/tap + teclado/TalkBack.
 * @param tooltipFormatter formato del valor en el tooltip.
 */
@Composable
fun ReEndLineChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    showArea: Boolean = true,
    showPoints: Boolean = true,
    gridLines: Int = 4,
    labels: List<String> = emptyList(),
    seriesLabel: String? = null,
    axes: ReEndChartAxes? = null,
    legend: List<ReEndChartLegendItem>? = null,
    legendOrientation: ReEndChartLegendOrientation = ReEndChartLegendOrientation.Horizontal,
    showTooltip: Boolean = false,
    tooltipFormatter: ReEndChartValueFormatter = ReEndChartValueFormatter.Default,
) {
    val colors = ReEndTheme.colors
    val resolved = if (color == Color.Unspecified) colors.chart1 else color
    ReEndCartesianChart(
        kind = ReEndCartesianKind.Line,
        values = values,
        modifier = modifier,
        primaryColor = resolved,
        palette = null,
        showArea = showArea,
        showPoints = showPoints,
        gridLines = gridLines,
        labels = labels,
        seriesLabel = seriesLabel,
        axes = axes,
        legend = legend,
        legendOrientation = legendOrientation,
        showTooltip = showTooltip,
        tooltipFormatter = tooltipFormatter,
        chartName = "Line chart",
    )
}

/**
 * Gráfico de barras dibujado con `Canvas`, usando la paleta del tema por defecto.
 *
 * Los parámetros nuevos son opcionales y sus defaults conservan la API y el
 * resultado históricos.
 *
 * @param values valores; cada barra toma el color de [palette] por índice.
 * @param palette paleta por barra; `null` usa `ReEndTheme.chartColors`.
 * @param gridLines líneas de grid horizontales cuando [axes] es `null`.
 * @param labels etiquetas X; si se omiten se usan `axes.x.labels` o `#1`, `#2`…
 * @param seriesLabel nombre de la serie para el tooltip.
 * @param axes ejes opcionales; el dominio empieza en 0 salvo [ReEndChartAxes.min].
 * @param legend leyenda opcional bajo el chart.
 * @param showTooltip activa hover/tap + teclado/TalkBack.
 * @param tooltipFormatter formato del valor en el tooltip.
 */
@Composable
fun ReEndBarChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    palette: List<Color>? = null,
    gridLines: Int = 4,
    labels: List<String> = emptyList(),
    seriesLabel: String? = null,
    axes: ReEndChartAxes? = null,
    legend: List<ReEndChartLegendItem>? = null,
    legendOrientation: ReEndChartLegendOrientation = ReEndChartLegendOrientation.Horizontal,
    showTooltip: Boolean = false,
    tooltipFormatter: ReEndChartValueFormatter = ReEndChartValueFormatter.Default,
) {
    val colors = ReEndTheme.colors
    ReEndCartesianChart(
        kind = ReEndCartesianKind.Bar,
        values = values,
        modifier = modifier,
        primaryColor = colors.chart1,
        palette = palette,
        showArea = false,
        showPoints = false,
        gridLines = gridLines,
        labels = labels,
        seriesLabel = seriesLabel,
        axes = axes,
        legend = legend,
        legendOrientation = legendOrientation,
        showTooltip = showTooltip,
        tooltipFormatter = tooltipFormatter,
        chartName = "Bar chart",
    )
}

/** Variante interna del renderer cartesiano. */
internal enum class ReEndCartesianKind { Line, Area, Bar }

@Composable
internal fun ReEndCartesianChart(
    kind: ReEndCartesianKind,
    values: List<Float>,
    modifier: Modifier,
    primaryColor: Color,
    palette: List<Color>?,
    showArea: Boolean,
    showPoints: Boolean,
    gridLines: Int,
    labels: List<String>,
    seriesLabel: String?,
    axes: ReEndChartAxes?,
    legend: List<ReEndChartLegendItem>?,
    legendOrientation: ReEndChartLegendOrientation,
    showTooltip: Boolean,
    tooltipFormatter: ReEndChartValueFormatter,
    chartName: String,
) {
    val colors = ReEndTheme.colors
    val theme = ReEndChartTheme.current()
    val reduceMotion = ReEndTheme.reduceMotion
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val tooltipState = rememberReEndChartTooltipState()

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val bar = kind == ReEndCartesianKind.Bar
    val geometry = remember(canvasSize, values, labels, axes, bar, theme, density, textMeasurer) {
        resolveChartGeometry(
            widthPx = canvasSize.width.toFloat(),
            heightPx = canvasSize.height.toFloat(),
            values = values,
            categoryLabels = labels,
            axes = axes,
            bar = bar,
            theme = theme,
            density = density,
            textMeasurer = textMeasurer,
        )
    }

    val resolvedPalette = palette ?: colors.chartColors
    val legendPalette = when {
        resolvedPalette.isEmpty() -> listOf(colors.primary)
        bar -> resolvedPalette
        // La primera entrada de una leyenda de línea/área representa la serie
        // principal y debe usar su color, no `chart-1` por defecto.
        else -> listOf(primaryColor) + resolvedPalette.drop(1)
    }
    val resolvedLegend = legend?.takeIf { it.isNotEmpty() }?.mapIndexed { index, item ->
        if (item.color == Color.Unspecified) {
            item.copy(color = legendPalette[index % legendPalette.size])
        } else {
            item
        }
    }
    val hasLegend = !resolvedLegend.isNullOrEmpty()
    val resolvedSeriesLabel = seriesLabel
        ?: resolvedLegend?.singleOrNull()?.label?.takeIf { it.isNotBlank() }

    val selectedIndex = tooltipState.selectedIndex?.takeIf { it in values.indices }
    val selectedColor = when {
        kind != ReEndCartesianKind.Bar -> primaryColor
        resolvedPalette.isEmpty() -> colors.primary
        else -> resolvedPalette[selectedIndex?.let { it % resolvedPalette.size } ?: 0]
    }
    val selectedLabel = selectedIndex?.let { index ->
        geometry.xLabels.getOrNull(index)
            ?: labels.getOrNull(index)
            ?: "#${index + 1}"
    }
    val tooltipData = if (selectedIndex != null && selectedLabel != null) {
        ReEndChartTooltipData(
            label = selectedLabel,
            value = tooltipFormatter.format(values[selectedIndex]),
            series = resolvedSeriesLabel,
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

    val summary = chartSummary(
        chartType = chartName,
        labels = geometry.xLabels,
        values = values,
        seriesLabel = resolvedSeriesLabel,
        formatter = tooltipFormatter,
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
                stateDescription = selectedDescription ?: "No data point selected"
                customActions = listOf(
                    CustomAccessibilityAction("Next data point") {
                        tooltipState.moveBy(1, values.size)
                        true
                    },
                    CustomAccessibilityAction("Previous data point") {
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
        val bounds = geometry.bounds
        if (bounds.width <= 0f || offset.x < bounds.left || offset.x > bounds.right) return null
        if (offset.y < bounds.top || offset.y > bounds.bottom) return null
        return if (bar) {
            chartSlotIndex(offset.x, values.size, bounds.left, bounds.right)
        } else {
            chartNearestIndex(offset.x, values.size, bounds.left, bounds.right)
        }
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .then(if (hasLegend) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxSize())
                .onSizeChanged { canvasSize = it }
                .semantics { contentDescription = summary }
                .then(interactionModifier)
                .then(
                    if (showTooltip && values.isNotEmpty()) {
                        Modifier.pointerInput(bar, values, geometry) {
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
                val width = size.width
                val height = size.height
                if (width <= 0f || height <= 0f) return@Canvas
                if (values.isEmpty()) return@Canvas
                if (axes == null) {
                    if (bar && (values.maxOrNull() ?: 0f) <= 0f) return@Canvas
                    if (!bar && values.size < 2) return@Canvas
                }
                val bounds = geometry.bounds
                if (bounds.width <= 0f || bounds.height <= 0f) return@Canvas

                if (axes == null) {
                    repeat(gridLines + 1) { index ->
                        val y = height * index / gridLines
                        drawLine(
                            color = theme.gridColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                } else {
                    drawReEndChartGrid(geometry, theme, axes)
                }

                val selected = tooltipState.selectedIndex?.takeIf { it in values.indices }
                clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom) {
                    if (bar) {
                        drawCartesianBars(
                            values = values,
                            geometry = geometry,
                            palette = resolvedPalette,
                            selectedIndex = selected,
                            highlightColor = colors.primary,
                            barMaxWidthPx = if (axes != null) 32.dp.toPx() else Float.MAX_VALUE,
                        )
                    } else {
                        drawCartesianLine(
                            values = values,
                            geometry = geometry,
                            color = primaryColor,
                            showArea = showArea,
                            showPoints = showPoints,
                            selectedIndex = selected,
                        )
                    }
                }

                if (selected != null) {
                    drawCartesianSelection(
                        values = values,
                        geometry = geometry,
                        selectedIndex = selected,
                        bar = bar,
                        color = selectedColor,
                        cursorColor = theme.tickColor,
                        background = colors.background,
                    )
                }

                if (axes != null) {
                    drawReEndChartAxes(geometry, theme, axes, textMeasurer)
                }
            }

            val anchorIndex = selectedIndex ?: lastSelectedIndex
            if (anchorIndex != null && anchorIndex in values.indices && geometry.xPositions.size > anchorIndex) {
                val bounds = geometry.bounds
                val valueY = chartValueToY(
                    value = values[anchorIndex],
                    min = geometry.domainMin,
                    max = geometry.domainMax,
                    top = bounds.top,
                    bottom = bounds.bottom,
                )
                val baselineY = chartValueToY(
                    value = 0f,
                    min = geometry.domainMin,
                    max = geometry.domainMax,
                    top = bounds.top,
                    bottom = bounds.bottom,
                ).coerceIn(bounds.top, bounds.bottom)
                val anchorY = if (bar) {
                    min(valueY, baselineY).coerceIn(bounds.top, bounds.bottom)
                } else {
                    valueY.coerceIn(bounds.top, bounds.bottom)
                }
                val tooltipWidth = with(density) { 180.dp.toPx() }
                val tooltipHeight = with(density) { 62.dp.toPx() }
                val offset = clampChartTooltipOffset(
                    anchorX = geometry.xPositions[anchorIndex],
                    anchorY = anchorY,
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

        if (!resolvedLegend.isNullOrEmpty()) {
            ReEndChartLegend(
                items = resolvedLegend,
                modifier = Modifier.padding(top = 8.dp),
                orientation = legendOrientation,
            )
        }
    }
}

private fun DrawScope.drawCartesianBars(
    values: List<Float>,
    geometry: ReEndChartGeometry,
    palette: List<Color>,
    selectedIndex: Int?,
    highlightColor: Color,
    barMaxWidthPx: Float,
) {
    val bounds = geometry.bounds
    val count = values.size
    if (count <= 0) return
    val slot = bounds.width / count
    val barWidth = min(slot * 0.6f, barMaxWidthPx)
    val baseline = chartValueToY(
        value = 0f,
        min = geometry.domainMin,
        max = geometry.domainMax,
        top = bounds.top,
        bottom = bounds.bottom,
    ).coerceIn(bounds.top, bounds.bottom)

    if (selectedIndex != null) {
        drawRect(
            color = highlightColor.copy(alpha = 0.05f),
            topLeft = Offset(bounds.left + slot * selectedIndex, bounds.top),
            size = Size(slot, bounds.height),
        )
    }
    values.forEachIndexed { index, value ->
        val y = chartValueToY(
            value = value,
            min = geometry.domainMin,
            max = geometry.domainMax,
            top = bounds.top,
            bottom = bounds.bottom,
        ).coerceIn(bounds.top, bounds.bottom)
        val top = min(y, baseline)
        val bottom = max(y, baseline)
        val height = bottom - top
        if (height <= 0f) return@forEachIndexed
        val color = when {
            palette.isEmpty() -> highlightColor
            else -> palette[index % palette.size]
        }
        drawRect(
            color = color,
            topLeft = Offset(bounds.left + slot * index + (slot - barWidth) / 2f, top),
            size = Size(barWidth, height),
        )
    }
}

private fun DrawScope.drawCartesianLine(
    values: List<Float>,
    geometry: ReEndChartGeometry,
    color: Color,
    showArea: Boolean,
    showPoints: Boolean,
    selectedIndex: Int?,
) {
    val bounds = geometry.bounds
    if (values.isEmpty()) return
    val points = values.mapIndexed { index, value ->
        Offset(
            x = geometry.xPositions.getOrElse(index) { bounds.left },
            y = chartValueToY(
                value = value,
                min = geometry.domainMin,
                max = geometry.domainMax,
                top = bounds.top,
                bottom = bounds.bottom,
            ),
        )
    }
    if (showArea && points.size >= 1) {
        val area = Path().apply {
            moveTo(points.first().x, bounds.bottom)
            points.forEach { lineTo(it.x, it.y) }
            lineTo(points.last().x, bounds.bottom)
            close()
        }
        drawPath(
            path = area,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.25f), color.copy(alpha = 0f)),
                startY = bounds.top,
                endY = bounds.bottom,
            ),
        )
    }
    if (points.size >= 2) {
        val line = Path().apply {
            points.forEachIndexed { index, point ->
                if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
        }
        drawPath(path = line, color = color, style = Stroke(width = 2.dp.toPx()))
    }
    if (showPoints) {
        points.forEachIndexed { index, point ->
            val isSelected = index == selectedIndex
            if (isSelected) {
                drawCircle(color, radius = 5.dp.toPx(), center = point)
            } else {
                drawCircle(color, radius = 3.dp.toPx(), center = point)
            }
        }
    }
}

private fun DrawScope.drawCartesianSelection(
    values: List<Float>,
    geometry: ReEndChartGeometry,
    selectedIndex: Int,
    bar: Boolean,
    color: Color,
    cursorColor: Color,
    background: Color,
) {
    val bounds = geometry.bounds
    if (bar) return
    val x = geometry.xPositions.getOrNull(selectedIndex) ?: return
    drawLine(
        color = cursorColor.copy(alpha = 0.35f),
        start = Offset(x, bounds.top),
        end = Offset(x, bounds.bottom),
        strokeWidth = 1.dp.toPx(),
    )
    val value = values.getOrNull(selectedIndex) ?: return
    val y = chartValueToY(
        value = value,
        min = geometry.domainMin,
        max = geometry.domainMax,
        top = bounds.top,
        bottom = bounds.bottom,
    ).coerceIn(bounds.top, bounds.bottom)
    drawCircle(background, radius = 4.5.dp.toPx(), center = Offset(x, y))
    drawCircle(color, radius = 3.dp.toPx(), center = Offset(x, y))
}
