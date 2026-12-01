package com.selios.reend.components.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import com.selios.reend.foundation.theme.ReEndTheme

/* ──────────────────────────────────────────────────────────────────────────
 * Visibilidad en viewport (equivalente a `useInView` de la web)
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Fracción del área de [bounds] visible dentro de la ventana de
 * [windowWidth] × [windowHeight]. Los bordes pueden ser negativos (contenido
 * parcialmente desplazado); el resultado queda en `0..1`.
 */
internal fun reEndVisibleFraction(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    windowWidth: Float,
    windowHeight: Float,
): Float {
    val width = (right - left).coerceAtLeast(0f)
    val height = (bottom - top).coerceAtLeast(0f)
    val area = width * height
    if (area <= 0f || windowWidth <= 0f || windowHeight <= 0f) return 0f

    val visibleWidth = (minOf(right, windowWidth) - maxOf(left, 0f)).coerceAtLeast(0f)
    val visibleHeight = (minOf(bottom, windowHeight) - maxOf(top, 0f)).coerceAtLeast(0f)
    return ((visibleWidth * visibleHeight) / area).coerceIn(0f, 1f)
}

internal fun reEndIsInView(
    fraction: Float,
    threshold: Float,
): Boolean = fraction >= threshold.coerceIn(0f, 1f)

/**
 * Estado de visibilidad de un nodo respecto a la ventana.
 *
 * Se crea con [rememberReEndInView] y se conecta al layout con
 * [reEndInView]. Con `once = true` permanece visible tras la primera
 * intersección (igual que `useInView({ once: true })`).
 */
@Stable
class ReEndInViewState internal constructor(
    initiallyInView: Boolean,
    internal val threshold: Float,
    internal val once: Boolean,
) {
    var isInView by mutableStateOf(initiallyInView)
        private set

    internal fun update(bounds: Rect, windowWidth: Int, windowHeight: Int) {
        if (once && isInView) return
        // Si la ventana aún no tiene tamaño (primer frame), no podemos decidir:
        // mostramos el contenido para no dejarlo oculto de forma permanente.
        if (windowWidth <= 0 || windowHeight <= 0) {
            if (!isInView) isInView = true
            return
        }
        val fraction = reEndVisibleFraction(
            left = bounds.left,
            top = bounds.top,
            right = bounds.right,
            bottom = bounds.bottom,
            windowWidth = windowWidth.toFloat(),
            windowHeight = windowHeight.toFloat(),
        )
        val visible = reEndIsInView(fraction, threshold)
        if (visible != isInView) isInView = visible
    }

    /** Fuerza el estado visible (reduced-motion o reveal manual). */
    fun show() {
        if (!isInView) isInView = true
    }
}

/**
 * Crea el estado de visibilidad y lo marca visible cuando
 * [ReEndTheme.reduceMotion] está activo. En ese caso no se espera a que el
 * nodo entre en pantalla: el contenido debe mostrarse en su estado final.
 *
 * @param threshold fracción mínima visible (`0..1`). Por defecto `0.1`,
 *   como `useInView` de la web.
 * @param once si `true`, no vuelve a ocultarse al salir de la ventana.
 */
@Composable
fun rememberReEndInView(
    threshold: Float = 0.1f,
    once: Boolean = true,
): ReEndInViewState {
    val reduceMotion = ReEndTheme.reduceMotion
    val state = remember(threshold, once) {
        ReEndInViewState(
            initiallyInView = reduceMotion,
            threshold = threshold.coerceIn(0f, 1f),
            once = once,
        )
    }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) state.show()
    }
    return state
}

/**
 * Conecta [state] al layout usando [onGloballyPositioned] y los límites de la
 * ventana de [LocalWindowInfo]. Se reevalúa al desplazarse, redimensionarse o
 * cambiar la posición del nodo (incluye scroll y listas perezosas).
 */
@Composable
fun Modifier.reEndInView(state: ReEndInViewState): Modifier {
    val windowInfo = LocalWindowInfo.current
    return onGloballyPositioned { coordinates ->
        val size = windowInfo.containerSize
        state.update(
            // `clipBounds = false`: el recorte lo calcula [reEndVisibleFraction]
            // contra la ventana, si no un sliver visible contaría como 100 %.
            bounds = coordinates.boundsInWindow(clipBounds = false),
            windowWidth = size.width,
            windowHeight = size.height,
        )
    }
}
