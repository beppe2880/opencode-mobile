package com.selios.reend.components.core

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndTheme

/** Tamaños de track del `Progress` React (`sm/md/lg`). */
enum class ReEndProgressSize { Sm, Md, Lg }

/** Variantes de color del relleno del `Progress` React (`default/success/danger/info`). */
enum class ReEndProgressVariant { Default, Success, Danger, Info }

internal fun reEndProgressTrackHeight(size: ReEndProgressSize): Dp = when (size) {
    ReEndProgressSize.Sm -> 4.dp
    ReEndProgressSize.Md -> 6.dp
    ReEndProgressSize.Lg -> 10.dp
}

internal fun reEndProgressFillColor(colors: ReEndColors, variant: ReEndProgressVariant): Color = when (variant) {
    ReEndProgressVariant.Default -> colors.primary
    ReEndProgressVariant.Success -> colors.green
    ReEndProgressVariant.Danger -> colors.destructive
    ReEndProgressVariant.Info -> colors.blue
}

/** Recorta el valor a 0..100. `null` (o fuera de rango) representa estado indeterminado. */
internal fun clampProgress(value: Int?): Int? = value?.coerceIn(0, 100)

/**
 * Igual que [clampProgress], pero conserva decimales porque la API web acepta
 * `number`. `null` representa el estado indeterminado.
 */
internal fun clampProgressPercent(value: Number?): Float? =
    value?.toFloat()?.coerceIn(0f, 100f)

/** Formatea el porcentaje como JavaScript (`42` → `42%`, `42.5` → `42.5%`). */
internal fun formatProgressLabel(value: Float): String =
    if (value == value.toInt().toFloat()) "${value.toInt()}%" else "$value%"

private val ProgressShape = RoundedCornerShape(0.dp)

/**
 * Barra de progreso ReEnd — portada de `Progress`.
 *
 * [value] en 0..100 determina el avance; `null` produce el estado indeterminado (shimmer).
 * [showLabel] muestra el porcentaje alineado a la derecha. Respeta [ReEndTheme.reduceMotion].
 */
@Composable
fun ReEndProgress(
    modifier: Modifier = Modifier,
    value: Number? = null,
    showLabel: Boolean = false,
    size: ReEndProgressSize = ReEndProgressSize.Sm,
    variant: ReEndProgressVariant = ReEndProgressVariant.Default,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val height = reEndProgressTrackHeight(size)
    val clamped = clampProgressPercent(value)

    val fillSpec = tween<Float>(
        durationMillis = if (reduceMotion) 0 else ReEndDuration.slow,
        easing = ReEndEasing.smooth,
    )
    val fraction = animateFloatAsState(
        targetValue = (clamped ?: 0f) / 100f,
        animationSpec = fillSpec,
        label = "progressFill",
    ).value
    // `transition-all 500ms ease-smooth` también anima el color al cambiar de variante.
    val fillColor by animateColorAsState(
        targetValue = reEndProgressFillColor(colors, variant),
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.slow,
            easing = ReEndEasing.smooth,
        ),
        label = "progressFillColor",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        if (showLabel && clamped != null) {
            Text(
                text = formatProgressLabel(clamped),
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    // `text-[11px]` hereda 1.5 (16.5px) de Tailwind.
                    lineHeight = 16.5.sp,
                    color = colors.mutedForeground,
                ),
                textAlign = TextAlign.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(ProgressShape)
                .background(colors.surface3)
                .semantics {
                    if (clamped != null) {
                        progressBarRangeInfo =
                            ProgressBarRangeInfo(clamped / 100f, 0f..1f, 0)
                    } else {
                        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    }
                },
        ) {
            if (clamped == null) {
                ReEndProgressShimmer(Modifier.fillMaxSize())
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction)
                        .background(fillColor),
                )
            }
        }
    }
}

/** Shimmer indeterminado (`animate-skeleton`): gradiente `surface-1 → surface-2 → surface-1`. */
@Composable
private fun ReEndProgressShimmer(modifier: Modifier = Modifier) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion

    val transition = if (reduceMotion) null else rememberInfiniteTransition(label = "progressShimmer")
    // `.animate-skeleton`: background-size 200% (imagen 2W), background-position
    // -200% → 200% y 1.5s ease. La imagen de 2W se desplaza de +2W a -2W y el
    // highlight central recorre 4W, igual que en CSS.
    val offset = transition?.animateFloat(
        initialValue = 1f,
        targetValue = -1f,
        animationSpec = ReEndMotionSpecs.loopSpec(ReEndKeyframe.SkeletonShimmer),
        label = "shimmerOffset",
    )?.value ?: 0f

    Box(
        modifier = modifier.drawBehind {
            if (reduceMotion) {
                drawRect(color = colors.surface1)
                return@drawBehind
            }
            val gradientWidth = 2f * size.width
            val startX = offset * gradientWidth
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(colors.surface1, colors.surface2, colors.surface1),
                    start = Offset(startX, 0f),
                    end = Offset(startX + gradientWidth, 0f),
                ),
            )
        },
    )
}
