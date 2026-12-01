package com.selios.reend.components.gesture

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme

/** Dirección del redimensionado de un panel. */
enum class ReEndResizeDirection { Horizontal, Vertical }

private val KeyboardStep = 16.dp

/**
 * Configuración de un panel dentro de [ReEndPanelGroup].
 *
 * Los pesos se normalizan internamente a fracciones que suman 1. [minWeight] y
 * [maxWeight] se expresan en esa misma escala (0..1) y limitan el resultado del arrastre.
 */
@Immutable
data class ReEndPanelConfig(
    val weight: Float = 1f,
    val minWeight: Float = 0f,
    val maxWeight: Float = 1f,
)

/**
 * Normaliza una lista de pesos a fracciones que suman 1. Pesos no finitos o negativos
 * cuentan como 0; si todos son 0 se reparte el espacio a partes iguales.
 */
internal fun normalizePanelWeights(weights: List<Float>): List<Float> {
    if (weights.isEmpty()) return emptyList()
    val sanitized = weights.map { weight ->
        if (weight.isFinite() && weight > 0f) weight else 0f
    }
    val total = sanitized.sum()
    if (total <= 0f) return List(weights.size) { 1f / weights.size }
    return sanitized.map { it / total }
}

/**
 * Mueve [deltaFraction] del panel [index] al panel [index] + 1, respetando sus mínimos y
 * máximos. La suma de la pareja se conserva; el resto de paneles no cambia.
 */
internal fun resizePanelWeights(
    weights: List<Float>,
    index: Int,
    deltaFraction: Float,
    minWeights: List<Float> = emptyList(),
    maxWeights: List<Float> = emptyList(),
): List<Float> {
    if (index !in 0 until weights.lastIndex) return weights
    if (!deltaFraction.isFinite() || deltaFraction == 0f) return weights

    val first = weights[index]
    val second = weights[index + 1]
    val pairTotal = first + second
    if (pairTotal <= 0f) return weights

    val minFirst = minWeights.getOrElse(index) { 0f }.coerceIn(0f, pairTotal)
    val maxFirst = maxWeights.getOrElse(index) { 1f }.coerceIn(minFirst, 1f)
    val minSecond = minWeights.getOrElse(index + 1) { 0f }.coerceIn(0f, pairTotal)
    val maxSecond = maxWeights.getOrElse(index + 1) { 1f }.coerceIn(minSecond, 1f)

    // Rango válido para el primer panel que además respeta los límites del segundo.
    val lower = maxOf(minFirst, pairTotal - maxSecond)
    val upper = minOf(maxFirst, pairTotal - minSecond)
    val desired = (first + deltaFraction).coerceIn(minFirst, maxFirst)
    val newFirst = if (lower <= upper) desired.coerceIn(lower, upper) else desired
    val newSecond = pairTotal - newFirst

    return weights.toMutableList().also {
        it[index] = newFirst
        it[index + 1] = newSecond
    }
}

/**
 * Estado de [ReEndPanelGroup]: pesos actuales y operación de resize entre paneles vecinos.
 * Se puede elevar para persistir el layout; [ReEndPanelGroup] usa
 * [rememberReEndPanelGroupState] por defecto.
 */
@Stable
class ReEndPanelGroupState internal constructor(
    initialWeights: List<Float>,
    initialMinWeights: List<Float>,
    initialMaxWeights: List<Float>,
) {
    var weights by mutableStateOf(initialWeights)
        private set

    internal var minWeights: List<Float> = initialMinWeights
    internal var maxWeights: List<Float> = initialMaxWeights

    val panelCount: Int get() = weights.size

    /**
     * Redimensiona la pareja ([separatorIndex], [separatorIndex] + 1).
     * @return `true` si los pesos cambiaron.
     */
    fun resize(separatorIndex: Int, deltaFraction: Float): Boolean {
        val next = resizePanelWeights(weights, separatorIndex, deltaFraction, minWeights, maxWeights)
        if (next == weights) return false
        weights = next
        return true
    }

    /** Restablece los pesos desde una configuración (no dispara callbacks del grupo). */
    fun applyConfig(panels: List<ReEndPanelConfig>) {
        weights = normalizePanelWeights(panels.map { it.weight })
        minWeights = panels.map { it.minWeight.coerceIn(0f, 1f) }
        maxWeights = panels.map { it.maxWeight.coerceIn(0f, 1f) }
    }

    internal fun sync(
        normalizedWeights: List<Float>,
        mins: List<Float>,
        maxs: List<Float>,
    ) {
        if (weights.size != normalizedWeights.size || weights != normalizedWeights) {
            weights = normalizedWeights
        }
        minWeights = mins
        maxWeights = maxs
    }
}

