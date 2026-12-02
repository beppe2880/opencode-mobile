package com.selios.reend.foundation.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/* ──────────────────────────────────────────────────────────────────────────
 * Geometría pura (testeable sin composición)
 * ────────────────────────────────────────────────────────────────────────── */

/** Punto en coordenadas de dibujo (píxeles lógicos). */
@Immutable
data class ReEndPoint(val x: Float, val y: Float)

/** Segmento de línea recta, ya recortado al área de dibujo. */
@Immutable
data class ReEndLineSegment(val start: ReEndPoint, val end: ReEndPoint)

/**
 * Contorno de una curva de nivel topográfica.
 *
 * [points] contiene los anclajes del encadenado de marching squares. El renderer
 * los suaviza con Catmull-Rom → bézier cúbica, igual que `generateTopoContours`
 * de la web; por eso no es una polilínea cerrada. [center] es el centro
 * ponderado de la curva suavizada (el mismo cálculo que usa `TopoPatternDemo`
 * para la proximidad del puntero) y [major] marca las curvas índice.
 *
 * Los campos añadidos tienen valores por defecto para que
 * `ReEndTopoContour(points)` siga siendo válido.
 */
@Immutable
data class ReEndTopoContour(
    val points: List<ReEndPoint>,
    val major: Boolean = false,
    val center: ReEndPoint = ReEndPoint(0f, 0f),
    val level: Int = 0,
)

/**
 * Marcador opcional de elevación/pico para superponer a un fondo topográfico.
 *
 * [x] e [y] son coordenadas normalizadas (`0..1`) respecto al tamaño del
 * overlay, de modo que el marcador sigue al patrón al redimensionar. El label se
 * dibuja centrado en el punto y el rombo 8 dp por debajo, como en
 * `TopoPatternDemo.tsx`.
 */
@Immutable
data class ReEndTopoMarker(
    val x: Float,
    val y: Float,
    val label: String? = null,
)

/** Tabla de aristas de marching squares; 0=top, 1=right, 2=bottom, 3=left. */
private val reEndTopoEdgeTable: Array<IntArray> = arrayOf(
    intArrayOf(),
    intArrayOf(3, 2),
    intArrayOf(2, 1),
    intArrayOf(3, 1),
    intArrayOf(1, 0),
    intArrayOf(3, 0, 1, 2),
    intArrayOf(2, 0),
    intArrayOf(3, 0),
    intArrayOf(0, 3),
    intArrayOf(0, 2),
    intArrayOf(0, 1, 2, 3),
    intArrayOf(0, 1),
    intArrayOf(1, 3),
    intArrayOf(1, 2),
    intArrayOf(2, 3),
    intArrayOf(),
)

/** Ancho lógico del `viewBox` de la demo web (600×300). */
internal const val ReEndTopoLogicalWidth: Float = 600f

/** Alto lógico del `viewBox` de la demo web (600×300). */
internal const val ReEndTopoLogicalHeight: Float = 300f

/** Radio de proximidad lógico de la web (120 px del viewBox). */
internal const val ReEndTopoDriftPeriod: Float = 6283.1853f

internal const val ReEndTopoLogicalHoverRadius: Float = 120f

/** Grosor lógico de una curva menor (`stroke-width=0.5`). */
internal const val ReEndTopoLogicalMinorStroke: Float = 0.5f

/** Grosor lógico de una curva índice (`stroke-width=1.2`). */
internal const val ReEndTopoLogicalMajorStroke: Float = 1.2f

/** Ruido multi-octava (7 armónicos) del `generateTopoContours` web. */
private fun reEndTopoNoise(x: Float, y: Float, gain: Float): Float {
    val value =
        sin(x * 0.008f + y * 0.006f) * 0.4f +
            cos(x * 0.005f - y * 0.012f + 2.1f) * 0.35f +
            sin(x * 0.018f + y * 0.015f + 1.3f) * 0.2f +
            cos(x * 0.012f - y * 0.022f + 3.7f) * 0.15f +
            sin(x * 0.035f + y * 0.028f - 0.5f) * 0.08f +
            cos(x * 0.025f - y * 0.038f + 1.9f) * 0.06f +
            sin(x * 0.055f + y * 0.045f + 2.7f) * 0.03f
    return value * gain
}

/**
 * Genera los contornos topográficos deterministas de un área.
 *
 * Es un port directo de `generateTopoContours` de
 * `ReEnd-components/src/components/home/signature.tsx`:
 *
 * 1. campo de altura con [reEndTopoNoise] (7 armónicos);
 * 2. rejilla de [spacing] px (la web usa `step = 6`);
 * 3. [bands] niveles entre el mínimo y el máximo del campo;
 * 4. marching squares con la tabla de 16 casos;
 * 5. encadenado de segmentos por extremos coincidentes;
 * 6. suavizado Catmull-Rom → bézier cúbica en el renderer.
 *
 * Las curvas índice (cada 4 niveles, empezando por el 0) se marcan con
 * [ReEndTopoContour.major]. La función es pura y determinista: los mismos
 * argumentos producen exactamente la misma geometría.
 *
 * @param width ancho del área de dibujo en px.
 * @param height alto del área de dibujo en px.
 * @param spacing paso de la rejilla de muestreo en px (web: 6).
 * @param seed semilla del campo; 0 reproduce la orientación de la web.
 * @param bands número de niveles de elevación (web: 16).
 * @param centers parámetro heredado; se conserva por compatibilidad y solo se
 *   valida (`<= 0` devuelve una lista vacía).
 * @param amplitude ganancia del ruido; 0.35 es la amplitud original de la web.
 * @param phase desplazamiento de fase en radianes (animación/seed adicional).
 * @return lista de contornos; vacía si el área o algún parámetro no es válido.
 */
