package com.selios.reend.patterns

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
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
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
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndIcon
import com.selios.reend.foundation.theme.ReEndShadows
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow
import com.selios.reend.foundation.theme.reEndTween
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// ─── Modelo ──────────────────────────────────────────────────────────────────

/**
 * Ítem de una columna del [ReEndMegaMenu].
 *
 * @param title etiqueta principal (se anuncia y se pinta como texto, no se fuerza mayúsculas).
 * @param description texto secundario opcional bajo el título.
 * @param icon icono opcional; si es `null` se usa el diamante `◆` de la web.
 * @param onClick acción al activar el ítem (tap, clic o `Enter`).
 */
@Immutable
data class ReEndMegaMenuItem(
    val title: String,
    val description: String? = null,
    val icon: ImageVector? = null,
    val onClick: () -> Unit = {},
)

/**
 * Grupo/columna del [ReEndMegaMenu]. En escritorio cada grupo se pinta como una
 * columna con su título; en compacto se apilan verticalmente.
 */
@Immutable
data class ReEndMegaMenuGroup(
    val title: String,
    val description: String? = null,
    val items: List<ReEndMegaMenuItem> = emptyList(),
)

// ─── Estado y teclado (puros, testables) ─────────────────────────────────────

/** Direcciones de foco soportadas por el panel. */
internal enum class ReEndMegaMenuDirection { Up, Down, Left, Right, First, Last }

/** Teclas interpretadas por el mega menú. */
internal enum class ReEndMegaMenuKey {
    Escape,
    Enter,
    Space,
    ArrowDown,
    ArrowUp,
    ArrowLeft,
    ArrowRight,
    Home,
    End,
}

/**
 * Resultado puro de una tecla:
 * - [openMenu] / [closeMenu] piden cambiar el estado controlado/no controlado.
 * - [focusIndex] es el índice plano del ítem que debe recibir foco.
 * - [activateIndex] indica qué ítem hay que activar antes de cerrar.
 */
internal data class ReEndMegaMenuKeyResult(
    val handled: Boolean,
    val openMenu: Boolean = false,
    val closeMenu: Boolean = false,
    val focusIndex: Int? = null,
    val activateIndex: Int? = null,
    val restoreTriggerFocus: Boolean = false,
)

/** Resuelve el estado visible: el valor controlado gana; `null` usa el interno. */
internal fun reEndMegaMenuExpanded(expanded: Boolean?, internalExpanded: Boolean): Boolean =
    expanded ?: internalExpanded

/** Un tap/clic sobre el trigger alterna abierto/cerrado. */
internal fun reEndMegaMenuToggle(currentExpanded: Boolean): Boolean = !currentExpanded

/** Hover abre solo si está habilitado y el menú aún está cerrado. */
internal fun reEndMegaMenuShouldHoverOpen(hoverOpen: Boolean, expanded: Boolean): Boolean =
    hoverOpen && !expanded

/** Duración efectiva: `0` con reduce-motion, igual que el resto del sistema. */
internal fun reEndMegaMenuMotionDuration(reduceMotion: Boolean, durationMillis: Int): Int =
    if (reduceMotion) 0 else durationMillis

/** Normaliza tamaños de grupo para que índices y sumas nunca sean negativos. */
internal fun reEndMegaMenuSafeGroupSizes(groupSizes: List<Int>): List<Int> =
    groupSizes.map { it.coerceAtLeast(0) }

/**
 * Navegación de foco sobre la lista plana de ítems.
 *
 * - `Up`/`Down` recorren la lista completa sin salir de los extremos.
 * - `Left`/`Right` cambian de columna conservando la fila (offset) y saltan
 *   grupos vacíos; si no hay columna en esa dirección devuelven `null`.
 * - `First`/`Last` van a los extremos (`Home`/`End`).
 */