/** Crea y recuerda el estado de un [ReEndPanelGroup] a partir de su configuración. */
@Composable
fun rememberReEndPanelGroupState(
    panels: List<ReEndPanelConfig>,
): ReEndPanelGroupState {
    val normalized = remember(panels) { normalizePanelWeights(panels.map { it.weight }) }
    val mins = remember(panels) { panels.map { it.minWeight.coerceIn(0f, 1f) } }
    val maxs = remember(panels) { panels.map { it.maxWeight.coerceIn(0f, 1f) } }
    val state = remember { ReEndPanelGroupState(normalized, mins, maxs) }
    LaunchedEffect(panels) {
        state.sync(normalized, mins, maxs)
    }
    return state
}

/**
 * Panel redimensionable de ReEnd, portado de `Panel` (react-resizable-panels).
 *
 * Contenedor simple pensado para usarse dentro de un `Row`/`Column` con
 * `Modifier.weight(...)`, separando paneles con [ReEndResizeHandle]. Para un grupo con
 * pesos gestionados y mínimos/máximos, usar [ReEndPanelGroup].
 */
@Composable
fun ReEndPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier, contentAlignment = Alignment.TopStart) { content() }
}

/**
 * Asa de redimensionado de ReEnd, portada de `ResizeHandle` (◆).
 *
 * Reporta el arrastre vía [onResize] (delta en px) y soporta teclado (flechas) como acción
 * alternativa de accesibilidad, con [onResizeStep]. El área táctil es de [hitTargetSize]
 * (48 dp por defecto) aunque el carril visual sea de 4 dp (`w-1`/`h-1`).
 *
 * Paridad web: carril `border` → `primary/40` en hover/focus, diamante de 8 px que pasa a
 * `primary` solo en hover, transición de color de 150 ms.
 *
 * @param direction horizontal (columna) o vertical (fila).
 * @param hitTargetSize grosor del área interactiva; el grupo usa 12 dp para no separar de más.
 */
