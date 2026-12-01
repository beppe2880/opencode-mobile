package com.selios.reend.components.feedback

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.selios.reend.components.core.reEndSafeArea
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Umbral en píxeles: arrastrar más allá descarta en lugar de hacer snap. */
private val DISMISS_THRESHOLD = 120.dp

/**
 * Bottom sheet portado de `BottomSheet`.
 *
 * Reproduce el original sin simplificar:
 * - scrim `bg-black/60` con fade de 300 ms;
 * - entrada/salida `translateY(100%) → 0` con `ease-out` 300 ms;
 * - arrastre del handle: > 120 dp descarta; con varios snap points hace snap al más
 *   cercano (fracciones de la altura de ventana);
 * - con un solo snap point la altura es la del contenido (`maxHeight`, 85 % por defecto);
 *   con varios, altura fija por snap y contenido con scroll;
 * - Escape / back dismiss, título y borde superior, handle `bg-border/50` 48×4.
 *
 * @param snapPoints fracciones de la altura de ventana (0..1). Por defecto `[0.5]`.
 * @param initialSnap índice inicial dentro de [snapPoints].
 * @param maxHeight altura máxima; por defecto 85 % de la ventana (`85vh`).
 * @param windowInsets insets aplicados al contenido; por defecto `WindowInsets.safeDrawing`
 *   (solo lados inferior y horizontales vía [reEndSafeArea], ya que la hoja está anclada abajo).
 * @param applyWindowInsets permite desactivar el padding de safe-area.
 */
@Composable
fun ReEndBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    snapPoints: List<Float> = listOf(0.5f),
    initialSnap: Int = 0,
    maxHeight: Dp? = null,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    applyWindowInsets: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val safeSnapPoints = remember(snapPoints) {
        snapPoints.ifEmpty { listOf(0.5f) }.map { it.coerceIn(0.05f, 1f) }
    }
    val multiSnap = safeSnapPoints.size > 1
    var activeIndex by remember { mutableIntStateOf(initialSnap.coerceIn(0, safeSnapPoints.lastIndex)) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    val hideOffset = remember { Animatable(1f) }

    Dialog(
        onDismissRequest = {
            if (!closing) {
                closing = true
                scope.launch {
                    hideOffset.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(if (reduceMotion) 0 else ReEndDuration.normal, easing = ReEndEasing.out),
                    )
                    onDismissRequest()
                }
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val screenHeight = this.maxHeight
            val limit = maxHeight ?: (screenHeight * 0.85f)
            val screenHeightPx = with(density) { screenHeight.toPx() }
            val thresholdPx = with(density) { DISMISS_THRESHOLD.toPx() }

            val targetFraction = if (multiSnap) safeSnapPoints[activeIndex.coerceIn(0, safeSnapPoints.lastIndex)] else 1f
            val animatedFraction by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = if (reduceMotion) snap() else tween(ReEndDuration.normal, easing = ReEndEasing.out),
                label = "sheetFraction",
            )
            val fixedHeight = (screenHeight * animatedFraction).coerceAtMost(limit)

            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                runCatching { focusRequester.requestFocus() }
                if (reduceMotion) hideOffset.snapTo(0f) else hideOffset.animateTo(0f, tween(ReEndDuration.normal, easing = ReEndEasing.out))
            }
            LaunchedEffect(initialSnap, safeSnapPoints.size) {
                activeIndex = initialSnap.coerceIn(0, safeSnapPoints.lastIndex)
            }

            fun requestClose() {
                if (closing) return
                closing = true
                scope.launch {
                    hideOffset.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(if (reduceMotion) 0 else ReEndDuration.normal, easing = ReEndEasing.out),
                    )
                    dragPx = 0f
                    onDismissRequest()
                }
            }

            fun settleAfterDrag() {
                if (dragPx > thresholdPx) {
                    requestClose()
                    return
                }
                if (multiSnap && dragPx > 0f) {
                    val snapHeightsPx = safeSnapPoints.map { it * screenHeightPx }
                    val current = activeIndex.coerceIn(0, safeSnapPoints.lastIndex)
                    val effective = snapHeightsPx[current] - dragPx
                    val closest = snapHeightsPx.indices.minByOrNull { abs(snapHeightsPx[it] - effective) }
                    if (closest != null) activeIndex = closest
                }
                val from = dragPx
                if (from > 0f) {
                    // Equivale a `transition-[transform,height] duration-300 ease-out`.
                    scope.launch {
                        if (reduceMotion) {
                            dragPx = 0f
                        } else {
                            animate(
                                initialValue = from,
                                targetValue = 0f,
                                animationSpec = tween(ReEndDuration.normal, easing = ReEndEasing.out),
                            ) { value, _ -> dragPx = value }
                        }
                    }
                }
            }

            val dragState = rememberDraggableState { delta ->
                dragPx = (dragPx + delta).coerceAtLeast(0f)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                            requestClose()
                            true
                        } else {
                            false
                        }
                    },
            ) {
                // Backdrop: siempre negro, independiente del tema.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.6f * (1f - hideOffset.value)))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { requestClose() },
                        ),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationY = hideOffset.value * screenHeightPx + dragPx
                        }
                        .drawBehind {
                            drawLine(
                                color = colors.border,
                                start = Offset(0f, 0f),
                                end = Offset(size.width, 0f),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                        .background(colors.surface1)
                        .then(if (multiSnap) Modifier.height(fixedHeight) else Modifier.heightIn(max = limit))
                        .then(
                            if (applyWindowInsets) {
                                Modifier.reEndSafeArea(
                                    windowInsets = windowInsets,
                                    sides = WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .focusRequester(focusRequester)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { /* consume clicks dentro del sheet */ }
                        .semantics { paneTitle = title ?: "Bottom sheet" },
                ) {
                    BottomSheetDragHandle(
                        modifier = Modifier.draggable(
                            state = dragState,
                            orientation = Orientation.Vertical,
                            onDragStopped = { settleAfterDrag() },
                        ),
                    )

                    title?.let {
                        Text(
                            text = it.uppercase(),
                            fontFamily = Orbitron,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            letterSpacing = 0.05.em,
                            color = colors.foreground,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ReEndSpace.s4)
                                .padding(bottom = ReEndSpace.s3)
                                .semantics { heading() },
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.border),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .then(if (multiSnap) Modifier.weight(1f) else Modifier)
                            .verticalScroll(rememberScrollState())
                            .padding(ReEndSpace.s4),
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomSheetDragHandle(modifier: Modifier = Modifier) {
    val colors = ReEndTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = ReEndSpace.s3)
            .semantics { contentDescription = "Drag to resize or dismiss" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(48.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.border.copy(alpha = colors.border.alpha * 0.5f)),
        )
    }
}
