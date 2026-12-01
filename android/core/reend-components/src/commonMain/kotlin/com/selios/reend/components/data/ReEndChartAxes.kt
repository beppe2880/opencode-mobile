package com.selios.reend.components.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.max
import kotlin.math.min

/**
 * Formatea valores de ejes, tooltips y leyendas.
 *
 * El valor por defecto usa [formatChartNumber]: enteros sin decimales y
 * abreviaturas `K`/`M` para magnitudes grandes. Pasa tu propio formatter para
 * añadir unidades, por ejemplo `{ "${'$'}it operators" }`.
 */
fun interface ReEndChartValueFormatter {
    fun format(value: Float): String

    companion object {
        /** Número compacto sin unidad. */
        val Default: ReEndChartValueFormatter = ReEndChartValueFormatter { formatChartNumber(it) }

        /** Solo la parte entera (equivalente a `allowDecimals={false}` de Recharts). */
        val Integer: ReEndChartValueFormatter =
            ReEndChartValueFormatter { formatChartNumber(it.toInt().toFloat()) }
    }
}

/**
 * Configuración de un eje cartesiano.
 *
 * @param title rótulo del eje. El de X se dibuja centrado bajo los ticks; el de
 *   Y, en la esquina superior izquierda del área de trazado.
 * @param labels etiquetas de categoría para X, o etiquetas explícitas de los
 *   ticks de Y (se usan en orden; si faltan se aplica [formatter]).
 * @param formatter formato numérico de los ticks de Y (ignorado en X, que usa
 *   [labels]).
 * @param showLabels si `false`, el eje no dibuja texto pero conserva su espacio
 *   de trazado y sus grid lines.
 * @param showGridLines dibuja las líneas de grid asociadas a este eje. Por
 *   defecto solo el eje Y dibuja grid horizontal, como en la web.
 * @param color color de los ticks; `Color.Unspecified` resuelve
 *   `ReEndChartTheme.tickColor`.
 */
@Immutable
data class ReEndChartAxis(
    val title: String? = null,
    val labels: List<String> = emptyList(),
    val formatter: ReEndChartValueFormatter = ReEndChartValueFormatter.Default,
    val showLabels: Boolean = true,
    val showGridLines: Boolean = false,
    val color: Color = Color.Unspecified,
)

/**
 * Ejes de un chart cartesiano (`ReEndLineChart`, `ReEndAreaChart`,
 * `ReEndBarChart`).
 *
 * Pasar `axes = null` (default) conserva el comportamiento histórico: grid
 * horizontal simple y sin texto. Con una instancia se activan ticks «nice»,
 * etiquetas X/Y y grid configurable.
 *
 * @param x eje horizontal (categorías).
 * @param y eje vertical (valores y grid horizontal).
 * @param tickCount número objetivo de divisiones del eje Y; el paso real se
 *   redondea a 1/2/2.5/5 × 10ⁿ.
 * @param min límite inferior explícito. En barras el dominio empieza en 0 si se
 *   omite.
 * @param max límite superior explícito; si se omite se deriva de los datos.
 * @param gridAlpha opacidad del grid (`0.4` en la web).
 */
@Immutable
data class ReEndChartAxes(
    val x: ReEndChartAxis = ReEndChartAxis(),
    val y: ReEndChartAxis = ReEndChartAxis(showGridLines = true),
    val tickCount: Int = 4,
    val min: Float? = null,
    val max: Float? = null,
    val gridAlpha: Float = 0.4f,
)

/** Geometría resuelta de un chart cartesiano. */
@Immutable
internal data class ReEndChartGeometry(
    val bounds: ReEndChartBounds,
    val domainMin: Float,
    val domainMax: Float,
    val yTicks: List<Float>,
    val yTickLabels: List<String>,
    val xLabels: List<String>,
    val xPositions: List<Float>,
    val visibleXIndices: List<Int>,
    val xLabelHeight: Float,
    val xTitle: String?,
    val yTitle: String?,
    val tickColor: Color,
    val xTickColor: Color,
)

internal fun ReEndChartAxis.resolvedTickColor(theme: ReEndChartTheme): Color =
    if (color == Color.Unspecified) theme.tickColor else color

/**
 * Calcula el área de trazado, los ticks Y y las posiciones X a partir del
 * tamaño disponible y de las etiquetas reales (medidas con [textMeasurer]).
 *
 * Es una función sin estado: los charts la memoizan y los tests JVM cubren las
 * partes puramente numéricas ([niceChartTicks], [chartPointX], …).
 */