internal fun reEndMegaMenuMoveFocus(
    focusedIndex: Int,
    groupSizes: List<Int>,
    direction: ReEndMegaMenuDirection,
): Int? {
    val sizes = reEndMegaMenuSafeGroupSizes(groupSizes)
    val total = sizes.sum()
    if (total == 0) return null

    return when (direction) {
        ReEndMegaMenuDirection.First -> 0
        ReEndMegaMenuDirection.Last -> total - 1
        ReEndMegaMenuDirection.Up -> when {
            focusedIndex !in 0 until total -> total - 1
            else -> (focusedIndex - 1).coerceAtLeast(0)
        }
        ReEndMegaMenuDirection.Down -> when {
            focusedIndex !in 0 until total -> 0
            else -> (focusedIndex + 1).coerceAtMost(total - 1)
        }
        ReEndMegaMenuDirection.Left,
        ReEndMegaMenuDirection.Right,
        -> {
            if (focusedIndex !in 0 until total) {
                return if (direction == ReEndMegaMenuDirection.Right) 0 else total - 1
            }

            var groupStart = 0
            var groupIndex = -1
            var offsetInGroup = 0
            for ((index, size) in sizes.withIndex()) {
                if (size > 0 && focusedIndex in groupStart until groupStart + size) {
                    groupIndex = index
                    offsetInGroup = focusedIndex - groupStart
                    break
                }
                groupStart += size
            }
            if (groupIndex < 0) return null

            val step = if (direction == ReEndMegaMenuDirection.Right) 1 else -1
            var targetGroup = groupIndex + step
            while (targetGroup in sizes.indices && sizes[targetGroup] == 0) {
                targetGroup += step
            }
            if (targetGroup !in sizes.indices) return null

            val targetStart = sizes.take(targetGroup).sum()
            targetStart + offsetInGroup.coerceAtMost(sizes[targetGroup] - 1)
        }
    }
}

/**
 * Traduce una tecla al contrato del mega menú.
 *
 * Cerrado: `Enter`/`Space`/`↓`/`→`/`Home` abren en el primer ítem; `↑`/`←`/`End`
 * abren en el último. Abierto: `Escape` cierra y devuelve el foco al trigger;
 * `Enter`/`Space` activan el ítem enfocado y cierran; las flechas mueven el foco.
 */
internal fun reEndMegaMenuHandleKey(
    key: ReEndMegaMenuKey,
    expanded: Boolean,
    focusedIndex: Int,
    groupSizes: List<Int>,
): ReEndMegaMenuKeyResult {
    val total = reEndMegaMenuSafeGroupSizes(groupSizes).sum()
    val firstIndex = if (total > 0) 0 else null
    val lastIndex = if (total > 0) total - 1 else null

    if (!expanded) {
        return when (key) {
            ReEndMegaMenuKey.Escape -> ReEndMegaMenuKeyResult(handled = false)
            ReEndMegaMenuKey.Enter,
            ReEndMegaMenuKey.Space,
            ReEndMegaMenuKey.ArrowDown,
            ReEndMegaMenuKey.ArrowLeft,
            ReEndMegaMenuKey.Home,
            -> ReEndMegaMenuKeyResult(handled = true, openMenu = true, focusIndex = firstIndex)
            ReEndMegaMenuKey.ArrowUp,
            ReEndMegaMenuKey.ArrowRight,
            ReEndMegaMenuKey.End,
            -> ReEndMegaMenuKeyResult(handled = true, openMenu = true, focusIndex = lastIndex)
        }
    }

    fun navigate(direction: ReEndMegaMenuDirection): ReEndMegaMenuKeyResult =
        ReEndMegaMenuKeyResult(
            handled = true,
            focusIndex = reEndMegaMenuMoveFocus(focusedIndex, groupSizes, direction),
        )

    return when (key) {
        ReEndMegaMenuKey.Escape -> ReEndMegaMenuKeyResult(
            handled = true,
            closeMenu = true,
            restoreTriggerFocus = true,
        )
        ReEndMegaMenuKey.Enter,
        ReEndMegaMenuKey.Space,
        -> ReEndMegaMenuKeyResult(
            handled = true,
            closeMenu = true,
            activateIndex = focusedIndex.takeIf { it in 0 until total },
            restoreTriggerFocus = true,
        )
        ReEndMegaMenuKey.ArrowDown -> navigate(ReEndMegaMenuDirection.Down)
        ReEndMegaMenuKey.ArrowUp -> navigate(ReEndMegaMenuDirection.Up)
        ReEndMegaMenuKey.ArrowLeft -> navigate(ReEndMegaMenuDirection.Left)
        ReEndMegaMenuKey.ArrowRight -> navigate(ReEndMegaMenuDirection.Right)
        ReEndMegaMenuKey.Home -> navigate(ReEndMegaMenuDirection.First)
        ReEndMegaMenuKey.End -> navigate(ReEndMegaMenuDirection.Last)
    }
}

