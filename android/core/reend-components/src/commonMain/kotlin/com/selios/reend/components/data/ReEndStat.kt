package com.selios.reend.components.data

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndCountUpText
import com.selios.reend.components.core.reEndCountUpFormat
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndFieldMotion
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira

/** Tendencia de una estadística (`up`/`down`/`neutral`). */
enum class ReEndTrend { Up, Down, Neutral }

/** Formatea un número como lo haría React/JS (`1.0` → `1`, `1.5` → `1.5`). */
internal fun formatStatNumber(value: Number): String {
    val double = value.toDouble()
    return if (double % 1.0 == 0.0 && double in Long.MIN_VALUE.toDouble()..Long.MAX_VALUE.toDouble()) {
        double.toLong().toString()
    } else {
        value.toString()
    }
}

/** Indicador de tendencia (▲/▼), `null` cuando es neutra. */
val ReEndTrend.indicator: String?
    get() = when (this) {
        ReEndTrend.Up -> "\u25B2"
        ReEndTrend.Down -> "\u25BC"
        ReEndTrend.Neutral -> null
    }

/** Forma de la tarjeta: esquinas rectas (`--radius: 0`). */
private val StatShape = RoundedCornerShape(0.dp)

/** `corner-brackets`: 24×24dp, 2dp de grosor, primario al 40%, TL + BR. */
private fun Modifier.statCornerBrackets(color: Color): Modifier = drawBehind {
    val b = 24.dp.toPx()
    val s = 2.dp.toPx()
    drawLine(color, Offset(0f, 0f), Offset(b, 0f), strokeWidth = s)
    drawLine(color, Offset(0f, 0f), Offset(0f, b), strokeWidth = s)
    drawLine(color, Offset(size.width - b, size.height), Offset(size.width, size.height), strokeWidth = s)
    drawLine(color, Offset(size.width, size.height - b), Offset(size.width, size.height), strokeWidth = s)
}

/**
 * Tarjeta de estadística field-bloom — número grande Saira en tinta sobre panel blanco,
 * 眉标 arriba, tendencia en grays y descripción. Las esquinas llevan brackets de tinta.
 *
 * @param alert cuando el dato requiere atención, el valor lleva relleno del acento con
 *   tinta encima (nunca color de texto).
 * @param animateValue en `true` el valor numérico cuenta hacia arriba al entrar (solo
 *   datos reales; respeta reduce-motion). Requiere [ReEndStat] numérico.
 * @param maxLines límite opcional de líneas para todos los textos con [String]. Si es
 *   `null`, el valor conserva el `truncate` de la web (1 línea) y el resto queda libre.
 * @param softWrap control opcional de ajuste de línea; `null` usa el comportamiento web.
 */
@Composable
fun ReEndStat(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    trend: ReEndTrend = ReEndTrend.Neutral,
    trendValue: String? = null,
    description: String? = null,
    alert: Boolean = false,
    animateValue: Boolean = false,
    maxLines: Int? = null,
    softWrap: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val valueMaxLines = maxLines ?: 1
    val otherMaxLines = maxLines ?: Int.MAX_VALUE
    val wrap = softWrap ?: true
    // Sin rojo/verde en indicadores: la flecha ya comunica la dirección.
    val trendColor = colors.textSecondary

    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .clip(StatShape)
            .background(colors.surface1)
            .border(1.dp, colors.border, StatShape)
            .statCornerBrackets(colors.trace.copy(alpha = 0.4f))
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = StatShape,
                color = colors.trace,
                inset = true,
            )
            .hoverable(interactionSource = interaction)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(20.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = saira(600, 125f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                lineHeight = 11.sp * 1.5f,
                letterSpacing = 0.14.em,
                color = colors.mutedForeground,
            ),
            maxLines = otherMaxLines,
            softWrap = wrap,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Box(
            modifier = Modifier
                .background(if (alert) colors.primary else Color.Transparent)
                .padding(horizontal = if (alert) 6.dp else 0.dp, vertical = if (alert) 2.dp else 0.dp),
        ) {
            if (animateValue) {
                val numeric = value.toDoubleOrNull()
                if (numeric != null) {
                    // Durante el conteo, los enteros se redondean (nada de 8.99999999) y
                    // los decimales se fijan a 2 (costes); el redondeo también es exacto
                    // para el valor final.
                    val integral = numeric.isFinite() && numeric == kotlin.math.floor(numeric)
                    ReEndCountUpText(
                        to = numeric,
                        durationMillis = ReEndFieldMotion.SETTLE_NUMBERS,
                        easing = ReEndEasing.ease,
                        decimals = if (integral) 0 else 2,
                        format = { v -> reEndCountUpFormat(v, if (integral) 0 else 2) },
                        style = TextStyle(
                            fontFamily = saira(800, 112f),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 40.sp,
                            lineHeight = 40.sp * 0.9f,
                            fontFeatureSettings = "tnum",
                            color = colors.textPrimary,
                        ),
                    )
                } else {
                    ValueText(value, valueMaxLines, wrap, colors)
                }
            } else {
                ValueText(value, valueMaxLines, wrap, colors)
            }
        }
        if (trendValue != null) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val arrow = trend.indicator
                if (arrow != null) {
                    Text(
                        text = arrow,
                        color = trendColor,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.semantics { hideFromAccessibility() },
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = trendValue,
                    style = TextStyle(
                        fontFamily = saira(500, 112f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = trendColor,
                    ),
                    maxLines = otherMaxLines,
                    softWrap = wrap,
                )
            }
        }
        if (description != null) {
            Text(
                text = description,
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    // `text-[12px]` hereda 1.5 de Tailwind (18px).
                    lineHeight = 18.sp,
                    color = colors.mutedForeground,
                ),
                maxLines = otherMaxLines,
                softWrap = wrap,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Valor de la estadística: Saira 800 ancho 112 %, cifras tabulares, tinta. */
@Composable
private fun ValueText(value: String, maxLines: Int, softWrap: Boolean, colors: ReEndColors) {
    Text(
        text = value,
        style = TextStyle(
            fontFamily = saira(800, 112f),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 40.sp,
            lineHeight = 40.sp * 0.9f,
            fontFeatureSettings = "tnum",
            color = colors.textPrimary,
        ),
        maxLines = maxLines,
        softWrap = softWrap,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Sobrecarga numérica de [ReEndStat] para reflejar `value: string | number`
 * del TSX (p. ej. `ReEndStat(value = 128, ...)`).
 */
@Composable
fun ReEndStat(
    value: Number,
    label: String,
    modifier: Modifier = Modifier,
    trend: ReEndTrend = ReEndTrend.Neutral,
    trendValue: String? = null,
    description: String? = null,
    maxLines: Int? = null,
    softWrap: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    ReEndStat(
        modifier = modifier,
        value = formatStatNumber(value),
        label = label,
        trend = trend,
        trendValue = trendValue,
        description = description,
        maxLines = maxLines,
        softWrap = softWrap,
        onClick = onClick,
    )
}

/**
 * Rejilla de estadísticas (`StatGrid`) con columnas auto-ajustables
 * (`repeat(auto-fit, minmax(200px, 1fr))`).
 */
@Composable
fun ReEndStatGrid(
    modifier: Modifier = Modifier,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 200.dp),
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ReEndSpace.s6),
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s6),
        content = content,
    )
}
