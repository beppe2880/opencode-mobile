package com.selios.reend.foundation.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Defaults de `useStagger` (`ai/09-animation.md` §7.1 y §7.4).
 *
 * La entrada por defecto es `fadeInUp` (400 ms, 16 dp, `--ease-default`) y el
 * escalonado entre hermanos es de 100 ms. La demo web usa 150 ms, pero ese
 * valor es específico de la sección: la API pública mantiene 100 ms.
 */
object ReEndStaggerDefaults {
    /** Incremento de retardo entre ítems consecutivos, en milisegundos. */
    const val stepMillis: Int = 100

    /** Duración de `fadeInUp` (catálogo: `ReEndKeyframe.FadeInUp`). */
    val durationMillis: Int = ReEndKeyframe.FadeInUp.durationMillis

    /** Desplazamiento vertical de `fadeInUp` (16 dp, no los 40 dp de Framer Motion). */
    val offsetY: Dp = ReEndMotionSpecs.fadeInUpOffsetY

    /** Curva de `fadeInUp`. */
    val easing = ReEndKeyframe.FadeInUp.easing
}

/**
 * Retardo de entrada de un ítem escalonado, en milisegundos.
 *
 * Es el equivalente puro de `useStagger(count, delay)[index]`:
 * `reEndStaggerDelay(0) = 0`, `reEndStaggerDelay(1) = 100`, …
 *
 * Los índices y pasos negativos se normalizan a `0` para que un dato
 * incorrecto nunca produzca un `delay` negativo o un desbordamiento.
 *
 * ```kotlin
 * items.forEachIndexed { index, item ->
 *     ReEndStagger(index = index) { ItemRow(item) }
 * }
 * ```
 *
 * @param index índice 0-based del ítem dentro de la secuencia.
 * @param stepMillis incremento por ítem; por defecto 100 ms.
 */
fun reEndStaggerDelay(
    index: Int,
    stepMillis: Int = ReEndStaggerDefaults.stepMillis,
): Int {
    val safeIndex = index.coerceAtLeast(0)
    val safeStep = stepMillis.coerceAtLeast(0)
    return safeIndex * safeStep
}

/**
 * Especificación resuelta de una entrada escalonada.
 *
 * @property delayMillis retardo antes de iniciar la animación.
 * @property durationMillis duración del fade/translate.
 * @property offsetY desplazamiento vertical inicial; `0.dp` con reduced motion.
 * @property easing curva usada por la animación.
 */
@Immutable
data class ReEndStaggerSpec(
    val delayMillis: Int,
    val durationMillis: Int,
    val offsetY: Dp,
    val easing: Easing,
)

/**
 * Resuelve la spec de entrada para [index].
 *
 * Con `reduceMotion = true` devuelve una spec instantánea: sin retardo, sin
 * duración y sin desplazamiento. El contenido queda visible de inmediato, tal
 * como exige `prefers-reduced-motion` en la web.
 *
 * Función pura (no lee composición) para poder testearla en JVM.
 */
fun reEndStaggerSpec(
    index: Int,
    stepMillis: Int = ReEndStaggerDefaults.stepMillis,
    durationMillis: Int = ReEndStaggerDefaults.durationMillis,
    offsetY: Dp = ReEndStaggerDefaults.offsetY,
    easing: Easing = ReEndStaggerDefaults.easing,
    reduceMotion: Boolean = false,
): ReEndStaggerSpec = if (reduceMotion) {
    ReEndStaggerSpec(
        delayMillis = 0,
        durationMillis = 0,
        offsetY = 0.dp,
        easing = easing,
    )
} else {
    ReEndStaggerSpec(
        delayMillis = reEndStaggerDelay(index, stepMillis),
        durationMillis = durationMillis.coerceAtLeast(0),
        offsetY = offsetY,
        easing = easing,
    )
}

/**
 * Entrada escalonada para listas y grids (`useStagger` + `fadeInUp`).
 *
 * Aplica opacidad `0 → 1` y `translateY(offsetY → 0)` con el retardo
 * [reEndStaggerDelay]. El contenido permanece invisible durante el retardo,
 * igual que `animation-fill-mode: both` en la web.
 *
 * Con [ReEndTheme.reduceMotion] el contenido se muestra en su estado final sin
 * retardo. El componente no conoce el `count` total: cada ítem recibe su
 * índice, de modo que funciona igual en `Column` que en `LazyColumn`.
 *
 * ```kotlin
 * Column {
 *     features.forEachIndexed { index, feature ->
 *         ReEndStagger(index = index) { FeatureCard(feature) }
 *     }
 * }
 * ```
 *
 * @param index índice 0-based del ítem.
 * @param modifier modifier del contenedor animado.
 * @param stepMillis retardo incremental por índice (100 ms por defecto).
 * @param durationMillis duración del fade; por defecto la de `fadeInUp`.
 * @param offsetY desplazamiento vertical inicial (16 dp por defecto).
 * @param reduceMotion desactiva retardo y movimiento.
 * @param content contenido del ítem.
 */
@Composable
fun ReEndStagger(
    index: Int,
    modifier: Modifier = Modifier,
    stepMillis: Int = ReEndStaggerDefaults.stepMillis,
    durationMillis: Int = ReEndStaggerDefaults.durationMillis,
    offsetY: Dp = ReEndStaggerDefaults.offsetY,
    reduceMotion: Boolean = ReEndTheme.reduceMotion,
    content: @Composable () -> Unit,
) {
    val spec = reEndStaggerSpec(
        index = index,
        stepMillis = stepMillis,
        durationMillis = durationMillis,
        offsetY = offsetY,
        reduceMotion = reduceMotion,
    )
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(index, stepMillis, durationMillis, offsetY, reduceMotion) {
        if (reduceMotion || spec.durationMillis <= 0) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            if (spec.delayMillis > 0) delay(spec.delayMillis.toLong())
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = spec.durationMillis,
                    easing = spec.easing,
                ),
            )
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress.value
            translationY = offsetY.toPx() * (1f - progress.value)
        },
    ) {
        content()
    }
}
