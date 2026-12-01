package com.selios.reend.components.data

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.selios.reend.foundation.theme.ReEndTheme

/**
 * Gráfico de área: línea + relleno degradado.
 *
 * Comparte escalas, ejes, leyenda y tooltip con [ReEndLineChart]. Es una
 * adición nativa; la web usa `Recharts` (`AreaChart`/`Area`).
 *
 * @param values valores de la serie en orden.
 * @param color color de línea/área; `Color.Unspecified` usa `chart-1`.
 * @param showPoints dibuja un punto por valor.
 * @param gridLines líneas de grid horizontales cuando [axes] es `null`.
 * @param labels etiquetas X opcionales.
 * @param seriesLabel nombre de la serie para el tooltip.
 * @param axes ejes opcionales con ticks «nice» y etiquetas.
 * @param legend leyenda opcional bajo el gráfico.
 * @param showTooltip activa hover/tap + teclado/TalkBack.
 * @param tooltipFormatter formato del valor en el tooltip.
 */
@Composable
fun ReEndAreaChart(
    values: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    showPoints: Boolean = true,
    gridLines: Int = 4,
    labels: List<String> = emptyList(),
    seriesLabel: String? = null,
    axes: ReEndChartAxes? = null,
    legend: List<ReEndChartLegendItem>? = null,
    legendOrientation: ReEndChartLegendOrientation = ReEndChartLegendOrientation.Horizontal,
    showTooltip: Boolean = false,
    tooltipFormatter: ReEndChartValueFormatter = ReEndChartValueFormatter.Default,
) {
    val colors = ReEndTheme.colors
    val resolved = if (color == Color.Unspecified) colors.chart1 else color
    ReEndCartesianChart(
        kind = ReEndCartesianKind.Area,
        values = values,
        modifier = modifier,
        primaryColor = resolved,
        palette = null,
        showArea = true,
        showPoints = showPoints,
        gridLines = gridLines,
        labels = labels,
        seriesLabel = seriesLabel,
        axes = axes,
        legend = legend,
        legendOrientation = legendOrientation,
        showTooltip = showTooltip,
        tooltipFormatter = tooltipFormatter,
        chartName = "Area chart",
    )
}
