package com.selios.reend.components.core

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider

/**
 * Lado físico al que se ancla un popup. Equivale a `side` de Radix (`top`/`right`/
 * `bottom`/`left`): los lados no cambian con RTL; solo lo hace `align`.
 */
enum class ReEndPopupSide { Top, Bottom, Left, Right }

/**
 * Alineación en el eje transversal. Equivale a `align` de Radix:
 * `start`/`end` son lógicos (se invierten en RTL) y `center` centra respecto al ancla.
 */
enum class ReEndPopupAlign { Start, Center, End }

/** Lado opuesto de [this] (usado por `avoidCollisions` al hacer flip). */
internal fun ReEndPopupSide.reEndOppositeSide(): ReEndPopupSide = when (this) {
    ReEndPopupSide.Top -> ReEndPopupSide.Bottom
    ReEndPopupSide.Bottom -> ReEndPopupSide.Top
    ReEndPopupSide.Left -> ReEndPopupSide.Right
    ReEndPopupSide.Right -> ReEndPopupSide.Left
}

/** Espacio disponible entre el ancla y el borde de la ventana para [side]. */
internal fun reEndAvailableSpace(
    side: ReEndPopupSide,
    anchor: IntRect,
    windowWidth: Int,
    windowHeight: Int,
    sideOffsetPx: Int,
    marginPx: Int,
): Int = when (side) {
    ReEndPopupSide.Top -> anchor.top - sideOffsetPx - marginPx
    ReEndPopupSide.Bottom -> windowHeight - anchor.bottom - sideOffsetPx - marginPx
    ReEndPopupSide.Left -> anchor.left - sideOffsetPx - marginPx
    ReEndPopupSide.Right -> windowWidth - anchor.right - sideOffsetPx - marginPx
}

/**
 * Resuelve el lado final aplicando flip (`avoidCollisions`) como Radix:
 * si el lado preferido no cabe, se elige el opuesto cuando ofrece más espacio.
 * Sin flip se conserva el lado solicitado y el clamp final evita salir de la ventana.
 */
internal fun reEndResolvePopupSide(
    side: ReEndPopupSide,
    anchor: IntRect,
    popupWidth: Int,
    popupHeight: Int,
    windowWidth: Int,
    windowHeight: Int,
    sideOffsetPx: Int,
    marginPx: Int,
    flip: Boolean,
): ReEndPopupSide {
    if (!flip) return side
    val required = when (side) {
        ReEndPopupSide.Top, ReEndPopupSide.Bottom -> popupHeight
        ReEndPopupSide.Left, ReEndPopupSide.Right -> popupWidth
    }
    val preferredSpace = reEndAvailableSpace(
        side, anchor, windowWidth, windowHeight, sideOffsetPx, marginPx,
    )
    if (preferredSpace >= required) return side
    val opposite = side.reEndOppositeSide()
    val oppositeSpace = reEndAvailableSpace(
        opposite, anchor, windowWidth, windowHeight, sideOffsetPx, marginPx,
    )
    return if (oppositeSpace > preferredSpace) opposite else side
}

/**
 * Calcula la posición final de un popup.
 *
 * - `sideOffset` separa el popup del ancla en el eje principal.
 * - `align` coloca el popup en el eje transversal (RTL-aware en lados verticales).
 * - `shift` recorta la posición a `[margin, ventana − popup − margin]` para que el
 *   panel nunca quede fuera de la ventana (equivalente a `shift` de Radix).
 */
