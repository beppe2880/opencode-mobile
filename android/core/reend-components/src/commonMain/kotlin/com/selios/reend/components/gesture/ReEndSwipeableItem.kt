package com.selios.reend.components.gesture

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.platform.LocalReEndHaptics
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Variante visual de una acción revelada por swipe. */
enum class ReEndSwipeActionVariant { Delete, Archive, Custom }

/**
 * Acción revelada al deslizar el elemento.
 *
 * [backgroundColor]/[textColor] permiten reproducir el `bgClass` libre de la web para
 * `variant = Custom` (en Compose no se pueden pasar clases Tailwind).
 */
class ReEndSwipeAction(
    val label: String,
    val variant: ReEndSwipeActionVariant = ReEndSwipeActionVariant.Custom,
    val onTrigger: () -> Unit,
    val backgroundColor: Color? = null,
    val textColor: Color? = null,
)

private val DefaultRevealWidth = 80.dp
private val DefaultTriggerWidth = 160.dp
private val OverscrollSlack = 40.dp
private val ActionWidth = 80.dp // `w-20`
private const val SettleMillis = 200 // `duration-200`

/** Límite máximo de desplazamiento del swipe, considerando la dirección permitida. */
internal fun clampSwipe(delta: Float, maxSwipe: Float, allowLeft: Boolean, allowRight: Boolean): Float {
    var next = delta
    if (next < 0f && !allowLeft) next = 0f
    if (next > 0f && !allowRight) next = 0f
    return next.coerceIn(-maxSwipe, maxSwipe)
}

/**
 * Elemento deslizable de ReEnd, portado de `SwipeableItem`.
 *
 * Revela acciones al deslizar: `leftSwipeAction` (deslizar a la izquierda, aparece a la
 * derecha) y `rightSwipeAction` (deslizar a la derecha, aparece a la izquierda). Superado
 * [triggerThreshold] se auto-dispara la acción al soltar. Incluye haptics y acciones
 * alternativas de accesibilidad (custom actions).
 *
 * Paridad web: las acciones miden siempre 80 dp (`w-20`, independiente del umbral), la
 * etiqueta es Orbitron 12 sp normal (sin tracking) y el contenido vuelve a su sitio con
 * una transición de 200 ms.
 */
