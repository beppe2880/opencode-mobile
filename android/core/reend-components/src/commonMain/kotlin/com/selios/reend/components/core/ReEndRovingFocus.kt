package com.selios.reend.components.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/** Eje de navegación de un grupo con roving focus. */
enum class ReEndRovingOrientation {
    Vertical,
    Horizontal,

    /** Acepta flechas de ambos ejes; `Right`/`Down` avanzan y `Left`/`Up` retroceden. */
    Both,
}

/** Acción lógica solicitada por una tecla. */
enum class ReEndRovingAction { Next, Previous, First, Last }

/**
 * Traduce una tecla a [ReEndRovingAction] según la orientación.
 *
 * `Home`/`End` funcionan en todas las orientaciones; las flechas solo en el eje
 * configurado. Función pura, sin foco ni composición.
 */
fun reEndRovingAction(
    key: Key,
    orientation: ReEndRovingOrientation,
): ReEndRovingAction? = when (key) {
    Key.MoveHome -> ReEndRovingAction.First
    Key.MoveEnd -> ReEndRovingAction.Last
    Key.DirectionDown -> if (orientation != ReEndRovingOrientation.Horizontal) {
        ReEndRovingAction.Next
    } else {
        null
    }
    Key.DirectionUp -> if (orientation != ReEndRovingOrientation.Horizontal) {
        ReEndRovingAction.Previous
    } else {
        null
    }
    Key.DirectionRight -> if (orientation != ReEndRovingOrientation.Vertical) {
        ReEndRovingAction.Next
    } else {
        null
    }
    Key.DirectionLeft -> if (orientation != ReEndRovingOrientation.Vertical) {
        ReEndRovingAction.Previous
    } else {
        null
    }
    else -> null
}

/**
 * Siguiente índice habilitado a partir de [currentIndex] en la dirección [step].
 *
 * - [step] > 0 avanza y < 0 retrocede (la magnitud no salta varios ítems).
 * - [wrap] `true` cicla del último al primero y viceversa.
 * - `isEnabled` permite saltar ítems deshabilitados.
 * - Si [currentIndex] no está habilitado, entra por el extremo correspondiente.
 *
 * Devuelve `-1` si la colección está vacía o no hay ítems habilitados.
 * Función pura para probar la lógica sin `FocusRequester`.
 */
fun reEndRovingIndex(
    currentIndex: Int,
    count: Int,
    step: Int,
    wrap: Boolean = true,
    isEnabled: (Int) -> Boolean = { true },
): Int {
    if (count <= 0) return -1
    val enabled = (0 until count).filter(isEnabled)
    if (enabled.isEmpty()) return -1
    if (step == 0) {
        return if (currentIndex in enabled) currentIndex else enabled.first()
    }

    val direction = if (step > 0) 1 else -1
    val position = enabled.indexOf(currentIndex)
    if (position < 0) return if (direction > 0) enabled.first() else enabled.last()

    var nextPosition = position + direction
    if (nextPosition !in enabled.indices) {
        if (!wrap) return enabled[position]
        nextPosition = if (direction > 0) 0 else enabled.lastIndex
    }
    return enabled[nextPosition]
}

/**
 * Primer o último índice habilitado (`Home`/`End`). Devuelve `-1` si no hay
 * ninguno. Función pura.
 */
fun reEndRovingEdgeIndex(
    count: Int,
    fromEnd: Boolean,
    isEnabled: (Int) -> Boolean = { true },
): Int {
    if (count <= 0) return -1
    return if (fromEnd) {
        (count - 1 downTo 0).firstOrNull(isEnabled) ?: -1
    } else {
        (0 until count).firstOrNull(isEnabled) ?: -1
    }
}

/**
 * Índice inicial del grupo: [preferredIndex] si está habilitado; si no, el
 * primer ítem habilitado. `-1` cuando no hay ítems.
 */
fun reEndRovingInitialIndex(
    count: Int,
    preferredIndex: Int,
    isEnabled: (Int) -> Boolean = { true },
): Int {
    if (count <= 0) return -1
    if (preferredIndex in 0 until count && isEnabled(preferredIndex)) return preferredIndex
    return (0 until count).firstOrNull(isEnabled) ?: -1
}

/**
 * Estado reutilizable de roving focus, independiente de Tabs/Table/Select y de
 * Command Palette.
 *
 * Mantiene el índice enfocado y un [FocusRequester] por ítem. La navegación
 * (`Next`/`Previous`/`First`/`Last`) se resuelve con [reEndRovingIndex], que
 * salta ítems deshabilitados y respeta [wrap].
 *
 * Se usa junto a:
 * - [Modifier.reEndRovingFocus] en el contenedor (escucha flechas/Home/End);
 * - [Modifier.reEndRovingFocusItem] en cada ítem (requester + seguimiento de foco).
 *
 * El ítem debe ser focusable por sí mismo (`Button`, `clickable`, `focusable`…):
 * el modificador no añade un nodo de foco extra para no duplicar la semántica.
 */