// ─── Componente ──────────────────────────────────────────────────────────────

/** Ancho de pantalla por debajo del cual el panel usa una sola columna. */
private val MegaMenuCompactBreakpoint = 768.dp

/**
 * Mega menú portado de `PatternsSection` (`#mega-menu`): panel superpuesto con
 * grupos en columnas, títulos `overline` en color primario y separador inferior.
 *
 * ## Estado
 *
 * Sin [expanded] el componente gestiona su propio estado y el trigger lo alterna.
 * Si se pasa [expanded] el estado lo posee el llamador: el componente solo notifica
 * por [onExpandedChange]. Pasar [expanded] sin callback deja el menú en modo de
 * solo lectura (no se puede abrir ni cerrar desde la UI).
 *
 * ## Interacción
 *
 * - Escritorio: el hover sobre el trigger abre el panel y salir de trigger/panel lo
 *   cierra tras un margen para poder cruzar el espacio entre ambos. En táctil el
 *   hover no existe; el tap sigue funcionando.
 * - Teclado: `Enter`/`Espacio` abre y activa, `Escape` cierra y devuelve el foco al
 *   trigger, flechas mueven el foco entre ítems/columnas, `Home`/`End` van a extremos.
 * - Clic fuera y back cierran vía `Popup` (`dismissOnClickOutside`/`dismissOnBackPress`).
 * - El trigger publica `Expanded`/`Collapsed` en `stateDescription`.
 *
 * ## Estilo
 *
 * Superficies y colores salen de [ReEndTheme] (`surface1`, `border`, `primary`,
 * `foreground`, `mutedForeground`, `surfaceHover`). No hay colores literales.
 * La entrada respeta `ReEndTheme.reduceMotion` (duración 0).
 *
 * @param groups columnas del panel.
 * @param expanded estado controlado; `null` = no controlado.
 * @param onExpandedChange petición de apertura/cierre.
 * @param triggerLabel texto del trigger por defecto (se ignora si hay [trigger]).
 * @param trigger slot opcional para un trigger custom; sustituye al botón por defecto.
 * @param hoverOpen abre con hover de ratón en escritorio.
 * @param columns columnas del panel; `null` = 1 en compacto y hasta 3 en escritorio.
 */
