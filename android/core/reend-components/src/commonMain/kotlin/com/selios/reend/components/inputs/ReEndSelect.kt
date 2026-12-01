package com.selios.reend.components.inputs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.selios.reend.components.core.ReEndPopupAlign
import com.selios.reend.components.core.ReEndPopupPositionProvider
import com.selios.reend.components.core.ReEndPopupSide
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.rememberReEndFocusVisibleState
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween
import kotlinx.coroutines.launch

/** Permite que los items cierren el menú, igual que Radix al elegir una opción. */
private val LocalReEndSelectDismiss = staticCompositionLocalOf<() -> Unit> { {} }

/* ──────────────────────────────────────────────────────────────────────────
 * Navegación por teclado y typeahead (lógica pura)
 * ────────────────────────────────────────────────────────────────────────── */

/** Movimiento solicitado por una tecla de navegación del menú. */
internal enum class ReEndSelectMove { Next, Previous, First, Last }

/**
 * Buffer de typeahead del select.
 *
 * Los caracteres consecutivos se acumulan mientras no transcurra
 * [ReEndSelectTypeaheadTimeoutMillis]; pasado ese tiempo, el siguiente carácter inicia
 * una búsqueda nueva. Se modela como valor puro para poder probar la ventana temporal
 * sin reloj real.
 */
internal data class ReEndSelectTypeaheadBuffer(
    val text: String = "",
    val lastInputMillis: Long = 0L,
)

/** Ventana de Radix/`typeahead` durante la cual se acumulan caracteres (500 ms). */
internal const val ReEndSelectTypeaheadTimeoutMillis = 500L

/**
 * Añade [character] al buffer. Si ya expiró la ventana (o el buffer estaba vacío),
 * el buffer se reinicia con el carácter nuevo.
 */
internal fun reEndSelectTypeaheadAppend(
    buffer: ReEndSelectTypeaheadBuffer,
    character: Char,
    nowMillis: Long,
    timeoutMillis: Long = ReEndSelectTypeaheadTimeoutMillis,
): ReEndSelectTypeaheadBuffer {
    val expired = buffer.text.isEmpty() ||
        nowMillis - buffer.lastInputMillis > timeoutMillis
    return ReEndSelectTypeaheadBuffer(
        text = if (expired) character.toString() else buffer.text + character,
        lastInputMillis = nowMillis,
    )
}

/**
 * Índice del siguiente ítem habilitado que empieza por [query] (sin distinguir
 * mayúsculas), buscando circularmente desde el ítem siguiente a [fromIndex].
 *
 * @return índice del ítem o `-1` si ninguno coincide.
 */
internal fun reEndSelectTypeaheadIndex(
    labels: List<String>,
    enabled: List<Boolean>,
    query: String,
    fromIndex: Int,
): Int {
    val needle = query.trim()
    if (needle.isEmpty() || labels.isEmpty()) return -1
    val size = minOf(labels.size, enabled.size)
    if (size == 0) return -1
    for (offset in 1..size) {
        val index = ((fromIndex + offset) % size + size) % size
        if (!enabled[index]) continue
        if (labels[index].startsWith(needle, ignoreCase = true)) return index
    }
    return -1
}

/**
 * Índice destino de una tecla de navegación, omitiendo ítems deshabilitados y
 * envolviendo en los extremos (comportamiento de Radix Select).
 *
 * @return índice habilitado o `-1` cuando no hay ninguno.
 */
