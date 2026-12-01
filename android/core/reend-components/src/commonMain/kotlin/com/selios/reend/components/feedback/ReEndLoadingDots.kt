package com.selios.reend.components.feedback

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Tamaño de cada dot del indicador (`sm` 3 dp, `md` 4 dp, `lg` 6 dp). */
enum class ReEndLoadingDotsSize { Sm, Md, Lg }

internal fun reEndLoadingDotSize(size: ReEndLoadingDotsSize): Dp = when (size) {
    ReEndLoadingDotsSize.Sm -> 3.dp
    ReEndLoadingDotsSize.Md -> 4.dp
    ReEndLoadingDotsSize.Lg -> 6.dp
}

/**
 * Delays escalonados de la fila de dots: `0, step, 2·step…`.
 *
 * El valor normativo del catálogo es 150 ms; la referencia web de la sección
 * usa 200 ms (`0/200/400`) y se conserva ese valor por defecto.
 */
internal fun reEndLoadingDotsDelays(
    count: Int,
    stepMillis: Int = 200,
): List<Int> = ReEndMotionSpecs.loadingDotDelays(count, stepMillis)

/**
 * Indicador de carga de tres puntos diamante — portado del bloque “Dots” de
 * `ai/05-feedback.md` §7.
 *
 * Cada dot es un cuadrado de 4 dp rotado 45°; la opacidad va de 0.2 a 1 y
 * vuelve a 0.2 en 1.4 s con delays escalonados. Con
 * [ReEndTheme.reduceMotion] el loop se detiene y los dots quedan en opacidad
 * fija (0.6), sin animación.
 *
 * A11y: el contenedor se fusiona como un único nodo con
 * `contentDescription` (“Loading” por defecto) y `liveRegion = Polite`; los
 * dots individuales son decorativos.
 *
 * @param size tamaño de cada dot.
 * @param count número de dots (se acota a 1..5).
 * @param color color de los dots; por defecto `primary`.
 * @param contentDescription etiqueta accesible del indicador.
 */
@Composable
fun ReEndLoadingDots(
    modifier: Modifier = Modifier,
    size: ReEndLoadingDotsSize = ReEndLoadingDotsSize.Md,
    count: Int = 3,
    color: Color = Color.Unspecified,
    contentDescription: String = "Loading",
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val resolvedColor = if (color == Color.Unspecified) colors.primary else color
    val dotSize = reEndLoadingDotSize(size)
    val dots = count.coerceIn(1, 5)
    val delays = reEndLoadingDotsDelays(dots)

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            this.contentDescription = contentDescription
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s1),
    ) {
        repeat(dots) { index ->
            LoadingDot(
                index = index,
                size = dotSize,
                color = resolvedColor,
                delayMillis = delays[index],
                reduceMotion = reduceMotion,
            )
        }
    }
}

@Composable
private fun LoadingDot(
    index: Int,
    size: Dp,
    color: Color,
    delayMillis: Int,
    reduceMotion: Boolean,
) {
    // Con reduce-motion no se crea el bucle; el dot queda visible sin animación.
    val alpha = if (reduceMotion) {
        0.6f
    } else {
        val transition = rememberInfiniteTransition(label = "reend-loading-dot-$index")
        val value by transition.animateFloat(
            initialValue = 0.2f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = ReEndKeyframe.LoadingDot.durationMillis
                    // CSS: 0 %, 80 %, 100 % → 0.2 ; 40 % → 1.
                    val peak = (ReEndKeyframe.LoadingDot.durationMillis * 0.4f).toInt()
                    val rest = (ReEndKeyframe.LoadingDot.durationMillis * 0.8f).toInt()
                    0.2f at 0 using ReEndKeyframe.LoadingDot.easing
                    1f at peak using ReEndKeyframe.LoadingDot.easing
                    0.2f at rest using ReEndKeyframe.LoadingDot.easing
                    0.2f at ReEndKeyframe.LoadingDot.durationMillis using ReEndKeyframe.LoadingDot.easing
                },
                repeatMode = RepeatMode.Restart,
                initialStartOffset = StartOffset(delayMillis),
            ),
            label = "dot-alpha",
        )
        value
    }

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = 45f }
            .background(color.copy(alpha = alpha)),
    )
}