@Composable
fun ReEndMegaMenu(
    modifier: Modifier = Modifier,
    groups: List<ReEndMegaMenuGroup>,
    expanded: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    triggerLabel: String = "MENU",
    trigger: (@Composable () -> Unit)? = null,
    hoverOpen: Boolean = true,
    columns: Int? = null,
) {
    val colors = ReEndTheme.colors
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val screenWidth = with(density) { windowInfo.containerSize.width.toDp() }
    val screenHeight = with(density) { windowInfo.containerSize.height.toDp() }

    val compact = screenWidth < MegaMenuCompactBreakpoint
    val resolvedColumns = columns?.coerceIn(1, 4)
        ?: if (compact) 1 else minOf(3, groups.size.coerceAtLeast(1))
    val panelWidth = (screenWidth - ReEndSpace.s8)
        .coerceAtLeast(240.dp)
        .coerceAtMost(if (compact) 480.dp else 960.dp)
    val maxPanelHeight = (screenHeight - ReEndSpace.s16).coerceAtLeast(240.dp)

    val flatItems = remember(groups) { groups.flatMap { it.items } }
    val groupSizes = remember(groups) { groups.map { it.items.size } }
    val groupStartIndices = remember(groupSizes) {
        buildList {
            var running = 0
            for (size in groupSizes) {
                add(running)
                running += size
            }
        }
    }
    val focusRequesters = remember(flatItems.size) {
        List(flatItems.size) { FocusRequester() }
    }

    var internalExpanded by remember { mutableStateOf(false) }
    val isExpanded = reEndMegaMenuExpanded(expanded, internalExpanded)
    val currentExpanded = rememberUpdatedState(isExpanded)

    var anchor by remember { mutableStateOf(IntRect.Zero) }
    var focusedIndex by remember { mutableStateOf(-1) }
    var pendingFocusIndex by remember { mutableStateOf<Int?>(null) }
    var restoreFocus by remember { mutableStateOf(false) }
    var openedByHover by remember { mutableStateOf(false) }
    var panelHovered by remember { mutableStateOf(false) }

    val triggerInteraction = remember { MutableInteractionSource() }
    val triggerHovered by triggerInteraction.collectIsHoveredAsState()
    val triggerFocusRequester = remember { FocusRequester() }

    val requestExpanded: (Boolean) -> Unit = { next ->
        if (expanded == null) internalExpanded = next
        onExpandedChange?.invoke(next)
    }
    val currentRequestExpanded = rememberUpdatedState(requestExpanded)

    fun focusItem(index: Int) {
        if (index !in focusRequesters.indices) return
        focusedIndex = index
        runCatching { focusRequesters[index].requestFocus() }
    }

    fun closeMenu(restoreTriggerFocus: Boolean) {
        focusedIndex = -1
        pendingFocusIndex = null
        openedByHover = false
        panelHovered = false
        if (restoreTriggerFocus) restoreFocus = true
        currentRequestExpanded.value(false)
    }

    fun openMenuWithFocus(index: Int?) {
        openedByHover = false
        focusedIndex = index ?: -1
        pendingFocusIndex = index
        currentRequestExpanded.value(true)
    }

    fun activateItem(index: Int) {
        flatItems.getOrNull(index)?.onClick?.invoke()
    }

    // Hover de escritorio: abre tras un pequeño retardo para no disparar al pasar.
    LaunchedEffect(hoverOpen, triggerHovered, isExpanded) {
        if (reEndMegaMenuShouldHoverOpen(hoverOpen, isExpanded) && triggerHovered) {
            delay(80)
            if (triggerHovered && reEndMegaMenuShouldHoverOpen(hoverOpen, currentExpanded.value)) {
                openedByHover = true
                currentRequestExpanded.value(true)
            }
        }
    }

    // Cierra si el puntero abandonó trigger y panel. El margen permite cruzar el
    // hueco entre ambos sin que el panel desaparezca.
    LaunchedEffect(hoverOpen, openedByHover, isExpanded, triggerHovered, panelHovered) {
        if (hoverOpen && openedByHover && isExpanded && !triggerHovered && !panelHovered) {
            delay(260)
            if (!triggerHovered && !panelHovered && currentExpanded.value) {
                openedByHover = false
                currentRequestExpanded.value(false)
            }
        }
    }

    LaunchedEffect(isExpanded, pendingFocusIndex) {
        val target = pendingFocusIndex
        if (isExpanded && target != null) {
            // El Popup se compone en otra ventana; esperar layout antes de pedir foco.
            repeat(2) { withFrameNanos { } }
            if (target in focusRequesters.indices) {
                runCatching { focusRequesters[target].requestFocus() }
                focusedIndex = target
            }
            pendingFocusIndex = null
        }
    }

    LaunchedEffect(isExpanded, restoreFocus) {
        if (!isExpanded && restoreFocus) {
            withFrameNanos { }
            runCatching { triggerFocusRequester.requestFocus() }
            restoreFocus = false
        }
    }

    LaunchedEffect(isExpanded) {
        if (!isExpanded) {
            focusedIndex = -1
            pendingFocusIndex = null
            openedByHover = false
            panelHovered = false
        }
    }

    val sideOffsetPx = with(LocalDensity.current) { ReEndSpace.s1.roundToPx() }
    val marginPx = with(LocalDensity.current) { ReEndSpace.s2.roundToPx() }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .onGloballyPositioned {
                    anchor = it.boundsInWindow(clipBounds = false).toIntRect()
                }
                .heightIn(min = 44.dp)
                .reEndFocusVisible(
                    interactionSource = triggerInteraction,
                    color = colors.primary,
                    inset = true,
                )
                .focusRequester(triggerFocusRequester)
                .hoverable(triggerInteraction)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val key = event.key.toReEndMegaMenuKey() ?: return@onPreviewKeyEvent false
                    val result = reEndMegaMenuHandleKey(
                        key = key,
                        expanded = currentExpanded.value,
                        focusedIndex = focusedIndex,
                        groupSizes = groupSizes,
                    )
                    if (!result.handled) return@onPreviewKeyEvent false

                    if (result.openMenu) {
                        openMenuWithFocus(result.focusIndex)
                    } else {
                        result.activateIndex?.let { activateItem(it) }
                        if (result.closeMenu) closeMenu(result.restoreTriggerFocus)
                        result.focusIndex?.let { target ->
                            if (currentExpanded.value) {
                                pendingFocusIndex = target
                            } else {
                                focusedIndex = target
                            }
                        }
                    }
                    true
                }
                .clickable(
                    interactionSource = triggerInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = if (isExpanded) {
                        "Collapse $triggerLabel"
                    } else {
                        "Expand $triggerLabel"
                    },
                    onClick = {
                        // Fallback para teclado y accesibilidad. Los punteros se
                        // gestionan abajo en la fase Initial.
                        openedByHover = false
                        focusedIndex = -1
                        pendingFocusIndex = null
                        currentRequestExpanded.value(reEndMegaMenuToggle(currentExpanded.value))
                    },
                )
                // Consume el tap antes de que un `clickable` del slot lo vea: así
                // un trigger custom (p. ej. ReEndButton) no ejecuta doble acción.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                        down.consume()
                        val expandedAtDown = currentExpanded.value
                        val up = waitForUpOrCancellation(PointerEventPass.Initial)
                        val isTap = up != null &&
                            (up.position - down.position).getDistance() <= viewConfiguration.touchSlop
                        if (isTap) {
                            up.consume()
                            openedByHover = false
                            focusedIndex = -1
                            pendingFocusIndex = null
                            currentRequestExpanded.value(
                                reEndMegaMenuToggle(expandedAtDown),
                            )
                        }
                    }
                }
                .semantics {
                    stateDescription = if (isExpanded) "Expanded" else "Collapsed"
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            if (trigger != null) {
                trigger()
            } else {
                ReEndMegaMenuDefaultTrigger(
                    label = triggerLabel,
                    expanded = isExpanded,
                    hovered = triggerHovered,
                )
            }
        }

        if (isExpanded) {
            Popup(
                popupPositionProvider = ReEndPopupPositionProvider(
                    anchor = anchor,
                    side = ReEndPopupSide.Bottom,
                    align = ReEndPopupAlign.Start,
                    sideOffsetPx = sideOffsetPx,
                    marginPx = marginPx,
                    flip = true,
                    shift = true,
                ),
                onDismissRequest = { closeMenu(restoreTriggerFocus = false) },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                    clippingEnabled = true,
                ),
            ) {
                val reduceMotion = ReEndTheme.reduceMotion
                var entered by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { entered = true }
                val progress by animateFloatAsState(
                    targetValue = if (entered) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = reEndMegaMenuMotionDuration(
                            reduceMotion,
                            ReEndDuration.fast,
                        ),
                        easing = ReEndEasing.cssEase,
                    ),
                    label = "megaMenuProgress",
                )

                val panelInteraction = remember { MutableInteractionSource() }
                val hovered by panelInteraction.collectIsHoveredAsState()
                val onPanelHoverChanged: (Boolean) -> Unit = { panelHovered = it }
                val currentOnPanelHoverChanged = rememberUpdatedState(onPanelHoverChanged)
                LaunchedEffect(hovered) { currentOnPanelHoverChanged.value(hovered) }
                DisposableEffect(Unit) {
                    onDispose { currentOnPanelHoverChanged.value(false) }
                }

                Column(
                    modifier = Modifier
                        .width(panelWidth)
                        .heightIn(max = maxPanelHeight)
                        .graphicsLayer {
                            alpha = progress
                            translationY = (1f - progress) * 8.dp.toPx()
                        }
                        .reEndBoxShadow(ReEndShadows.deep(colors.primary))
                        .background(colors.surface1)
                        .border(1.dp, colors.border)
                        .hoverable(panelInteraction)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
                                return@onPreviewKeyEvent false
                            }
                            val key = event.key.toReEndMegaMenuKey()
                                ?: return@onPreviewKeyEvent false
                            val result = reEndMegaMenuHandleKey(
                                key = key,
                                expanded = true,
                                focusedIndex = focusedIndex,
                                groupSizes = groupSizes,
                            )
                            if (!result.handled) return@onPreviewKeyEvent false

                            result.activateIndex?.let { activateItem(it) }
                            if (result.closeMenu) closeMenu(result.restoreTriggerFocus)
                            result.focusIndex?.let { focusItem(it) }
                            true
                        }
                        .semantics {
                            if (triggerLabel.isNotBlank()) {
                                paneTitle = "${triggerLabel.uppercase()} menu"
                            }
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(ReEndSpace.s6),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(ReEndSpace.s6)) {
                            groups.withIndex()
                                .chunked(resolvedColumns)
                                .forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(
                                            ReEndSpace.s6,
                                        ),
                                    ) {
                                        row.forEach { indexedGroup ->
                                            val groupIndex = indexedGroup.index
                                            ReEndMegaMenuGroupColumn(
                                                modifier = Modifier.weight(1f),
                                                group = indexedGroup.value,
                                                startIndex = groupStartIndices.getOrElse(
                                                    groupIndex,
                                                ) { 0 },
                                                focusRequesters = focusRequesters,
                                                onFocusIndexChange = { focusedIndex = it },
                                                onItemClick = { index, item ->
                                                    item.onClick()
                                                    closeMenu(restoreTriggerFocus = false)
                                                },
                                            )
                                        }
                                        repeat(resolvedColumns - row.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                        }
                    }
                }
            }
        }
    }
}