internal fun resolveChartGeometry(
    widthPx: Float,
    heightPx: Float,
    values: List<Float>,
    categoryLabels: List<String>,
    axes: ReEndChartAxes?,
    bar: Boolean,
    theme: ReEndChartTheme,
    density: Density,
    textMeasurer: TextMeasurer,
): ReEndChartGeometry {
    val finiteValues = values.filter { it.isFinite() }
    val dataMin = finiteValues.minOrNull() ?: 0f
    val dataMax = finiteValues.maxOrNull() ?: 1f

    var domainMin = axes?.min ?: if (bar) min(0f, dataMin) else dataMin
    var domainMax = axes?.max ?: if (bar) max(0f, dataMax) else dataMax
    if (axes == null) {
        // Reproduce exactamente el escalado histórico de `ReEndLineChart`.
        if (!bar && domainMax == domainMin) domainMax = domainMin + 1f
        if (bar && domainMax <= 0f) domainMax = 1f
    }

    val yTicks = if (axes == null) {
        emptyList()
    } else {
        niceChartTicks(domainMin, domainMax, axes.tickCount)
    }
    if (yTicks.isNotEmpty()) {
        domainMin = yTicks.first()
        domainMax = yTicks.last()
    }

    val tickStyle = TextStyle(
        fontFamily = theme.fontFamily,
        fontSize = theme.fontSize,
        color = theme.tickColor,
    )
    val yLabelWidth: Float
    val yTickLabels: List<String>
    if (axes != null && axes.y.showLabels) {
        yTickLabels = yTicks.mapIndexed { index, value ->
            axes.y.labels.getOrNull(index) ?: axes.y.formatter.format(value)
        }
        yLabelWidth = yTickLabels.maxOfOrNull {
            textMeasurer.measure(it, tickStyle).size.width.toFloat()
        } ?: 0f
    } else {
        yTickLabels = emptyList()
        yLabelWidth = 0f
    }

    val xTickColor = axes?.x?.resolvedTickColor(theme) ?: theme.tickColor
    val yTickColor = axes?.y?.resolvedTickColor(theme) ?: theme.tickColor
    val titleGap = with(density) { 2.dp.toPx() }
    val labelGap = with(density) { 6.dp.toPx() }
    val edgeGap = with(density) { 4.dp.toPx() }
    val yTitle = axes?.y?.title?.takeIf { it.isNotBlank() }
    val xTitle = axes?.x?.title?.takeIf { it.isNotBlank() }
    val yTitleHeight = if (yTitle != null) {
        textMeasurer.measure(yTitle.uppercase(), tickStyle).size.height.toFloat() + titleGap
    } else {
        0f
    }

    val resolvedXLabels = when {
        axes != null && axes.x.labels.isNotEmpty() -> axes.x.labels
        categoryLabels.isNotEmpty() -> categoryLabels
        else -> values.indices.map { "#${it + 1}" }
    }
    val xLabelHeight = if (axes != null && axes.x.showLabels && resolvedXLabels.isNotEmpty()) {
        textMeasurer.measure(resolvedXLabels.first(), tickStyle).size.height.toFloat()
    } else {
        0f
    }
    val xTitleHeight = if (xTitle != null) {
        textMeasurer.measure(xTitle.uppercase(), tickStyle).size.height.toFloat() + titleGap
    } else {
        0f
    }

    val leftInset = if (yLabelWidth > 0f) yLabelWidth + labelGap else 0f
    val topInset = edgeGap + yTitleHeight
    val bottomInset = if (axes == null) 0f else {
        xLabelHeight + edgeGap + xTitleHeight
    }
    val maxLeft = (widthPx * 0.45f).coerceAtLeast(0f)
    val bounds = ReEndChartBounds(
        left = leftInset.coerceAtMost(maxLeft),
        top = topInset.coerceAtMost(heightPx * 0.35f),
        right = (widthPx - edgeGap).coerceAtLeast(widthPx * 0.55f),
        bottom = (heightPx - bottomInset).coerceAtLeast(heightPx * 0.55f),
    )

    val count = values.size
    val xPositions = when {
        count <= 0 -> emptyList()
        bar -> List(count) { chartSlotCenterX(it, count, bounds.left, bounds.right) }
        else -> List(count) { chartPointX(it, count, bounds.left, bounds.right) }
    }
    val visibleXIndices = if (axes != null && axes.x.showLabels && xLabelHeight > 0f && count > 0) {
        val maxWidth = resolvedXLabels.maxOfOrNull {
            textMeasurer.measure(it, tickStyle).size.width.toFloat()
        } ?: 0f
        val slot = when {
            count <= 1 -> bounds.width
            bar -> bounds.width / count
            else -> bounds.width / (count - 1)
        }
        val stride = chartLabelStride(maxWidth, slot)
        resolvedXLabels.indices.filter { it % stride == 0 }
    } else {
        emptyList()
    }

    return ReEndChartGeometry(
        bounds = bounds,
        domainMin = domainMin,
        domainMax = domainMax,
        yTicks = yTicks,
        yTickLabels = yTickLabels,
        xLabels = resolvedXLabels,
        xPositions = xPositions,
        visibleXIndices = visibleXIndices,
        xLabelHeight = xLabelHeight,
        xTitle = xTitle,
        yTitle = yTitle,
        tickColor = yTickColor,
        xTickColor = xTickColor,
    )
}

