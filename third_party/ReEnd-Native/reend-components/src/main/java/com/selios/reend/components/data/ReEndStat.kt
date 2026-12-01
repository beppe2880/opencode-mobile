package com.selios.reend.components.data

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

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
 * Tarjeta de estadística — valor en Orbitron 48, etiqueta, tendencia y descripción.
 *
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
    maxLines: Int? = null,
    softWrap: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val valueMaxLines = maxLines ?: 1
    val otherMaxLines = maxLines ?: Int.MAX_VALUE
    val wrap = softWrap ?: true
    val trendColor = when (trend) {
        ReEndTrend.Up -> colors.textSuccess
        ReEndTrend.Down -> colors.destructive
        ReEndTrend.Neutral -> colors.mutedForeground
    }

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val glowBlurPx = with(LocalDensity.current) { 20.dp.toPx() }
    // `group-hover:drop-shadow-[0_0_20px_rgba(255,212,41,0.3)] transition-all duration-300`
    val glow by animateFloatAsState(
        targetValue = if (hovered || pressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.normal,
            easing = ReEndEasing.default,
        ),
        label = "statValueGlow",
    )

    Column(
        modifier = modifier
            .clip(StatShape)
            .background(colors.surface1)
            .border(1.dp, colors.border, StatShape)
            .statCornerBrackets(colors.primary.copy(alpha = 0.4f))
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = StatShape,
                color = colors.primary,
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
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                lineHeight = 11.sp * 1.5f,
                letterSpacing = 0.15.em,
                color = colors.mutedForeground,
            ),
            maxLines = otherMaxLines,
            softWrap = wrap,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = 48.sp,
                lineHeight = 48.sp,
                color = colors.primary,
                shadow = Shadow(
                    color = colors.primary.copy(alpha = 0.3f * glow),
                    offset = Offset.Zero,
                    blurRadius = glowBlurPx * glow,
                ),
            ),
            maxLines = valueMaxLines,
            softWrap = wrap,
            overflow = TextOverflow.Ellipsis,
        )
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
                        fontFamily = Inter,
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
