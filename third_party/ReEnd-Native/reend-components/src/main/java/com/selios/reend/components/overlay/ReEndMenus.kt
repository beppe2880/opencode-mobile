package com.selios.reend.components.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.selios.reend.components.core.ReEndPopupAlign
import com.selios.reend.components.core.ReEndPopupPositionProvider
import com.selios.reend.components.core.ReEndPopupSide
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndShadows
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Variante de ítem de menú: normal o destructivo (rojo). */
enum class ReEndMenuVariant { Default, Danger }

/** Alineación horizontal del panel respecto al trigger (`align` de radix). */
enum class ReEndMenuAlign { Start, Center, End }

internal fun ReEndMenuAlign.toReEndPopupAlign(): ReEndPopupAlign = when (this) {
    ReEndMenuAlign.Start -> ReEndPopupAlign.Start
    ReEndMenuAlign.Center -> ReEndPopupAlign.Center
    ReEndMenuAlign.End -> ReEndPopupAlign.End
}

/** Ítem de menú compartido por `ReEndDropdown` y `ReEndContextMenu`. */
class ReEndMenuItem(
    val label: String,
    val shortcut: String? = null,
    val variant: ReEndMenuVariant = ReEndMenuVariant.Default,
    val disabled: Boolean = false,
    val onClick: () -> Unit = {},
)

/** Grupo de ítems con etiqueta opcional. */
class ReEndMenuGroup(
    val label: String? = null,
    val items: List<ReEndMenuItem>,
)

internal fun normalizeMenuGroups(
    groups: List<ReEndMenuGroup>?,
    items: List<ReEndMenuItem>?,
): List<ReEndMenuGroup> = when {
    groups != null -> groups
    items != null -> listOf(ReEndMenuGroup(items = items))
    else -> emptyList()
}

/**
 * Resuelve el estado visible de un menú controlado/no controlado.
 * `expanded != null` (controlado) siempre gana; `null` usa el estado interno.
 * Función pura para probar el contrato sin composición.
 */
internal fun reEndMenuExpanded(expanded: Boolean?, internalExpanded: Boolean): Boolean =
    expanded ?: internalExpanded

/** Estado siguiente de un trigger de menú: un tap alterna abierto/cerrado. */
internal fun reEndMenuToggle(currentExpanded: Boolean): Boolean = !currentExpanded

/**
 * Menú desplegable ReEnd — portado de `Dropdown` (popover anclado al `trigger`).
 *
 * `min-w-[180px]`, `bg-surface-2`, borde, sombra `0 16px 48px rgba(0,0,0,.5)`,
 * `py-1`, separadores `border-t my-1`, labels Orbitron 10 px `tracking-[0.12em]`
 * y entrada fade + zoom de 150 ms (salida 100 ms).
 *
 * ## Contrato del trigger
 *
 * El slot `trigger` puede contener un control con su propio `clickable` (por ejemplo
 * [com.selios.reend.components.core.ReEndButton]). La apertura se detecta en
 * [PointerEventPass.Initial]: el `down` y el `up` se consumen antes de que el
 * `clickable` interno los vea, de modo que el menú abre sin ejecutar además la acción
 * del trigger. Como contrapartida, el área del trigger es de un solo tap: no propaga
 * gestos de arrastre/scroll a sus hijos. La activación por teclado y accesibilidad
 * sigue disponible en el nodo (`Role.Button` + `stateDescription`).
 *
 * ## Estado controlado (opcional)
 *
 * Sin [expanded] el componente gestiona su propio estado (no controlado) y el
 * trigger lo alterna. Si se pasa [expanded] (`true`/`false`) el estado lo posee el
 * llamador: el componente solo notifica las peticiones por [onExpandedChange] y no
 * modifica su copia interna. Pasar [expanded] sin [onExpandedChange] deja el menú en
 * modo solo lectura (no se puede abrir ni cerrar desde la UI).
 *
 * @param expanded estado controlado; `null` = no controlado (por defecto).
 * @param onExpandedChange recibe la petición de apertura/cierre del trigger o del
 *   cierre por fuera/back/Escape.
 */
