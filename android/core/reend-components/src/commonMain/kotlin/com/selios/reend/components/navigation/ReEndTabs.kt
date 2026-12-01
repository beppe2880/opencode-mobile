package com.selios.reend.components.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndRadius
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Variantes de lista de pestañas (equivalentes a las `tabsListVariants` del CSS). */
enum class ReEndTabsVariant { Underline, Pill, Bordered }

/**
 * Estado de un [ReEndTabs]. Mantiene el índice seleccionado, notifica los cambios y
 * registra cuántos triggers hay para la navegación por teclado.
 *
 * En modo no controlado ([controlledIndex] `null`), [select] actualiza el índice
 * interno y, si cambia, invoca [onSelectedChange]. En modo controlado el índice
 * visible es siempre [controlledIndex]; [select] solo notifica el índice solicitado
 * y deja que el llamador actualice `selectedIndex` en [ReEndTabs].
 *
 * El constructor es `internal` porque [ReEndTabs] crea el estado; las propiedades
 * públicas permiten leerlo y probarlo sin composición.
 */
@Stable
class ReEndTabsState internal constructor(
    initialIndex: Int = 0,
    controlledIndex: Int? = null,
    onSelectedChange: ((Int) -> Unit)? = null,
    initialValue: String? = null,
    controlledValue: String? = null,
    onValueChange: ((String) -> Unit)? = null,
) {
    private var uncontrolledIndex by mutableIntStateOf(initialIndex.coerceAtLeast(0))
    private var controlledIndex by mutableStateOf(controlledIndex)
    private var listener: ((Int) -> Unit)? = onSelectedChange
    private var uncontrolledValue by mutableStateOf(initialValue)
    private var controlledValue by mutableStateOf(controlledValue)
    private var valueListener: ((String) -> Unit)? = onValueChange

    /** Índice seleccionado actual (controlado si [controlledIndex] no es `null`). */
    val selectedIndex: Int
        get() = controlledIndex ?: uncontrolledIndex

    /** Valor seleccionado actual (controlado si [controlledValue] no es `null`). */
    val selectedValue: String?
        get() = controlledValue ?: uncontrolledValue

    internal var triggerCount by mutableIntStateOf(0)
    internal var triggerIndexCounter = 0
    internal var contentIndexCounter = 0
    internal val valueByIndex = mutableMapOf<Int, String>()

    internal fun claimTriggerIndex(): Int = triggerIndexCounter++
    internal fun claimContentIndex(): Int = contentIndexCounter++

    /** Sincroniza el modo controlado (índice y valor) con la composición de [ReEndTabs]. */
    internal fun syncControlled(
        index: Int?,
        onChange: ((Int) -> Unit)?,
        value: String?,
        onValueChange: ((String) -> Unit)?,
    ) {
        controlledIndex = index
        listener = onChange
        controlledValue = value
        valueListener = onValueChange
    }

    /**
     * Selecciona por índice. Si el trigger de ese índice declaró un `value`, la
     * selección se resuelve por valor para sobrevivir a reordenamientos.
     *
     * En modo no controlado actualiza el estado; en controlado solo notifica. Los
     * índices negativos se normalizan a 0 y repetir la selección actual no dispara
     * callbacks (mismo contrato que Radix).
     */
    fun select(index: Int) {
        val normalized = index.coerceAtLeast(0)
        val value = valueByIndex[normalized]
        if (value != null) {
            selectByValue(value, normalized)
            return
        }
        if (normalized == selectedIndex && selectedValue == null) return
        uncontrolledIndex = normalized
        uncontrolledValue = null
        listener?.invoke(normalized)
    }

    /** Selecciona por valor (equivalente a `TabsTrigger value=…` del fuente). */
    fun selectValue(value: String, index: Int = selectedIndex) {
        selectByValue(value, index.coerceAtLeast(0))
    }

    private fun selectByValue(value: String, index: Int) {
        val changed = selectedValue != value
        uncontrolledIndex = index
        uncontrolledValue = value
        if (changed) valueListener?.invoke(value)
        if (index != selectedIndex) listener?.invoke(index)
    }

    internal fun isSelected(index: Int, value: String?): Boolean =
        if (value != null) selectedValue == value
        else selectedValue == null && selectedIndex == index
}

