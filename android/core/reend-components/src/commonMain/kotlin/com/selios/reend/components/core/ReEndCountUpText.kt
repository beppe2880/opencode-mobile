package com.selios.reend.components.core

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import kotlin.math.pow
import kotlin.math.roundToLong

/** Duración del conteo en móvil: los números se asientan en ≤ 700 ms (field-bloom). */
const val ReEndCountUpDurationMillis: Int = 600

/**
 * Progreso lineal de un conteo.
 *
 * @param elapsedMillis tiempo transcurrido desde el inicio.
 * @param durationMillis duración total; `<= 0` se considera completado.
 * @return `0..1`; nunca negativo ni mayor que 1.
 */
fun reEndCountUpProgress(
    elapsedMillis: Long,
    durationMillis: Int,
): Float {
    if (durationMillis <= 0) return 1f
    if (elapsedMillis <= 0L) return 0f
    return (elapsedMillis.toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
}

/**
 * Interpola el valor visible del conteo entre [from] y [to] sin redondear.
 *
 * El redondeo/formato es responsabilidad del formateador final, para no perder
 * precisión si el host muestra decimales.
 */
fun reEndCountUpValue(
    from: Double,
    to: Double,
    progress: Float,
): Double {
    val t = progress.coerceIn(0f, 1f).toDouble()
    return from + (to - from) * t
}

/**
 * Formateador por defecto del conteo: sin separador de miles (igual que la web)
 * y con [decimals] decimales fijos.
 *
 * ```kotlin
 * reEndCountUpFormat(1337.0)        // "1337"
 * reEndCountUpFormat(42.456, 1)     // "42.5"
 * ```
 */
fun reEndCountUpFormat(
    value: Double,
    decimals: Int = 0,
): String {
    val safeDecimals = decimals.coerceIn(0, 10)
    if (safeDecimals == 0) return value.roundToLong().toString()
    val scale = 10.0.pow(safeDecimals)
    val rounded = (value * scale).roundToLong()
    val whole = rounded / scale.toLong()
    val fraction = (rounded % scale.toLong()).toString().padStart(safeDecimals, '0')
    return "$whole.$fraction"
}

/**
 * Texto count-up — de [from] a [to] con duración/easing del catálogo.
 *
 * El número se anima con interpolación lineal (1500 ms por defecto, igual que
 * `useCountUp` de `06-interactive.md` §3.5). Al terminar, el valor es
 * exactamente [to]. Si [reduceMotion] está activo se pinta el valor final de
 * inmediato, sin frames intermedios.
 *
 * **Accesibilidad:** la semántica del texto se fija al **valor final** (nunca a
 * los frames intermedios), por lo que TalkBack anuncia la métrica definitiva.
 *
 * ```kotlin
 * ReEndCountUpText(to = 1337)
 * ReEndCountUpText(
 *     from = 100,
 *     to = 99.5,
 *     decimals = 1,
 *     format = { reEndCountUpFormat(it, 1) },
 * )
 * ```
 *
 * @param to valor final.
 * @param modifier modifier del `Text`.
 * @param from valor inicial (0 por defecto).
 * @param durationMillis duración del conteo; 1500 ms por defecto.
 * @param easing curva del progreso; lineal por defecto (spec de count-up).
 * @param decimals decimales del formateador por defecto (0–10).
 * @param format formateador personalizado; recibe el valor interpolado.
 * @param style estilo opcional; por defecto Orbitron 30sp bold con `tnum`.
 * @param color color opcional; por defecto `ReEndTheme.colors.primary`.
 * @param reduceMotion salta al valor final sin animar.
 * @param restartKey cambia este valor para reiniciar el conteo desde [from].
 */
@Composable
fun ReEndCountUpText(
    to: Number,
    modifier: Modifier = Modifier,
    from: Number = 0,
    durationMillis: Int = ReEndCountUpDurationMillis,
    easing: Easing = LinearEasing,
    decimals: Int = 0,
    format: ((Double) -> String)? = null,
    style: TextStyle? = null,
    color: Color? = null,
    reduceMotion: Boolean = ReEndTheme.reduceMotion,
    restartKey: Any? = null,
) {
    val colors = ReEndTheme.colors
    val fromValue = from.toDouble()
    val toValue = to.toDouble()
    val formatter: (Double) -> String = format ?: { value ->
        reEndCountUpFormat(value, decimals)
    }
    val finalText = formatter(toValue)
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(fromValue, toValue, durationMillis, easing, reduceMotion, restartKey) {
        if (reduceMotion || durationMillis <= 0) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMillis,
                    easing = easing,
                ),
            )
        }
    }

    val displayValue = reEndCountUpValue(fromValue, toValue, progress.value)
    // Evita "-0" cuando el redondeo cae por debajo de cero.
    val displayText = formatter(
        if (displayValue > -0.5 && displayValue < 0.0) 0.0 else displayValue,
    )

    Text(
        text = if (progress.value >= 1f) finalText else displayText,
        modifier = modifier.clearAndSetSemantics {
            contentDescription = finalText
        },
        style = style ?: TextStyle(
            fontFamily = Orbitron,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 30.sp,
            fontFeatureSettings = "tnum",
            color = color ?: colors.primary,
        ),
        color = color ?: Color.Unspecified,
    )
}
