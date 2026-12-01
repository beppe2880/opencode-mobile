package com.selios.reend.components.utility

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndMotionDuration
import com.selios.reend.platform.ReEndClipboard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Fracción de scroll [0,1] a partir de posición y total desplazable. */
internal fun scrollProgressFraction(scrolled: Float, total: Float): Float =
    if (total > 0f) (scrolled / total).coerceIn(0f, 1f) else 0f

/**
 * Botón "copiar al portapapeles" ReEnd — portado de `CopyClipboard`.
 *
 * `inline-flex gap-1.5 px-3 py-1.5 bg-surface-2 border font-mono text-xs`,
 * hover `border-primary/30 text-primary`, transición de 150 ms; tras copiar
 * muestra `✓ Copied!` en verde durante [resetDelayMillis].
 */
@Composable
fun ReEndCopyClipboard(
    text: String,
    modifier: Modifier = Modifier,
    resetDelayMillis: Long = 2000L,
    onCopy: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val context = LocalContext.current
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    var copied by remember { mutableStateOf(false) }
    var copyCount by remember { mutableIntStateOf(0) }

    fun doCopy() {
        ReEndClipboard.copy(context, text = text)
        copied = true
        copyCount += 1
        onCopy?.invoke()
    }

    LaunchedEffect(copyCount) {
        if (copyCount > 0) {
            delay(resetDelayMillis)
            copied = false
        }
    }

    val colorSpec = tween<Color>(if (reduceMotion) 0 else ReEndDuration.fast, easing = ReEndEasing.sharp)
    val labelColor by animateColorAsState(
        targetValue = when {
            copied -> colors.green
            hovered -> colors.primary
            else -> colors.mutedForeground
        },
        animationSpec = colorSpec,
        label = "copyLabel",
    )
    val borderColor by animateColorAsState(
        targetValue = if (hovered) colors.primary.copy(alpha = 0.30f) else colors.border,
        animationSpec = colorSpec,
        label = "copyBorder",
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = { doCopy() },
            )
            .semantics { contentDescription = if (copied) "Copied!" else "Copy to clipboard" },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(0.dp))
                .background(colors.surface2)
                .border(1.dp, borderColor, RoundedCornerShape(0.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (copied) "✓" else "⎘",
                style = typography.mono.copy(fontSize = 10.sp, lineHeight = 12.sp, color = if (copied) colors.green else labelColor),
            )
            Text(
                text = if (copied) "Copied!" else "Copy",
                style = typography.mono.copy(fontSize = 12.sp, lineHeight = 16.sp, color = labelColor),
            )
        }
    }
}

/**
 * Botón "volver arriba" ReEnd — portado de `BackToTop`.
 *
 * Se muestra al superar [thresholdPx] de scroll, con entrada fade + slide de 8 dp
 * en 200 ms, y anima el desplazamiento a 0. Ubícalo en un `Box`
 * (p. ej. `Modifier.align(Alignment.BottomEnd).padding(24.dp)`).
 */
@Composable
fun ReEndBackToTop(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    thresholdPx: Int = 300,
    smooth: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val density = LocalDensity.current

    val visible by remember { derivedStateOf { scrollState.value > thresholdPx } }

    fun scrollToTop() {
        scope.launch {
            if (smooth && !reduceMotion) scrollState.animateScrollTo(0) else scrollState.scrollTo(0)
        }
    }

    val slidePx = with(density) { 8.dp.roundToPx() }
    val fadeSpec = tween<Float>(reEndMotionDuration(200), easing = ReEndEasing.cssEase)
    val slideSpec = tween<IntOffset>(reEndMotionDuration(200), easing = ReEndEasing.cssEase)
    val enter: EnterTransition = if (reduceMotion) {
        EnterTransition.None
    } else {
        fadeIn(fadeSpec) + slideInVertically(slideSpec) { slidePx }
    }
    // La web desmonta el botón al instante (`if (!visible) return null`), sin salida.
    val exit: ExitTransition = ExitTransition.None

    val colorSpec = tween<Color>(reEndMotionDuration(200), easing = ReEndEasing.sharp)
    val contentColor by animateColorAsState(
        targetValue = if (hovered) colors.primary else colors.mutedForeground,
        animationSpec = colorSpec,
        label = "backToTopColor",
    )
    val borderColor by animateColorAsState(
        targetValue = if (hovered) colors.primary.copy(alpha = 0.30f) else colors.border,
        animationSpec = colorSpec,
        label = "backToTopBorder",
    )

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = { scrollToTop() },
                )
                .semantics { contentDescription = "Back to top" },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(0.dp))
                    .background(colors.surface2)
                    .border(1.dp, borderColor, RoundedCornerShape(0.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "↑",
                    fontSize = 16.sp,
                    lineHeight = 16.sp,
                    color = contentColor,
                )
            }
        }
    }
}

/**
 * Barra de progreso de scroll ReEnd — portado de `ScrollProgress`.
 *
 * Barra fija superior cuyo ancho refleja la fracción de scroll con transición
 * de 100 ms.
 */
@Composable
fun ReEndScrollProgress(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    height: Dp = 2.dp,
) {
    val resolvedColor = if (color == Color.Unspecified) ReEndTheme.colors.primary else color
    val reduceMotion = ReEndTheme.reduceMotion

    val progress by remember {
        derivedStateOf {
            scrollProgressFraction(scrollState.value.toFloat(), scrollState.maxValue.toFloat())
        }
    }
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = if (reduceMotion) snap() else tween(ReEndDuration.instant, easing = ReEndEasing.sharp),
        label = "scrollProgress",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(animated, 0f..1f) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .background(resolvedColor),
        )
    }
}