private val LocalReEndTabsState = staticCompositionLocalOf<ReEndTabsState?> { null }

/**
 * Tabs ReEnd — portado de `Tabs` (Radix). Contenedor raíz que orquesta la selección
 * entre [ReEndTabsList], [ReEndTabsTrigger] y [ReEndTabsContent].
 *
 * Los triggers y contenidos pueden emparejarse por `value` (contrato del fuente
 * Radix) o, si no se declara valor, por orden de declaración. Las etiquetas deben
 * proveerse en MAYÚSCULAS (Compose no aplica `text-transform`).
 *
 * La selección puede ser **no controlada** ([initialIndex]/[initialValue]) o
 * **controlada** ([selectedIndex]+[onSelectedChange] y/o
 * [selectedValue]+[onValueChange]). En modo controlado, un clic o una tecla
 * invocan el callback correspondiente; el componente no cambia de pestaña hasta
 * que el llamador actualice el valor. El fade de [ReEndTabsContent] sigue
 * respetando `ReEndTheme.reduceMotion`.
 *
 * @param initialIndex índice inicial del modo no controlado (sin `value`).
 * @param selectedIndex índice controlado. `null` (por defecto) mantiene el modo no
 *   controlado; cualquier valor hace que el estado visible sea ese índice.
 * @param onSelectedChange callback de cambio solicitado por índice.
 * @param initialValue valor inicial del modo no controlado (con `value`).
 * @param selectedValue valor controlado; tiene prioridad sobre el índice cuando el
 *   trigger declara `value`.
 * @param onValueChange callback de cambio solicitado por valor.
 */