fun reEndTopoContours(
    width: Float,
    height: Float,
    spacing: Float = ReEndDecorativeTokens.topographicSpacing.value,
    seed: Int = 0,
    bands: Int = ReEndDecorativeTokens.topographicLevels,
    centers: Int = 3,
    amplitude: Float = 0.35f,
    phase: Float = 0f,
): List<ReEndTopoContour> {
    if (width <= 0f || height <= 0f || spacing <= 0f) return emptyList()
    if (bands <= 0 || centers <= 0) return emptyList()

    val step = spacing
    val cols = ceil(width / step).toInt() + 1
    val rows = ceil(height / step).toInt() + 1
    if (cols < 2 || rows < 2) return emptyList()

    // seed = 0 no desplaza el campo: así el caso por defecto coincide con la web.
    val seedOffsetX = if (seed == 0) 0f else (reEndHash01(seed * 31 + 17) - 0.5f) * 4096f
    val seedOffsetY = if (seed == 0) 0f else (reEndHash01(seed * 61 + 29) - 0.5f) * 4096f
    // Deriva lineal continua. El campo tiene frecuencias X múltiplos de 0.001,
    // así que su periodo espacial exacto es 2π / 0.001. Avanzar la fase sobre
    // ese periodo da un loop perfecto: al llegar a 2π el campo coincide con 0,
    // pero la fase nunca retrocede. La Y conserva el bob original (periódico).
    val twoPi = (2.0 * PI).toFloat()
    val wrappedPhase = ((phase % twoPi) + twoPi) % twoPi
    val loopPhase = if (wrappedPhase < 1e-5f || twoPi - wrappedPhase < 1e-5f) 0f else wrappedPhase
    val phaseOffsetX = (loopPhase / twoPi) * ReEndTopoDriftPeriod
    val phaseOffsetY = sin(loopPhase) * 24f
    val gain = (amplitude / 0.35f).coerceIn(0f, 4f)

    val field = FloatArray(cols * rows)
    var fmin = Float.POSITIVE_INFINITY
    var fmax = Float.NEGATIVE_INFINITY
    for (j in 0 until rows) {
        val rowStart = j * cols
        for (i in 0 until cols) {
            val value = reEndTopoNoise(
                x = i * step + seedOffsetX + phaseOffsetX,
                y = j * step + seedOffsetY + phaseOffsetY,
                gain = gain,
            )
            field[rowStart + i] = value
            if (value < fmin) fmin = value
            if (value > fmax) fmax = value
        }
    }

    if (!fmin.isFinite() || !fmax.isFinite() || fmax <= fmin) return emptyList()
    val span = fmax - fmin

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun edgeKey(x: Float, y: Float): Long {
        val ix = (x * 10f).roundToLong()
        val iy = (y * 10f).roundToLong()
        return (ix shl 32) xor (iy and 0xFFFFFFFFL)
    }

    return buildList {
        for (level in 0 until bands) {
            val threshold = fmin + ((level + 1).toFloat() * span) / (bands + 1).toFloat()
            val isMajor = level % 4 == 0
            val segments = ArrayList<ReEndLineSegment>()

            for (j in 0 until rows - 1) {
                val row = j * cols
                val nextRow = (j + 1) * cols
                for (i in 0 until cols - 1) {
                    val tl = field[row + i]
                    val tr = field[row + i + 1]
                    val br = field[nextRow + i + 1]
                    val bl = field[nextRow + i]

                    var index = 0
                    if (tl >= threshold) index = index or 8
                    if (tr >= threshold) index = index or 4
                    if (br >= threshold) index = index or 2
                    if (bl >= threshold) index = index or 1

                    val edges = reEndTopoEdgeTable[index]
                    if (edges.isEmpty()) continue

                    fun edgePoint(edge: Int): ReEndPoint {
                        val x0 = i * step
                        val y0 = j * step
                        return when (edge) {
                            0 -> {
                                val denominator = tr - tl
                                val t = (threshold - tl) / if (denominator == 0f) 1e-10f else denominator
                                ReEndPoint(lerp(x0, x0 + step, t), y0)
                            }
                            1 -> {
                                val denominator = br - tr
                                val t = (threshold - tr) / if (denominator == 0f) 1e-10f else denominator
                                ReEndPoint(x0 + step, lerp(y0, y0 + step, t))
                            }
                            2 -> {
                                val denominator = br - bl
                                val t = (threshold - bl) / if (denominator == 0f) 1e-10f else denominator
                                ReEndPoint(lerp(x0, x0 + step, t), y0 + step)
                            }
                            else -> {
                                val denominator = bl - tl
                                val t = (threshold - tl) / if (denominator == 0f) 1e-10f else denominator
                                ReEndPoint(x0, lerp(y0, y0 + step, t))
                            }
                        }
                    }

                    var edgeIndex = 0
                    while (edgeIndex < edges.size) {
                        val start = edgePoint(edges[edgeIndex])
                        val end = edgePoint(edges[edgeIndex + 1])
                        segments += ReEndLineSegment(start, end)
                        edgeIndex += 2
                    }
                }
            }

            // Encadenado: dos segmentos se unen si comparten un extremo redondeado
            // a 0.1 px, exactamente como el `key()` de la web.
            val endMap = HashMap<Long, MutableList<Int>>(segments.size * 2)
            segments.forEachIndexed { segmentIndex, segment ->
                val startKey = edgeKey(segment.start.x, segment.start.y)
                val endKey = edgeKey(segment.end.x, segment.end.y)
                endMap.getOrPut(startKey) { ArrayList(2) }.add(segmentIndex)
                endMap.getOrPut(endKey) { ArrayList(2) }.add(segmentIndex)
            }

            val used = BooleanArray(segments.size)
            for (segmentIndex in segments.indices) {
                if (used[segmentIndex]) continue
                used[segmentIndex] = true
                val seedSegment = segments[segmentIndex]
                val chain = mutableListOf(seedSegment.start, seedSegment.end)

                var extending = true
                while (extending) {
                    extending = false
                    val last = chain.last()
                    val key = edgeKey(last.x, last.y)
                    val candidates = endMap[key] ?: continue
                    for (candidateIndex in candidates) {
                        if (used[candidateIndex]) continue
                        used[candidateIndex] = true
                        val candidate = segments[candidateIndex]
                        val append = if (
                            edgeKey(candidate.start.x, candidate.start.y) == key
                        ) {
                            candidate.end
                        } else {
                            candidate.start
                        }
                        chain += append
                        extending = true
                        break
                    }
                }

                extending = true
                while (extending) {
                    extending = false
                    val first = chain.first()
                    val key = edgeKey(first.x, first.y)
                    val candidates = endMap[key] ?: continue
                    for (candidateIndex in candidates) {
                        if (used[candidateIndex]) continue
                        used[candidateIndex] = true
                        val candidate = segments[candidateIndex]
                        val prepend = if (
                            edgeKey(candidate.start.x, candidate.start.y) == key
                        ) {
                            candidate.end
                        } else {
                            candidate.start
                        }
                        chain.add(0, prepend)
                        extending = true
                        break
                    }
                }

                if (chain.size < 4) continue
                val points = chain.toList()
                add(
                    ReEndTopoContour(
                        points = points,
                        major = isMajor,
                        center = reEndTopoSmoothCenter(points),
                        level = level,
                    ),
                )
            }
        }
    }
}

