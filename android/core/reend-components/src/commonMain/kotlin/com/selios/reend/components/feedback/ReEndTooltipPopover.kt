package com.selios.reend.components.feedback

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.selios.reend.components.core.ReEndPopupAlign
import com.selios.reend.components.core.ReEndPopupPositionProvider
import com.selios.reend.components.core.ReEndPopupSide
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.time.Clock

/** Lado al que se ancla un tooltip/popover respecto a su ancla. */
enum class ReEndOverlayPlacement { Top, Bottom, Left, Right }

/** Alineación en el eje transversal (`align` de radix Popover). */
enum class ReEndOverlayAlign { Start, Center, End }

/** Traducción de los enums públicos de feedback al provider común de core. */
internal fun ReEndOverlayPlacement.toReEndPopupSide(): ReEndPopupSide = when (this) {
    ReEndOverlayPlacement.Top -> ReEndPopupSide.Top
    ReEndOverlayPlacement.Bottom -> ReEndPopupSide.Bottom
    ReEndOverlayPlacement.Left -> ReEndPopupSide.Left
    ReEndOverlayPlacement.Right -> ReEndPopupSide.Right
}

internal fun ReEndOverlayAlign.toReEndPopupAlign(): ReEndPopupAlign = when (this) {
    ReEndOverlayAlign.Start -> ReEndPopupAlign.Start
    ReEndOverlayAlign.Center -> ReEndPopupAlign.Center
    ReEndOverlayAlign.End -> ReEndPopupAlign.End
}

/** Retardo de apertura del tooltip de radix (`delayDuration` por defecto = 700 ms). */
internal const val REEND_TOOLTIP_DELAY_MS = 700L

/** Ventana de `skipDelayDuration` de radix: si otro tooltip se cerró hace menos, abre al instante. */
internal const val REEND_TOOLTIP_SKIP_DELAY_MS = 300L

/** Tiempo que un tooltip revelado con un gesto táctil permanece visible antes de auto-ocultarse. */
internal const val REEND_TOOLTIP_TOUCH_HIDE_MS = 2_500L

/** `true` si algún gesto táctil (long-press y/o tap) puede revelar el tooltip. */
internal fun reEndTooltipTouchEnabled(
    showOnLongPress: Boolean,
    showOnTap: Boolean,
): Boolean = showOnLongPress || showOnTap

/** Marca de “nunca se cerró un tooltip” para [reEndTooltipOpenDelay]. */
internal const val REEND_TOOLTIP_NEVER_CLOSED = Long.MIN_VALUE

/**
 * Calcula el retardo de apertura con la semántica de `Tooltip.Provider` de Radix:
 * dentro de [skipDelayMillis] desde el último cierre, el siguiente tooltip abre sin espera.
 *
 * Función pura para poder probarla sin relojes de Android.
 */
internal fun reEndTooltipOpenDelay(
    delayMillis: Long,
    skipDelayMillis: Long,
    lastClosedUptimeMillis: Long,
    nowUptimeMillis: Long,
): Long {
    val base = delayMillis.coerceAtLeast(0L)
    if (base == 0L || skipDelayMillis <= 0L || lastClosedUptimeMillis == REEND_TOOLTIP_NEVER_CLOSED) {
        return base
    }
    val elapsed = nowUptimeMillis - lastClosedUptimeMillis
    return if (elapsed in 0L..skipDelayMillis) 0L else base
}

/**
 * Estado compartido de [ReEndTooltipProvider]: retardo por defecto y ventana de skip.
 * Los tooltips lo consultan sin crear dependencias de composición adicionales.
 */
@Stable
class ReEndTooltipProviderState(
    delayMillis: Long = REEND_TOOLTIP_DELAY_MS,
    skipDelayMillis: Long = REEND_TOOLTIP_SKIP_DELAY_MS,
) {
    var delayMillis by mutableLongStateOf(delayMillis.coerceAtLeast(0L))
    var skipDelayMillis by mutableLongStateOf(skipDelayMillis.coerceAtLeast(0L))

    internal var lastClosedUptimeMillis: Long = REEND_TOOLTIP_NEVER_CLOSED
        private set

    internal fun openDelay(
        baseDelayMillis: Long = delayMillis,
        nowUptimeMillis: Long = Clock.System.now().toEpochMilliseconds(),
    ): Long = reEndTooltipOpenDelay(
        delayMillis = baseDelayMillis,
        skipDelayMillis = skipDelayMillis,
        lastClosedUptimeMillis = lastClosedUptimeMillis,
        nowUptimeMillis = nowUptimeMillis,
    )

    internal fun markClosed(nowUptimeMillis: Long = Clock.System.now().toEpochMilliseconds()) {
        lastClosedUptimeMillis = nowUptimeMillis
    }
}