// ─── Subcomposiciones ────────────────────────────────────────────────────────

@Composable
private fun ReEndMegaMenuDefaultTrigger(
    label: String,
    expanded: Boolean,
    hovered: Boolean,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val reduceMotion = ReEndTheme.reduceMotion

    val foreground by animateColorAsState(
        targetValue = if (expanded || hovered) colors.primary else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "megaMenuTriggerForeground",
    )
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(
            durationMillis = reEndMegaMenuMotionDuration(
                reduceMotion,
                ReEndDuration.fast,
            ),
            easing = ReEndEasing.sharp,
        ),
        label = "megaMenuTriggerChevron",
    )

    Row(
        modifier = Modifier.padding(horizontal = ReEndSpace.s2, vertical = ReEndSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label.uppercase(),
            style = typography.overline.copy(fontWeight = FontWeight.Bold),
            color = foreground,
        )
        Spacer(Modifier.width(ReEndSpace.s2))
        Icon(
            imageVector = ReEndIcons.ChevronDown,
            contentDescription = null,
            tint = foreground,
            modifier = Modifier
                .size(ReEndIcon.xs)
                .graphicsLayer { rotationZ = rotation },
        )
    }
}

@Composable
private fun ReEndMegaMenuGroupColumn(
    modifier: Modifier = Modifier,
    group: ReEndMegaMenuGroup,
    startIndex: Int,
    focusRequesters: List<FocusRequester>,
    onFocusIndexChange: (Int) -> Unit,
    onItemClick: (Int, ReEndMegaMenuItem) -> Unit,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography

    Column(modifier = modifier) {
        Text(
            text = group.title.uppercase(),
            style = typography.overline.copy(
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.1.em,
            ),
            color = colors.primary,
            modifier = Modifier.semantics { heading() },
        )
        Box(
            modifier = Modifier
                .padding(top = ReEndSpace.s2)
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border),
        )
        if (!group.description.isNullOrBlank()) {
            Text(
                text = group.description,
                style = typography.caption,
                color = colors.mutedForeground,
                modifier = Modifier.padding(top = ReEndSpace.s2),
            )
        }
        Spacer(Modifier.height(ReEndSpace.s3))
        Column(verticalArrangement = Arrangement.spacedBy(ReEndSpace.s1)) {
            group.items.forEachIndexed { itemIndex, item ->
                val flatIndex = startIndex + itemIndex
                ReEndMegaMenuItemRow(
                    item = item,
                    focusRequester = focusRequesters.getOrNull(flatIndex),
                    onFocused = { onFocusIndexChange(flatIndex) },
                    onClick = { onItemClick(flatIndex, item) },
                )
            }
        }
    }
}

