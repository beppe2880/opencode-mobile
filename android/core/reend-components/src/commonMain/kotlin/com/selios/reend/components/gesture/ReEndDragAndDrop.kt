package com.selios.reend.components.gesture

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndOpacity
import com.selios.reend.foundation.theme.ReEndRadius
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween
import com.selios.reend.platform.LocalReEndHaptics

/* ──────────────────────────────────────────────────────────────────────────
 * Modelo
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Zona que puede recibir un elemento arrastrado.
 *
 * [id] identifica la zona de forma estable; [label] es la etiqueta humana que usan las
 * acciones de accesibilidad (“Move to …”). [order] define el orden lógico para la
 * navegación por teclado (`Ctrl/Alt + flechas`); con el valor por defecto las zonas
 * conservan el orden de registro.
 */
@Immutable
data class ReEndDropTarget(
    val id: String,
    val label: String,
    val order: Int = 0,
)

/** Resultado de un drop válido. */
@Immutable
data class ReEndDropResult<T>(
    val item: T,
    val itemId: String,
    val targetId: String,
)

/** Dirección de recorrido entre drop targets para la alternativa de teclado. */
enum class ReEndDragDirection { Previous, Next }

/** Cómo se inicia el arrastre de un [reEndDragSource]. */
enum class ReEndDragActivation {
    /** Long-press sobre el elemento completo; no compite con el scroll táctil. */
    LongPress,

    /**
     * Arrastre inmediato, pensado para un asa (drag handle) dedicada. Aplica el modifier
     * solo al asa, no a toda la tarjeta/fila.
     */
    Handle,
}

/** Bounds de una zona registrada, en coordenadas de la raíz de la ventana. */
@Immutable
internal data class ReEndTargetBounds(
    val id: String,
    val bounds: Rect,
)

/* ──────────────────────────────────────────────────────────────────────────
 * Lógica pura (JVM)
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Hit-test puro: devuelve el id de la última zona registrada cuyo rectángulo contiene
 * [position], o `null` si el punto cae fuera.
 *
 * La última zona gana porque los hijos se posicionan después de sus padres; así un
 * target anidado tiene prioridad sobre el contenedor que lo envuelve.
 */
internal fun reEndTargetAt(
    bounds: List<ReEndTargetBounds>,
    position: Offset,
): String? = bounds.lastOrNull { it.bounds.contains(position) }?.id

/**
 * Resuelve la zona anterior/siguiente respecto a [currentTargetId].
 *
 * Sin zona actual, [ReEndDragDirection.Next] empieza por la primera y
 * [ReEndDragDirection.Previous] por la última. En los extremos devuelve `null` (no
 * envuelve), igual que la navegación por flechas del Kanban.
 */
internal fun reEndAdjacentTarget(
    targets: List<ReEndDropTarget>,
    currentTargetId: String?,
    direction: ReEndDragDirection,
): ReEndDropTarget? {
    if (targets.isEmpty()) return null
    val currentIndex = targets.indexOfFirst { it.id == currentTargetId }
    val index = when {
        currentIndex < 0 && direction == ReEndDragDirection.Next -> 0
        currentIndex < 0 -> targets.lastIndex
        direction == ReEndDragDirection.Next -> currentIndex + 1
        else -> currentIndex - 1
    }
    return targets.getOrNull(index)
}

/* ──────────────────────────────────────────────────────────────────────────
 * Estado
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Estado de una sesión de drag & drop genérica.
 *
 * El estado es la única fuente de verdad para el gesto y para la alternativa accesible:
 * guarda los items, la zona activa y el target resaltado. Es deliberadamente independiente
 * de Android, así que la lógica de inicio/actualización/drop se prueba en JVM.
 *
 * ```kotlin
 * val dnd = rememberReEndDragAndDropState(
 *     items = columns,
 *     idOf = { it.id },
 * )
 *
 * Modifier.reEndDragSource(id = column.id, state = dnd)
 * Modifier.reEndDropTarget(targetId = "done", state = dnd) { item, targetId ->
 *     onMove(item.id, targetId)
 * }
 * ```
 *
 * Los ids deben ser únicos dentro de [items]. Las zonas ([targets]) pueden no corresponder
 * a los items: un tablero, una papelera o una columna son targets válidos.
 *
 * @param initialItems items arrastrables visibles.
 * @param idOf extrae el id estable de cada item.
 */