/** Provider activo, o `null` si el consumidor no usa [ReEndTooltipProvider]. */
val LocalReEndTooltipProvider = staticCompositionLocalOf<ReEndTooltipProviderState?> { null }

/**
 * Provider de tooltips compartido (equivalente a `TooltipProvider` de Radix).
 *
 * - [delayMillis]: retardo por defecto para los tooltips que no fijan uno propio.
 * - [skipDelayMillis]: ventana tras cerrar un tooltip en la que el siguiente abre al instante.
 *
 * Es opcional: sin provider, cada [ReEndTooltip] mantiene su retardo local de 700 ms.
 */
@Composable
fun ReEndTooltipProvider(
    delayMillis: Long = REEND_TOOLTIP_DELAY_MS,
    skipDelayMillis: Long = REEND_TOOLTIP_SKIP_DELAY_MS,
    content: @Composable () -> Unit,
) {
    val state = remember { ReEndTooltipProviderState(delayMillis, skipDelayMillis) }
    SideEffect {
        state.delayMillis = delayMillis.coerceAtLeast(0L)
        state.skipDelayMillis = skipDelayMillis.coerceAtLeast(0L)
    }
    CompositionLocalProvider(LocalReEndTooltipProvider provides state) {
        content()
    }
}

/**
 * Tooltip portado de `Tooltip` (radix): contenido que se muestra sobre el ancla al
 * hacer hover (escritorio), al recibir foco (teclado/lector de pantalla) o con un gesto
 * táctil (long-press y/o tap).
 *
 * Apertura con retardo, cierre inmediato, Escape para descartar y animación
 * fade/zoom + slide de 8 dp desde el lado opuesto. El gesto táctil se auto-oculta a los
 * [touchAutoHideMillis] (~2.5 s). El `pointerInput` del contenedor escucha en la fase
 * Main: si el ancla es un `clickable` propio, ese nodo consume primero el gesto y el
 * tooltip no se activa, evitando disparar ambos comportamientos.
 *
 * @param delayMillis retardo de apertura propio (700 ms por defecto). Si se deja el valor
 *   por defecto y hay [ReEndTooltipProvider], se usa el retardo del provider; un valor
 *   explícito distinto lo sobrescribe. El skip compartido se aplica en ambos casos.
 * @param sideOffset separación respecto al ancla (`sideOffset`, 4 dp por defecto).
 * @param align alineación transversal (`align` de Radix, centro por defecto).
 * @param flip permite invertir el lado si el tooltip no cabe (`avoidCollisions`).
 * @param shift recorta el tooltip a los bordes de la ventana (`shift` de Radix).
 * @param showOnLongPress revela el tooltip con long-press (táctil) y lo auto-oculta.
 * @param showOnTap revela el tooltip con un tap cuando el ancla no es clickable. Está
 *   desactivado por defecto para no competir con el click propio del ancla.
 * @param touchAutoHideMillis tiempo visible tras un gesto táctil (2.5 s por defecto).
 */
