package com.selios.reend.components.feedback

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Política de reintentos con backoff exponencial.
 *
 * Por defecto produce los delays `1s → 2s → 4s` (3 reintentos) y después se agota.
 * [maxAttempts] es configurable; [multiplier] y [maxDelayMillis] permiten ajustar
 * la curva sin cambiar la API del estado.
 *
 * ```kotlin
 * val retry = rememberReEndRetryState(
 *     ReEndRetryPolicy(maxAttempts = 5, maxDelayMillis = 8_000L),
 * )
 * ```
 *
 * @param maxAttempts número máximo de reintentos; `0` desactiva los reintentos.
 * @param initialDelayMillis espera antes del primer reintento.
 * @param multiplier factor aplicado a cada intento (2 = duplica).
 * @param maxDelayMillis tope del delay.
 */
@Immutable
data class ReEndRetryPolicy(
    val maxAttempts: Int = 3,
    val initialDelayMillis: Long = 1_000L,
    val multiplier: Double = 2.0,
    val maxDelayMillis: Long = 4_000L,
) {
    /**
     * Delay del reintento [attemptIndex] (0-based): 1s, 2s, 4s… recortado a
     * [maxDelayMillis]. Un índice negativo se trata como `0`.
     */
    fun delayForAttempt(attemptIndex: Int): Long {
        val index = attemptIndex.coerceAtLeast(0)
        val factor = multiplier.coerceAtLeast(1.0)
        val raw = initialDelayMillis.coerceAtLeast(0L).toDouble() * factor.pow(index)
        return raw.roundToLong().coerceIn(0L, maxDelayMillis.coerceAtLeast(0L))
    }

    companion object {
        /** 1s → 2s → 4s con un máximo de 3 reintentos. */
        val Default = ReEndRetryPolicy()
    }
}

/**
 * Estado observable de reintentos, sin dependencias de Android.
 *
 * `attempts` cuenta los reintentos ya consumidos. Antes de cada reintento,
 * [nextDelayMillis] indica cuánto esperar (`1s`, `2s`, `4s`…). [consumeRetry]
 * devuelve ese delay y avanza el contador; [isExhausted] pasa a `true` cuando se
 * alcanza `policy.maxAttempts`.
 *
 * Integración con [ReEndErrorState] / [ReEndConnectivityState]:
 *
 * ```kotlin
 * val retry = rememberReEndRetryState()
 * val scope = rememberCoroutineScope()
 * ReEndConnectivityState(
 *     state = ReEndConnectivity.Offline,
 *     onRetry = {
 *         scope.launch {
 *             retry.retry { api.load() } // espera 1s, 2s, 4s entre fallos
 *         }
 *     },
 * )
 * ```
 *
 * Para control manual del scheduler:
 *
 * ```kotlin
 * val wait = retry.consumeRetry() ?: return@onRetry
 * scope.launch { delay(wait); load() }
 * ```
 *
 * [reset] vuelve a `attempts = 0`; [retry] ya lo hace al terminar con éxito.
 */
@Stable
class ReEndRetryState(
    val policy: ReEndRetryPolicy = ReEndRetryPolicy.Default,
) {
    /** Reintentos consumidos hasta ahora. */
    var attempts by mutableIntStateOf(0)
        private set

    /** `true` cuando se agotó [ReEndRetryPolicy.maxAttempts]. */
    val isExhausted: Boolean get() = attempts >= policy.maxAttempts.coerceAtLeast(0)

    /** `true` mientras quede al menos un reintento. */
    val canRetry: Boolean get() = !isExhausted

    /**
     * Delay antes del próximo reintento, o `0` si ya se agotó.
     * No modifica el estado.
     */
    val nextDelayMillis: Long
        get() = if (isExhausted) 0L else policy.delayForAttempt(attempts)

    /**
     * Consume un reintento y devuelve el delay que debe esperarse antes de
     * ejecutarlo, o `null` si la política está agotada.
     */
    fun consumeRetry(): Long? {
        if (isExhausted) return null
        val delayMillis = nextDelayMillis
        attempts += 1
        return delayMillis
    }

    /** Vuelve a cero reintentos (por ejemplo al recuperar la conexión). */
    fun reset() {
        attempts = 0
    }

    /**
     * Ejecuta [block] con la cadencia de la política hasta que devuelva `true`.
     *
     * Cada iteración consume un reintento y espera [nextDelayMillis] antes de
     * llamar a [block]. Devuelve `true` si [block] tuvo éxito y `false` si la
     * política se agotó. El host decide cuándo iniciar la secuencia (p. ej. al
     * pulsar `RETRY`); no se reintenta automáticamente al fallar el envío.
     */
    suspend fun retry(block: suspend () -> Boolean): Boolean {
        while (true) {
            val wait = consumeRetry() ?: return false
            if (wait > 0) delay(wait)
            if (block()) {
                reset()
                return true
            }
        }
    }
}

/**
 * Recuerda un [ReEndRetryState] para la [policy] actual.
 *
 * Cambiar la política recrea el estado y reinicia los intentos.
 */
@Composable
fun rememberReEndRetryState(
    policy: ReEndRetryPolicy = ReEndRetryPolicy.Default,
): ReEndRetryState = remember(policy) { ReEndRetryState(policy) }