/**
 * Centro de la curva suavizada, calculado con los mismos puntos que emite el
 * path SVG de la web (ancla inicial + dos controles + punto final por tramo).
 */
private fun reEndTopoSmoothCenter(points: List<ReEndPoint>): ReEndPoint {
    if (points.isEmpty()) return ReEndPoint(0f, 0f)
    if (points.size < 2) return points.first()

    var sumX = points.first().x
    var sumY = points.first().y
    var count = 1
    for (i in 0 until points.size - 1) {
        val p0 = points[max(0, i - 1)]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[min(points.size - 1, i + 2)]
        val c1x = p1.x + (p2.x - p0.x) / 6f
        val c1y = p1.y + (p2.y - p0.y) / 6f
        val c2x = p2.x - (p3.x - p1.x) / 6f
        val c2y = p2.y - (p3.y - p1.y) / 6f
        sumX += c1x + c2x + p2.x
        sumY += c1y + c2y + p2.y
        count += 3
    }
    return ReEndPoint(sumX / count, sumY / count)
}

/** Convierte el encadenado en el mismo path Catmull-Rom → bézier que la web. */
private fun ReEndTopoContour.toSmoothPath(): Path {
    val path = Path()
    if (points.size < 2) return path
    val first = points.first()
    path.moveTo(first.x, first.y)
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 0 until points.size - 1) {
        val p0 = points[max(0, i - 1)]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[min(points.size - 1, i + 2)]
        path.cubicTo(
            p1.x + (p2.x - p0.x) / 6f,
            p1.y + (p2.y - p0.y) / 6f,
            p2.x - (p3.x - p1.x) / 6f,
            p2.y - (p3.y - p1.y) / 6f,
            p2.x,
            p2.y,
        )
    }
    return path
}

/**
 * Segmentos de un patrón de rayas diagonales recortados a `[0,width] × [0,height]`.
 *
 * Equivale a un `repeating-linear-gradient(angle, …)` con periodo [spacing]: cada
 * segmento es la línea central de una raya de [ReEndDecorativeTokens.diagonalStroke]
 * de grosor. El recorte es geométrico (intersección con los cuatro bordes), por lo
 * que ningún punto cae fuera del área y el modificador puede dibujar sin `clip`.
 *
 * @param width ancho del área.
 * @param height alto del área.
 * @param spacing distancia perpendicular entre rayas, en px (token: 8 dp).
 * @param angleDegrees dirección de las rayas respecto al eje X.
 * @param offset desplazamiento del patrón a lo largo de la normal (animación/fase).
 */