/** Dibuja el grid horizontal/vertical configurado en [axes]. */
internal fun DrawScope.drawReEndChartGrid(
    geometry: ReEndChartGeometry,
    theme: ReEndChartTheme,
    axes: ReEndChartAxes,
) {
    if (axes.y.showGridLines) {
        geometry.yTicks.forEach { value ->
            val y = chartValueToY(
                value = value,
                min = geometry.domainMin,
                max = geometry.domainMax,
                top = geometry.bounds.top,
                bottom = geometry.bounds.bottom,
            )
            drawLine(
                color = theme.gridColor,
                start = Offset(geometry.bounds.left, y),
                end = Offset(geometry.bounds.right, y),
                strokeWidth = 1.dp.toPx(),
                alpha = axes.gridAlpha,
            )
        }
    }
    if (axes.x.showGridLines) {
        geometry.xPositions.forEach { x ->
            drawLine(
                color = theme.gridColor,
                start = Offset(x, geometry.bounds.top),
                end = Offset(x, geometry.bounds.bottom),
                strokeWidth = 1.dp.toPx(),
                alpha = axes.gridAlpha,
            )
        }
    }
}

/**
 * Dibuja los ticks y títulos de los ejes dentro del Canvas.
 *
 * Es un primitivo compartido por los charts; no necesita un composable propio.
 */
internal fun DrawScope.drawReEndChartAxes(
    geometry: ReEndChartGeometry,
    theme: ReEndChartTheme,
    axes: ReEndChartAxes,
    textMeasurer: TextMeasurer,
) {
    val tickStyle = TextStyle(
        fontFamily = theme.fontFamily,
        fontSize = theme.fontSize,
        color = theme.tickColor,
    )
    if (axes.y.showLabels) {
        val style = tickStyle.copy(color = geometry.tickColor)
        geometry.yTicks.forEachIndexed { index, value ->
            val label = geometry.yTickLabels.getOrNull(index) ?: return@forEachIndexed
            val layout = textMeasurer.measure(label, style)
            val y = chartValueToY(
                value = value,
                min = geometry.domainMin,
                max = geometry.domainMax,
                top = geometry.bounds.top,
                bottom = geometry.bounds.bottom,
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    x = geometry.bounds.left - 4.dp.toPx() - layout.size.width,
                    y = y - layout.size.height / 2f,
                ),
            )
        }
    }
    if (axes.x.showLabels) {
        val style = tickStyle.copy(color = geometry.xTickColor)
        geometry.visibleXIndices.forEach { index ->
            val label = geometry.xLabels.getOrNull(index) ?: return@forEach
            val x = geometry.xPositions.getOrNull(index) ?: return@forEach
            val layout = textMeasurer.measure(label, style)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    x = x - layout.size.width / 2f,
                    y = geometry.bounds.bottom + 2.dp.toPx(),
                ),
            )
        }
    }
    geometry.yTitle?.let { title ->
        val style = tickStyle.copy(color = geometry.tickColor, letterSpacing = 0.05.em)
        drawText(
            textLayoutResult = textMeasurer.measure(title.uppercase(), style),
            topLeft = Offset(0f, 0f),
        )
    }
    geometry.xTitle?.let { title ->
        val style = tickStyle.copy(color = geometry.xTickColor, letterSpacing = 0.05.em)
        val layout = textMeasurer.measure(title.uppercase(), style)
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                x = geometry.bounds.left + (geometry.bounds.width - layout.size.width) / 2f,
                y = geometry.bounds.bottom + geometry.xLabelHeight + 2.dp.toPx(),
            ),
        )
    }
}
