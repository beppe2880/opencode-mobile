package com.selios.reend.foundation.theme

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Velocidad base de deriva de [ReEndParticleField]. */
enum class ReEndParticleSpeed(val durationMillis: Int) {
    /**
     * 4.5 s de base (demo web: duraciones 2.5/3.5/4.5 s según `i % 3`).
     * Es el valor por defecto y reproduce exactamente la demo.
     */
    Slow(ReEndMotionSpecs.particleSlowMillis),

    /** Escala las duraciones de la demo a una base de 3.5 s. */
    Medium(ReEndMotionSpecs.particleMediumMillis),

    /** Escala las duraciones de la demo a una base de 2.5 s. */
    Fast(ReEndMotionSpecs.particleFastMillis),
}

/** Variante visual del campo de partículas. */
enum class ReEndParticleVariant {
    /** Paridad exacta con la demo web: deriva de ±2/±3 dp y líneas estáticas. */
    Classic,

    /** Órbitas amplias, líneas recalculadas por frame, pulso y glow opcional. */
    Dynamic,
}

// ── Geometría lógica de la demo web (viewBox 320×128) ───────────────────────
/** Ancho lógico del `viewBox` de la web: las líneas se calculan aquí. */
internal const val ReEndParticleLogicalWidth: Float = 320f

/** Alto lógico del `viewBox` de la web: las líneas se calculan aquí. */
internal const val ReEndParticleLogicalHeight: Float = 128f

/** Umbral de conexión en unidades lógicas (`CONNECTION_THRESHOLD = 100`). */
internal const val ReEndParticleConnectionThreshold: Float = 100f

/** Grosor lógico de las líneas (`stroke-width="0.5"`). */
internal const val ReEndParticleLineStrokeWidth: Float = 0.5f

/** Lado del cuadrado que `clip-path` convierte en diamante (`w-1 h-1`). */
internal const val ReEndParticleDiamondSizeDp: Float = 4f

/** Retardo de la partícula `i`: `i * 300 ms` (`animationDelay`). */
internal const val ReEndParticleDelayStepMillis: Long = 300L

/** Desplazamientos del keyframe `particleDrift`: (2, -3) → (-2, 2). */
internal const val ReEndParticleDriftAmplitudeX: Float = 2f
internal const val ReEndParticleDriftAmplitudeY: Float = 3f

private const val PARTICLE_KEYFRAME_ONE_THIRD = 0.33f
private const val PARTICLE_KEYFRAME_TWO_THIRDS = 0.66f
private const val PARTICLE_KEYFRAME_LAST_SEGMENT = 1f - PARTICLE_KEYFRAME_TWO_THIRDS

/**
 * Posición determinista de la partícula [index] en coordenadas relativas
 * (`0..1`). Reproduce la demo web: `x = 10 + (i*7)%80 %`,
 * `y = 15 + (i*13)%70 %`.
 */
internal fun reEndParticleSeed(index: Int): Offset = Offset(
    x = 0.10f + ((index * 7) % 80) / 100f,
    y = 0.15f + ((index * 13) % 70) / 100f,
)

/** Semillas deterministas para [count] partículas. */
internal fun reEndParticleSeeds(count: Int): List<Offset> =
    List(count.coerceAtLeast(0)) { reEndParticleSeed(it) }

/** Línea de conexión en coordenadas lógicas (320×128), como el SVG web. */
internal data class ReEndParticleLine(val start: Offset, val end: Offset)

/**
 * Pares de partículas conectados, calculados **en el espacio lógico 320×128**
 * y con el umbral de 100 unidades de la web. Los extremos se escalan después
 * al Canvas (equivalente a `preserveAspectRatio="none"`).
 */