internal fun reEndSelectTargetIndex(
    currentIndex: Int,
    enabled: List<Boolean>,
    move: ReEndSelectMove,
): Int {
    val indices = enabled.indices.filter { enabled[it] }
    if (indices.isEmpty()) return -1
    return when (move) {
        ReEndSelectMove.First -> indices.first()
        ReEndSelectMove.Last -> indices.last()
        ReEndSelectMove.Next ->
            indices.firstOrNull { it > currentIndex } ?: indices.first()
        ReEndSelectMove.Previous ->
            indices.lastOrNull { it < currentIndex } ?: indices.last()
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Estado compartido entre el menú y sus items
 * ────────────────────────────────────────────────────────────────────────── */

/** Registro de un item del menú para navegación por teclado y typeahead. */
private class ReEndSelectItemRegistration(
    val text: String,
    val enabled: Boolean,
    val selected: Boolean,
    val requestFocus: () -> Unit,
    val activate: () -> Unit,
    val isFocused: () -> Boolean,
)

/**
 * Estado compartido entre el select y los items del menú. Los items se registran al
 * componerse dentro del `Popup` y se dan de baja al cerrarse.
 */
private class ReEndSelectMenuState {
    val items = mutableListOf<ReEndSelectItemRegistration>()

    private var typeahead = ReEndSelectTypeaheadBuffer()
    private val typeaheadNow: () -> Long = { Clock.System.now().toEpochMilliseconds() }

    private fun currentIndex(): Int = items.indexOfFirst { it.isFocused() }

    /** Enfoca el ítem seleccionado o, en su defecto, el primero habilitado. */
    fun focusInitial() {
        typeahead = ReEndSelectTypeaheadBuffer()
        val target = items.firstOrNull { it.selected && it.enabled }
            ?: items.firstOrNull { it.enabled }
        target?.requestFocus()
    }

    /** Aplica un movimiento de flechas/Home/End al foco actual. */
    fun move(move: ReEndSelectMove) {
        // Igual que Radix: una flecha cancela la búsqueda acumulada.
        typeahead = ReEndSelectTypeaheadBuffer()
        val target = reEndSelectTargetIndex(
            currentIndex = currentIndex(),
            enabled = items.map { it.enabled },
            move = move,
        )
        if (target >= 0) items[target].requestFocus()
    }

    /** Acumula un carácter y enfoca la primera coincidencia circular. */
    fun typeahead(character: Char) {
        typeahead = reEndSelectTypeaheadAppend(
            buffer = typeahead,
            character = character,
            nowMillis = typeaheadNow(),
        )
        val target = reEndSelectTypeaheadIndex(
            labels = items.map { it.text },
            enabled = items.map { it.enabled },
            query = typeahead.text,
            fromIndex = currentIndex(),
        )
        if (target >= 0) items[target].requestFocus()
    }

    /** Activa el ítem con foco (Enter/Espacio). Devuelve `true` si había uno. */
    fun activateFocused(): Boolean {
        val item = items.firstOrNull { it.isFocused() } ?: return false
        item.activate()
        return true
    }
}

private val LocalReEndSelectMenuState = staticCompositionLocalOf<ReEndSelectMenuState?> { null }

/**
 * Select ReEnd — portado de `Select` (dropdown con grupos/items). El contenido del menú
 * se compone con [ReEndSelectGroup], [ReEndSelectLabel], [ReEndSelectItem] y
 * [ReEndSelectSeparator].
 *
 * **Teclado (Radix Select):** el trigger abre con `Enter`, `Espacio` o `↓`. Dentro del
 * `Popup` enfocado, `↑/↓` mueven el foco entre items habilitados (con envolvente),
 * `Home/End` van al primero/último, `Enter/Espacio` activan el item enfocado, `Escape`
 * cierra y los caracteres imprimibles alimentan un buffer de *typeahead* de 500 ms que
 * enfoca la primera etiqueta que empieza por lo tecleado. Al abrir se enfoca el item
 * `selected` o el primero habilitado.
 *
 * @param align alineación transversal del panel (`align` de Radix, `start` por defecto).
 * @param sideOffset separación respecto al trigger (`sideOffset`, 4 dp por defecto).
 * @param flip invierte el panel hacia arriba cuando no cabe abajo (`avoidCollisions`).
 * @param shift recorta el panel a los bordes de la ventana (`shift` de Radix).
 */
@Composable
fun ReEndSelect(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    selectedText: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    showScrollButtons: Boolean = true,
    maxMenuHeight: Dp = 320.dp,
    align: ReEndPopupAlign = ReEndPopupAlign.Start,
    sideOffset: Dp = 4.dp,
    flip: Boolean = true,
    shift: Boolean = true,
    focusFlash: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)
    val density = LocalDensity.current

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    val focusVisible by rememberReEndFocusVisibleState(interaction, enabled)
    val flash = if (focusFlash) {
        rememberReEndFieldFlash(
            focused = focused && enabled,
            expanded = expanded && enabled,
        )
    } else {
        null
    }
    val staticRing = if (focusVisible) colors.primary.copy(alpha = 0.1f) else null
    val flashColor = if (flash != null) {
        colors.white.copy(
            alpha = reEndFieldFlashAlpha(
                peakAlpha = ReEndFieldFlashPeakAlpha,
                flash = flash.alpha,
            ),
        )
    } else {
        Color.Transparent
    }
    val ringModifier = if (flash != null) {
        Modifier.reEndFieldRings(
            shape = shape,
            flashColor = flashColor,
            flashProgress = flash.progress,
            staticColor = staticRing,
            inside = true,
        )
    } else if (staticRing != null) {
        Modifier.reEndFieldRing(shape, staticRing, progress = 1f, inside = true)
    } else {
        Modifier
    }
    var anchor by remember { mutableStateOf(IntRect.Zero) }
    val menuState = remember { ReEndSelectMenuState() }

    val interactionBorderColor by animateColorAsState(
        targetValue = when {
            focused || expanded -> colors.primary
            hovered -> colors.borderStrong
            else -> colors.input
        },
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "selectBorder",
    )

    Box {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(44.dp)
                .onGloballyPositioned { anchor = it.boundsInWindow(clipBounds = false).toIntRect() }
                .then(ringModifier)
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
                .clip(shape)
                .background(colors.surface1)
                .border(1.dp, interactionBorderColor, shape)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || !enabled) {
                        return@onPreviewKeyEvent false
                    }
                    when {
                        event.key == Key.Escape && expanded -> {
                            onExpandedChange(false)
                            true
                        }
                        !expanded && (
                            event.key == Key.DirectionDown ||
                                event.key == Key.Enter ||
                                event.key == Key.NumPadEnter ||
                                event.key == Key.Spacebar
                            ) -> {
                            onExpandedChange(true)
                            true
                        }
                        else -> false
                    }
                }
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.DropdownList,
                    onClick = { onExpandedChange(!expanded) },
                )
                .semantics(mergeDescendants = true) {
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                }
                .padding(horizontal = ReEndSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selectedText ?: placeholder ?: "",
                modifier = Modifier.weight(1f),
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 14.sp,
                    color = if (selectedText == null) colors.mutedForeground else colors.foreground,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "▾",
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, color = colors.mutedForeground),
            )
        }

        if (expanded) {
            Popup(
                popupPositionProvider = ReEndPopupPositionProvider(
                    anchor = anchor,
                    side = ReEndPopupSide.Bottom,
                    align = align,
                    sideOffsetPx = with(density) { sideOffset.roundToPx() },
                    marginPx = with(density) { 8.dp.roundToPx() },
                    flip = flip,
                    shift = shift,
                ),
                onDismissRequest = { onExpandedChange(false) },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                ),
            ) {
                val reduceMotion = ReEndTheme.reduceMotion
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { shown = true }
                val enterProgress by animateFloatAsState(
                    targetValue = if (shown) 1f else 0f,
                    animationSpec = ReEndMotionSpecs.fadeInUp<Float>(reduceMotion),
                    label = "select-popup-enter",
                )
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = enterProgress
                            translationY = (1f - enterProgress) * 16.dp.toPx()
                        }
                        .widthIn(
                            // La web fija `min-w-[var(--radix-select-trigger-width)]`.
                            min = with(density) { anchor.width.toDp() },
                        )
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(0.dp),
                            clip = false,
                            ambientColor = Color.Black,
                            spotColor = Color.Black,
                        )
                        .background(colors.surface2)
                        .border(1.dp, colors.border)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
                                return@onPreviewKeyEvent false
                            }
                            when {
                                event.key == Key.Escape -> {
                                    onExpandedChange(false)
                                    true
                                }
                                event.key == Key.DirectionDown -> {
                                    menuState.move(ReEndSelectMove.Next)
                                    true
                                }
                                event.key == Key.DirectionUp -> {
                                    menuState.move(ReEndSelectMove.Previous)
                                    true
                                }
                                event.key == Key.MoveHome -> {
                                    menuState.move(ReEndSelectMove.First)
                                    true
                                }
                                event.key == Key.MoveEnd -> {
                                    menuState.move(ReEndSelectMove.Last)
                                    true
                                }
                                event.key == Key.Enter ||
                                    event.key == Key.NumPadEnter ||
                                    event.key == Key.Spacebar -> {
                                    menuState.activateFocused()
                                }
                                event.isCtrlPressed ||
                                    event.isAltPressed ||
                                    event.isMetaPressed -> false
                                else -> {
                                    val codePoint = event.utf16CodePoint
                                    if (codePoint >= 33 && codePoint != 127) {
                                        menuState.typeahead(codePoint.toChar())
                                        true
                                    } else {
                                        false
                                    }
                                }
                            }
                        }
                        .padding(vertical = 8.dp),
                ) {
                    CompositionLocalProvider(
                        LocalReEndSelectDismiss provides { onExpandedChange(false) },
                    ) {
                        ReEndSelectMenu(
                            state = menuState,
                            showScrollButtons = showScrollButtons,
                            maxMenuHeight = maxMenuHeight,
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Contenido del menú: glifos `▴`/`▾` (paridad con `SelectScrollUp/DownButton` de Radix) y
 * viewport desplazable. Los glifos se mantienen fuera del viewport interno y actúan sobre
 * su [ScrollState]; se atenúan cuando ya no queda contenido en esa dirección.
 */
@Composable
private fun ReEndSelectMenu(
    state: ReEndSelectMenuState,
    showScrollButtons: Boolean,
    maxMenuHeight: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val reduceMotion = ReEndTheme.reduceMotion
    val step = with(LocalDensity.current) { ReEndSelectScrollStepDistance.toPx() }

    fun scrollByStep(direction: Int) {
        scope.launch {
            val delta = step * direction
            if (reduceMotion) scrollState.scrollBy(delta) else scrollState.animateScrollBy(delta)
        }
    }

    // Tras el primer frame del Popup los items ya se registraron (DisposableEffect);
    // movemos el foco al seleccionado o al primero habilitado.
    LaunchedEffect(state) { state.focusInitial() }

    if (showScrollButtons) {
        ReEndSelectScrollGlyph(
            up = true,
            enabled = scrollState.canScrollBackward,
            onClick = { scrollByStep(-1) },
        )
    }
    CompositionLocalProvider(LocalReEndSelectMenuState provides state) {
        Column(
            modifier = Modifier
                .heightIn(max = maxMenuHeight)
                .verticalScroll(scrollState),
        ) {
            content()
        }
    }
    if (showScrollButtons) {
        ReEndSelectScrollGlyph(
            up = false,
            enabled = scrollState.canScrollForward,
            onClick = { scrollByStep(1) },
        )
    }
}

/** Distancia de scroll por pulsación del glifo (3 filas de 32 dp). */
internal val ReEndSelectScrollStepDistance = 96.dp

internal const val ReEndSelectScrollUpGlyph = "\u25B4"
internal const val ReEndSelectScrollDownGlyph = "\u25BE"

@Composable
private fun ReEndSelectScrollGlyph(
    up: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .reEndFocusVisible(
                interactionSource = interaction,
                enabled = enabled,
                color = colors.primary,
                inset = true,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (up) "Scroll up" else "Scroll down"
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (up) ReEndSelectScrollUpGlyph else ReEndSelectScrollDownGlyph,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = if (enabled) colors.mutedForeground else colors.mutedForeground.copy(alpha = 0.3f),
            ),
        )
    }
}

/** Grupo del menú del select (etiqueta opcional + items). */
@Composable
fun ReEndSelectGroup(
    modifier: Modifier = Modifier,
    label: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (label != null) {
            ReEndSelectLabel(label)
        }
        content()
    }
}