fun reEndDiagonalLineSegments(
    width: Float,
    height: Float,
    spacing: Float = ReEndDecorativeTokens.diagonalSpacing.value,
    angleDegrees: Float = ReEndDecorativeTokens.diagonalAngleDegrees,
    offset: Float = 0f,
): List<ReEndLineSegment> {
    if (width <= 0f || height <= 0f || spacing <= 0f) return emptyList()

    val theta = angleDegrees * PI.toFloat() / 180f
    val dirX = cos(theta)
    val dirY = sin(theta)
    // Normal unitaria a la dirección de la raya.
    val normalX = -sin(theta)
    val normalY = cos(theta)

    val projections = listOf(
        normalX * 0f + normalY * 0f,
        normalX * width + normalY * 0f,
        normalX * 0f + normalY * height,
        normalX * width + normalY * height,
    )
    val minProjection = projections.minOrNull() ?: 0f
    val maxProjection = projections.maxOrNull() ?: 0f
    val start = floor((minProjection - offset) / spacing) * spacing + offset

    return buildList {
        var c = start
        while (c <= maxProjection + spacing * 0.5f) {
            val p0 = ReEndPoint(c * normalX, c * normalY)
            val candidates = ArrayList<Pair<Float, ReEndPoint>>(4)
            addEdgeHit(p0, dirX, dirY, edge = 0, fixed = 0f, width = width, height = height, output = candidates)
            addEdgeHit(p0, dirX, dirY, edge = 1, fixed = width, width = width, height = height, output = candidates)
            addEdgeHit(p0, dirX, dirY, edge = 2, fixed = 0f, width = width, height = height, output = candidates)
            addEdgeHit(p0, dirX, dirY, edge = 3, fixed = height, width = width, height = height, output = candidates)
            if (candidates.size >= 2) {
                val distinct = candidates.distinctBy { (_, p) ->
                    (p.x * 1000f).toInt() to (p.y * 1000f).toInt()
                }
                if (distinct.size >= 2) {
                    val first = distinct.minBy { it.first }
                    val last = distinct.maxBy { it.first }
                    add(ReEndLineSegment(first.second, last.second))
                }
            }
            c += spacing
        }
    }
}

private fun addEdgeHit(
    p0: ReEndPoint,
    dirX: Float,
    dirY: Float,
    edge: Int,
    fixed: Float,
    width: Float,
    height: Float,
    output: MutableList<Pair<Float, ReEndPoint>>,
) {
    val t = when (edge) {
        0, 1 -> if (abs(dirX) <= 1e-6f) return else (fixed - p0.x) / dirX
        else -> if (abs(dirY) <= 1e-6f) return else (fixed - p0.y) / dirY
    }
    val x = p0.x + dirX * t
    val y = p0.y + dirY * t
    val epsilon = 0.01f
    val inside = x >= -epsilon && x <= width + epsilon && y >= -epsilon && y <= height + epsilon
    if (inside) output += t to ReEndPoint(x.coerceIn(0f, width), y.coerceIn(0f, height))
}

/** Esquinas que puede dibujar [reEndCornerBracketSegments] / `Modifier.reEndCornerBrackets`. */
enum class ReEndCorner { TopLeft, TopRight, BottomLeft, BottomRight }

/**
 * Segmentos en “L” de los corner brackets de Endfield.
 *
 * Cada esquina aporta dos segmentos de [length] px. [inset] reproduce el
 * `top: -1px; left: -1px` de la utilidad web: un valor positivo dibuja el bracket
 * ligeramente por fuera del borde.
 *
 * @param width ancho de la superficie.
 * @param height alto de la superficie.
 * @param length longitud de cada brazo (token: 24 dp).
 * @param inset desplazamiento hacia fuera (token: 1 px en `Card`).
 * @param corners esquinas a dibujar; por defecto TL + BR, como `.corner-brackets`.
 */
fun reEndCornerBracketSegments(
    width: Float,
    height: Float,
    length: Float = ReEndDecorativeTokens.bracketSize.value,
    inset: Float = 0f,
    corners: Set<ReEndCorner> = setOf(ReEndCorner.TopLeft, ReEndCorner.BottomRight),
): List<ReEndLineSegment> {
    if (length <= 0f) return emptyList()
    val safeWidth = width.coerceAtLeast(0f)
    val safeHeight = height.coerceAtLeast(0f)
    val bend = length.coerceAtMost(minOf(safeWidth, safeHeight))

    return buildList {
        for (corner in ReEndCorner.entries) {
            if (corner !in corners) continue
            when (corner) {
                ReEndCorner.TopLeft -> {
                    add(ReEndLineSegment(ReEndPoint(-inset, -inset), ReEndPoint(-inset + bend, -inset)))
                    add(ReEndLineSegment(ReEndPoint(-inset, -inset), ReEndPoint(-inset, -inset + bend)))
                }
                ReEndCorner.TopRight -> {
                    add(ReEndLineSegment(ReEndPoint(safeWidth + inset, -inset), ReEndPoint(safeWidth + inset - bend, -inset)))
                    add(ReEndLineSegment(ReEndPoint(safeWidth + inset, -inset), ReEndPoint(safeWidth + inset, -inset + bend)))
                }
                ReEndCorner.BottomLeft -> {
                    add(
                        ReEndLineSegment(
                            ReEndPoint(-inset, safeHeight + inset),
                            ReEndPoint(-inset + bend, safeHeight + inset),
                        ),
                    )
                    add(
                        ReEndLineSegment(
                            ReEndPoint(-inset, safeHeight + inset),
                            ReEndPoint(-inset, safeHeight + inset - bend),
                        ),
                    )
                }
                ReEndCorner.BottomRight -> {
                    add(
                        ReEndLineSegment(
                            ReEndPoint(safeWidth + inset, safeHeight + inset),
                            ReEndPoint(safeWidth + inset - bend, safeHeight + inset),
                        ),
                    )
                    add(
                        ReEndLineSegment(
                            ReEndPoint(safeWidth + inset, safeHeight + inset),
                            ReEndPoint(safeWidth + inset, safeHeight + inset - bend),
                        ),
                    )
                }
            }
        }
    }
}

