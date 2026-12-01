package com.selios.reend.components.data

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/**
 * Estado de selección del tooltip de un chart.
 *
 * Lo usan los charts para hover (ratón/lápiz), tap (táctil) y navegación por
 * teclado/TalkBack. Es observable y puede compartirse entre chart y consumidor.
 */
@Stable
class ReEndChartTooltipState(initialIndex: Int? = null) {
    /** Índice seleccionado, o `null` si no hay selección. */
    var selectedIndex: Int? by mutableStateOf(initialIndex)
        private set

    /** Selecciona un índice concreto; los negativos limpian la selección. */
    fun select(index: Int?) {
        selectedIndex = index?.takeIf { it >= 0 }
    }

    /** Limpia la selección (por ejemplo al salir del área con el ratón). */
    fun clear() {
        selectedIndex = null
    }

    /**
     * Mueve la selección [delta] posiciones dentro de `0 until itemCount`.
     * Si no hay selección, avanza al primero o al último según el signo.
     */
    fun moveBy(delta: Int, itemCount: Int) {
        if (itemCount <= 0) {
            selectedIndex = null
            return
        }
        val current = selectedIndex
        selectedIndex = when {
            current == null -> if (delta >= 0) 0 else itemCount - 1
            else -> (current + delta).coerceIn(0, itemCount - 1)
        }
    }
}

/** Recuerda un [ReEndChartTooltipState] estable. */
@Composable
fun rememberReEndChartTooltipState(initialIndex: Int? = null): ReEndChartTooltipState =
    remember { ReEndChartTooltipState(initialIndex) }

/**
 * Contenido del tooltip: serie, categoría y valor.
 *
 * @param label categoría o etiqueta X (`PHYSICAL`, `Q1`, …).
 * @param value valor ya formateado, con unidad si aplica (`6 operators`).
 * @param series nombre de la serie; opcional.
 * @param color color del swatch; `Color.Unspecified` usa `ReEndTheme.colors.primary`.
 */
@Immutable
data class ReEndChartTooltipData(
    val label: String,
    val value: String,
    val series: String? = null,
    val color: Color = Color.Unspecified,
)

/**
 * Tarjeta de tooltip de chart: `surface-2`, borde de 1 dp, radio 0 y JetBrains
 * Mono 11. Se anuncia como región viva para TalkBack.
 *
 * El chart la coloca y la muestra/oculta respetando `ReEndTheme.reduceMotion`.
 */
@Composable
fun ReEndChartTooltip(
    data: ReEndChartTooltipData,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val swatch = if (data.color == Color.Unspecified) colors.primary else data.color
    val baseStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontSize = 11.sp,
        letterSpacing = 0.05.em,
    )

    Column(
        modifier = modifier
            .widthIn(max = 180.dp)
            .background(colors.surface2)
            .border(1.dp, colors.border)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!data.series.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(6.dp).background(swatch))
                Text(
                    text = data.series.uppercase(),
                    style = baseStyle,
                    color = colors.mutedForeground,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (data.series.isNullOrBlank() && data.color != Color.Unspecified) {
                Box(Modifier.size(6.dp).background(swatch))
            }
            Text(
                text = data.label.uppercase(),
                style = baseStyle,
                color = colors.mutedForeground,
            )
        }
        Text(
            text = data.value,
            style = baseStyle.copy(fontWeight = FontWeight.Medium),
            color = colors.foreground,
        )
    }
}

/**
 * Host del tooltip: coloca la tarjeta y la muestra/oculta con un fade corto.
 *
 * `reduceMotion` se aplica con `reEndTween`, que devuelve duración 0 cuando el
 * tema tiene `reduceMotion` activo. Se encapsula aquí para que los charts no
 * aniden `AnimatedVisibility` dentro de un `ColumnScope`.
 */
@Composable
internal fun ReEndChartTooltipOverlay(
    visible: Boolean,
    data: ReEndChartTooltipData?,
    offset: IntOffset,
    reduceMotion: Boolean,
) {
    val spec = if (reduceMotion) {
        snap<Float>()
    } else {
        // `reEndTween` también respeta `ReEndTheme.reduceMotion`; el check
        // explícito mantiene el contrato del parámetro y evita animar.
        reEndTween<Float>(ReEndDuration.fast, easing = ReEndEasing.default)
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = spec),
        exit = fadeOut(animationSpec = spec),
        modifier = Modifier.offset { offset },
    ) {
        if (data != null) ReEndChartTooltip(data)
    }
}