internal fun reEndPopupOffset(
    side: ReEndPopupSide,
    align: ReEndPopupAlign,
    anchor: IntRect,
    popupWidth: Int,
    popupHeight: Int,
    windowWidth: Int,
    windowHeight: Int,
    sideOffsetPx: Int,
    marginPx: Int,
    layoutDirection: LayoutDirection,
    shift: Boolean,
): IntOffset {
    // `align: start/end` es lógico en el eje horizontal (Radix usa `dir`).
    val horizontalAlign = if (layoutDirection == LayoutDirection.Rtl) {
        when (align) {
            ReEndPopupAlign.Start -> ReEndPopupAlign.End
            ReEndPopupAlign.End -> ReEndPopupAlign.Start
            ReEndPopupAlign.Center -> ReEndPopupAlign.Center
        }
    } else {
        align
    }

    val alignedX = when (horizontalAlign) {
        ReEndPopupAlign.Start -> anchor.left
        ReEndPopupAlign.Center -> anchor.left + (anchor.width - popupWidth) / 2
        ReEndPopupAlign.End -> anchor.right - popupWidth
    }
    val alignedY = when (align) {
        ReEndPopupAlign.Start -> anchor.top
        ReEndPopupAlign.Center -> anchor.top + (anchor.height - popupHeight) / 2
        ReEndPopupAlign.End -> anchor.bottom - popupHeight
    }

    var x = alignedX
    var y = alignedY
    when (side) {
        ReEndPopupSide.Top -> y = anchor.top - popupHeight - sideOffsetPx
        ReEndPopupSide.Bottom -> y = anchor.bottom + sideOffsetPx
        ReEndPopupSide.Left -> {
            x = anchor.left - popupWidth - sideOffsetPx
            y = alignedY
        }
        ReEndPopupSide.Right -> {
            x = anchor.right + sideOffsetPx
            y = alignedY
        }
    }

    if (!shift) return IntOffset(x, y)

    val safeMargin = marginPx.coerceAtLeast(0)
    val maxX = (windowWidth - popupWidth - safeMargin).coerceAtLeast(safeMargin)
    val maxY = (windowHeight - popupHeight - safeMargin).coerceAtLeast(safeMargin)
    return IntOffset(
        x = x.coerceIn(safeMargin, maxX),
        y = y.coerceIn(safeMargin, maxY),
    )
}

/**
 * Provider de posicionamiento común para Tooltip, Popover, Dropdown, Select y
 * ContextMenu.
 *
 * Mantiene el ancla medida por el llamador en coordenadas de ventana (Popups de
 * Compose reciben `windowSize` en las mismas unidades), aplica flip/shift y
 * garantiza que el panel quede dentro de la ventana.
 *
 * @param anchor rectángulo del ancla en coordenadas de ventana.
 * @param side lado preferido; puede invertirse por flip.
 * @param align alineación transversal.
 * @param sideOffsetPx separación en px respecto al ancla.
 * @param marginPx margen mínimo respecto a los bordes de la ventana.
 * @param flip permite cambiar de lado si no cabe (`avoidCollisions`).
 * @param shift permite recortar la posición a la ventana.
 */
class ReEndPopupPositionProvider(
    private val anchor: IntRect,
    private val side: ReEndPopupSide = ReEndPopupSide.Bottom,
    private val align: ReEndPopupAlign = ReEndPopupAlign.Center,
    private val sideOffsetPx: Int = 0,
    private val marginPx: Int = 0,
    private val flip: Boolean = true,
    private val shift: Boolean = true,
) : PopupPositionProvider {

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val resolvedSide = reEndResolvePopupSide(
            side = side,
            anchor = anchor,
            popupWidth = popupContentSize.width,
            popupHeight = popupContentSize.height,
            windowWidth = windowSize.width,
            windowHeight = windowSize.height,
            sideOffsetPx = sideOffsetPx,
            marginPx = marginPx,
            flip = flip,
        )
        return reEndPopupOffset(
            side = resolvedSide,
            align = align,
            anchor = anchor,
            popupWidth = popupContentSize.width,
            popupHeight = popupContentSize.height,
            windowWidth = windowSize.width,
            windowHeight = windowSize.height,
            sideOffsetPx = sideOffsetPx,
            marginPx = marginPx,
            layoutDirection = layoutDirection,
            shift = shift,
        )
    }
}