internal fun reEndParticleLines(seeds: List<Offset>): List<ReEndParticleLine> {
    val points = seeds.map { seed ->
        Offset(
            x = seed.x * ReEndParticleLogicalWidth,
            y = seed.y * ReEndParticleLogicalHeight,
        )
    }
    return buildList {
        for (i in points.indices) {
            for (j in i + 1 until points.size) {
                if ((points[i] - points[j]).getDistance() < ReEndParticleConnectionThreshold) {
                    add(ReEndParticleLine(points[i], points[j]))
                }
            }
        }
    }
}

/** Opacidad de la partícula [index]: 0.30 / 0.45 / 0.60 con los valores web. */
internal fun reEndParticleAlpha(
    index: Int,
    minAlpha: Float = 0.30f,
    maxAlpha: Float = 0.60f,
): Float {
    val step = (index % 3) / 2f
    return (minAlpha + (maxAlpha - minAlpha) * step).coerceIn(0f, 1f)
}

/**
 * Duración de la partícula [index] (`2.5 + (i % 3)` s en la web).
 *
 * [baseDurationMillis] es la duración de [ReEndParticleSpeed]; con
 * [ReEndParticleSpeed.Slow] (4.5 s) las duraciones son exactamente
 * 2.5/3.5/4.5 s. Las demás velocidades escalan las tres proporcionalmente.
 */
internal fun reEndParticleDurationMillis(
    index: Int,
    baseDurationMillis: Int = ReEndMotionSpecs.particleSlowMillis,
): Int {
    val webDuration = 2500L + (index % 3) * 1000L
    return (webDuration * baseDurationMillis / ReEndMotionSpecs.particleSlowMillis).toInt()
}

/** Retardo de la partícula [index] (`i * 300 ms`). */
internal fun reEndParticleDelayMillis(index: Int): Long =
    index.coerceAtLeast(0) * ReEndParticleDelayStepMillis

/**
 * Fase `0..1` de la partícula [index] para un tiempo global [elapsedMillis].
 *
 * En CSS, `animation-delay` retiene la partícula en su estado inicial hasta
 * que termina el retardo; después avanza con su propia duración.
 */
internal fun reEndParticlePhase(
    elapsedMillis: Long,
    index: Int,
    durationMillis: Int,
): Float {
    if (durationMillis <= 0) return 0f
    val localMillis = elapsedMillis - reEndParticleDelayMillis(index)
    if (localMillis <= 0L) return 0f
    return (localMillis % durationMillis) / durationMillis.toFloat()
}

/** Deriva normalizada de `particleDrift` (x e y), con easing `ease-in-out`. */
internal data class ReEndParticleDrift(val x: Float, val y: Float)

/**
 * Desplazamiento normalizado de `@keyframes particleDrift`:
 *
 * ```
 * 0%   translate(0, 0)
 * 33%  translate(2, -3)
 * 66%  translate(-2, 2)
 * 100% translate(0, 0)
 * ```
 *
 * Devuelve valores en `[-1, 1]` (x) y `[-1, 2/3]` (y); se multiplican
 * por ±2 dp / ±3 dp al dibujar. Cada tramo usa `ease-in-out`, igual que
 * `.animate-particle-drift`.
 */
internal fun reEndParticleDriftOffset(phase: Float): ReEndParticleDrift {
    val f = ((phase % 1f) + 1f) % 1f
    return when {
        f < PARTICLE_KEYFRAME_ONE_THIRD -> {
            val t = ReEndEasing.inOut.transform(f / PARTICLE_KEYFRAME_ONE_THIRD)
            ReEndParticleDrift(x = t, y = -t)
        }
        f < PARTICLE_KEYFRAME_TWO_THIRDS -> {
            val t = ReEndEasing.inOut.transform(
                (f - PARTICLE_KEYFRAME_ONE_THIRD) / PARTICLE_KEYFRAME_ONE_THIRD,
            )
            ReEndParticleDrift(
                x = 1f - 2f * t,
                y = -1f + (5f / 3f) * t,
            )
        }
        else -> {
            val t = ReEndEasing.inOut.transform(
                (f - PARTICLE_KEYFRAME_TWO_THIRDS) / PARTICLE_KEYFRAME_LAST_SEGMENT,
            )
            ReEndParticleDrift(
                x = -1f + t,
                y = (2f / 3f) - (2f / 3f) * t,
            )
        }
    }
}