@Stable
class ReEndDragAndDropState<T>(
    initialItems: List<T> = emptyList(),
    val idOf: (T) -> String,
) {
    /** Items arrastrables. Se reemplazan con [updateItems]. */
    var items by mutableStateOf(initialItems)
        private set

    /** Id del item en arrastre, o `null` si no hay sesión activa. */
    var draggingId by mutableStateOf<String?>(null)
        private set

    /** Zona bajo el puntero durante un arrastre, o `null` si está fuera de todo target. */
    var hoveredTargetId by mutableStateOf<String?>(null)
        private set

    /** Zonas registradas por [reEndDropTarget], ordenadas por [ReEndDropTarget.order]. */
    var targets by mutableStateOf<List<ReEndDropTarget>>(emptyList())
        private set

    private var targetBounds by mutableStateOf<List<ReEndTargetBounds>>(emptyList())
    private val dropHandlers = mutableMapOf<String, (T, String) -> Unit>()

    /** `true` mientras hay un item arrastrándose. */
    val isDragging: Boolean get() = draggingId != null

    /** Item que se está arrastrando, resuelto contra [items]. */
    val draggedItem: T?
        get() = draggingId?.let(::itemById)

    /** Busca un item por su id estable. */
    fun itemById(id: String): T? = items.firstOrNull { idOf(it) == id }

    /**
     * Reemplaza los items (por ejemplo, tras un reordenamiento del host). Si el item en
     * arrastre desaparece, la sesión se cancela para no dejar un estado inconsistente.
     */
    fun updateItems(newItems: List<T>) {
        items = newItems
        val activeId = draggingId
        if (activeId != null && itemById(activeId) == null) cancel()
    }

    /**
     * Inicia un arrastre. Devuelve `false` si [itemId] no existe.
     *
     * El target inicial siempre es `null`; el primer [updateTarget] lo resuelve por
     * hit-testing.
     */
    fun startDrag(itemId: String): Boolean {
        if (itemById(itemId) == null) return false
        draggingId = itemId
        hoveredTargetId = null
        return true
    }

    /**
     * Actualiza la zona resaltada. Devuelve `true` solo si el valor cambió.
     *
     * Sin arrastre activo, o con un id que no está registrado, el target queda en `null`.
     */
    fun updateTarget(targetId: String?): Boolean {
        if (!isDragging) return false
        val resolved = targetId?.takeIf { id -> targets.any { it.id == id } }
        if (hoveredTargetId == resolved) return false
        hoveredTargetId = resolved
        return true
    }

    /**
     * Finaliza el arrastre sobre [hoveredTargetId].
     *
     * - Devuelve el [ReEndDropResult] y ejecuta el `onDrop` de la zona.
     * - Si no hay item o target válido, cancela y devuelve `null` (drop fuera de zona).
     */
    fun drop(): ReEndDropResult<T>? {
        val activeId = draggingId ?: run {
            cancel()
            return null
        }
        val item: T = itemById(activeId) ?: run {
            cancel()
            return null
        }
        val targetId = hoveredTargetId ?: run {
            cancel()
            return null
        }
        val result = ReEndDropResult(item = item, itemId = activeId, targetId = targetId)
        resetSession()
        dropHandlers[targetId]?.invoke(item, targetId)
        return result
    }

    /** Cancela el arrastre y limpia el target resaltado. */
    fun cancel() {
        resetSession()
    }

    /**
     * Alternativa accesible: mueve [itemId] a [targetId] sin gesto.
     *
     * La usan las acciones “Move to …” y el atajo `Ctrl/Alt + flechas`. Devuelve `false`
     * si el item o la zona no existen, o si la zona no tiene handler registrado (sin
     * [reEndDropTarget] montado).
     */
    fun moveTo(itemId: String, targetId: String): Boolean {
        if (targets.none { it.id == targetId }) return false
        val item = itemById(itemId) ?: return false
        val handler = dropHandlers[targetId] ?: return false
        if (draggingId == itemId) resetSession()
        handler(item, targetId)
        return true
    }

    /** Zona anterior/siguiente para la navegación por teclado. */
    fun adjacentTarget(
        currentTargetId: String?,
        direction: ReEndDragDirection,
    ): ReEndDropTarget? = reEndAdjacentTarget(targets, currentTargetId, direction)

    /** Resuelve la zona bajo [position] en coordenadas de la raíz. */
    fun targetAt(position: Offset): String? = reEndTargetAt(targetBounds, position)

    /**
     * Registra una zona y su handler. Lo hace [reEndDropTarget] mientras está montado;
     * también se puede llamar manualmente en tests o en hosts que gestionen su propio
     * hit-testing.
     */
    internal fun registerTarget(
        target: ReEndDropTarget,
        onDrop: (T, String) -> Unit,
    ) {
        val index = targets.indexOfFirst { it.id == target.id }
        val next = if (index >= 0) {
            targets.toMutableList().also { it[index] = target }
        } else {
            targets + target
        }
        targets = next.sortedBy { it.order }
        dropHandlers[target.id] = onDrop
    }

    /** Da de baja una zona y su handler. */
    internal fun unregisterTarget(targetId: String) {
        targets = targets.filterNot { it.id == targetId }
        targetBounds = targetBounds.filterNot { it.id == targetId }
        dropHandlers.remove(targetId)
        if (hoveredTargetId == targetId) hoveredTargetId = null
    }

    /** Actualiza los bounds de una zona ya registrada. */
    internal fun updateTargetBounds(targetId: String, bounds: Rect) {
        val index = targetBounds.indexOfFirst { it.id == targetId }
        targetBounds = if (index >= 0) {
            targetBounds.toMutableList().also { it[index] = ReEndTargetBounds(targetId, bounds) }
        } else {
            targetBounds + ReEndTargetBounds(targetId, bounds)
        }
    }

    private fun resetSession() {
        draggingId = null
        hoveredTargetId = null
    }
}