@Composable
fun ReEndDropdown(
    modifier: Modifier = Modifier,
    groups: List<ReEndMenuGroup>? = null,
    items: List<ReEndMenuItem>? = null,
    align: ReEndMenuAlign = ReEndMenuAlign.Start,
    sideOffset: Dp = 4.dp,
    expanded: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    trigger: @Composable () -> Unit,
) {
    val normalized = remember(groups, items) { normalizeMenuGroups(groups, items) }
    var internalExpanded by remember { mutableStateOf(false) }
    val isExpanded = reEndMenuExpanded(expanded, internalExpanded)
    var anchor by remember { mutableStateOf(IntRect.Zero) }
    val triggerInteraction = remember { MutableInteractionSource() }

    // Petición única de cambio: actualiza el estado interno solo en modo no controlado
    // y siempre informa al llamador. `rememberUpdatedState` evita reiniciar el gesto
    // de puntero en cada recomposición.
    val requestExpanded: (Boolean) -> Unit = { next ->
        if (expanded == null) internalExpanded = next
        onExpandedChange?.invoke(next)
    }
    val currentRequestExpanded = rememberUpdatedState(requestExpanded)
    val currentExpanded = rememberUpdatedState(isExpanded)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .onGloballyPositioned { anchor = it.boundsInWindow(clipBounds = false).toIntRect() }
                .reEndFocusVisible(
                    interactionSource = triggerInteraction,
                    color = ReEndTheme.colors.primary,
                    inset = true,
                )
                // Mantiene foco, teclado y la acción semántica de botón. El puntero NO
                // llega aquí: se consume en la fase Initial (ver más abajo).
                .clickable(
                    interactionSource = triggerInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = { currentRequestExpanded.value(reEndMenuToggle(currentExpanded.value)) },
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        // Clic secundario: pertenece al menú contextual, no al dropdown.
                        if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                        // Consume el down: el clickable del trigger (hijo o el propio)
                        // no inicia su gesto, así no se dispara la acción del trigger.
                        down.consume()
                        // Se decide con el estado al iniciar la pulsación: si el menú
                        // estaba abierto, soltar siempre lo cierra (aunque el Popup se
                        // haya descartado por clic fuera durante el gesto).
                        val expandedAtDown = currentExpanded.value
                        val up = waitForUpOrCancellation(PointerEventPass.Initial)
                        // Un arrastre/scroll cancela la apertura (comportamiento de tap).
                        val isTap = up != null &&
                            (up.position - down.position).getDistance() <= viewConfiguration.touchSlop
                        if (isTap) {
                            up.consume()
                            currentRequestExpanded.value(reEndMenuToggle(expandedAtDown))
                        }
                    }
                }
                .semantics { stateDescription = if (isExpanded) "Expanded" else "Collapsed" },
        ) {
            trigger()
        }
        if (isExpanded) {
            ReEndMenuPopup(
                anchor = ReEndMenuAnchor.Rect(anchor),
                align = align,
                sideOffset = sideOffset,
                minWidth = 180.dp,
                groups = normalized,
                showShortcut = false,
                flip = true,
                onDismiss = { requestExpanded(false) },
            )
        }
    }
}

/**
 * Menú contextual ReEnd — portado de `ContextMenu`.
 *
 * Se abre con pulsación larga (táctil) o clic secundario (escritorio) y se ancla a
 * la posición del puntero, recortándose a los bordes de la ventana como el original.
 *
 * ## Contrato del trigger
 *
 * La detección se hace en [PointerEventPass.Initial] con
 * `awaitFirstDown(requireUnconsumed = false)`, de modo que un `clickable` en el
 * contenido (p. ej. un `ReEndButton`) no consume el gesto antes de que el menú lo
 * vea. El clic secundario se consume al abrirse (`Role` del contenedor intacto).
 *
 * La pulsación larga **no consume el `down`**: así un tap normal y el scroll siguen
 * llegando al contenido. Al reconocerse la pulsación se consumen los eventos
 * restantes para evitar la doble acción; aun así, un `clickable` hijo puede haber
 * iniciado ya su gesto y disparar su click al soltar (limitación de Compose: no se
 * puede cancelar un gesto ya iniciado). Si el contenido es interactivo conviene
 * ofrecer además una acción explícita de menú (p. ej. un botón).
 *
 * @param align alineación horizontal del panel respecto al punto del puntero.
 * @param sideOffset separación vertical respecto al punto (0 dp por defecto).
 * @param flip permite abrir hacia arriba si no cabe abajo; por defecto `false`
 *   para mantener el anclaje exacto al puntero.
 */