/** Hash entero mezclado y estable entre plataformas; `[0,1)`. */
private fun reEndHash01(value: Int): Float {
    var h = value * 374761393
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF).toFloat() / 2147483648f
}

/* ──────────────────────────────────────────────────────────────────────────
 * Modificadores de dibujo
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Fondo topográfico procedural (`Illustration` de Foundations).
 *
 * Pinta el mapa de curvas de nivel que produce [reEndTopoContours] con el mismo
 * tratamiento visual que `TopoPatternDemo.tsx`: color base `foreground` al 18 %,
 * curvas índice de 1.2 dp, curvas menores de 0.5 dp y glow de proximidad.
 *
 * La interacción está activa por defecto. Sigue el puntero con ratón (hover) y
 * con el dedo (tap/arrastre). Cuando el centro de una curva está a menos de
 * [hoverRadius] del puntero, la curva pasa a [highlightColor] con alpha
 * `0.15 + intensidad * 0.55` y un glow suave; al salir o levantar el dedo se
 * limpia. La interacción no consume los eventos, así que el contenido sigue
 * siendo pulsable.
 *
 * El patrón es estático por defecto. Con [animate] = `true` las curvas respiran
 * muy lentamente; `ReEndTheme.reduceMotion` lo desactiva por completo (se pinta
 * la fase 0), igual que la regla global `prefers-reduced-motion`.
 *
 * ```kotlin
 * Box(Modifier.fillMaxWidth().height(240.dp).reEndTopographic())
 * ```
 *
 * @param color color base de las curvas; `Color.Unspecified` usa `foreground`
 *   al 18 % (`hsl(var(--foreground) / 0.18)`).
 * @param spacing paso de la rejilla de muestreo (web: 6 dp).
 * @param strokeWidth grosor de las curvas menores (web: 0.5 px).
 * @param seed semilla del campo (determinista).
 * @param bands número de niveles de elevación (web: 16).
 * @param centers parámetro heredado; se conserva por compatibilidad.
 * @param amplitude ganancia del ruido (0.35 es la amplitud original de la web).
 * @param animate animación de fase opcional (desactivada con reduce-motion).
 * @param animationDurationMillis duración de un ciclo completo de fase.
 * @param interactive activa el seguimiento de puntero/touch.
 * @param hoverRadius radio de proximidad para el resaltado (web: 120 px).
 * @param highlightColor color del resaltado; `Color.Unspecified` usa `primary`.
 * @param majorStrokeWidth grosor de las curvas índice (web: 1.2 px).
 */
