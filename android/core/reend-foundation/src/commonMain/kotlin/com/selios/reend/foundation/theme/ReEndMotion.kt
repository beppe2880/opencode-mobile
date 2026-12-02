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

    /** field-bloom: llega rápido y se asienta — entradas de filas, piezas y FLIP. */
    val snap: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    /** field-bloom: arranque lento, parada dura — cortinas, barridos, rellenos, salidas. */
    val mech: Easing = CubicBezierEasing(0.7f, 0f, 0.2f, 1f)

    /** field-bloom: transición corriente — barrido de la tira tricolor, cambios de color. */
    val ease: Easing = CubicBezierEasing(0.2f, 0.7f, 0.1f, 1f)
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

/**
 * Duraciones y escalones de la variante field-bloom (ms).
 *
 * Responder a una acción: 100–400 ms. Una entrada individual al abrir una pantalla:
 * ≤ 650 ms. Una secuencia completa de entrada: ≤ 1000 ms. Toda salida usa [ReEndEasing.mech]
 * y dura 60–70 % de su entrada. Con reduce-motion todo salta directo al estado final.
 */
object ReEndFieldMotion {
    // Respuesta a acciones.
    const val PRESS = 100
    const val ROW = 200
    const val FIG_FILL = 220
    const val WIPE = 280
    const val EDGE = 300
    const val TAB_MOVE = 280

    // Entradas.
    const val COME = 320
    const val SCRAMBLE = 360
    const val SHUTTER = 360
    const val ASSEMBLE = 360
    const val POWER = 520
    const val SWEEP = 600
    const val DRIVE = 620

    // Salidas y overlays (60–70 % de su entrada).
    const val SHEET_IN = 360
    const val SHEET_OUT = 240
    const val DIALOG_IN = 280
    const val DIALOG_OUT = 180
    const val SCRIM_IN = 200
    const val SCRIM_OUT = 160
    const val TOAST_IN = 280
    const val TOAST_HOLD = 2000
    const val TOAST_OUT = 160
    const val ROW_OUT = 200
    const val DONE = 600

    // Retardos de arranque.
    const val DELAY_DRIVE = 140
    const val DELAY_POWER = 120
    const val DELAY_ASSEMBLE = 80
    const val DELAY_STROKE = 420

    /** Los números grandes ruedan y se asientan (360–700 ms, solo una vez). */
    const val SETTLE_NUMBERS = 600

    // Escalones de stagger (solo estos tres).
    const val STAGGER_ROW = 38
    const val STAGGER_SEGMENT = 45
    const val STAGGER_BLOCK = 100
    const val STAGGER_BLOCK_APP = 40

    /** Revelado del cambio de tema: px/ms, con mínimo y máximo. */
    const val THEME_REVEAL_PX_PER_MS = 3
    const val THEME_REVEAL_MIN = 240
    const val THEME_REVEAL_MAX = 600

    /** Desplazamiento de una fila pulsada (press hint). */
    const val ROW_SHIFT_DP = 6f
    /** Grosor de la barra de posición que cae sobre la fila pulsada. */
    const val ROW_TRACE_DP = 4f
    /** Desplazamiento vertical de la pulsación en un botón. */
    const val PRESS_SINK_DP = 1f
}