@Composable
fun ReEndContextMenu(
    modifier: Modifier = Modifier,
    groups: List<ReEndMenuGroup>? = null,
    items: List<ReEndMenuItem>? = null,
    align: ReEndMenuAlign = ReEndMenuAlign.Start,
    sideOffset: Dp = 0.dp,
    flip: Boolean = false,
    content: @Composable () -> Unit,
) {
    val normalized = remember(groups, items) { normalizeMenuGroups(groups, items) }
    var expanded by remember { mutableStateOf(false) }
    var wrapper by remember { mutableStateOf(IntRect.Zero) }
    var pressPoint by remember { mutableStateOf<Offset?>(null) }

    fun openAt(offset: Offset) {
        pressPoint = offset
        expanded = true
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { wrapper = it.boundsInWindow(clipBounds = false).toIntRect() }
            // Pulsación larga en la fase Initial: el contenido puede tener su propio
            // `clickable` y consumir el evento en Main. No se consume el down para no
            // romper taps ni scroll; al reconocerse la pulsación se consumen los
            // eventos restantes.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    // El botón secundario lo gestiona el otro `pointerInput`.
                    if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                    val longPressed = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: return@withTimeoutOrNull false
                            if (!change.pressed) return@withTimeoutOrNull false
                            if (
                                change.isConsumed ||
                                (change.position - down.position).getDistance() >
                                viewConfiguration.touchSlop
                            ) {
                                return@withTimeoutOrNull false
                            }
                        }
                        @Suppress("UNREACHABLE_CODE")
                        false
                    } == null
                    if (longPressed) {
                        currentEvent.changes.forEach { it.consume() }
                        openAt(down.position)
                        consumeUntilUp()
                    }
                }
            }
            // Clic secundario (ratón/lápiz). Se consume para que ningún hijo lo trate
            // como acción propia. En táctil no existe botón secundario.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            event.changes.forEach { it.consume() }
                            event.changes.firstOrNull()?.let { openAt(it.position) }
                        }
                    }
                }
            },
    ) {
        content()
        val point = pressPoint
        if (expanded && point != null) {
            ReEndMenuPopup(
                anchor = ReEndMenuAnchor.Point(
                    IntOffset(
                        x = wrapper.left + point.x.roundToInt(),
                        y = wrapper.top + point.y.roundToInt(),
                    ),
                ),
                align = align,
                sideOffset = sideOffset,
                minWidth = 200.dp,
                groups = normalized,
                showShortcut = true,
                flip = flip,
                onDismiss = {
                    expanded = false
                    pressPoint = null
                },
            )
        }
    }
}

/** Consume todos los eventos (fase Initial) hasta que no quede puntero pulsado. */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.consumeUntilUp() {
    var pressed = currentEvent.changes.any { it.pressed }
    while (pressed) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
        pressed = event.changes.any { it.pressed }
    }
}

private sealed interface ReEndMenuAnchor {
    data class Rect(val rect: IntRect) : ReEndMenuAnchor
    data class Point(val offset: IntOffset) : ReEndMenuAnchor
}