@Composable
fun ReEndTooltip(
    text: String,
    modifier: Modifier = Modifier,
    placement: ReEndOverlayPlacement = ReEndOverlayPlacement.Top,
    delayMillis: Long = REEND_TOOLTIP_DELAY_MS,
    sideOffset: Dp = 4.dp,
    align: ReEndOverlayAlign = ReEndOverlayAlign.Center,
    flip: Boolean = true,
    shift: Boolean = true,
    showOnLongPress: Boolean = true,
    showOnTap: Boolean = false,
    touchAutoHideMillis: Long = REEND_TOOLTIP_TOUCH_HIDE_MS,
    content: @Composable () -> Unit,
) {
    var anchorBounds by remember { mutableStateOf(IntRect.Zero) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var mounted by remember { mutableStateOf(false) }
    var touchOpen by remember { mutableStateOf(false) }
    var touchRevealId by remember { mutableIntStateOf(0) }
    val touchEnabled = reEndTooltipTouchEnabled(showOnLongPress = showOnLongPress, showOnTap = showOnTap)
    val touchHideMillis = touchAutoHideMillis.coerceAtLeast(0L)
    val reduceMotion = ReEndTheme.reduceMotion
    val provider = LocalReEndTooltipProvider.current
    val baseDelayMillis = when {
        provider == null -> delayMillis
        delayMillis != REEND_TOOLTIP_DELAY_MS -> delayMillis
        else -> provider.delayMillis
    }.coerceAtLeast(0L)

    LaunchedEffect(hovered, focused, touchOpen, baseDelayMillis, provider) {
        if (touchOpen) {
            visible = true
        } else if (focused) {
            visible = true
        } else if (hovered) {
            val openDelay = provider?.openDelay(baseDelayMillis) ?: baseDelayMillis.coerceAtLeast(0L)
            if (openDelay > 0L) delay(openDelay)
            visible = true
        } else {
            if (visible) provider?.markClosed()
            visible = false
        }
    }

    // Cada gesto incrementa touchRevealId: reinicia el auto-ocultado si ya estaba visible.
    LaunchedEffect(touchRevealId, touchHideMillis) {
        if (touchRevealId == 0) return@LaunchedEffect
        touchOpen = true
        delay(touchHideMillis)
        touchOpen = false
    }

    LaunchedEffect(visible) {
        if (visible) {
            mounted = true
        } else if (mounted) {
            delay(if (reduceMotion) 0L else ReEndDuration.fast.toLong())
            mounted = false
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { anchorBounds = it.boundsInWindow(clipBounds = false).toIntRect() }
            .hoverable(interaction)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    if (visible) provider?.markClosed()
                    visible = false
                    touchOpen = false
                    true
                } else {
                    false
                }
            }
            .then(
                if (touchEnabled) {
                    Modifier.pointerInput(showOnLongPress, showOnTap) {
                        // Se observa en la fase Initial: un botón hijo consume el gesto
                        // en Main y, sin esto, el long-press nunca llegaba al tooltip.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val releasedInTime = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                var pressed = true
                                while (pressed) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    pressed = event.changes.any { it.pressed }
                                }
                                true
                            }
                            if (releasedInTime == null) {
                                if (showOnLongPress) touchRevealId++
                            } else if (showOnTap) {
                                touchRevealId++
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }

    if (mounted) {
        Popup(
            popupPositionProvider = ReEndPopupPositionProvider(
                anchor = anchorBounds,
                side = placement.toReEndPopupSide(),
                align = align.toReEndPopupAlign(),
                sideOffsetPx = with(LocalDensity.current) { sideOffset.roundToPx() },
                flip = flip,
                shift = shift,
            ),
            onDismissRequest = {
                if (visible) provider?.markClosed()
                visible = false
                touchOpen = false
            },
            properties = PopupProperties(
                focusable = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
        ) {
            ReEndOverlayContent(text = text, placement = placement, visible = visible)
        }
    }
}

/**
 * Resuelve el ancla efectiva del popover: un [anchorBounds] explícito gana; sin él
 * se usa el rectángulo medido del trigger. Ambos están en coordenadas de ventana.
 */
internal fun reEndPopoverAnchor(anchorBounds: Rect?, triggerBounds: IntRect): IntRect {
    if (anchorBounds == null || anchorBounds == Rect.Zero) return triggerBounds
    return anchorBounds.toIntRect()
}

/**
 * Popover portado de `Popover` (radix): panel anclado a un `trigger`, controlado por
 * [expanded]. Se cierra con clic fuera o back press.
 *
 * El panel se ancla al `trigger` por defecto. Para anclarlo a **otro** elemento
 * (equivalente a `PopoverAnchor` de Radix), pasa [anchorBounds] con el rectángulo en
 * coordenadas de ventana de ese elemento:
 *
 * ```kotlin
 * var avatarBounds by remember { mutableStateOf<Rect?>(null) }
 * Avatar(
 *     modifier = Modifier.onGloballyPositioned {
 *         avatarBounds = it.boundsInWindow(clipBounds = false)
 *     },
 * )
 * ReEndPopover(
 *     expanded = open,
 *     onDismissRequest = { open = false },
 *     anchorBounds = avatarBounds,
 *     trigger = { IconButton(onClick = { open = true }) { … } },
 * ) {
 *     Text("Panel anclado al avatar")
 * }
 * ```
 *
 * Si [anchorBounds] es `null` (o el elemento aún no se ha medido, `Rect.Zero`), se
 * usa el trigger como fallback. [ReEndTheme.reduceMotion] sigue desactivando el
 * fade/deslizamiento del panel.
 *
 * @param align alineación en el eje transversal (`align`, centro por defecto).
 * @param sideOffset separación respecto al ancla (`sideOffset`, 6 dp por defecto).
 * @param flip invierte el lado cuando el panel no cabe (`avoidCollisions`).
 * @param shift recorta el panel a los bordes de la ventana (`shift` de Radix).
 * @param anchorBounds ancla opcional en coordenadas de ventana (`boundsInWindow`).
 *   Tiene prioridad sobre el trigger.
 */
@Composable
fun ReEndPopover(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    placement: ReEndOverlayPlacement = ReEndOverlayPlacement.Bottom,
    align: ReEndOverlayAlign = ReEndOverlayAlign.Center,
    sideOffset: Dp = 6.dp,
    flip: Boolean = true,
    shift: Boolean = true,
    anchorBounds: Rect? = null,
    trigger: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)
    var triggerBounds by remember { mutableStateOf(IntRect.Zero) }
    val effectiveAnchor = reEndPopoverAnchor(anchorBounds, triggerBounds)
    var mounted by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    val reduceMotion = ReEndTheme.reduceMotion

    LaunchedEffect(expanded) {
        if (expanded) {
            shown = true
            mounted = true
        } else if (mounted) {
            delay(if (reduceMotion) 0L else ReEndDuration.fast.toLong())
            mounted = false
        }
    }

    Box(
        modifier = modifier.onGloballyPositioned { triggerBounds = it.boundsInWindow(clipBounds = false).toIntRect() },
    ) {
        trigger()
    }

    if (mounted) {
        Popup(
            popupPositionProvider = ReEndPopupPositionProvider(
                anchor = effectiveAnchor,
                side = placement.toReEndPopupSide(),
                align = align.toReEndPopupAlign(),
                sideOffsetPx = with(LocalDensity.current) { sideOffset.roundToPx() },
                flip = flip,
                shift = shift,
            ),
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
        ) {
            val progress by animateFloatAsState(
                targetValue = if (expanded && shown) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (reduceMotion) 0 else if (expanded) {
                        ReEndKeyframe.FadeInUp.durationMillis
                    } else {
                        ReEndDuration.fast
                    },
                    easing = if (expanded) ReEndEasing.default else ReEndEasing.cssEase,
                ),
                label = "popoverProgress",
            )
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = progress
                        // `fade-in-up` solo en apertura; la salida web es únicamente `fade-out`.
                        translationY = if (expanded) (1f - progress) * 16.dp.toPx() else 0f
                    }
                    .widthIn(min = 200.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black,
                        spotColor = Color.Black,
                    )
                    .clip(shape)
                    .background(colors.surface2, shape)
                    .border(1.dp, colors.border, shape)
                    .padding(ReEndSpace.s4),
            ) { content() }
        }
    }
}

