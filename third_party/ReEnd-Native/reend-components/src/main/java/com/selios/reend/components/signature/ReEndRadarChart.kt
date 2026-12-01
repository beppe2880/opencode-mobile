package com.selios.reend.components.signature

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndInView
import com.selios.reend.components.core.rememberReEndInView
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndRadarChart — portado de `radar-chart.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

data class ReEndRadarAxis(val label: String, val min: Float = 0f, val max: Float = 100f)

data class ReEndRadarDataset(
    val values: List<Float>,
    val label: String? = null,
    val color: Color? = null,
    val fillOpacity: Float = 0.15f,
)

/** Entrada legacy equivalente a `RadarChartDataPoint`. */
data class ReEndRadarDataPoint(val label: String, val value: Float)

enum class ReEndRadarColor { Primary, Cyan }

internal fun normalizeRadarValue(value: Float, min: Float, max: Float): Float =
    if (max > min) ((value - min) / (max - min)).coerceIn(0f, 1f) else 0f

internal fun radarPoint(cx: Float, cy: Float, r: Float, angleStep: Float, index: Int): Offset =
    Offset(cx + r * sin(index * angleStep), cy - r * cos(index * angleStep))

/** Índice del eje más cercano a un toque, o `null` si cae fuera del radar. */
internal fun radarAxisIndexAt(
    x: Float,
    y: Float,
    cx: Float,
    cy: Float,
    angleStep: Float,
    axisCount: Int,
    maxRadius: Float,
): Int? {
    if (axisCount <= 0 || angleStep <= 0f) return null
    val dx = x - cx
    val dy = y - cy
    val distance = hypot(dx, dy)
    if (distance > maxRadius * 1.12f) return null
    // El centro no pertenece a ningún eje.
    if (distance < maxRadius * 0.08f) return null
    val angle = atan2(dx, -dy)
    val raw = (angle / angleStep).roundToInt()
    return ((raw % axisCount) + axisCount) % axisCount
}

/** Resumen accesible del gráfico. */
internal fun radarSummary(
    axes: List<ReEndRadarAxis>,
    datasets: List<ReEndRadarDataset>,
): String {
    val axisPart = axes.joinToString(", ") { it.label }
    val dataPart = datasets.joinToString("; ") { dataset ->
        val label = dataset.label ?: "series"
        val values = axes.indices.joinToString(", ") { index ->
            "${axes[index].label}=${dataset.values.getOrElse(index) { 0f }.roundToInt()}"
        }
        "$label: $values"
    }
    return "Radar chart. Axes: $axisPart. $dataPart"
}

private fun polygonPath(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
    close()
}

/** Colores por defecto de la web: primary, ef-blue, ef-green (NO la paleta chart-*). */
private fun defaultDatasetColor(index: Int, colors: com.selios.reend.foundation.theme.ReEndColors): Color =
    when (index % 3) {
        0 -> colors.primary
        1 -> colors.blue
        else -> colors.green
    }

/**
 * Gráfico radar polar dibujado con [Canvas]. Admite la API nueva (`axes` + `datasets`)
 * o la legacy (`data`). Cada dataset entra desde el centro en 800 ms con retardo de
 * 100 ms por índice; los puntos del primer dataset, con 50 ms de retardo.
 *
 * @param revealOnView si `true` (por defecto, como `useInView({ once: true })` en
 *   la web), la animación de entrada empieza cuando el gráfico entra en la
 *   ventana. Con `false` arranca al componer. `ReEndTheme.reduceMotion` salta
 *   directamente al estado final.
 */
@Composable
fun ReEndRadarChart(
    modifier: Modifier = Modifier,
    axes: List<ReEndRadarAxis> = emptyList(),
    datasets: List<ReEndRadarDataset> = emptyList(),
    data: List<ReEndRadarDataPoint> = emptyList(),
    color: ReEndRadarColor = ReEndRadarColor.Primary,
    showLegend: Boolean = false,
    size: Dp = 260.dp,
    revealOnView: Boolean = true,
    levels: Int = 4,
    showPoints: Boolean = true,
    showAllDatasetPoints: Boolean = false,
    interactive: Boolean = true,
    valueFormatter: (Float) -> String = { it.roundToInt().toString() },
    onAxisSelected: ((Int, ReEndRadarAxis) -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion

    val resolvedAxes: List<ReEndRadarAxis> =
        if (axes.isNotEmpty()) axes else data.map { ReEndRadarAxis(it.label, 0f, 100f) }
    val resolvedDatasets: List<ReEndRadarDataset> = when {
        datasets.isNotEmpty() -> datasets
        data.isNotEmpty() -> listOf(
            ReEndRadarDataset(
                values = data.map { it.value },
                color = if (color == ReEndRadarColor.Cyan) colors.cyan else colors.primary,
            ),
        )
        else -> emptyList()
    }

    val n = resolvedAxes.size
    if (n < 3) return

    val safeLevels = levels.coerceIn(1, 8)
    var selectedAxis by remember(resolvedAxes) { mutableStateOf<Int?>(null) }
    val summary = remember(resolvedAxes, resolvedDatasets) {
        radarSummary(resolvedAxes, resolvedDatasets)
    }

    val inViewState = rememberReEndInView()
    val revealed = !revealOnView || inViewState.isInView

    val datasetProgress = remember(resolvedAxes, resolvedDatasets) {
        resolvedDatasets.map { Animatable(if (reduceMotion) 1f else 0f) }
    }
    val pointProgress = remember(resolvedAxes, resolvedDatasets) {
        resolvedAxes.map { Animatable(if (reduceMotion) 1f else 0f) }
    }

    LaunchedEffect(resolvedAxes, resolvedDatasets, reduceMotion, revealed) {
        if (reduceMotion) {
            datasetProgress.forEach { it.snapTo(1f) }
            pointProgress.forEach { it.snapTo(1f) }
            return@LaunchedEffect
        }
        if (!revealed) {
            datasetProgress.forEach { it.snapTo(0f) }
            pointProgress.forEach { it.snapTo(0f) }
            return@LaunchedEffect
        }
        coroutineScope {
            datasetProgress.forEachIndexed { di, animatable ->
                launch {
                    delay(di * 100L)
                    animatable.animateTo(1f, tween(ReEndDuration.slower, easing = ReEndEasing.default))
                }
            }
            pointProgress.forEachIndexed { i, animatable ->
                launch {
                    delay(i * 50L)
                    animatable.animateTo(1f, tween(ReEndDuration.slower, easing = ReEndEasing.default))
                }
            }
        }
    }

    val density = LocalDensity.current
    val angleStep = (2.0 * PI / n).toFloat()

    Column(
        modifier = modifier.fillMaxWidth().reEndInView(inViewState),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // La web renderiza el SVG a `w-full max-w-[260px]`; `size` es el viewBox y
        // solo se percibe como tamaño real hasta 260 dp. Reproducimos ese escalado.
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val displaySize = minOf(maxWidth, size, 260.dp)
            val scale = if (size.value > 0f) displaySize.value / size.value else 1f
            val displayPx = with(density) { displaySize.toPx() }
            val cx = displayPx / 2f
            val cy = displayPx / 2f
            val r = displayPx * 0.38f
            val labelRadiusPx = r + with(density) { 24.dp.toPx() } * scale
            val stroke1 = with(density) { 1.dp.toPx() } * scale
            val stroke2 = with(density) { 2.dp.toPx() } * scale
            val pointRadius = with(density) { 4.dp.toPx() } * scale

            Box(
                Modifier
                    .size(displaySize)
                    .testTag("radar-canvas")
                    .semantics { contentDescription = summary }
                    .then(
                        if (interactive) {
                            Modifier.pointerInput(resolvedAxes, cx, cy, r, angleStep) {
                                detectTapGestures { tap ->
                                    val index = radarAxisIndexAt(
                                        x = tap.x,
                                        y = tap.y,
                                        cx = cx,
                                        cy = cy,
                                        angleStep = angleStep,
                                        axisCount = n,
                                        maxRadius = r,
                                    )
                                    selectedAxis = if (selectedAxis == index) null else index
                                    if (index != null) onAxisSelected?.invoke(index, resolvedAxes[index])
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    // Grid rings
                    for (lvl in 1..safeLevels) {
                        val lr = r * (lvl / safeLevels.toFloat())
                        val path = polygonPath(resolvedAxes.indices.map { radarPoint(cx, cy, lr, angleStep, it) })
                        drawPath(path, colors.border, alpha = 0.5f, style = Stroke(stroke1))
                    }
                    // Axis lines
                    resolvedAxes.indices.forEach { i ->
                        val p = radarPoint(cx, cy, r, angleStep, i)
                        val active = selectedAxis == i
                        drawLine(
                            color = if (active) colors.primary else colors.border,
                            start = Offset(cx, cy),
                            end = p,
                            strokeWidth = if (active) stroke2 else stroke1,
                            alpha = if (active) 0.85f else 0.3f,
                        )
                        if (active) {
                            drawCircle(colors.primary.copy(alpha = 0.14f), radius = 10.dp.toPx() * scale, center = p)
                            drawCircle(colors.primary, radius = 2.5.dp.toPx() * scale, center = p)
                        }
                    }
                    // Dataset polygons
                    resolvedDatasets.forEachIndexed { di, ds ->
                        val fillColor = ds.color ?: defaultDatasetColor(di, colors)
                        val progress = datasetProgress[di].value
                        val path = polygonPath(
                            resolvedAxes.indices.map { i ->
                                val norm = normalizeRadarValue(ds.values.getOrElse(i) { 0f }, resolvedAxes[i].min, resolvedAxes[i].max)
                                radarPoint(cx, cy, norm * r * progress, angleStep, i)
                            },
                        )
                        // Aproximación de `drop-shadow(0 0 8px color/0.3)`.
                        drawPath(path, fillColor.copy(alpha = 0.10f), style = Stroke(8.dp.toPx() * scale))
                        drawPath(path, fillColor.copy(alpha = 0.18f), style = Stroke(5.dp.toPx() * scale))
                        drawPath(path, fillColor.copy(alpha = ds.fillOpacity))
                        drawPath(path, fillColor, style = Stroke(stroke2))
                    }
                    // Puntos: por defecto solo el primer dataset (paridad web);
                    // `showAllDatasetPoints` dibuja también el resto.
                    if (showPoints) {
                        val datasetsToPoint = if (showAllDatasetPoints) {
                            resolvedDatasets.indices.toList()
                        } else {
                            listOf(0)
                        }
                        datasetsToPoint.forEach { di ->
                            val ds = resolvedDatasets[di]
                            val fillColor = ds.color ?: defaultDatasetColor(di, colors)
                            resolvedAxes.indices.forEach { i ->
                                val progress = if (di == 0) pointProgress[i].value else datasetProgress[di].value
                                val norm = normalizeRadarValue(
                                    ds.values.getOrElse(i) { 0f },
                                    resolvedAxes[i].min,
                                    resolvedAxes[i].max,
                                )
                                val p = radarPoint(cx, cy, norm * r * progress, angleStep, i)
                                val active = selectedAxis == i
                                drawCircle(
                                    fillColor.copy(alpha = if (active) 0.45f else 0.25f),
                                    radius = (if (active) 11.dp else 8.dp).toPx() * scale,
                                    center = p,
                                )
                                drawCircle(fillColor, radius = if (active) pointRadius * 1.35f else pointRadius, center = p)
                                drawCircle(
                                    colors.background,
                                    radius = if (active) pointRadius * 1.35f else pointRadius,
                                    center = p,
                                    style = Stroke(stroke2),
                                )
                            }
                        }
                    }
                }

                // Axis labels (Text overlay, centered on each vertex)
                val textMeasurer = rememberTextMeasurer()
                val labelFontSize = (9f * scale).coerceAtLeast(1f).sp
                val labelStyle = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = labelFontSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.1.em,
                )
                resolvedAxes.forEachIndexed { i, axis ->
                    val p = radarPoint(cx, cy, labelRadiusPx, angleStep, i)
                    val layout = textMeasurer.measure(axis.label.uppercase(), labelStyle)
                    val labelWidth = layout.size.width
                    val x = when {
                        p.x < cx - 1f -> p.x - labelWidth
                        p.x > cx + 1f -> p.x
                        else -> p.x - labelWidth / 2f
                    }
                    Text(
                        text = axis.label.uppercase(),
                        style = labelStyle.copy(
                            color = if (selectedAxis == i) colors.primary else colors.mutedForeground,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = if (p.x < cx - 1f) TextAlign.End else if (p.x > cx + 1f) TextAlign.Start else TextAlign.Center,
                        modifier = Modifier
                            .widthIn(max = 86.dp)
                            .offset {
                                IntOffset(
                                    x.roundToInt(),
                                    (p.y - layout.size.height / 2f).roundToInt(),
                                )
                            },
                    )
                }
            }
        }

        val axis = selectedAxis?.let { resolvedAxes.getOrNull(it) }
        if (axis != null) {
            Column(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .widthIn(max = 260.dp)
                    .background(colors.surface2)
                    .border(1.dp, colors.border)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("radar-tooltip"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = axis.label.uppercase(),
                    style = TextStyle(fontFamily = Orbitron, fontSize = 10.sp, letterSpacing = 0.1.em),
                    color = colors.primary,
                )
                resolvedDatasets.forEachIndexed { di, ds ->
                    val color = ds.color ?: defaultDatasetColor(di, colors)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(6.dp).background(color))
                        Text(
                            text = ds.label?.uppercase() ?: "SERIES ${di + 1}",
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                            color = colors.mutedForeground,
                        )
                        Text(
                            text = valueFormatter(ds.values.getOrElse(selectedAxis ?: 0) { 0f }),
                            style = TextStyle(fontFamily = Orbitron, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = colors.foreground,
                        )
                    }
                }
            }
        }

        if (showLegend && resolvedDatasets.any { !it.label.isNullOrEmpty() }) {
            Row(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                resolvedDatasets.forEachIndexed { di, ds ->
                    if (!ds.label.isNullOrEmpty()) {
                        val c = ds.color ?: defaultDatasetColor(di, colors)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(Modifier.size(10.dp).background(c))
                            Text(
                                text = ds.label.uppercase(),
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, letterSpacing = 0.05.em),
                                color = colors.mutedForeground,
                            )
                        }
                    }
                }
            }
        }
    }
}