@Composable
fun ReEndResizeHandle(
    modifier: Modifier = Modifier,
    direction: ReEndResizeDirection = ReEndResizeDirection.Horizontal,
    onResize: (deltaPx: Float) -> Unit = {},
    onResizeStep: (stepPx: Float) -> Unit = {},
    hitTargetSize: Dp = 48.dp,
) {
    val colors = ReEndTheme.colors
    val density = LocalDensity.current

    var dragging by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    val currentOnResize = rememberUpdatedState(onResize)
    val currentOnResizeStep = rememberUpdatedState(onResizeStep)

    val active = dragging || focused || hovered
    val stripColor by animateColorAsState(
        targetValue = if (active) colors.primary.copy(alpha = 0.4f) else colors.border,
        animationSpec = tween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "resize-strip",
    )
    // `group-hover:text-primary` — el foco no cambia el diamante (solo el carril).
    val diamondColor by animateColorAsState(
        targetValue = if (hovered) colors.primary else colors.mutedForeground,
        animationSpec = tween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "resize-diamond",
    )

    val horizontal = direction == ReEndResizeDirection.Horizontal

    Box(
        modifier = modifier
            .then(
                if (horizontal) {
                    Modifier.width(hitTargetSize).fillMaxHeight()
                } else {
                    Modifier.height(hitTargetSize).fillMaxWidth()
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .hoverable(interaction)
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    val step = with(density) { KeyboardStep.toPx() }
                    // react-resizable-panels solo responde al eje del separador:
                    // horizontal ←/→, vertical ↑/↓.
                    when {
                        horizontal && event.key == Key.DirectionLeft -> { currentOnResizeStep.value(-step); true }
                        horizontal && event.key == Key.DirectionRight -> { currentOnResizeStep.value(step); true }
                        !horizontal && event.key == Key.DirectionUp -> { currentOnResizeStep.value(-step); true }
                        !horizontal && event.key == Key.DirectionDown -> { currentOnResizeStep.value(step); true }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .semantics { contentDescription = "Resize" }
            .pointerInput(direction) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDrag = { change, amount ->
                        change.consume()
                        val delta = if (horizontal) amount.x else amount.y
                        currentOnResize.value(delta)
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        // Carril visual fino (1 px = 4 dp en la escala del sistema).
        Box(
            if (horizontal) {
                Modifier.width(4.dp).fillMaxHeight().background(stripColor)
            } else {
                Modifier.height(4.dp).fillMaxWidth().background(stripColor)
            },
        )
        // Diamante central de 8 px.
        Box(
            Modifier
                .size(8.dp)
                .graphicsLayer { rotationZ = if (horizontal) 0f else 90f }
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val path = Path().apply {
                        moveTo(w / 2f, 0f)
                        lineTo(w, h / 2f)
                        lineTo(w / 2f, h)
                        lineTo(0f, h / 2f)
                        close()
                    }
                    drawPath(path, diamondColor)
                },
        )
    }
}

/**
 * Grupo redimensionable real, portado de `PanelGroup` (react-resizable-panels).
 *
 * Distribuye [panels] con `Modifier.weight` (normalizado), inserta [ReEndResizeHandle]
 * entre cada pareja y actualiza los pesos durante el arrastre o con las flechas del teclado.
 * [onWeightsChange] permite elevar/persistir el layout.
 *
 * Ejemplo:
 * ```kotlin
 * ReEndPanelGroup(
 *     panels = listOf(
 *         ReEndPanelConfig(weight = 2f),
 *         ReEndPanelConfig(weight = 1f, minWeight = 0.2f),
 *     ),
 *     onWeightsChange = { saved = it },
 * ) { index -> when (index) { 0 -> Editor() else -> Preview() } }
 * ```
 *
 * @param handleThickness grosor del área táctil de cada asa (12 dp por defecto).
 * @param state estado elevable; por defecto se recuerda desde [panels].
 * @param content contenido de cada panel, recibiendo su índice.
 */
@Composable
fun ReEndPanelGroup(
    panels: List<ReEndPanelConfig>,
    modifier: Modifier = Modifier,
    direction: ReEndResizeDirection = ReEndResizeDirection.Horizontal,
    handleThickness: Dp = 12.dp,
    state: ReEndPanelGroupState = rememberReEndPanelGroupState(panels),
    onWeightsChange: ((List<Float>) -> Unit)? = null,
    content: @Composable (index: Int) -> Unit,
) {
    if (panels.isEmpty()) return
    val horizontal = direction == ReEndResizeDirection.Horizontal
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val totalDp = if (horizontal) maxWidth else maxHeight
        val totalPx = with(density) { totalDp.toPx() }.let { if (it.isFinite()) it else 1f }
        val handlePx = with(density) { handleThickness.toPx() }
        val panelSpacePx = (totalPx - handlePx * (panels.size - 1)).coerceAtLeast(1f)
        val fillCrossAxis = if (horizontal) constraints.hasBoundedHeight else constraints.hasBoundedWidth
        val crossAxisModifier = if (fillCrossAxis) {
            if (horizontal) Modifier.fillMaxHeight() else Modifier.fillMaxWidth()
        } else {
            Modifier
        }
        val groupModifier = if (horizontal) {
            if (fillCrossAxis) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        } else {
            if (fillCrossAxis) Modifier.fillMaxSize() else Modifier.fillMaxHeight()
        }

        fun applyDelta(separatorIndex: Int, deltaPx: Float) {
            val fraction = deltaPx / panelSpacePx
            if (state.resize(separatorIndex, fraction)) {
                onWeightsChange?.invoke(state.weights)
            }
        }

        @Composable
        fun GroupHandle(separatorIndex: Int) {
            ReEndResizeHandle(
                direction = direction,
                hitTargetSize = handleThickness,
                onResize = { deltaPx -> applyDelta(separatorIndex, deltaPx) },
                onResizeStep = { stepPx -> applyDelta(separatorIndex, stepPx) },
            )
        }

        if (horizontal) {
            Row(modifier = groupModifier) {
                panels.forEachIndexed { index, _ ->
                    if (index > 0) GroupHandle(index - 1)
                    Box(
                        modifier = Modifier
                            .weight(state.weights.getOrElse(index) { 1f }.coerceAtLeast(0.0001f))
                            .then(crossAxisModifier),
                    ) {
                        content(index)
                    }
                }
            }
        } else {
            Column(modifier = groupModifier) {
                panels.forEachIndexed { index, _ ->
                    if (index > 0) GroupHandle(index - 1)
                    Box(
                        modifier = Modifier
                            .weight(state.weights.getOrElse(index) { 1f }.coerceAtLeast(0.0001f))
                            .then(crossAxisModifier),
                    ) {
                        content(index)
                    }
                }
            }
        }
    }
}
