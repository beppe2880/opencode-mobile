package com.selios.reend.patterns

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndBreakpoint
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Variantes de slot publicitario de `11-patterns.md` §32. */
enum class ReEndAdSlotVariant { Leaderboard, Sidebar, InArticle }

/**
 * Métricas de un ad slot. Reservar altura evita CLS (el anuncio puede no cargar).
 */
data class ReEndAdSlotMetrics(
    val width: Dp?,
    val maxWidth: Dp?,
    val minHeight: Dp,
    val verticalPadding: Dp,
)

internal fun reEndAdSlotMetrics(
    variant: ReEndAdSlotVariant,
    compact: Boolean,
): ReEndAdSlotMetrics = when (variant) {
    ReEndAdSlotVariant.Leaderboard -> if (compact) {
        ReEndAdSlotMetrics(width = null, maxWidth = 320.dp, minHeight = 100.dp, verticalPadding = 0.dp)
    } else {
        ReEndAdSlotMetrics(width = null, maxWidth = 728.dp, minHeight = 90.dp, verticalPadding = 0.dp)
    }
    ReEndAdSlotVariant.Sidebar -> ReEndAdSlotMetrics(
        width = 300.dp,
        maxWidth = 300.dp,
        minHeight = 250.dp,
        verticalPadding = 0.dp,
    )
    ReEndAdSlotVariant.InArticle -> ReEndAdSlotMetrics(
        width = null,
        maxWidth = null,
        minHeight = 250.dp,
        verticalPadding = 32.dp,
    )
}

/** La variante Sidebar se oculta en compacto, como en el CSS. */
internal fun reEndAdSlotVisible(variant: ReEndAdSlotVariant, compact: Boolean): Boolean =
    !(compact && variant == ReEndAdSlotVariant.Sidebar)

/**
 * Slot publicitario con espacio reservado (CLS = 0).
 *
 * El SDK de anuncios lo aporta el host en [content]; el componente garantiza
 * dimensiones, borde discontinuo, etiqueta `AD`/`SPONSORED` y ocultación del
 * sidebar en compacto. No colocar dentro de modales, formularios o checkout.
 *
 * @param variant Leaderboard (728×90), Sidebar (300×250) o InArticle (100 % × 250).
 * @param label etiqueta visible, por defecto `AD`.
 * @param content slot del anuncio; si falta, se muestra el placeholder.
 */
@Composable
fun ReEndAdSlot(
    variant: ReEndAdSlotVariant,
    modifier: Modifier = Modifier,
    label: String = "AD",
    content: (@Composable BoxScope.() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val density = LocalDensity.current
    val compact = with(density) {
        LocalWindowInfo.current.containerSize.width.toDp()
    } < ReEndBreakpoint.tablet
    if (!reEndAdSlotVisible(variant, compact)) return
    val metrics = reEndAdSlotMetrics(variant, compact)
    val dashed = PathEffect.dashPathEffect(floatArrayOf(6.dp.value, 6.dp.value))

    Box(
        modifier = modifier
            .then(if (metrics.width != null) Modifier.width(metrics.width) else Modifier.fillMaxWidth())
            .then(if (metrics.maxWidth != null) Modifier.widthIn(max = metrics.maxWidth) else Modifier)
            .heightIn(min = metrics.minHeight)
            .padding(vertical = metrics.verticalPadding)
            .background(colors.surface0)
            .drawBehind {
                drawRect(
                    color = colors.border.copy(alpha = 0.3f),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = dashed),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (content != null) {
            content()
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ReEndSpace.s1),
            ) {
                Text(
                    text = when (variant) {
                        ReEndAdSlotVariant.Leaderboard -> "LEADERBOARD AD — 728×90"
                        ReEndAdSlotVariant.Sidebar -> "SIDEBAR AD — 300×250"
                        ReEndAdSlotVariant.InArticle -> "IN-ARTICLE AD — 100% × 250"
                    },
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        letterSpacing = 0.12.em,
                    ),
                    color = colors.mutedForeground,
                )
            }
        }
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = Orbitron,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp,
                letterSpacing = 0.15.em,
            ),
            color = colors.mutedForeground,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, end = 8.dp),
        )
    }
}
