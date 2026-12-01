package com.selios.reend.components.data

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndTheme

/** Ancho relativo de una línea de skeleton (`full`/`3/4`/`1/2`/`1/3`/`1/4`). */
enum class ReEndSkeletonWidth { Full, ThreeQuarters, Half, Third, Quarter }

/** Alto de una línea de skeleton (`xs`/`sm`/`md`/`lg`). */
enum class ReEndSkeletonHeight { Xs, Sm, Md, Lg }

/** Tamaño de un avatar de skeleton (`xs`/`sm`/`md`/`lg`/`xl`). */
enum class ReEndSkeletonAvatarSize { Xs, Sm, Md, Lg, Xl }

/** Relación de aspecto de una imagen de skeleton. */
enum class ReEndSkeletonAspectRatio { Video, Square, Portrait }

/**
 * `.animate-skeleton` declara `animation: skeletonShimmer 1.5s infinite` sin
 * timing-function, por lo que el navegador aplica `ease`
 * (`cubic-bezier(0.25, 0.1, 0.25, 1)`), no `linear`. El catálogo
 * ([com.selios.reend.foundation.theme.ReEndMotionSpecs.skeletonShimmer])
 * conserva esa duración y curva.
 */

val ReEndSkeletonWidth.fraction: Float
    get() = when (this) {
        ReEndSkeletonWidth.Full -> 1f
        ReEndSkeletonWidth.ThreeQuarters -> 0.75f
        ReEndSkeletonWidth.Half -> 0.5f
        ReEndSkeletonWidth.Third -> 1f / 3f
        ReEndSkeletonWidth.Quarter -> 0.25f
    }

val ReEndSkeletonHeight.dp: Dp
    get() = when (this) {
        ReEndSkeletonHeight.Xs -> 8.dp
        ReEndSkeletonHeight.Sm -> 12.dp
        ReEndSkeletonHeight.Md -> 16.dp
        ReEndSkeletonHeight.Lg -> 24.dp
    }

val ReEndSkeletonAvatarSize.dp: Dp
    get() = when (this) {
        ReEndSkeletonAvatarSize.Xs -> 24.dp
        ReEndSkeletonAvatarSize.Sm -> 32.dp
        ReEndSkeletonAvatarSize.Md -> 40.dp
        ReEndSkeletonAvatarSize.Lg -> 56.dp
        ReEndSkeletonAvatarSize.Xl -> 80.dp
    }

val ReEndSkeletonAspectRatio.ratio: Float
    get() = when (this) {
        ReEndSkeletonAspectRatio.Video -> 16f / 9f
        ReEndSkeletonAspectRatio.Square -> 1f
        ReEndSkeletonAspectRatio.Portrait -> 3f / 4f
    }

/**
 * Fondo de skeleton con shimmer. Cuando `animated` es falso (reduce-motion) el
 * skeleton queda estático.
 */
@Composable
private fun Modifier.skeletonShimmer(
    base: Color,
    highlight: Color,
    animated: Boolean,
): Modifier {
    if (!animated) return background(base)
    val transition = rememberInfiniteTransition(label = "skeleton-shimmer")
    // CSS: background-size 200% (imagen de 2×ancho), background-position
    // -200% → 200%, 1.5s ease. Con una imagen de 2W, `background-position`
    // -200%/+200% equivalen a desplazar su borde izquierdo de +2W a -2W.
    // El degradado tiene 3 paradas (base, highlight al 50%, base) a lo ancho
    // de 2W, por lo que el highlight recorre exactamente 4W como en la web.
    val shift by transition.animateFloat(
        initialValue = 1f,
        targetValue = -1f,
        // shimmer normativo del catálogo: 1.5 s + `ease`, Restart.
        animationSpec = ReEndMotionSpecs.loopSpec(ReEndKeyframe.SkeletonShimmer),
        label = "shift",
    )
    return this
        .background(base)
        .drawWithCache {
            val gradientWidth = 2f * size.width
            val startX = shift * gradientWidth
            val brush = Brush.linearGradient(
                colors = listOf(base, highlight, base),
                start = Offset(startX, 0f),
                end = Offset(startX + gradientWidth, 0f),
            )
            onDrawBehind { drawRect(brush = brush) }
        }
}