/** Crea y recuerda un [ReEndDragAndDropState] para [items]. */
@Composable
fun <T> rememberReEndDragAndDropState(
    items: List<T>,
    idOf: (T) -> String,
): ReEndDragAndDropState<T> {
    val state = remember { ReEndDragAndDropState(items, idOf) }
    // Mantiene el estado sincronizado sin recrearlo (y sin perder una sesión activa).
    SideEffect { state.updateItems(items) }
    return state
}

/* ──────────────────────────────────────────────────────────────────────────
 * Modifiers
 * ────────────────────────────────────────────────────────────────────────── */

private val DraggedElevation = ReEndSpace.s2
private val DropTargetBorderWidth = ReEndSpace.s1 / 2
private val DefaultDragShape = RoundedCornerShape(ReEndRadius.md)

/**
 * Convierte el elemento [id] en una fuente de arrastre.
 *
 * - [ReEndDragActivation.LongPress] (por defecto) evita competir con el scroll táctil.
 * - [ReEndDragActivation.Handle] inicia el arrastre inmediatamente; úsalo en un asa
 *   pequeña, no en toda la tarjeta.
 * - El origen se eleva y se atenúa mientras se arrastra; con
 *   `ReEndTheme.reduceMotion` las transiciones se aplican de inmediato.
 * - Al soltar, resuelve el target por hit-testing con los bounds registrados por
 *   [reEndDropTarget] y llama a `state.drop()` (que ejecuta el `onDrop` del target).
 * - Si el gesto se cancela, limpia el estado con `state.cancel()`.
 *
 * ## Accesibilidad
 *
 * No depende solo del gesto. La semántica del elemento expone una acción
 * `Move to <label>` por cada zona registrada y el teclado acepta `Ctrl/Alt + flechas`
 * (izquierda/arriba = anterior, derecha/abajo = siguiente). [currentTargetId] permite
 * indicar en qué zona está el item para empezar el recorrido desde ahí.
 *
 * ## Límites
 *
 * - El hit-testing usa bounds de la raíz de la ventana: no cruza ventanas, diálogos en
 *   otra `Window` ni procesos.
 * - No dibuja un preview flotante ni hace auto-scroll. El item se eleva en su sitio y el
 *   host decide si desplaza el contenedor durante el arrastre.
 *
 * @param id id del item en [state].
 * @param state estado compartido con los drop targets.
 * @param enabled desactiva gesto, foco y acciones accesibles.
 * @param activation long-press o asa inmediata.
 * @param currentTargetId zona actual del item, usada por el teclado.
 * @param interactionSource fuente para compartir foco con el `clickable` del host; si
 *   es `null` se crea una propia.
 * @param shape forma usada por la elevación (y por el anillo de foco del host).
 */