/**
 * Deriva vertical normalizada de `particleDrift`
 * (`0 → 0`, `33% → -1`, `66% → 2/3`, `100% → 0`).
 */
internal fun reEndParticleDrift(phase: Float): Float = reEndParticleDriftOffset(phase).y

/** Deriva horizontal normalizada de `particleDrift` (`0 → 1 → -1 → 0`). */
internal fun reEndParticleDriftX(phase: Float): Float = reEndParticleDriftOffset(phase).x

/**
 * Posición relativa de una partícula en modo [ReEndParticleVariant.Dynamic].
 *
 * Combina dos armónicos para evitar un patrón circular obvio. La amplitud
 * depende del índice y del tamaño del campo, y se mantiene dentro de
 * `0.03..0.97` para no salir del Canvas.
 */
internal fun reEndDynamicParticlePosition(
    index: Int,
    seed: Offset,
    elapsedMillis: Long,
    durationMillis: Int,
): Offset {
    if (durationMillis <= 0) return seed
    val t = elapsedMillis.toFloat() / durationMillis * 2f * PI.toFloat()
    val phase = index * 0.91f
    val amplitudeX = 0.055f + (index % 4) * 0.012f
    val amplitudeY = 0.075f + (index % 3) * 0.015f
    val x = seed.x + sin(t + phase) * amplitudeX
    val y = seed.y + cos(t * 1.3f + phase * 0.7f) * amplitudeY
    return Offset(
        x = x.coerceIn(0.03f, 0.97f),
        y = y.coerceIn(0.03f, 0.97f),
    )
}

/** Escala pulsante del diamante en modo Dynamic (0.85..1.20). */
internal fun reEndParticlePulse(index: Int, elapsedMillis: Long, durationMillis: Int): Float {
    if (durationMillis <= 0) return 1f
    val t = elapsedMillis.toFloat() / durationMillis * 2f * PI.toFloat()
    return 0.85f + 0.35f * (0.5f + 0.5f * sin(t * 1.7f + index * 1.3f))
}

/**
 * Alpha de una conexión dinámica: se desvanece linealmente con la distancia y
 * nunca supera el alpha base. Devuelve 0 fuera del umbral.
 */
internal fun reEndParticleConnectionAlpha(
    distancePx: Float,
    thresholdPx: Float,
    baseAlpha: Float,
): Float {
    if (thresholdPx <= 0f || distancePx >= thresholdPx) return 0f
    val proximity = 1f - (distancePx / thresholdPx).coerceIn(0f, 1f)
    return (baseAlpha * proximity * 0.85f).coerceIn(0f, 1f)
}

/**
 * Campo de partículas ambientales dibujado en Canvas (diamantes de 4 dp con
 * líneas de conexión). Es la versión nativa de `ParticleField` /
 * `.animate-particle-drift` de la demo web.
 *
 * Fidelidad con la web:
 * - 12 partículas deterministas (`x = 10 + (i*7)%80 %`,
 *   `y = 15 + (i*13)%70 %`).
 * - Las conexiones se calculan en el espacio lógico **320×128** con umbral
 *   **100** y se escalan al Canvas (equivale a `viewBox` +
 *   `preserveAspectRatio="none"`).
 * - Líneas `foreground` al 12 % de opacidad y 0.5 de grosor lógico.
 * - Diamantes de 4×4 dp con opacidades 0.30/0.45/0.60, retardo `i*300 ms` y
 *   duración 2.5/3.5/4.5 s según `i % 3` (escaladas por [speed]).
 * - Deriva por partícula: cada una avanza con su propia fase; el estado
 *   inicial se mantiene hasta que termina su retardo.
 *
 * Reglas del sistema:
 * - Solo para hero/ambient, nunca en secciones de contenido.
 * - 12 partículas por defecto, máximo recomendado 20 desktop / 8 móvil.
 * - Deriva sutil (hasta ±2 dp en x y ±3 dp en y) y opacidad baja (0.3–0.6).
 * - Con `reduceMotion` se dibuja el estado estático y **no** se inicia el loop.
 *
 * @param count número de partículas.
 * @param color color de los diamantes (por defecto `primary`).
 * @param lineColor color de las líneas de conexión (por defecto `foreground` al 12 %).
 * @param speed duración base de la deriva; [ReEndParticleSpeed.Slow] reproduce
 *   exactamente las duraciones de la web.
 * @param minAlpha opacidad mínima de un diamante.
 * @param maxAlpha opacidad máxima de un diamante.
 * @param reduceMotion desactiva la animación y deja el campo estático.
 */