@Composable
fun Modifier.reEndTopographic(
    color: Color = Color.Unspecified,
    spacing: Dp = ReEndDecorativeTokens.topographicSpacing,
    strokeWidth: Dp = ReEndDecorativeTokens.topographicStroke,
    seed: Int = 0,
    bands: Int = ReEndDecorativeTokens.topographicLevels,
    centers: Int = 3,
    amplitude: Float = 0.35f,
    animate: Boolean = false,
    animationDurationMillis: Int = 180_000,
    interactive: Boolean = true,
    hoverRadius: Dp = ReEndDecorativeTokens.topographicHoverRadius,
    highlightColor: Color = Color.Unspecified,
    majorStrokeWidth: Dp = ReEndDecorativeTokens.topographicMajorStroke,
): Modifier {
    val themeColors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val resolvedColor = when {
        color != Color.Unspecified -> color
        else -> themeColors.foreground.copy(alpha = ReEndDecorativeTokens.topographicAlpha)
    }
    val resolvedHighlight = when {
        highlightColor != Color.Unspecified -> highlightColor
        else -> themeColors.primary
    }
    val shouldAnimate = animate && !reduceMotion

    val phase = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "reEndTopographic")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = animationDurationMillis.coerceAtLeast(1),
                    easing = LinearEasing,
                ),
            ),
            label = "reEndTopographicPhase",
        )
        animated
    } else {
        0f
    }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    // La geometría solo se recalcula cuando cambia el tamaño o algún parámetro;
    // mover el puntero únicamente invalida la fase de dibujo.
    // La web genera el SVG en un viewBox fijo 600×300 y lo estira al contenedor
    // (`width: 100%`). Generar en el tamaño real cambiaría la frecuencia del ruido
    // y, por tanto, el dibujo. Mantenemos el mismo espacio lógico y escalamos.
    val contours = remember(canvasSize, spacing, seed, bands, centers, amplitude, phase) {
        reEndTopoContours(
            width = ReEndTopoLogicalWidth,
            height = ReEndTopoLogicalHeight,
            spacing = spacing.value,
            seed = seed,
            bands = bands,
            centers = centers,
            amplitude = amplitude,
            phase = phase,
        )
    }

    var pointerPosition by remember { mutableStateOf<Offset?>(null) }
    val interaction = if (interactive) {
        Modifier.pointerInput(interactive) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    when (event.type) {
                        PointerEventType.Exit,
                        PointerEventType.Release,
                        -> pointerPosition = null

                        else -> event.changes.firstOrNull()?.let { change ->
                            pointerPosition = change.position
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    return onSizeChanged { canvasSize = it }.drawBehind {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@drawBehind
        val scaleX = size.width / ReEndTopoLogicalWidth
        val scaleY = size.height / ReEndTopoLogicalHeight
        val logicalPointer = if (interactive) {
            pointerPosition?.let { Offset(it.x / scaleX, it.y / scaleY) }
        } else {
            null
        }
        // El radio y los grosores viven en el espacio lógico 600×300, como el SVG.
        val radius = if (hoverRadius == ReEndDecorativeTokens.topographicHoverRadius) {
            ReEndTopoLogicalHoverRadius
        } else {
            hoverRadius.value.coerceAtLeast(0.1f)
        }
        val minorStroke = if (strokeWidth == ReEndDecorativeTokens.topographicStroke) {
            ReEndTopoLogicalMinorStroke
        } else {
            strokeWidth.value.coerceAtLeast(0.1f)
        }
        val majorStroke = if (majorStrokeWidth == ReEndDecorativeTokens.topographicMajorStroke) {
            ReEndTopoLogicalMajorStroke
        } else {
            majorStrokeWidth.value.coerceAtLeast(0.1f)
        }

        scale(scaleX, scaleY, pivot = Offset.Zero) {
            contours.forEach { contour ->
                if (contour.points.size < 2) return@forEach
                val path = contour.toSmoothPath()
                val contourStroke = if (contour.major) majorStroke else minorStroke
                val distance = if (logicalPointer == null) {
                    Float.POSITIVE_INFINITY
                } else {
                    hypot(contour.center.x - logicalPointer.x, contour.center.y - logicalPointer.y)
                }
                val intensity = if (distance < radius) {
                    (1f - distance / radius).coerceIn(0f, 1f)
                } else {
                    0f
                }

                if (intensity > 0.3f) {
                    val glowWidth = contourStroke +
                        intensity * ReEndDecorativeTokens.topographicGlowBlur.value
                    drawPath(
                        path = path,
                        color = resolvedHighlight.copy(alpha = 0.2f * intensity),
                        style = Stroke(
                            width = glowWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                val strokeColor = if (intensity > 0f) {
                    resolvedHighlight.copy(
                        alpha = (ReEndDecorativeTokens.topographicHoverAlpha +
                            intensity * ReEndDecorativeTokens.topographicHoverAlphaRange).coerceIn(0f, 1f),
                    )
                } else {
                    resolvedColor
                }
                drawPath(
                    path = path,
                    color = strokeColor,
                    style = Stroke(
                        width = contourStroke,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }.then(interaction)
}

/**
 * Envoltorio de [reEndTopographic] para usar como fondo de una caja.
 *
 * El patrón se dibuja detrás del contenido. La interacción de proximidad no
 * consume los eventos, por lo que el contenido sigue recibiendo taps y gestos.
 *
 * @see Modifier.reEndTopographic
 */
@Composable
fun ReEndTopographicBackground(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    spacing: Dp = ReEndDecorativeTokens.topographicSpacing,
    strokeWidth: Dp = ReEndDecorativeTokens.topographicStroke,
    seed: Int = 0,
    bands: Int = ReEndDecorativeTokens.topographicLevels,
    centers: Int = 3,
    amplitude: Float = 0.35f,
    animate: Boolean = false,
    animationDurationMillis: Int = 180_000,
    interactive: Boolean = true,
    hoverRadius: Dp = ReEndDecorativeTokens.topographicHoverRadius,
    highlightColor: Color = Color.Unspecified,
    majorStrokeWidth: Dp = ReEndDecorativeTokens.topographicMajorStroke,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier = modifier.reEndTopographic(
            color = color,
            spacing = spacing,
            strokeWidth = strokeWidth,
            seed = seed,
            bands = bands,
            centers = centers,
            amplitude = amplitude,
            animate = animate,
            animationDurationMillis = animationDurationMillis,
            interactive = interactive,
            hoverRadius = hoverRadius,
            highlightColor = highlightColor,
            majorStrokeWidth = majorStrokeWidth,
        ),
        content = content,
    )
}

/**
 * Overlay opcional de labels de elevación y rombos de pico.
 *
 * No forma parte del fondo para que pueda colocarse por encima del contenido con
 * el orden que necesite la pantalla. Dibuja el texto centrado y un rombo de 4 dp
 * al 25 % de alpha 8 dp por debajo, igual que el demo web.
 *
 * ```kotlin
 * Box {
 *     ReEndTopographicBackground(Modifier.fillMaxSize())
 *     ReEndTopoMarkerOverlay(
 *         markers = listOf(
 *             ReEndTopoMarker(0.33f, 0.40f, "720m"),
 *             ReEndTopoMarker(0.67f, 0.67f, "580m"),
 *         ),
 *         modifier = Modifier.fillMaxSize(),
 *     )
 * }
 * ```
 *
 * @param markers posiciones normalizadas y labels opcionales.
 * @param markerColor color del rombo; `Color.Unspecified` usa `primary`.
 * @param labelColor color del texto; `Color.Unspecified` usa `mutedForeground`.
 */
@Composable
fun ReEndTopoMarkerOverlay(
    markers: List<ReEndTopoMarker>,
    modifier: Modifier = Modifier,
    markerColor: Color = Color.Unspecified,
    labelColor: Color = Color.Unspecified,
) {
    if (markers.isEmpty()) return
    val colors = ReEndTheme.colors
    val resolvedMarker = when {
        markerColor != Color.Unspecified -> markerColor
        else -> colors.primary
    }
    val resolvedLabel = when {
        labelColor != Color.Unspecified -> labelColor
        else -> colors.mutedForeground
    }
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = remember {
        TextStyle(fontFamily = JetBrainsMono, fontSize = 7.sp)
    }

    Canvas(modifier = modifier) {
        val diamondSize = 4.dp.toPx()
        val diamondOffset = 8.dp.toPx()
        markers.forEach { marker ->
            val x = marker.x * size.width
            val y = marker.y * size.height
            marker.label?.let { text ->
                val layout = textMeasurer.measure(
                    text = text,
                    style = labelStyle.copy(color = resolvedLabel.copy(alpha = 0.55f)),
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        x = x - layout.size.width / 2f,
                        y = y - layout.size.height / 2f,
                    ),
                )
            }
            rotate(degrees = 45f, pivot = Offset(x, y + diamondOffset)) {
                drawRect(
                    color = resolvedMarker.copy(alpha = 0.25f),
                    topLeft = Offset(
                        x = x - diamondSize / 2f,
                        y = y + diamondOffset - diamondSize / 2f,
                    ),
                    size = Size(diamondSize, diamondSize),
                )
            }
        }
    }
}

/**
 * Glow radial superior (`.bg-radial-glow` / `--bg-glow-primary`).
 *
 * Reproduce `radial-gradient(ellipse 80% 50% at 50% 0%, hsl(var(--primary) / 0.12),
 * transparent 70%)` con `background-size: 100% 600px`: una elipse centrada en el
 * borde superior, con radio horizontal del 40 % del ancho y vertical del 25 % del
 * alto configurado. No captura eventos porque se dibuja con `drawBehind`.
 *
 * ```kotlin
 * Box(Modifier.reEndRadialGlow(height = 600.dp))
 * ```
 *
 * @param color color del glow; `Color.Unspecified` usa `ReEndTheme.colors.primary`.
 * @param alpha opacidad máxima (token: 0.12).
 * @param height alto del degradado (token: 600 dp), limitado al alto real.
 * @param horizontalRadiusFraction radio horizontal relativo al ancho.
 * @param verticalRadiusFraction radio vertical relativo al alto del degradado.
 */
@Composable
fun Modifier.reEndRadialGlow(
    color: Color = Color.Unspecified,
    alpha: Float = ReEndDecorativeTokens.radialGlowAlpha,
    height: Dp = ReEndDecorativeTokens.radialGlowHeight,
    horizontalRadiusFraction: Float = ReEndDecorativeTokens.radialGlowHorizontalRadius,
    verticalRadiusFraction: Float = ReEndDecorativeTokens.radialGlowVerticalRadius,
): Modifier {
    val resolvedColor = if (color == Color.Unspecified) ReEndTheme.colors.primary else color
    return drawBehind {
        drawReEndRadialGlow(
            color = resolvedColor,
            alpha = alpha,
            glowHeight = height.toPx(),
            horizontalRadiusFraction = horizontalRadiusFraction,
            verticalRadiusFraction = verticalRadiusFraction,
        )
    }
}

private fun DrawScope.drawReEndRadialGlow(
    color: Color,
    alpha: Float,
    glowHeight: Float,
    horizontalRadiusFraction: Float,
    verticalRadiusFraction: Float,
) {
    if (size.width <= 0f || size.height <= 0f) return
    val topHeight = glowHeight.coerceIn(1f, size.height)
    val radiusX = size.width * horizontalRadiusFraction.coerceIn(0.01f, 1f)
    val radiusY = topHeight * verticalRadiusFraction.coerceIn(0.01f, 1f)
    if (radiusX <= 0f || radiusY <= 0f) return

    val centerX = size.width / 2f
    val colorCenter = color.copy(alpha = alpha.coerceIn(0f, 1f))
    val brush = Brush.radialGradient(
        colors = listOf(colorCenter, colorCenter.copy(alpha = 0f)),
        center = Offset(centerX, 0f),
        radius = radiusX,
    )
    // Escala vertical para convertir el degradado circular en la elipse CSS.
    scale(scaleX = 1f, scaleY = radiusY / radiusX, pivot = Offset(centerX, 0f)) {
        drawCircle(
            brush = brush,
            radius = radiusX,
            center = Offset(centerX, 0f),
        )
    }
}

/**
 * Rayas diagonales (`.bg-diagonal-lines` / `--bg-diagonal`).
 *
 * Dibuja líneas paralelas cada [spacing] px con [strokeWidth] de grosor y el ángulo
 * de [angleDegrees]. El color por defecto es `foreground` al 2 % en dark y al 1.5 %
 * en light, como los valores de `--bg-diagonal`.
 *
 * ```kotlin
 * Box(Modifier.reEndDiagonalLines(color = ReEndTheme.colors.foreground.copy(alpha = 0.02f)))
 * ```
 *
 * @param color color de las rayas.
 * @param spacing separación perpendicular entre rayas (token: 8 dp).
 * @param strokeWidth grosor de la raya (token: 1 dp).
 * @param angleDegrees dirección de las rayas (token: -45°).
 */
fun Modifier.reEndDiagonalLines(
    color: Color,
    spacing: Dp = ReEndDecorativeTokens.diagonalSpacing,
    strokeWidth: Dp = ReEndDecorativeTokens.diagonalStroke,
    angleDegrees: Float = ReEndDecorativeTokens.diagonalAngleDegrees,
): Modifier = drawBehind {
    val segments = reEndDiagonalLineSegments(
        width = size.width,
        height = size.height,
        spacing = spacing.toPx().coerceAtLeast(1f),
        angleDegrees = angleDegrees,
    )
    val stroke = strokeWidth.toPx().coerceAtLeast(0.5f)
    segments.forEach { segment ->
        drawLine(
            color = color,
            start = Offset(segment.start.x, segment.start.y),
            end = Offset(segment.end.x, segment.end.y),
            strokeWidth = stroke,
        )
    }
}

/**
 * Corner brackets de Endfield (`--bracket-*`).
 *
 * Por defecto dibuja las dos esquinas de `.corner-brackets` (superior-izquierda e
 * inferior-derecha). Con [corners] se pueden activar las cuatro, como los paneles
 * HUD manuales de la web. [inset] reproduce el `-1px` de la utilidad original.
 *
 * Es un modificador **no composable**: el color debe resolverse fuera, lo que
 * permite reutilizarlo en `DrawScope` y testear la geometría por separado.
 *
 * ```kotlin
 * Box(
 *   Modifier
 *     .reEndCornerBrackets(ReEndTheme.colors.primary.copy(alpha = 0.4f))
 *     .border(1.dp, ReEndTheme.colors.border)
 * )
 * ```
 *
 * @param color color de los brackets.
 * @param size longitud de cada brazo (token: 24 dp).
 * @param strokeWidth grosor (token: 2 dp).
 * @param corners esquinas a dibujar.
 * @param inset desplazamiento hacia fuera; `1.dp` replica `Card`.
 */
fun Modifier.reEndCornerBrackets(
    color: Color,
    size: Dp = ReEndDecorativeTokens.bracketSize,
    strokeWidth: Dp = ReEndDecorativeTokens.bracketWidth,
    corners: Set<ReEndCorner> = setOf(ReEndCorner.TopLeft, ReEndCorner.BottomRight),
    inset: Dp = 1.dp,
): Modifier = drawBehind {
    if (color.alpha <= 0f) return@drawBehind
    val segments = reEndCornerBracketSegments(
        width = this.size.width,
        height = this.size.height,
        length = size.toPx(),
        inset = inset.toPx(),
        corners = corners,
    )
    val stroke = strokeWidth.toPx().coerceAtLeast(0.5f)
    segments.forEach { segment ->
        drawLine(
            color = color,
            start = Offset(segment.start.x, segment.start.y),
            end = Offset(segment.end.x, segment.end.y),
            strokeWidth = stroke,
        )
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Utilidades internas expuestas para tests de geometría
 * ────────────────────────────────────────────────────────────────────────── */

/** Distancia perpendicular entre dos segmentos paralelos (útil en tests). */
internal fun reEndSegmentDistance(first: ReEndLineSegment, second: ReEndLineSegment): Float {
    val dx = first.end.x - first.start.x
    val dy = first.end.y - first.start.y
    val length = sqrt(dx * dx + dy * dy)
    if (length <= 1e-6f) return 0f
    val nx = -dy / length
    val ny = dx / length
    val projected = (second.start.x - first.start.x) * nx + (second.start.y - first.start.y) * ny
    return abs(projected)
}

/** Longitud euclídea del segmento (útil en tests y depuración). */
internal fun reEndSegmentLength(segment: ReEndLineSegment): Float = hypot(
    segment.end.x - segment.start.x,
    segment.end.y - segment.start.y,
)

/**
 * field-bloom: 线纹 (hatch) — rayas diagonales "/" de 1.5 dp con periodo 6.5 dp medido
 * perpendicular a la raya (paso horizontal 9.2 dp). Se usa en estado vacío, bandas de
 * título, sombra dura de marcos y trabajo en curso; tinta al 22 % por defecto.
 */
fun Modifier.reEndHatch(
    color: Color,
    alpha: Float = 0.22f,
): Modifier = reEndDiagonalLines(
    color = color.copy(alpha = alpha),
    spacing = 9.2.dp,
    strokeWidth = 1.5.dp,
    angleDegrees = -45f,
)