@Composable
private fun ReEndMenuPopup(
    anchor: ReEndMenuAnchor,
    align: ReEndMenuAlign,
    sideOffset: Dp,
    minWidth: Dp,
    groups: List<ReEndMenuGroup>,
    showShortcut: Boolean,
    flip: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)
    val reduceMotion = ReEndTheme.reduceMotion
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { shown = true }

    val enter = shown && !closing
    val progress by animateFloatAsState(
        targetValue = if (enter) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (enter) ReEndDuration.fast else ReEndDuration.instant,
            easing = ReEndEasing.cssEase,
        ),
        label = "menuProgress",
    )

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            delay(if (reduceMotion) 0L else ReEndDuration.instant.toLong())
            onDismiss()
        }
    }

    val sideOffsetPx = with(LocalDensity.current) { sideOffset.roundToPx() }
    val marginPx = with(LocalDensity.current) { 8.dp.roundToPx() }

    Popup(
        popupPositionProvider = reEndMenuPopupPositionProvider(
            anchor = anchor,
            align = align,
            sideOffsetPx = sideOffsetPx,
            marginPx = marginPx,
            flip = flip,
        ),
        onDismissRequest = { close() },
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            clippingEnabled = true,
        ),
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    alpha = progress
                    scaleX = 0.95f + 0.05f * progress
                    scaleY = 0.95f + 0.05f * progress
                }
                .widthIn(min = minWidth)
                .width(androidx.compose.foundation.layout.IntrinsicSize.Max)
                .reEndBoxShadow(ReEndShadows.deep(colors.primary), shape)
                .clip(shape)
                .background(colors.surface2)
                .border(1.dp, colors.border, shape)
                .padding(vertical = ReEndSpace.s1)
                // Radix cierra el menú con Escape además del back press.
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                        close()
                        true
                    } else {
                        false
                    }
                }
                .semantics {
                    if (showShortcut) paneTitle = "Context menu"
                },
        ) {
            // Fija el ancho intrínseco mínimo (los ítems usan fillMaxWidth).
            Spacer(Modifier.width(minWidth))
            for (groupIndex in groups.indices) {
                val group = groups[groupIndex]

                if (groupIndex > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = ReEndSpace.s1)
                            .height(1.dp)
                            .background(colors.border),
                    )
                }

                val label = group.label
                if (label != null) {
                    Text(
                        text = label.uppercase(),
                        modifier = Modifier.padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2),
                        style = TextStyle(
                            fontFamily = Orbitron,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.12.em,
                        ),
                        color = colors.mutedForeground,
                    )
                }

                for (item in group.items) {
                    ReEndMenuItemRow(
                        item = item,
                        showShortcut = showShortcut,
                        onClick = {
                            item.onClick()
                            close()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReEndMenuItemRow(
    item: ReEndMenuItem,
    showShortcut: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val danger = item.variant == ReEndMenuVariant.Danger

    // `transition-colors` (150 ms `ease`) del ítem.
    val colorSpec = tween<Color>(if (reduceMotion) 0 else ReEndDuration.fast, easing = ReEndEasing.sharp)
    val foreground by animateColorAsState(
        targetValue = when {
            item.disabled -> colors.mutedForeground
            danger && hovered -> colors.red
            danger -> colors.mutedForeground
            hovered -> colors.primary
            else -> colors.mutedForeground
        },
        animationSpec = colorSpec,
        label = "menuItemForeground",
    )
    val background by animateColorAsState(
        targetValue = when {
            item.disabled -> Color.Transparent
            danger && hovered -> colors.red.copy(alpha = 0.06f)
            hovered -> colors.primary.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        animationSpec = colorSpec,
        label = "menuItemBackground",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .graphicsLayer { alpha = if (item.disabled) 0.4f else 1f }
            .background(background)
            .then(
                if (item.disabled) {
                    Modifier
                } else {
                    Modifier
                        .reEndFocusVisible(
                            interactionSource = interaction,
                            color = colors.primary,
                            inset = true,
                        )
                        .hoverable(interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick,
                        )
                },
            )
            .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2)
            .semantics {
                role = Role.Button
                if (item.disabled) stateDescription = "Disabled"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = item.label,
            style = ReEndTheme.typography.bodySm.copy(color = foreground, lineHeight = 20.sp),
        )

        val shortcut = item.shortcut
        if (showShortcut && shortcut != null) {
            Text(
                text = shortcut,
                modifier = Modifier.padding(start = ReEndSpace.s8),
                style = TextStyle(
                    fontFamily = com.selios.reend.foundation.theme.JetBrainsMono,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.grayMid,
                ),
            )
        }
    }
}

/**
 * Provider común de menús: usa el ancla rectangular con flip/shift; para el menú
 * contextual ancla un rectángulo vacío en la posición del puntero y deja que el
 * shift lo recorte a la ventana. En ambos casos respeta `align`/`sideOffset`/`flip`.
 */
private fun reEndMenuPopupPositionProvider(
    anchor: ReEndMenuAnchor,
    align: ReEndMenuAlign,
    sideOffsetPx: Int,
    marginPx: Int,
    flip: Boolean,
): ReEndPopupPositionProvider = when (anchor) {
    is ReEndMenuAnchor.Rect -> ReEndPopupPositionProvider(
        anchor = anchor.rect,
        side = ReEndPopupSide.Bottom,
        align = align.toReEndPopupAlign(),
        sideOffsetPx = sideOffsetPx,
        marginPx = marginPx,
        flip = flip,
        shift = true,
    )
    is ReEndMenuAnchor.Point -> ReEndPopupPositionProvider(
        anchor = IntRect(
            left = anchor.offset.x,
            top = anchor.offset.y,
            right = anchor.offset.x,
            bottom = anchor.offset.y,
        ),
        side = ReEndPopupSide.Bottom,
        align = align.toReEndPopupAlign(),
        sideOffsetPx = sideOffsetPx,
        marginPx = marginPx,
        flip = flip,
        shift = true,
    )
}

private fun androidx.compose.ui.geometry.Rect.toIntRect(): IntRect = IntRect(
    left = left.roundToInt(),
    top = top.roundToInt(),
    right = right.roundToInt(),
    bottom = bottom.roundToInt(),
)