@Composable
fun ReEndParticleField(
    modifier: Modifier = Modifier,
    count: Int = 12,
    color: Color = ReEndTheme.colors.primary,
    lineColor: Color = ReEndTheme.colors.foreground.copy(alpha = 0.12f),
    speed: ReEndParticleSpeed = ReEndParticleSpeed.Slow,
    minAlpha: Float = 0.30f,
    maxAlpha: Float = 0.60f,
    variant: ReEndParticleVariant = ReEndParticleVariant.Classic,
    connectionDistance: Dp = 100.dp,
    glow: Boolean = false,
    reduceMotion: Boolean = ReEndTheme.reduceMotion,
) {
    val seeds = remember(count) { reEndParticleSeeds(count) }
    if (reduceMotion) {
        Canvas(modifier) {
            drawReEndParticles(
                seeds = seeds,
                elapsedMillis = 0L,
                speed = speed,
                color = color,
                lineColor = lineColor,
                minAlpha = minAlpha,
                maxAlpha = maxAlpha,
                variant = variant,
                connectionDistance = connectionDistance,
                glow = glow,
                animated = false,
            )
        }
    } else {
        // Un único reloj global; cada partícula deriva de él con su delay y
        // duración, igual que el `animation-delay` + `--particle-dur` web.
        val elapsedMillis = remember { mutableLongStateOf(0L) }
        LaunchedEffect(speed) {
            var startMillis = -1L
            while (true) {
                withInfiniteAnimationFrameMillis { frameMillis ->
                    if (startMillis < 0L) startMillis = frameMillis
                    elapsedMillis.longValue = frameMillis - startMillis
                }
            }
        }
        Canvas(modifier) {
            drawReEndParticles(
                seeds = seeds,
                elapsedMillis = elapsedMillis.longValue,
                speed = speed,
                color = color,
                lineColor = lineColor,
                minAlpha = minAlpha,
                maxAlpha = maxAlpha,
                variant = variant,
                connectionDistance = connectionDistance,
                glow = glow,
                animated = true,
            )
        }
    }
}