@Composable
private fun ReEndOverlayContent(
    text: String,
    placement: ReEndOverlayPlacement,
    visible: Boolean,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)
    val reduceMotion = ReEndTheme.reduceMotion
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (visible && shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.cssEase,
        ),
        label = "tooltipProgress",
    )

    val slidePx = with(LocalDensity.current) { 8.dp.toPx() }
    Box(
        modifier = Modifier
            .graphicsLayer {
                alpha = progress
                scaleX = 0.95f + 0.05f * progress
                scaleY = 0.95f + 0.05f * progress
                when (placement) {
                    ReEndOverlayPlacement.Bottom -> translationY = (1f - progress) * -slidePx
                    ReEndOverlayPlacement.Top -> translationY = (1f - progress) * slidePx
                    ReEndOverlayPlacement.Left -> translationX = (1f - progress) * slidePx
                    ReEndOverlayPlacement.Right -> translationX = (1f - progress) * -slidePx
                }
            }
            .shadow(
                elevation = 6.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(shape)
            .background(colors.surface2, shape)
            .border(1.dp, colors.border, shape)
            .semantics { contentDescription = text }
            .padding(horizontal = ReEndSpace.s3, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = ReEndTheme.typography.caption,
            color = colors.foreground,
        )
    }
}

private fun androidx.compose.ui.geometry.Rect.toIntRect(): IntRect = IntRect(
    left = left.roundToInt(),
    top = top.roundToInt(),
    right = right.roundToInt(),
    bottom = bottom.roundToInt(),
)