fun <T> Modifier.reEndDragSource(
    id: String,
    state: ReEndDragAndDropState<T>,
    enabled: Boolean = true,
    activation: ReEndDragActivation = ReEndDragActivation.LongPress,
    currentTargetId: String? = null,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = DefaultDragShape,
): Modifier = composed {
    val haptics = LocalReEndHaptics.current
    val fallbackInteraction = remember { MutableInteractionSource() }
    val interaction = interactionSource ?: fallbackInteraction

    var originInRoot by remember { mutableStateOf(Offset.Zero) }
    val currentOrigin = rememberUpdatedState(originInRoot)

    // Si la fuente se desmonta o se desactiva a mitad de gesto, no dejamos una sesión
    // huérfana con el item atenuado.
    DisposableEffect(state, id) {
        onDispose {
            if (state.draggingId == id) state.cancel()
        }
    }
    LaunchedEffect(enabled) {
        if (!enabled && state.draggingId == id) state.cancel()
    }

    val dragging = state.draggingId == id
    val elevation by animateDpAsState(
        targetValue = if (dragging) DraggedElevation else 0.dp,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "reEndDragElevation",
    )
    val dragAlpha by animateFloatAsState(
        targetValue = if (dragging) ReEndOpacity.muted else 1f,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "reEndDragAlpha",
    )

    val moveActions = if (enabled) {
        state.targets.map { target ->
            CustomAccessibilityAction(label = "Move to ${target.label}") {
                state.moveTo(id, target.id)
            }
        }
    } else {
        emptyList()
    }
    val dragStateDescription = when {
        !enabled || state.targets.isEmpty() -> null
        dragging -> "Dragging. Use Move to actions or Control or Alt plus arrow keys to move."
        else -> "Draggable. Use Move to actions or Control or Alt plus arrow keys to move."
    }

    this
        .onGloballyPositioned { originInRoot = it.boundsInRoot().topLeft }
        .graphicsLayer {
            shadowElevation = elevation.toPx()
            this.alpha = dragAlpha
            this.shape = shape
        }
        .focusable(interactionSource = interaction, enabled = enabled)
        .onPreviewKeyEvent { event ->
            if (!enabled || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            if (!event.isCtrlPressed && !event.isAltPressed) return@onPreviewKeyEvent false
            val direction = when (event.key) {
                Key.DirectionLeft, Key.DirectionUp -> ReEndDragDirection.Previous
                Key.DirectionRight, Key.DirectionDown -> ReEndDragDirection.Next
                else -> return@onPreviewKeyEvent false
            }
            val target = state.adjacentTarget(currentTargetId, direction)
                ?: return@onPreviewKeyEvent false
            state.moveTo(id, target.id)
        }
        .semantics {
            dragStateDescription?.let { stateDescription = it }
            if (moveActions.isNotEmpty()) customActions = moveActions
        }
        .pointerInput(id, state, enabled, activation) {
            if (!enabled) return@pointerInput

            var lastPosition = Offset.Zero

            fun begin(local: Offset) {
                lastPosition = currentOrigin.value + local
                if (state.startDrag(id)) {
                    when (activation) {
                        ReEndDragActivation.LongPress -> haptics?.longPress()
                        ReEndDragActivation.Handle -> haptics?.selection()
                    }
                }
            }

            fun move(change: androidx.compose.ui.input.pointer.PointerInputChange, amount: Offset) {
                change.consume()
                lastPosition += amount
                state.updateTarget(state.targetAt(lastPosition))
            }

            fun end() {
                state.updateTarget(state.targetAt(lastPosition))
                state.drop()
            }

            fun cancelDrag() {
                state.cancel()
            }

            when (activation) {
                ReEndDragActivation.LongPress -> detectDragGesturesAfterLongPress(
                    onDragStart = ::begin,
                    onDrag = ::move,
                    onDragEnd = ::end,
                    onDragCancel = ::cancelDrag,
                )

                ReEndDragActivation.Handle -> detectDragGestures(
                    onDragStart = ::begin,
                    onDrag = ::move,
                    onDragEnd = ::end,
                    onDragCancel = ::cancelDrag,
                )
            }
        }
}

/**
 * Convierte el elemento en una zona de drop.
 *
 * Registra el target (id, etiqueta y orden), guarda sus bounds en coordenadas de la raíz
 * y ejecuta [onDrop] cuando el gesto o una acción accesible sueltan un item encima.
 *
 * Mientras es el [ReEndDragAndDropState.hoveredTargetId], dibuja un tinte y un borde con
 * los tokens del tema; en reposo no altera el aspecto del host. La animación respeta
 * `ReEndTheme.reduceMotion`.
 *
 * Los [targetId] deben ser únicos entre los targets montados: el estado guarda un handler
 * y unos bounds por id. Si el target se desmonta o se desactiva, se da de baja y se limpia
 * el resaltado.
 *
 * @param targetId id estable de la zona.
 * @param state estado compartido con las fuentes.
 * @param label etiqueta humana para “Move to …”; por defecto se usa [targetId].
 * @param order posición lógica para la navegación por teclado.
 * @param enabled desactiva el registro, el hit-testing y el resaltado.
 * @param shape forma del resaltado.
 * @param onDrop recibe el item soltado y el id de la zona.
 */
fun <T> Modifier.reEndDropTarget(
    targetId: String,
    state: ReEndDragAndDropState<T>,
    label: String? = null,
    order: Int = 0,
    enabled: Boolean = true,
    shape: Shape = DefaultDragShape,
    onDrop: (T, String) -> Unit,
): Modifier = composed {
    val colors = ReEndTheme.colors
    val currentOnDrop by rememberUpdatedState(onDrop)
    val resolvedLabel = label ?: targetId

    DisposableEffect(state, targetId, resolvedLabel, order, enabled) {
        if (enabled) {
            state.registerTarget(
                target = ReEndDropTarget(id = targetId, label = resolvedLabel, order = order),
                onDrop = { item, id -> currentOnDrop(item, id) },
            )
        }
        onDispose { state.unregisterTarget(targetId) }
    }

    val active = enabled &&
        state.draggingId != null &&
        state.hoveredTargetId == targetId

    val fillColor by animateColorAsState(
        targetValue = colors.primary.copy(alpha = if (active) ReEndOpacity.hover else 0f),
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "reEndDropFill",
    )
    val borderColor by animateColorAsState(
        targetValue = colors.primary.copy(alpha = if (active) 1f else 0f),
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "reEndDropBorder",
    )

    this
        .onGloballyPositioned {
            if (enabled) state.updateTargetBounds(targetId, it.boundsInRoot())
        }
        .drawBehind {
            if (fillColor.alpha == 0f && borderColor.alpha == 0f) return@drawBehind
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, color = fillColor)
            drawOutline(
                outline = outline,
                color = borderColor,
                style = Stroke(width = DropTargetBorderWidth.toPx()),
            )
        }
        .semantics {
            if (active) stateDescription = "Drop target active"
        }
}