/** Línea de skeleton (`SkeletonLine`). */
@Composable
fun ReEndSkeletonLine(
    modifier: Modifier = Modifier,
    width: ReEndSkeletonWidth = ReEndSkeletonWidth.Full,
    height: ReEndSkeletonHeight = ReEndSkeletonHeight.Md,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    Box(
        modifier = modifier
            .fillMaxWidth(width.fraction)
            .height(height.dp)
            .skeletonShimmer(colors.surface1, colors.surface2, animated = !reduceMotion)
            .semantics { hideFromAccessibility() },
    )
}

/** Bloque de texto de skeleton con anchos alternados (`SkeletonText`). */
@Composable
fun ReEndSkeletonText(
    modifier: Modifier = Modifier,
    lines: Int = 3,
) {
    val widths = listOf(
        ReEndSkeletonWidth.Full,
        ReEndSkeletonWidth.ThreeQuarters,
        ReEndSkeletonWidth.Full,
        ReEndSkeletonWidth.Half,
        ReEndSkeletonWidth.ThreeQuarters,
    )
    Column(
        modifier = modifier.semantics { hideFromAccessibility() },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(lines) { index ->
            ReEndSkeletonLine(
                width = widths[index % widths.size],
                height = ReEndSkeletonHeight.Sm,
            )
        }
    }
}

/** Avatar de skeleton (`SkeletonAvatar`). */
@Composable
fun ReEndSkeletonAvatar(
    modifier: Modifier = Modifier,
    size: ReEndSkeletonAvatarSize = ReEndSkeletonAvatarSize.Md,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(ReEndClipCornerShape(8.dp))
            .skeletonShimmer(colors.surface1, colors.surface2, animated = !reduceMotion)
            .semantics { hideFromAccessibility() },
    )
}

/** Tarjeta de skeleton (`SkeletonCard`). */
@Composable
fun ReEndSkeletonCard(
    modifier: Modifier = Modifier,
    showAvatar: Boolean = false,
    lines: Int = 3,
) {
    val colors = ReEndTheme.colors
    Column(
        modifier = modifier
            .background(colors.surface1)
            .border(1.dp, colors.border, RoundedCornerShape(0.dp))
            .padding(16.dp)
            .semantics { hideFromAccessibility() },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showAvatar) {
                ReEndSkeletonAvatar(size = ReEndSkeletonAvatarSize.Md)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReEndSkeletonLine(width = ReEndSkeletonWidth.ThreeQuarters, height = ReEndSkeletonHeight.Md)
                ReEndSkeletonLine(width = ReEndSkeletonWidth.Half, height = ReEndSkeletonHeight.Sm)
            }
        }
        ReEndSkeletonText(lines = lines)
        ReEndSkeletonLine(width = ReEndSkeletonWidth.Third, height = ReEndSkeletonHeight.Xs)
    }
}

/** Imagen de skeleton (`SkeletonImage`) con relación de aspecto. */
@Composable
fun ReEndSkeletonImage(
    modifier: Modifier = Modifier,
    aspectRatio: ReEndSkeletonAspectRatio = ReEndSkeletonAspectRatio.Video,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio.ratio)
            .skeletonShimmer(colors.surface1, colors.surface2, animated = !reduceMotion)
            .semantics { hideFromAccessibility() },
    )
}

/** Fila de tabla de skeleton (`SkeletonTableRow`). */
@Composable
fun ReEndSkeletonTableRow(
    modifier: Modifier = Modifier,
    columns: Int = 4,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .semantics { hideFromAccessibility() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // En la web cada línea lleva `flex-1` (`flex: 1 1 0%`) ADEMÁS de
        // `w-1/4`/`w-full`; flex-basis 0 anula el width, así que las columnas
        // quedan equitativas. No se debe ponderar 0.25 la primera.
        repeat(columns) {
            ReEndSkeletonLine(
                width = ReEndSkeletonWidth.Full,
                height = ReEndSkeletonHeight.Sm,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