private fun DrawScope.drawReEndParticles(
    seeds: List<Offset>,
    elapsedMillis: Long,
    speed: ReEndParticleSpeed,
    color: Color,
    lineColor: Color,
    minAlpha: Float,
    maxAlpha: Float,
    variant: ReEndParticleVariant,
    connectionDistance: Dp,
    glow: Boolean,
    animated: Boolean,
) {
    if (seeds.isEmpty() || size.width <= 0f || size.height <= 0f) return

    if (variant == ReEndParticleVariant.Dynamic) {
        drawReEndDynamicParticles(
            seeds = seeds,
            elapsedMillis = elapsedMillis,
            durationMillis = speed.durationMillis,
            color = color,
            lineColor = lineColor,
            minAlpha = minAlpha,
            maxAlpha = maxAlpha,
            connectionDistancePx = connectionDistance.toPx(),
            glow = glow,
            animated = animated,
        )
        return
    }

    // Las líneas viven en 320×128 lógicos y se estiran al Canvas completo
    // (preserveAspectRatio="none"), incluido el grosor del trazo.
    val lines = reEndParticleLines(seeds)
    if (lines.isNotEmpty()) {
        scale(
            scaleX = size.width / ReEndParticleLogicalWidth,
            scaleY = size.height / ReEndParticleLogicalHeight,
            pivot = Offset.Zero,
        ) {
            lines.forEach { line ->
                drawLine(
                    color = lineColor,
                    start = line.start,
                    end = line.end,
                    strokeWidth = ReEndParticleLineStrokeWidth,
                )
            }
        }
    }

    // Los diamantes son DOM en la web (4 px reales, no unidades del viewBox).
    val side = ReEndParticleDiamondSizeDp.dp.toPx()
    val half = side / 2f
    val amplitudeX = ReEndParticleDriftAmplitudeX.dp.toPx()
    val amplitudeY = ReEndParticleDriftAmplitudeY.dp.toPx()

    seeds.forEachIndexed { index, seed ->
        val drift = if (animated) {
            val phase = reEndParticlePhase(
                elapsedMillis = elapsedMillis,
                index = index,
                durationMillis = reEndParticleDurationMillis(index, speed.durationMillis),
            )
            reEndParticleDriftOffset(phase)
        } else {
            ReEndParticleDrift(0f, 0f)
        }

        // `left`/`top` en % son la esquina del contenedor de 4×4; el clip-path
        // dibuja el diamante dentro de esa caja.
        val centerX = seed.x * size.width + half + drift.x * amplitudeX
        val centerY = seed.y * size.height + half + drift.y * amplitudeY

        val diamond = Path().apply {
            moveTo(centerX, centerY - half)
            lineTo(centerX + half, centerY)
            lineTo(centerX, centerY + half)
            lineTo(centerX - half, centerY)
            close()
        }
        drawPath(
            path = diamond,
            color = color.copy(alpha = reEndParticleAlpha(index, minAlpha, maxAlpha)),
        )
    }
}

private fun DrawScope.drawReEndDynamicParticles(
    seeds: List<Offset>,
    elapsedMillis: Long,
    durationMillis: Int,
    color: Color,
    lineColor: Color,
    minAlpha: Float,
    maxAlpha: Float,
    connectionDistancePx: Float,
    glow: Boolean,
    animated: Boolean,
) {
    val positions = seeds.mapIndexed { index, seed ->
        if (animated) {
            reEndDynamicParticlePosition(index, seed, elapsedMillis, durationMillis)
        } else {
            seed
        }
    }
    val points = positions.map { Offset(it.x * size.width, it.y * size.height) }

    for (i in points.indices) {
        for (j in i + 1 until points.size) {
            val distance = (points[i] - points[j]).getDistance()
            val alpha = reEndParticleConnectionAlpha(distance, connectionDistancePx, lineColor.alpha)
            if (alpha > 0f) {
                drawLine(
                    color = lineColor.copy(alpha = alpha),
                    start = points[i],
                    end = points[j],
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
    }

    val baseHalf = ReEndParticleDiamondSizeDp.dp.toPx() / 2f
    points.forEachIndexed { index, center ->
        val pulse = if (animated) {
            reEndParticlePulse(index, elapsedMillis, durationMillis)
        } else {
            1f
        }
        val half = baseHalf * pulse
        val particleColor = color.copy(alpha = reEndParticleAlpha(index, minAlpha, maxAlpha))
        if (glow) {
            drawPath(
                path = reEndDiamondPath(center, half * 2.4f),
                color = color.copy(alpha = 0.08f),
            )
        }
        drawPath(path = reEndDiamondPath(center, half), color = particleColor)
    }
}

private fun reEndDiamondPath(center: Offset, half: Float): Path = Path().apply {
    moveTo(center.x, center.y - half)
    lineTo(center.x + half, center.y)
    lineTo(center.x, center.y + half)
    lineTo(center.x - half, center.y)
    close()
}