@Composable
private fun ReEndMegaMenuItemRow(
    item: ReEndMegaMenuItem,
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val emphasized = hovered || focused

    val foreground by animateColorAsState(
        targetValue = if (emphasized) colors.primary else colors.foreground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "megaMenuItemForeground",
    )
    val markerColor by animateColorAsState(
        targetValue = if (emphasized) colors.primary else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "megaMenuItemMarker",
    )
    val background by animateColorAsState(
        targetValue = when {
            hovered -> colors.surfaceHover
            focused -> colors.surfaceActive
            else -> colors.surface1.copy(alpha = 0f)
        },
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "megaMenuItemBackground",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .background(background)
            .reEndFocusVisible(
                interactionSource = interaction,
                color = colors.primary,
                inset = true,
            )
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier,
            )
            .onFocusChanged { if (it.isFocused) onFocused() }
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "Open ${item.title}",
                onClick = onClick,
            )
            .padding(horizontal = ReEndSpace.s2, vertical = ReEndSpace.s2),
        verticalAlignment = Alignment.Top,
    ) {
        if (item.icon != null) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = markerColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(ReEndIcon.sm),
            )
        } else {
            Text(
                text = "◆",
                style = typography.label.copy(fontSize = 8.sp),
                color = markerColor,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.width(ReEndSpace.s2))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = typography.bodySm.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = foreground,
                ),
            )
            if (!item.description.isNullOrBlank()) {
                Text(
                    text = item.description,
                    style = typography.caption.copy(lineHeight = 16.sp),
                    color = colors.mutedForeground,
                    modifier = Modifier.padding(top = ReEndSpace.s1),
                )
            }
        }
    }
}

// ─── Helpers internos ────────────────────────────────────────────────────────

private fun Key.toReEndMegaMenuKey(): ReEndMegaMenuKey? = when (this) {
    Key.Escape -> ReEndMegaMenuKey.Escape
    Key.Enter, Key.NumPadEnter -> ReEndMegaMenuKey.Enter
    Key.Spacebar -> ReEndMegaMenuKey.Space
    Key.DirectionDown -> ReEndMegaMenuKey.ArrowDown
    Key.DirectionUp -> ReEndMegaMenuKey.ArrowUp
    Key.DirectionLeft -> ReEndMegaMenuKey.ArrowLeft
    Key.DirectionRight -> ReEndMegaMenuKey.ArrowRight
    Key.MoveHome -> ReEndMegaMenuKey.Home
    Key.MoveEnd -> ReEndMegaMenuKey.End
    else -> null
}

private fun Rect.toIntRect(): IntRect = IntRect(
    left = left.roundToInt(),
    top = top.roundToInt(),
    right = right.roundToInt(),
    bottom = bottom.roundToInt(),
)
