package com.selios.reend.components.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Lógica pura de los gráficos: escalas, ticks «nice», geometría de pie/donut y
 * hit-testing de tooltip. Sin dependencias de Android para poder probarse en JVM.
 */

/** Rectángulo del área de trazado en píxeles. */
@Immutable
internal data class ReEndChartBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

/** Sector calculado de un pie/donut. Ángulos en grados, `0` = 3 en punto. */
@Immutable
internal data class ReEndChartSlice(
    val index: Int,
    val startAngle: Float,
    val sweepAngle: Float,
    val fraction: Float,
)

/** Paso «nice» (1, 2, 2.5, 5 o 10 × potencia de diez) para un eje numérico. */
internal fun niceChartStep(rawStep: Float): Float {
    if (!rawStep.isFinite() || rawStep <= 0f) return 1f
    val exponent = floor(log10(rawStep.toDouble())).toInt()
    val magnitude = 10.0.pow(exponent).toFloat()
    val normalized = rawStep / magnitude
    val fraction = when {
        normalized <= 1f -> 1f
        normalized <= 2f -> 2f
        normalized <= 2.5f -> 2.5f
        normalized <= 5f -> 5f
        else -> 10f
    }
    return fraction * magnitude
}

/**
 * Ticks redondeados que cubren `[minValue, maxValue]` con un paso «nice».
 *
 * Siempre devuelve al menos dos valores cuando la entrada es finita. Si el rango
 * es cero se expande para que la serie plana no quede pegada al borde.
 */
internal fun niceChartTicks(
    minValue: Float,
    maxValue: Float,
    targetCount: Int = 4,
): List<Float> {
    if (!minValue.isFinite() || !maxValue.isFinite()) return listOf(0f, 1f)
    var min = min(minValue, maxValue)
    var max = max(minValue, maxValue)
    if (max - min <= 1e-6f) {
        val pad = if (abs(max) < 1f) 1f else abs(max) * 0.1f
        min -= pad
        max += pad
        if (max - min <= 1e-6f) max = min + 1f
    }
    val step = niceChartStep((max - min) / targetCount.coerceAtLeast(1))
    val start = floor((min / step).toDouble()).toFloat() * step
    val end = ceil((max / step).toDouble()).toFloat() * step
    val count = ((end - start) / step).roundToInt().coerceAtLeast(1)
    if (count > 40) return listOf(min, max)
    return (0..count).map { i ->
        val value = start + i * step
        // Evita `-0.0` y ruido de coma flotante en el tick cero.
        if (abs(value) < step * 1e-4f) 0f else value
    }
}

/** Convierte un valor del dominio al eje Y (píxeles, 0 arriba). */
internal fun chartValueToY(
    value: Float,
    min: Float,
    max: Float,
    top: Float,
    bottom: Float,
): Float {
    val range = max - min
    if (!range.isFinite() || range == 0f) return bottom
    val progress = (value - min) / range
    return bottom - progress * (bottom - top)
}

/** Convierte una posición Y al valor del dominio. */
internal fun chartYToValue(
    y: Float,
    min: Float,
    max: Float,
    top: Float,
    bottom: Float,
): Float {
    val height = bottom - top
    if (height <= 0f) return min
    val progress = ((bottom - y) / height).coerceIn(0f, 1f)
    return min + progress * (max - min)
}

/** Posición X de un punto de línea/área por índice. */
internal fun chartPointX(
    index: Int,
    count: Int,
    left: Float,
    right: Float,
): Float {
    if (count <= 1) return (left + right) / 2f
    return left + (right - left) * (index.toFloat() / (count - 1))
}

/** Posición X del centro de una barra por índice. */
internal fun chartSlotCenterX(
    index: Int,
    count: Int,
    left: Float,
    right: Float,
): Float {
    if (count <= 0) return left
    val slot = (right - left) / count
    return left + slot * (index + 0.5f)
}

