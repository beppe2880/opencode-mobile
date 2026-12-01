package com.selios.reend.components.inputs

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndEasing

/** Duración del crecimiento de la banda (transición de `box-shadow` web). */
internal const val ReEndFieldRingSpreadMillis: Int = 200

/** Subida del destello blanco. */
internal const val ReEndFieldFlashInMillis: Int = 40

/** Sostén del destello en el pico. */
internal const val ReEndFieldFlashHoldMillis: Int = 20

/** Desvanecido del destello. */
internal const val ReEndFieldFlashOutMillis: Int = 100

/** Pico de alfa del destello blanco. */
internal const val ReEndFieldFlashPeakAlpha: Float = 0.9f

/**
 * Estado del destello de foco/error/success de un campo.
 *
 * [alpha] va de 0 a 1 y vuelve a 0 en un solo disparo; [progress] es el avance
 * del grosor de la banda (0→1) y se mantiene mientras el campo está activo.
 */
internal data class ReEndFieldFlashState(
    val alpha: Float,
    val progress: Float,
)

/**
 * Dispara el destello en el flanco de subida de [focused], [error] o [success].
 * Limpiar un error no vuelve a destellar.
 */
@Composable
internal fun rememberReEndFieldFlash(
    focused: Boolean,
    error: Boolean = false,
    success: Boolean = false,
    expanded: Boolean = false,
): ReEndFieldFlashState {
    val active = focused || error || success || expanded
    val flash = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    var flashToken by remember { mutableIntStateOf(0) }

    // El estado inicial no dispara: solo los flancos reales. Así no hay
    // destello al entrar a una pantalla con el campo ya enfocado/activo.
    var previousFocused by remember { mutableStateOf(focused) }
    var previousError by remember { mutableStateOf(error) }
    var previousSuccess by remember { mutableStateOf(success) }
    var previousExpanded by remember { mutableStateOf(expanded) }
    LaunchedEffect(focused) {
        if (reEndFieldShouldFlash(previousFocused, focused)) flashToken += 1
        previousFocused = focused
    }
    LaunchedEffect(error) {
        if (reEndFieldShouldFlash(previousError, error)) flashToken += 1
        previousError = error
    }
    LaunchedEffect(success) {
        if (reEndFieldShouldFlash(previousSuccess, success)) flashToken += 1
        previousSuccess = success
    }
    LaunchedEffect(expanded) {
        if (reEndFieldShouldFlash(previousExpanded, expanded)) flashToken += 1
        previousExpanded = expanded
    }

    LaunchedEffect(flashToken) {
        if (flashToken == 0) return@LaunchedEffect
        flash.snapTo(0f)
        flash.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = ReEndFieldFlashInMillis,
                easing = ReEndEasing.out,
            ),
        )
        flash.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = ReEndFieldFlashOutMillis,
                delayMillis = ReEndFieldFlashHoldMillis,
                easing = ReEndEasing.out,
            ),
        )
    }

    LaunchedEffect(active) {
        if (active) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ReEndFieldRingSpreadMillis,
                    easing = ReEndEasing.sharp,
                ),
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = ReEndFieldRingSpreadMillis,
                    easing = ReEndEasing.sharp,
                ),
            )
            flash.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = ReEndFieldFlashOutMillis,
                    easing = ReEndEasing.out,
                ),
            )
        }
    }

    return ReEndFieldFlashState(alpha = flash.value, progress = progress.value)
}

/** Solo hay destello en un flanco real de subida, nunca en el estado inicial. */
internal fun reEndFieldShouldFlash(previous: Boolean, current: Boolean): Boolean =
    current && !previous

/** Alfa del destello: pico × avance 0..1. Al final del destello es 0. */
internal fun reEndFieldFlashAlpha(peakAlpha: Float, flash: Float): Float =
    peakAlpha * flash.coerceIn(0f, 1f)

/** Grosor en píxeles de la banda para un [progress] 0..1. */
internal fun reEndFieldRingStrokePx(width: Dp, progress: Float, density: Density): Float =
    with(density) { (width * progress.coerceIn(0f, 1f)).toPx() }

/**
 * `box-shadow: 0 0 0 {width} color` adaptado a Compose: banda exterior que no
 * participa del layout. Se dibuja sobre un contenedor que no recorte, porque un
 * `BasicTextField` recorta su propio nodo.
 */
internal fun Modifier.reEndFieldRing(
    shape: Shape,
    color: Color,
    width: Dp = 4.dp,
    progress: Float = 1f,
    inside: Boolean = false,
): Modifier = if (inside) {
    // El anillo interior debe ir ENCIMA del contenido: si va detrás, el fondo
    // del campo (BasicTextField, Row con background) lo tapa.
    drawWithContent {
        drawContent()
        drawFieldRing(shape, color, width, progress, inside = true)
    }
} else {
    drawBehind {
        drawFieldRing(shape, color, width, progress, inside = false)
    }
}

/**
 * Static ring plus the one-shot flash in a single draw pass. The flash is drawn
 * last so it sits on top during the burst; the static ring remains afterwards.
 */
internal fun Modifier.reEndFieldRings(
    shape: Shape,
    flashColor: Color,
    flashProgress: Float,
    staticColor: Color? = null,
    width: Dp = 4.dp,
    inside: Boolean = false,
): Modifier = if (inside) {
    drawWithContent {
        drawContent()
        staticColor?.let { drawFieldRing(shape, it, width, 1f, inside = true) }
        drawFieldRing(shape, flashColor, width, flashProgress, inside = true)
    }
} else {
    drawBehind {
        staticColor?.let { drawFieldRing(shape, it, width, 1f, inside = false) }
        drawFieldRing(shape, flashColor, width, flashProgress, inside = false)
    }
}

private fun DrawScope.drawFieldRing(
    shape: Shape,
    color: Color,
    width: Dp,
    progress: Float,
    inside: Boolean,
) {
    val stroke = reEndFieldRingStrokePx(width, progress, this)
    if (stroke <= 0f || color.alpha <= 0f) return
    val outline = shape.createOutline(
        size = if (inside) {
            Size(size.width - stroke, size.height - stroke)
        } else {
            Size(size.width + stroke, size.height + stroke)
        },
        layoutDirection = layoutDirection,
        density = this,
    )
    val offset = if (inside) stroke / 2f else -stroke / 2f
    translate(offset, offset) {
        drawOutline(
            outline = outline,
            color = color,
            style = Stroke(width = stroke),
        )
    }
}