@Composable
fun ReEndTabs(
    modifier: Modifier = Modifier,
    initialIndex: Int = 0,
    selectedIndex: Int? = null,
    onSelectedChange: ((Int) -> Unit)? = null,
    initialValue: String? = null,
    selectedValue: String? = null,
    onValueChange: ((String) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val state = remember { ReEndTabsState(initialIndex) }
    // Se sincroniza en composición para no congelar el valor controlado ni el callback.
    state.syncControlled(selectedIndex, onSelectedChange, selectedValue, onValueChange)
    // Los índices se asignan por orden de declaración en cada composición.
    state.triggerIndexCounter = 0
    state.contentIndexCounter = 0
    CompositionLocalProvider(LocalReEndTabsState provides state) {
        Column(modifier = modifier) { content() }
    }
}

/**
 * Lista de triggers. `underline` y `bordered` ocupan todo el ancho; `pill` se ajusta
 * a su contenido con fondo `surface1`.
 */
@Composable
fun ReEndTabsList(
    modifier: Modifier = Modifier,
    variant: ReEndTabsVariant = ReEndTabsVariant.Underline,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val pillShape = RoundedCornerShape(ReEndRadius.md)
    val listModifier = when (variant) {
        ReEndTabsVariant.Underline ->
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = colors.border,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
        ReEndTabsVariant.Pill ->
            Modifier
                .background(colors.surface1, pillShape)
                .padding(ReEndSpace.s1)
        ReEndTabsVariant.Bordered ->
            Modifier
                .fillMaxWidth()
                .border(1.dp, colors.border, RoundedCornerShape(0.dp))
    }
    Row(
        modifier = modifier.then(listModifier),
        horizontalArrangement = if (variant == ReEndTabsVariant.Pill) {
            Arrangement.spacedBy(ReEndSpace.s1)
        } else {
            Arrangement.Start
        },
        content = content,
    )
}

/**
 * Trigger de pestaña. Soporta selección por clic/tap y navegación por teclado
 * (flechas, Home/End). Expone semántica de rol `Tab` y estado `selected`.
 */
@Composable
fun ReEndTabsTrigger(
    modifier: Modifier = Modifier,
    variant: ReEndTabsVariant = ReEndTabsVariant.Underline,
    enabled: Boolean = true,
    value: String? = null,
    testTag: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val state = LocalReEndTabsState.current
        ?: error("ReEndTabsTrigger debe usarse dentro de ReEndTabs")
    val colors = ReEndTheme.colors
    val index = remember { state.claimTriggerIndex() }
    val isSelected = state.isSelected(index, value)

    DisposableEffect(index, value) {
        state.triggerCount += 1
        if (value != null) state.valueByIndex[index] = value
        onDispose {
            state.triggerCount -= 1
            if (value != null && state.valueByIndex[index] == value) {
                state.valueByIndex.remove(index)
            }
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val shape = if (variant == ReEndTabsVariant.Underline) {
        RoundedCornerShape(0.dp)
    } else {
        RoundedCornerShape(ReEndRadius.md)
    }

    val bg = when {
        !enabled -> Color.Transparent
        variant == ReEndTabsVariant.Pill && isSelected -> colors.surface3
        variant == ReEndTabsVariant.Bordered && isSelected -> colors.surface3
        variant == ReEndTabsVariant.Bordered && hovered -> colors.surfaceHover
        else -> Color.Transparent
    }

    val fg = when {
        !enabled -> colors.mutedForeground
        isSelected -> colors.primary
        hovered -> colors.foreground
        else -> colors.mutedForeground
    }
    val colorSpec = tween<Color>(
        durationMillis = if (ReEndTheme.reduceMotion) 0 else ReEndDuration.fast,
        easing = ReEndEasing.cssEase,
    )
    val animatedBg by animateColorAsState(bg, colorSpec, label = "tabsTriggerBg")
    val animatedFg by animateColorAsState(fg, colorSpec, label = "tabsTriggerFg")
    val underlineColor by animateColorAsState(
        targetValue = if (variant == ReEndTabsVariant.Underline && isSelected) {
            colors.primary
        } else {
            Color.Transparent
        },
        animationSpec = colorSpec,
        label = "tabsUnderline",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val total = state.triggerCount
                if (total <= 1) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionRight -> {
                        state.select((index + 1).coerceAtMost(total - 1))
                        focusManager.moveFocus(FocusDirection.Next)
                    }
                    Key.DirectionLeft -> {
                        state.select((index - 1).coerceAtLeast(0))
                        focusManager.moveFocus(FocusDirection.Previous)
                    }
                    Key.DirectionDown -> state.select((index + 1).coerceAtMost(total - 1))
                    Key.DirectionUp -> state.select((index - 1).coerceAtLeast(0))
                    Key.MoveHome -> state.select(0)
                    Key.MoveEnd -> state.select(total - 1)
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .clip(shape)
            .background(animatedBg)
            .drawBehind {
                if (variant == ReEndTabsVariant.Underline) {
                    drawLine(
                        color = underlineColor,
                        start = Offset(0f, size.height - 2.dp.toPx()),
                        end = Offset(size.width, size.height - 2.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
                if (variant == ReEndTabsVariant.Bordered && index != 0) {
                    drawLine(
                        color = colors.border,
                        start = Offset(0f, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
            .then(if (focused) Modifier.border(2.dp, colors.ring, shape) else Modifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .focusable(enabled = enabled)
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Tab,
                        onClick = { state.select(index) },
                    )
                } else {
                    Modifier
                },
            )
            .semantics { selected = isSelected }
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s3),
    ) {
        ProvideTextStyle(
            TextStyle(
                fontFamily = Orbitron,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.05.em,
                color = animatedFg,
            ),
        ) {
            content()
        }
    }
}

/**
 * Contenido de una pestaña. Solo se compone cuando su índice coincide con la
 * selección; incluye el fade-in `animate-in` del original (respetando reduceMotion).
 */
@Composable
fun ReEndTabsContent(
    modifier: Modifier = Modifier,
    value: String? = null,
    testTag: String? = null,
    content: @Composable () -> Unit,
) {
    val state = LocalReEndTabsState.current
        ?: error("ReEndTabsContent debe usarse dentro de ReEndTabs")
    val index = remember { state.claimContentIndex() }
    val visible = state.isSelected(index, value)
    val reduceMotion = ReEndTheme.reduceMotion
    val tagged = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    if (reduceMotion) {
        if (visible) {
            Box(modifier = tagged.padding(top = ReEndSpace.s4)) { content() }
        }
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(ReEndDuration.fast, easing = ReEndEasing.default)),
            exit = fadeOut(animationSpec = tween(ReEndDuration.fast, easing = ReEndEasing.default)),
        ) {
            Box(modifier = tagged.padding(top = ReEndSpace.s4)) { content() }
        }
    }
}