/** Índice de línea/área más cercano a una X de puntero. */
internal fun chartNearestIndex(
    pointerX: Float,
    count: Int,
    left: Float,
    right: Float,
): Int? {
    if (count <= 0) return null
    if (count == 1 || right <= left) return 0
    val progress = ((pointerX - left) / (right - left)).coerceIn(0f, 1f)
    return (progress * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

/** Índice de barra bajo una X de puntero. */
internal fun chartSlotIndex(
    pointerX: Float,
    count: Int,
    left: Float,
    right: Float,
): Int? {
    if (count <= 0) return null
    if (count == 1 || right <= left) return 0
    val slot = (right - left) / count
    return floor((pointerX - left) / slot).toInt().coerceIn(0, count - 1)
}

/**
 * Cada cuántas etiquetas X se dibuja una para que no se solapen.
 * Devuelve `1` cuando hay espacio suficiente.
 */
internal fun chartLabelStride(
    maxLabelWidthPx: Float,
    slotWidthPx: Float,
    gapPx: Float = 8f,
): Int {
    if (slotWidthPx <= 0f || maxLabelWidthPx <= 0f) return 1
    return ceil((maxLabelWidthPx + gapPx) / slotWidthPx).toInt().coerceAtLeast(1)
}

/**
 * Coloca el tooltip junto a un ancla sin salir del área del gráfico.
 * Si no cabe arriba, se muestra debajo; la X se centra y se recorta.
 */
internal fun clampChartTooltipOffset(
    anchorX: Float,
    anchorY: Float,
    tooltipWidth: Float,
    tooltipHeight: Float,
    chartWidth: Float,
    chartHeight: Float,
    margin: Float = 4f,
    gap: Float = 8f,
): Offset {
    val width = max(chartWidth, 1f)
    val height = max(chartHeight, 1f)
    val left = (anchorX - tooltipWidth / 2f).coerceIn(margin, max(margin, width - tooltipWidth - margin))
    val above = anchorY - tooltipHeight - gap
    val below = anchorY + gap
    val top = when {
        above >= margin -> above
        below + tooltipHeight <= height - margin -> below
        else -> (anchorY - tooltipHeight / 2f).coerceIn(margin, max(margin, height - tooltipHeight - margin))
    }
    return Offset(left, top)
}

/** Número compacto para ticks/tooltips (`6`, `128.5`, `1.2K`). */
internal fun formatChartNumber(value: Float): String {
    if (!value.isFinite()) return "\u2014"
    return when {
        abs(value) >= 1_000_000f -> oneDecimal(value / 1_000_000f) + "M"
        abs(value) >= 1_000f -> oneDecimal(value / 1_000f) + "K"
        abs(value - round(value)) < 1e-4f -> round(value).toLong().toString()
        else -> twoDecimals(value)
    }
}

/** Porcentaje legible (`26%`, `8.3%`). */
internal fun formatChartPercent(fraction: Float, decimals: Int = 0): String {
    if (!fraction.isFinite()) return "\u2014"
    val places = decimals.coerceIn(0, 2)
    val scaled = fraction * 100f
    return if (places == 0) "${scaled.roundToInt()}%" else "${scaled.roundToInt() / 10f}%"
}

/** Normaliza un ángulo a `[0, 360)`. */
internal fun normalizeChartAngle(degrees: Float): Float {
    if (!degrees.isFinite()) return 0f
    val mod = degrees % 360f
    return if (mod < 0f) mod + 360f else mod
}

/**
 * Divide valores en sectores. Los valores negativos o no finitos cuentan como 0.
 * `startAngle = -90` hace que el primer sector empiece arriba (12 en punto).
 */
internal fun pieChartSlices(
    values: List<Float>,
    startAngle: Float = -90f,
): List<ReEndChartSlice> {
    val positive = values.map { if (it.isFinite() && it > 0f) it else 0f }
    val total = positive.sum()
    if (total <= 0f) return emptyList()
    var cursor = startAngle
    return positive.mapIndexed { index, value ->
        val fraction = value / total
        val sweep = fraction * 360f
        val slice = ReEndChartSlice(index, cursor, sweep, fraction)
        cursor += sweep
        slice
    }
}

/**
 * Sector bajo un punto. [innerRadius] > 0 permite tratar un donut: el centro
 * del anillo no devuelve ningún sector.
 */
internal fun pieChartIndexAt(
    x: Float,
    y: Float,
    centerX: Float,
    centerY: Float,
    outerRadius: Float,
    innerRadius: Float,
    slices: List<ReEndChartSlice>,
): Int? {
    if (slices.isEmpty() || outerRadius <= 0f) return null
    val dx = x - centerX
    val dy = y - centerY
    val distance = hypot(dx, dy)
    if (distance > outerRadius || distance < innerRadius) return null
    val angle = normalizeChartAngle((atan2(dy, dx) * 180f / kotlin.math.PI.toFloat()))
    return slices.firstOrNull { slice ->
        if (slice.sweepAngle <= 0f) return@firstOrNull false
        val delta = normalizeChartAngle(angle - slice.startAngle)
        delta < slice.sweepAngle
    }?.index
}

/** Punto medio de un sector, usado para anclar su tooltip. */
internal fun pieChartSliceAnchor(
    slice: ReEndChartSlice,
    centerX: Float,
    centerY: Float,
    outerRadius: Float,
    innerRadius: Float,
): Offset {
    val midAngle = slice.startAngle + slice.sweepAngle / 2f
    val radius = if (innerRadius > 0f) {
        (innerRadius + outerRadius) / 2f
    } else {
        outerRadius * 0.62f
    }
    val radians = midAngle * kotlin.math.PI.toFloat() / 180f
    return Offset(
        x = centerX + (cos(radians) * radius).toFloat(),
        y = centerY + (sin(radians) * radius).toFloat(),
    )
}

/** Resumen textual para accesibilidad de charts cartesianos. */
internal fun chartSummary(
    chartType: String,
    labels: List<String>,
    values: List<Float>,
    seriesLabel: String? = null,
    formatter: ReEndChartValueFormatter = ReEndChartValueFormatter.Default,
    limit: Int = 8,
): String {
    if (values.isEmpty()) return "$chartType. No data."
    val series = seriesLabel?.takeIf { it.isNotBlank() }?.let { "$it. " } ?: ""
    val points = values.take(limit).mapIndexed { index, value ->
        val label = labels.getOrNull(index)?.takeIf { it.isNotBlank() } ?: "#${index + 1}"
        "$label ${formatter.format(value)}"
    }
    val rest = if (values.size > limit) ", and ${values.size - limit} more" else ""
    return "$chartType. $series${points.joinToString(", ")}$rest."
}

private fun oneDecimal(value: Float): String {
    val scaled = (value * 10f).roundToInt()
    val whole = scaled / 10
    val fraction = kotlin.math.abs(scaled % 10)
    return if (fraction == 0) whole.toString() else "$whole.$fraction"
}

private fun twoDecimals(value: Float): String {
    val scaled = (value * 100f).roundToInt()
    val whole = scaled / 100
    val fraction = kotlin.math.abs(scaled % 100).toString().padStart(2, '0').trimEnd('0')
    return if (fraction.isEmpty()) whole.toString() else "$whole.$fraction"
}