@Stable
class ReEndRovingFocusState internal constructor(
    val count: Int,
    initialIndex: Int = 0,
    val wrap: Boolean = true,
    val orientation: ReEndRovingOrientation = ReEndRovingOrientation.Vertical,
    isItemEnabled: (Int) -> Boolean = { true },
) {
    private val requesters = List(count.coerceAtLeast(0)) { FocusRequester() }

    internal var isItemEnabled: (Int) -> Boolean = isItemEnabled

    /** Índice que tiene (o tuvo por última vez) el foco; `-1` si no hay ítems. */
    var focusedIndex by mutableIntStateOf(
        reEndRovingInitialIndex(count, initialIndex, isItemEnabled),
    )
        private set

    /** FocusRequester del ítem [index]. */
    fun requester(index: Int): FocusRequester = requesters[index]

    /**
     * Sincroniza el índice cuando el foco llega por otra vía (Tab, click,
     * TalkBack). Lo llama [Modifier.reEndRovingFocusItem].
     */
    fun syncFocus(index: Int) {
        if (index in requesters.indices) focusedIndex = index
    }

    /** Índice destino para [action], o `-1` si no hay ninguno. */
    fun indexFor(action: ReEndRovingAction): Int = when (action) {
        ReEndRovingAction.Next ->
            reEndRovingIndex(focusedIndex, count, 1, wrap, isItemEnabled)
        ReEndRovingAction.Previous ->
            reEndRovingIndex(focusedIndex, count, -1, wrap, isItemEnabled)
        ReEndRovingAction.First ->
            reEndRovingEdgeIndex(count, fromEnd = false, isEnabled = isItemEnabled)
        ReEndRovingAction.Last ->
            reEndRovingEdgeIndex(count, fromEnd = true, isEnabled = isItemEnabled)
    }

    /**
     * Mueve el foco lógico y real. Devuelve `false` si no hay destino o ya estaba
     * en el extremo sin wrap, para que la tecla no se consuma.
     */
    fun move(action: ReEndRovingAction): Boolean {
        val target = indexFor(action)
        if (target < 0 || target == focusedIndex) return false
        // En listas lazy el ítem destino puede no estar compuesto todavía;
        // requestFocus lanza si el nodo no está attached. No se consume la tecla
        // ni se desincroniza el índice en ese caso.
        if (!runCatching { requesters[target].requestFocus() }.isSuccess) return false
        focusedIndex = target
        return true
    }

    /** Enfoca [index] si está en rango y habilitado. */
    fun focus(index: Int): Boolean {
        if (index !in requesters.indices || !isItemEnabled(index)) return false
        if (!runCatching { requesters[index].requestFocus() }.isSuccess) return false
        focusedIndex = index
        return true
    }

    fun focusFirst(): Boolean = focus(indexFor(ReEndRovingAction.First))

    fun focusLast(): Boolean = focus(indexFor(ReEndRovingAction.Last))
}

/**
 * Recuerda un [ReEndRovingFocusState] para [count] ítems.
 *
 * Cambiar [count], [initialIndex], [wrap] u [orientation] recrea el estado; el
 * predicado [isItemEnabled] se actualiza sin perder el foco.
 */
@Composable
fun rememberReEndRovingFocusState(
    count: Int,
    initialIndex: Int = 0,
    wrap: Boolean = true,
    orientation: ReEndRovingOrientation = ReEndRovingOrientation.Vertical,
    isItemEnabled: (Int) -> Boolean = { true },
): ReEndRovingFocusState {
    val state = remember(count, initialIndex, wrap, orientation) {
        ReEndRovingFocusState(
            count = count,
            initialIndex = initialIndex,
            wrap = wrap,
            orientation = orientation,
            isItemEnabled = isItemEnabled,
        )
    }
    state.isItemEnabled = isItemEnabled
    return state
}

/**
 * Navegación por teclado para un grupo con roving focus.
 *
 * Escucha en burbuja (`onKeyEvent`) las teclas del ítem enfocado:
 * flechas según [ReEndRovingFocusState.orientation], `Home` y `End`. Solo consume
 * la tecla si hay un destino distinto; en los extremos sin wrap permite que el
 * evento siga su curso. No intercepta `Tab` ni la semántica de TalkBack.
 *
 * @param state estado del grupo.
 * @param enabled desactiva la navegación sin desmontar el grupo.
 */
fun Modifier.reEndRovingFocus(
    state: ReEndRovingFocusState,
    enabled: Boolean = true,
): Modifier = if (!enabled) {
    this
} else {
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val action = reEndRovingAction(event.key, state.orientation) ?: return@onKeyEvent false
        state.move(action)
    }
}

/**
 * Conecta el ítem [index] con [state]: añade su [FocusRequester], aplica
 * `canFocus` según [enabled] y actualiza el índice al recibir foco.
 *
 * No añade `focusable()`; el ítem debe ser focusable (botón, `clickable`, etc.).
 * Aplícalo antes del `clickable`/`selectable` del ítem para que comparta el mismo
 * nodo de foco.
 */
fun Modifier.reEndRovingFocusItem(
    state: ReEndRovingFocusState,
    index: Int,
    enabled: Boolean = true,
): Modifier = this
    .focusRequester(state.requester(index))
    .focusProperties { canFocus = enabled && state.isItemEnabled(index) }
    .onFocusChanged { focusState ->
        if (focusState.isFocused) state.syncFocus(index)
    }
