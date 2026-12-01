package com.selios.reend.components.core

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndTheme

/* ──────────────────────────────────────────────────────────────────────────
 * Focus-visible
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Regla pura de `:focus-visible`: el anillo solo se muestra cuando el foco proviene
 * de teclado (o de un modo de entrada no táctil) y no hay un puntero pulsando.
 *
 * [focusFromPointer] cubre el caso de ratón/touch cuando el último modo registrado
 * seguía siendo teclado: si el foco llegó tras una pulsación, se oculta el anillo.
 */
internal fun reEndIsFocusVisible(
    enabled: Boolean,
    focused: Boolean,
    keyboardMode: Boolean,
    pressing: Boolean,
    focusFromPointer: Boolean = false,
): Boolean = enabled && focused && keyboardMode && !pressing && !focusFromPointer

/**
 * Estado de `focus-visible` para un [InteractionSource].
 *
 * Compose no distingue por sí solo `:focus` de `:focus-visible`; se aproxima con
 * [LocalInputModeManager] (último modo de entrada) y las interacciones de pulsación:
 * - Tab / flechas / D-pad → [InputMode.Keyboard] → anillo visible.
 * - Click / touch → [InputMode.Touch] → sin anillo (aunque el control quede enfocado).
 * - Foco programático mientras el último modo es teclado → anillo visible.
 *
 * Debe reutilizarse la misma [interactionSource] que usa `clickable`/`selectable`/`toggleable`
 * para recibir las interacciones de foco y pulsación.
 */
@Composable
fun rememberReEndFocusVisibleState(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
): State<Boolean> {
    val inputModeManager = LocalInputModeManager.current
    val focusedState = interactionSource.collectIsFocusedAsState()
    val keyboardMode = remember {
        mutableStateOf(inputModeManager.inputMode == InputMode.Keyboard)
    }
    val pressing = remember { mutableStateOf(false) }
    val focusFromPointer = remember { mutableStateOf(false) }
    val pressedSinceFocus = remember { mutableStateOf(false) }

    LaunchedEffect(inputModeManager) {
        snapshotFlow { inputModeManager.inputMode }.collect { mode ->
            keyboardMode.value = mode == InputMode.Keyboard
        }
    }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressing.value = true
                    pressedSinceFocus.value = true
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    pressing.value = false
                }
                is FocusInteraction.Focus -> {
                    focusFromPointer.value = pressedSinceFocus.value
                    pressedSinceFocus.value = false
                }
                is FocusInteraction.Unfocus -> {
                    focusFromPointer.value = false
                }
            }
        }
    }

    return remember(enabled, focusedState) {
        derivedStateOf {
            reEndIsFocusVisible(
                enabled = enabled,
                focused = focusedState.value,
                keyboardMode = keyboardMode.value,
                pressing = pressing.value,
                focusFromPointer = focusFromPointer.value,
            )
        }
    }
}

/**
 * Anillo de foco dibujado con `drawBehind`.
 *
 * @param inset `true` dibuja el trazo dentro del borde (`ring-inset`); `false` lo dibuja
 *   fuera, separado [offset] dp del borde (`ring-offset`).
 */
fun Modifier.reEndFocusRing(
    shape: Shape = RoundedCornerShape(0.dp),
    color: Color,
    offset: Dp = 2.dp,
    width: Dp = 2.dp,
    inset: Boolean = false,
): Modifier = drawBehind {
    val stroke = width.toPx()
    if (inset) {
        val outline = shape.createOutline(
            Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f)),
            layoutDirection,
            this,
        )
        translate(stroke / 2f, stroke / 2f) {
            drawOutline(outline, color = color, style = Stroke(width = stroke))
        }
    } else {
        val ringInset = offset.toPx() + stroke / 2f
        val outline = shape.createOutline(
            Size(size.width + ringInset * 2f, size.height + ringInset * 2f),
            layoutDirection,
            this,
        )
        translate(-ringInset, -ringInset) {
            drawOutline(outline, color = color, style = Stroke(width = stroke))
        }
    }
}

/**
 * Añade el anillo de foco únicamente cuando [rememberReEndFocusVisibleState] lo indica.
 * Reemplaza el patrón antiguo de `onFocusChanged { focused }` para conseguir paridad
 * con `focus-visible` de la web.
 */
@Composable
fun Modifier.reEndFocusVisible(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(0.dp),
    color: Color = ReEndTheme.colors.primary,
    offset: Dp = 2.dp,
    width: Dp = 2.dp,
    inset: Boolean = false,
): Modifier {
    val visible by rememberReEndFocusVisibleState(interactionSource, enabled)
    return then(
        if (visible) {
            Modifier.reEndFocusRing(
                shape = shape,
                color = color,
                offset = offset,
                width = width,
                inset = inset,
            )
        } else {
            Modifier
        },
    )
}

/* ──────────────────────────────────────────────────────────────────────────
 * Semántica de colecciones (`role="list"` / `role="listitem"`)
 * ────────────────────────────────────────────────────────────────────────── */

/** Eje lógico de una colección. En horizontal los ítems se reparten en columnas. */
enum class ReEndCollectionAxis { Horizontal, Vertical }

