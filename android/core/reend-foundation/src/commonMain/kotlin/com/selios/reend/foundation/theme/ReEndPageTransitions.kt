package com.selios.reend.foundation.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset

/**
 * Tipo de transición de página equivalente a las View Transitions web
 * (`fade | slide | scale`). El valor por defecto es [Fade].
 */
enum class ReEndPageTransition { Fade, Slide, Scale }

/** Entrada de página normativa: 300 ms con `--ease-default`. */
const val ReEndPageEnterDurationMillis: Int = ReEndDuration.normal

/**
 * Salida de página normativa: 200 ms con `--ease-sharp`.
 * (Valor fuera de escala documentado en `09-animation.md` §2.3/§6.)
 */
const val ReEndPageExitDurationMillis: Int = 200

/** Fracción del ancho usada por la transición `Slide` (1/8 ≈ 12.5 %). */
private const val PageSlideDivisor: Int = 8

/**
 * Entrada de página para `AnimatedContent` / `AnimatedVisibility`.
 *
 * Equivale a `::view-transition-new(root)`:
 * `fadeIn 0.3s var(--ease-default)`.
 *
 * - [ReEndPageTransition.Fade]: cross-fade (comportamiento por defecto).
 * - [ReEndPageTransition.Slide]: cross-fade + desplazamiento horizontal sutil
 *   (1/8 del contenedor). Es una extensión nativa del tipo "slide" documentado;
 *   el ancho exacto no está definido en CSS.
 * - [ReEndPageTransition.Scale]: cross-fade + escala 0.96 → 1.
 *
 * Con [reduceMotion] devuelve [EnterTransition.None] para no retrasar ni
 * ocultar el contenido.
 *
 * ```kotlin
 * AnimatedContent(
 *     targetState = route,
 *     transitionSpec = {
 *         reEndPageEnter() togetherWith reEndPageExit()
 *     },
 * ) { target -> Screen(target) }
 * ```
 */
@Composable
fun reEndPageEnter(
    type: ReEndPageTransition = ReEndPageTransition.Fade,
    durationMillis: Int = ReEndPageEnterDurationMillis,
    reduceMotion: Boolean = ReEndTheme.reduceMotion,
): EnterTransition {
    if (reduceMotion) return EnterTransition.None

    val spec = tween<Float>(
        durationMillis = durationMillis,
        easing = ReEndEasing.default,
    )
    return when (type) {
        ReEndPageTransition.Fade -> fadeIn(spec)
        ReEndPageTransition.Slide -> {
            val slideSpec = tween<IntOffset>(
                durationMillis = durationMillis,
                easing = ReEndEasing.default,
            )
            fadeIn(spec) + slideInHorizontally(slideSpec) { fullWidth ->
                fullWidth / PageSlideDivisor
            }
        }
        ReEndPageTransition.Scale ->
            fadeIn(spec) + scaleIn(
                animationSpec = spec,
                initialScale = ReEndMotionSpecs.dialogInitialScale,
            )
    }
}

/**
 * Salida de página para `AnimatedContent` / `AnimatedVisibility`.
 *
 * Equivale a `::view-transition-old(root)`:
 * `fadeOut 0.2s var(--ease-sharp)`.
 *
 * Con [reduceMotion] devuelve [ExitTransition.None].
 */
@Composable
fun reEndPageExit(
    type: ReEndPageTransition = ReEndPageTransition.Fade,
    durationMillis: Int = ReEndPageExitDurationMillis,
    reduceMotion: Boolean = ReEndTheme.reduceMotion,
): ExitTransition {
    if (reduceMotion) return ExitTransition.None

    val spec = tween<Float>(
        durationMillis = durationMillis,
        easing = ReEndEasing.sharp,
    )
    return when (type) {
        ReEndPageTransition.Fade -> fadeOut(spec)
        ReEndPageTransition.Slide -> {
            val slideSpec = tween<IntOffset>(
                durationMillis = durationMillis,
                easing = ReEndEasing.sharp,
            )
            fadeOut(spec) + slideOutHorizontally(slideSpec) { fullWidth ->
                -fullWidth / PageSlideDivisor
            }
        }
        ReEndPageTransition.Scale ->
            fadeOut(spec) + scaleOut(
                animationSpec = spec,
                targetScale = ReEndMotionSpecs.dialogInitialScale,
            )
    }
}
