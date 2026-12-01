package com.selios.reend.components.data

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme

/** Orientación de [ReEndChartLegend]. */
enum class ReEndChartLegendOrientation { Horizontal, Vertical }

/**
 * Entrada de leyenda: swatch + etiqueta + valor opcional.
 *
 * @param label nombre de la serie o categoría.
 * @param color swatch; `Color.Unspecified` toma el color correspondiente de
 *   `ReEndTheme.chartColors` según su índice.
 * @param value texto auxiliar ya formateado (por ejemplo `26%` o `6`).
 */
@Immutable
data class ReEndChartLegendItem(
    val label: String,
    val color: Color = Color.Unspecified,
    val value: String? = null,
)

/**
 * Leyenda de un chart: swatch cuadrado y texto monoespaciado, como la web.
 *
 * La información nunca depende solo del color: cada swatch va acompañado de su
 * etiqueta textual. Con [ReEndChartLegendItem.value] el consumidor puede añadir
 * porcentajes.
 *
 * @param items series/categorías en orden.
 * @param orientation horizontal (fila, por defecto) o vertical (columna).
 */
@Composable
fun ReEndChartLegend(
    items: List<ReEndChartLegendItem>,
    modifier: Modifier = Modifier,
    orientation: ReEndChartLegendOrientation = ReEndChartLegendOrientation.Horizontal,
) {
    if (items.isEmpty()) return
    val colors = ReEndTheme.colors
    val palette = colors.chartColors

    @Composable
    fun renderItem(item: ReEndChartLegendItem, index: Int) {
        val swatch = if (item.color == Color.Unspecified) {
            palette[index % palette.size]
        } else {
            item.color
        }
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(10.dp).background(swatch))
            Text(
                text = item.label.uppercase(),
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    letterSpacing = 0.05.em,
                ),
                color = colors.mutedForeground,
            )
            if (!item.value.isNullOrBlank()) {
                Text(
                    text = item.value,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        letterSpacing = 0.05.em,
                    ),
                    color = colors.foreground,
                    modifier = Modifier.padding(start = 2.dp),
                )
            }
        }
    }

    when (orientation) {
        ReEndChartLegendOrientation.Horizontal -> Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item -> renderItem(item, index) }
        }
        ReEndChartLegendOrientation.Vertical -> Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEachIndexed { index, item -> renderItem(item, index) }
        }
    }
}
