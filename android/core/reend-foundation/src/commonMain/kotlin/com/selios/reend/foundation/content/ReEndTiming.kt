package com.selios.reend.foundation.content

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.sample

/**
 * Presupuestos de timing del sistema ReEnd (`11-patterns.md` §9.1).
 *
 * Son valores de comportamiento, no animaciones: búsqueda, resize, scroll y autosave.
 */
object ReEndTiming {
    /** Búsqueda incremental: 300 ms. */
    const val searchDebounceMillis: Int = 300

    /** Resize de ventana: 150 ms. */
    const val resizeDebounceMillis: Int = 150

    /** Scroll (~60 fps): 16 ms. */
    const val scrollThrottleMillis: Int = 16

    /** Autosave de formulario: 2000 ms. */
    const val autosaveDebounceMillis: Int = 2000

    /** Validación inline mientras se escribe: 300 ms. */
    const val validationDebounceMillis: Int = 300
}

/**
 * Debounce de un [Flow] con el presupuesto de ReEnd.
 *
 * Ideal para búsqueda (`searchDebounceMillis`), resize y autosave. El consumidor
 * decide el alcance del flow; no se impone ningún ViewModel.
 */
@OptIn(FlowPreview::class)
fun <T> Flow<T>.reEndDebounce(
    millis: Int = ReEndTiming.searchDebounceMillis,
): Flow<T> = debounce(millis.coerceAtLeast(0).toLong())

/**
 * Throttle de un [Flow] con el presupuesto de ReEnd (scroll ≈ 60 fps).
 *
 * Emite como máximo un valor por ventana; útil para scroll y telemetría.
 */
@OptIn(FlowPreview::class)
fun <T> Flow<T>.reEndThrottle(
    millis: Int = ReEndTiming.scrollThrottleMillis,
): Flow<T> = sample(millis.coerceAtLeast(1).toLong())
