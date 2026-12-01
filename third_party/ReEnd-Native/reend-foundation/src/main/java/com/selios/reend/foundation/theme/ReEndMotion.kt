package com.selios.reend.foundation.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue

/**
 * Curvas de easing portadas desde `--ease-*` (cubic-bezier).
 */
object ReEndEasing {
    /** cubic-bezier(0.25, 0.8, 0.25, 1) */
    val default: Easing = CubicBezierEasing(0.25f, 0.8f, 0.25f, 1f)

    /** cubic-bezier(0.34, 1.56, 0.64, 1) — rebote */
    val bounce: Easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

    /** cubic-bezier(0.4, 0, 0.2, 1) */
    val sharp: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    /** cubic-bezier(0.45, 0, 0.55, 1) */
    val smooth: Easing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)

    /** CSS `ease` = cubic-bezier(0.25, 0.1, 0.25, 1) — `animate-in/out` y CSS literal. */
    val cssEase: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

    /** Tailwind `ease-out` = cubic-bezier(0, 0, 0.2, 1) — `transition-[...] ease-out`. */
    val out: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

    /** CSS `ease-in-out` = cubic-bezier(0.42, 0, 0.58, 1). */
    val inOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

    /** `animate-pulse` de Tailwind = cubic-bezier(0.4, 0, 0.6, 1). */
    val pulse: Easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)

    /** `accordion-down` = cubic-bezier(0.16, 1, 0.3, 1) — apertura con desaceleración. */
    val accordionDown: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    /** `accordion-up` = cubic-bezier(0.7, 0, 1, 1) — cierre que acelera. */
    val accordionUp: Easing = CubicBezierEasing(0.7f, 0f, 1f, 1f)
}

/** Especificaciones de animación estándar con las duraciones del sistema. */
object ReEndMotion {
    fun <T> tween(durationMillis: Int = ReEndDuration.normal, easing: Easing = ReEndEasing.default) =
        TweenSpec<T>(durationMillis = durationMillis, easing = easing)

    val instant = ReEndDuration.instant
    val fast = ReEndDuration.fast
    val normal = ReEndDuration.normal
    val slow = ReEndDuration.slow
    val slower = ReEndDuration.slower
}

/**
 * Duración efectiva de una transición **finita** según `prefers-reduced-motion`.
 *
 * La web recorta `transition-duration`/`animation-duration` a ~0 sin cambiar el estado final;
 * en Compose el equivalente es animar con duración 0 (se pinta el valor destino de inmediato).
 * Devuelve [durationMillis] o `0` cuando [ReEndTheme.reduceMotion] está activo.
 */
@Composable
@ReadOnlyComposable
fun reEndMotionDuration(durationMillis: Int): Int =
    if (ReEndTheme.reduceMotion) 0 else durationMillis

/**
 * `tween` que respeta `ReEndTheme.reduceMotion`. Uso en transiciones finitas
 * (`animateColorAsState`, `animateDpAsState`, `animateFloatAsState`, …).
 */
@Composable
@ReadOnlyComposable
fun <T> reEndTween(
    durationMillis: Int = ReEndDuration.normal,
    easing: Easing = ReEndEasing.default,
    delayMillis: Int = 0,
): TweenSpec<T> = TweenSpec(
    durationMillis = reEndMotionDuration(durationMillis),
    delay = delayMillis,
    easing = easing,
)

/**
 * Conserva [spec] o lo sustituye por un salto instantáneo cuando `reduceMotion` está activo.
 * Para animaciones finitas que ya traen su propia especificación.
 */
@Composable
@ReadOnlyComposable
fun <T> reEndFiniteSpec(spec: AnimationSpec<T>): AnimationSpec<T> =
    if (ReEndTheme.reduceMotion) snap() else spec

/**
 * Loop infinito de un `Float` que respeta `reduceMotion`.
 *
 * `rememberInfiniteTransition` exige [InfiniteRepeatableSpec], por lo que no
 * puede consumir directamente las funciones del catálogo que devuelven
 * `snap()` con `reduceMotion`. Este helper encapsula el patrón: con
 * `reduceMotion` devuelve [frozenValue] sin crear la transición; en caso
 * contrario anima entre [initialValue] y [targetValue] con [spec].
 *
 * ```kotlin
 * val rotation = reEndInfiniteFloat(
 *     spec = ReEndMotionSpecs.loopSpec(ReEndKeyframe.Rotate),
 *     initialValue = 0f,
 *     targetValue = 360f,
 *     label = "rotation",
 * )
 * ```
 */
@Composable
fun reEndInfiniteFloat(
    spec: InfiniteRepeatableSpec<Float>,
    initialValue: Float,
    targetValue: Float,
    label: String,
    reduceMotion: Boolean = ReEndTheme.reduceMotion,
    frozenValue: Float = initialValue,
): Float {
    if (reduceMotion) return frozenValue
    val transition = rememberInfiniteTransition(label = label)
    val value by transition.animateFloat(
        initialValue = initialValue,
        targetValue = targetValue,
        animationSpec = spec,
        label = label,
    )
    return value
}

/** Variante pura de [reEndMotionDuration] (testeable sin composición). */
internal fun reEndDurationFor(reduceMotion: Boolean, durationMillis: Int): Int =
    if (reduceMotion) 0 else durationMillis

/** Variante pura de [reEndFiniteSpec] para animaciones no composables. */
internal fun <T> reEndSpecFor(reduceMotion: Boolean, spec: AnimationSpec<T>): AnimationSpec<T> =
    if (reduceMotion) snap() else spec