@Composable
fun ReEndSwipeableItem(
    modifier: Modifier = Modifier,
    leftSwipeAction: ReEndSwipeAction? = null,
    rightSwipeAction: ReEndSwipeAction? = null,
    revealThreshold: Dp = DefaultRevealWidth,
    triggerThreshold: Dp = DefaultTriggerWidth,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val haptics = LocalReEndHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val offsetX = remember { Animatable(0f) }
    val revealFired = remember { mutableStateOf(false) }
    val triggerFired = remember { mutableStateOf(false) }

    val revealPx = with(density) { revealThreshold.toPx() }
    val triggerPx = with(density) { triggerThreshold.toPx() }
    val maxSwipePx = triggerPx + with(density) { OverscrollSlack.toPx() }

    val currentLeft = rememberUpdatedState(leftSwipeAction)
    val currentRight = rememberUpdatedState(rightSwipeAction)

    fun actionBg(variant: ReEndSwipeActionVariant): Color = when (variant) {
        ReEndSwipeActionVariant.Delete -> colors.destructive
        // `bg-surface-2`
        ReEndSwipeActionVariant.Archive,
        ReEndSwipeActionVariant.Custom -> colors.surface2
    }

    fun actionFg(variant: ReEndSwipeActionVariant): Color = when (variant) {
        // `text-white` → --ef-white (no pure white).
        ReEndSwipeActionVariant.Delete -> colors.white
        // `text-[#4DA8DA]`
        ReEndSwipeActionVariant.Archive -> colors.chart6
        // `text-foreground`
        ReEndSwipeActionVariant.Custom -> colors.foreground
    }

    Box(modifier.clipToBounds()) {
        // Acción derecha (revelada al deslizar a la izquierda). `matchParentSize` se
        // mide después del contenido, de modo que la altura del padre la define el
        // contenido (igual que el flujo normal de la web) y no `fillMaxSize`.
        currentLeft.value?.let { action ->
            val bg = action.backgroundColor ?: actionBg(action.variant)
            val fg = action.textColor ?: actionFg(action.variant)
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(ActionWidth)
                        .background(bg)
                        .then(
                            // `border-l border-[#4DA8DA]/30` solo para archive.
                            if (action.variant == ReEndSwipeActionVariant.Archive && action.backgroundColor == null) {
                                Modifier.drawBehind {
                                    drawLine(
                                        color = colors.chart6.copy(alpha = 0.3f),
                                        start = Offset(0.5.dp.toPx(), 0f),
                                        end = Offset(0.5.dp.toPx(), size.height),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                }
                            } else {
                                Modifier
                            },
                        )
                        .semantics { contentDescription = action.label },
                    contentAlignment = Alignment.Center,
                ) {
                    ActionLabel(action.label, fg)
                }
            }
        }

        // Acción izquierda (revelada al deslizar a la derecha).
        currentRight.value?.let { action ->
            val bg = action.backgroundColor ?: actionBg(action.variant)
            val fg = action.textColor ?: actionFg(action.variant)
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterStart) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(ActionWidth)
                        .background(bg)
                        .then(
                            if (action.variant == ReEndSwipeActionVariant.Archive && action.backgroundColor == null) {
                                Modifier.drawBehind {
                                    drawLine(
                                        color = colors.chart6.copy(alpha = 0.3f),
                                        start = Offset(0.5.dp.toPx(), 0f),
                                        end = Offset(0.5.dp.toPx(), size.height),
                                        strokeWidth = 1.dp.toPx(),
                                    )
                                }
                            } else {
                                Modifier
                            },
                        )
                        .semantics { contentDescription = action.label },
                    contentAlignment = Alignment.Center,
                ) {
                    ActionLabel(action.label, fg)
                }
            }
        }

        // Contenido deslizable: define el tamaño del componente (la web no fuerza
        // `h-full`; solo la capa interna ocupa el ancho).
        Box(
            Modifier
                .fillMaxWidth()
                // El layer va ANTES del fondo: si el background queda fuera,
                // la fila se desplaza pero su fondo sigue tapando las acciones.
                .graphicsLayer { translationX = offsetX.value }
                .background(colors.surface1)
                .pointerInput(enabled, revealPx, triggerPx, maxSwipePx) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = {
                            revealFired.value = false
                            triggerFired.value = false
                        },
                        onHorizontalDrag = { change, delta ->
                            val next = clampSwipe(
                                delta = offsetX.value + delta,
                                maxSwipe = maxSwipePx,
                                allowLeft = currentLeft.value != null,
                                allowRight = currentRight.value != null,
                            )
                            val absNext = abs(next)
                            if (absNext >= revealPx && !revealFired.value) {
                                revealFired.value = true
                                // navigator.vibrate(10)
                                haptics?.selection()
                            }
                            if (absNext >= triggerPx && !triggerFired.value) {
                                triggerFired.value = true
                                // navigator.vibrate(20)
                                haptics?.confirm()
                            }
                            // Mientras se arrastra no hay transición (`transition-none`).
                            scope.launch { offsetX.snapTo(next) }
                            change.consume()
                        },
                        onDragEnd = {
                            val delta = offsetX.value
                            if (abs(delta) >= triggerPx) {
                                if (delta < 0f) currentLeft.value?.onTrigger()
                                else if (delta > 0f) currentRight.value?.onTrigger()
                            }
                            scope.launch {
                                offsetX.animateTo(
                                    0f,
                                    tween(SettleMillis, easing = ReEndEasing.sharp),
                                )
                            }
                        },
                        onDragCancel = {
                            // La web usa el mismo `handlePointerUp` en `onPointerCancel`.
                            val delta = offsetX.value
                            if (abs(delta) >= triggerPx) {
                                if (delta < 0f) currentLeft.value?.onTrigger()
                                else if (delta > 0f) currentRight.value?.onTrigger()
                            }
                            scope.launch {
                                offsetX.animateTo(
                                    0f,
                                    tween(SettleMillis, easing = ReEndEasing.sharp),
                                )
                            }
                        },
                    )
                }
                .semantics {
                    val actions = buildList {
                        currentLeft.value?.let {
                            add(CustomAccessibilityAction(it.label) { it.onTrigger(); true })
                        }
                        currentRight.value?.let {
                            add(CustomAccessibilityAction(it.label) { it.onTrigger(); true })
                        }
                    }
                    if (actions.isNotEmpty()) customActions = actions
                },
        ) {
            content()
        }
    }
}

@Composable
private fun ActionLabel(label: String, color: Color) {
    Text(
        text = label.uppercase(),
        style = TextStyle(
            fontFamily = Orbitron,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            color = color,
        ),
    )
}