/** Etiqueta de grupo dentro del menú del select. */
@Composable
fun ReEndSelectLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    Text(
        text = text.uppercase(),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        style = TextStyle(
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            letterSpacing = 0.1.em,
            color = colors.mutedForeground.copy(alpha = 0.6f),
        ),
    )
}

/**
 * Item del menú del select (con estado hover/focus/selected/danger).
 *
 * Se registra en el menú de [ReEndSelect] para participar en la navegación con
 * flechas/Home/End, la activación con Enter/Espacio y el typeahead. Publica
 * `selected` en semántica para que el lector anuncie el estado de la opción.
 */
@Composable
fun ReEndSelectItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val colors = ReEndTheme.colors
    val dismiss = LocalReEndSelectDismiss.current
    val menuState = LocalReEndSelectMenuState.current

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focusedState = interaction.collectIsFocusedAsState()
    val focused by focusedState
    val active = hovered || focused
    val focusRequester = remember { FocusRequester() }
    val latestOnClick = rememberUpdatedState(onClick)

    if (menuState != null) {
        val registration = remember(menuState, text, enabled, selected) {
            ReEndSelectItemRegistration(
                text = text,
                enabled = enabled,
                selected = selected,
                requestFocus = { focusRequester.requestFocus() },
                activate = {
                    latestOnClick.value()
                    dismiss()
                },
                isFocused = { focusedState.value },
            )
        }
        DisposableEffect(menuState, registration) {
            menuState.items += registration
            onDispose { menuState.items -= registration }
        }
    }

    val bg = when {
        danger && active -> colors.destructive.copy(alpha = 0.06f)
        active -> colors.primary.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> colors.mutedForeground
        selected && !active -> colors.primary
        danger -> if (active) colors.destructive else colors.mutedForeground
        selected || active -> colors.primary
        else -> colors.mutedForeground
    }
    // `transition-colors duration-100`; reduced-motion ⇒ 0.
    val bgColor by animateColorAsState(
        bg,
        reEndTween(100),
        label = "selectItemBg",
    )
    val fgColor by animateColorAsState(
        fg,
        reEndTween(100),
        label = "selectItemFg",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .reEndFocusVisible(
                interactionSource = interaction,
                enabled = enabled,
                color = colors.primary,
                inset = true,
            )
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = {
                    onClick()
                    // Radix cierra el menú tras seleccionar un item.
                    dismiss()
                },
            )
            .background(bgColor)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = Inter,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = fgColor,
            ),
        )
    }
}

/** Separador dentro del menú del select. */
@Composable
fun ReEndSelectSeparator(
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(1.dp)
            .background(colors.border),
    )
}

private fun androidx.compose.ui.geometry.Rect.toIntRect(): IntRect = IntRect(
    left = left.toInt(),
    top = top.toInt(),
    right = right.toInt(),
    bottom = bottom.toInt(),
)