/**
 * [CollectionInfo] equivalente a `role="list"` + `aria-setsize`.
 *
 * - [ReEndCollectionAxis.Horizontal]: una fila y `count` columnas.
 * - [ReEndCollectionAxis.Vertical]: `count` filas y una columna.
 *
 * `count` se normaliza a `0` para no publicar colecciones negativas.
 */
internal fun reEndCollectionInfo(
    count: Int,
    axis: ReEndCollectionAxis,
): CollectionInfo {
    val safeCount = count.coerceAtLeast(0)
    return when (axis) {
        ReEndCollectionAxis.Horizontal -> CollectionInfo(rowCount = 1, columnCount = safeCount)
        ReEndCollectionAxis.Vertical -> CollectionInfo(rowCount = safeCount, columnCount = 1)
    }
}

/**
 * [CollectionItemInfo] equivalente a `role="listitem"` + `aria-posinset`.
 *
 * El índice se recorta al rango válido de la colección para que un llamador con
 * datos incorrectos no rompa el anuncio del lector de pantalla.
 */
internal fun reEndCollectionItemInfo(
    index: Int,
    count: Int,
    axis: ReEndCollectionAxis,
): CollectionItemInfo {
    val safeCount = count.coerceAtLeast(0)
    val safeIndex = index.coerceIn(0, (safeCount - 1).coerceAtLeast(0))
    return when (axis) {
        ReEndCollectionAxis.Horizontal -> CollectionItemInfo(
            rowIndex = 0,
            rowSpan = 1,
            columnIndex = safeIndex,
            columnSpan = 1,
        )
        ReEndCollectionAxis.Vertical -> CollectionItemInfo(
            rowIndex = safeIndex,
            rowSpan = 1,
            columnIndex = 0,
            columnSpan = 1,
        )
    }
}

/**
 * Marca un contenedor como colección (`ul`/`ol`/`role="list"`).
 *
 * Compose no tiene `Role.List`; la información de colección es la vía nativa para
 * que TalkBack anuncie “N elementos” al entrar en la lista.
 */
fun Modifier.reEndCollectionContainer(
    count: Int,
    axis: ReEndCollectionAxis = ReEndCollectionAxis.Vertical,
): Modifier = semantics {
    collectionInfo = reEndCollectionInfo(count, axis)
}

/**
 * Marca un ítem dentro de una colección (`li`/`role="listitem"`).
 *
 * Publica [CollectionInfo] y [CollectionItemInfo] en el propio nodo para que el
 * anuncio “elemento X de N” funcione incluso si el contenedor no fue anotado
 * (por ejemplo, listas con slots arbitrarios). Cuando el contenedor usa
 * [reEndCollectionContainer], la información del padre tiene prioridad.
 *
 * @param index índice 0-based del ítem.
 * @param count número total de ítems.
 * @param axis eje de la colección; por defecto vertical (listas y tablas).
 * @param heading `true` para ítems que son encabezados de sección.
 * @param selected `true` para ítems seleccionados.
 */
fun Modifier.reEndCollection(
    index: Int,
    count: Int,
    axis: ReEndCollectionAxis = ReEndCollectionAxis.Vertical,
    heading: Boolean = false,
    selected: Boolean = false,
): Modifier = semantics {
    collectionInfo = reEndCollectionInfo(count, axis)
    collectionItemInfo = reEndCollectionItemInfo(
        index = index,
        count = count,
        axis = axis,
    )
    if (heading) heading()
    if (selected) this.selected = true
}

/* ──────────────────────────────────────────────────────────────────────────
 * `text-transform: uppercase` para slots arbitrarios
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Señal de composición que replica `text-transform: uppercase` en slots arbitrarios.
 *
 * Compose no puede transformar el texto de composables ajenos, así que los componentes
 * con `uppercase = true` proveen este local y los consumidores pueden usar [ReEndSlotText]
 * (o leerlo) para respetarlo. Los slots que usan `Text` directamente conservan su texto.
 */
val LocalReEndUppercase = staticCompositionLocalOf { false }

/** Transformación pura y testeable usada por [ReEndSlotText]. */
fun reEndTransformText(text: String, uppercase: Boolean): String =
    if (uppercase) text.uppercase() else text

/**
 * Texto para slots arbitrarios que respeta [LocalReEndUppercase].
 *
 * Es un reemplazo directo de `Text` dentro del `content` de los componentes que exponen
 * `uppercase` (TopBanner, TableHead/Footer, DescriptionTerm, TacticalBadge…).
 */
@Composable
fun ReEndSlotText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    uppercase: Boolean = LocalReEndUppercase.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = reEndTransformText(text, uppercase),
        modifier = modifier,
        style = style,
        color = color,
        textAlign = textAlign,
        overflow = overflow,
        maxLines = maxLines,
    )
}

/** Provee [LocalReEndUppercase] y el [TextStyle] del slot, preservando la API de los componentes. */
@Composable
fun ReEndSlotTextStyle(
    baseStyle: TextStyle,
    textStyle: TextStyle?,
    uppercase: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalReEndUppercase provides uppercase) {
        androidx.compose.material3.ProvideTextStyle(
            textStyle?.let { baseStyle.merge(it) } ?: baseStyle,
        ) {
            content()
        }
    }
}
