package com.selios.reend.components.core

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndPopupPositioningTest {

    private val window = IntSize(width = 300, height = 300)

    private fun position(
        anchor: IntRect,
        popup: IntSize,
        side: ReEndPopupSide = ReEndPopupSide.Bottom,
        align: ReEndPopupAlign = ReEndPopupAlign.Center,
        sideOffsetPx: Int = 0,
        marginPx: Int = 0,
        flip: Boolean = true,
        shift: Boolean = true,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ): IntOffset = ReEndPopupPositionProvider(
        anchor = anchor,
        side = side,
        align = align,
        sideOffsetPx = sideOffsetPx,
        marginPx = marginPx,
        flip = flip,
        shift = shift,
    ).calculatePosition(
        anchorBounds = anchor,
        windowSize = window,
        layoutDirection = layoutDirection,
        popupContentSize = popup,
    )

    @Test
    fun bottomCenteredAppliesSideOffset() {
        val result = position(
            anchor = IntRect(left = 100, top = 100, right = 200, bottom = 140),
            popup = IntSize(width = 80, height = 40),
            sideOffsetPx = 6,
        )
        assertEquals(IntOffset(110, 146), result)
    }

    @Test
    fun bottomFlipsToTopWhenItDoesNotFit() {
        val result = position(
            anchor = IntRect(left = 100, top = 250, right = 200, bottom = 290),
            popup = IntSize(width = 80, height = 40),
            sideOffsetPx = 4,
        )
        assertEquals(IntOffset(110, 206), result)
    }

    @Test
    fun topFlipsToBottomWhenItDoesNotFit() {
        val result = position(
            anchor = IntRect(left = 100, top = 10, right = 200, bottom = 50),
            popup = IntSize(width = 80, height = 40),
            side = ReEndPopupSide.Top,
            sideOffsetPx = 4,
        )
        assertEquals(IntOffset(110, 54), result)
    }

    @Test
    fun rightFlipsToLeftWhenItDoesNotFit() {
        val result = position(
            anchor = IntRect(left = 260, top = 100, right = 295, bottom = 140),
            popup = IntSize(width = 60, height = 40),
            side = ReEndPopupSide.Right,
            align = ReEndPopupAlign.Start,
            sideOffsetPx = 4,
        )
        assertEquals(IntOffset(196, 100), result)
    }

    @Test
    fun alignEndShiftsInsideWindowMargin() {
        val result = position(
            anchor = IntRect(left = 270, top = 50, right = 300, bottom = 90),
            popup = IntSize(width = 100, height = 40),
            align = ReEndPopupAlign.End,
            marginPx = 8,
        )
        // 300 - 100 = 200, recortado al máximo 300 - 100 - 8 = 192.
        assertEquals(IntOffset(192, 90), result)
    }

    @Test
    fun alignStartHonoursRtl() {
        val anchor = IntRect(left = 100, top = 50, right = 200, bottom = 90)
        val ltr = position(
            anchor = anchor,
            popup = IntSize(width = 60, height = 40),
            align = ReEndPopupAlign.Start,
        )
        val rtl = position(
            anchor = anchor,
            popup = IntSize(width = 60, height = 40),
            align = ReEndPopupAlign.Start,
            layoutDirection = LayoutDirection.Rtl,
        )
        assertEquals(100, ltr.x)
        // En RTL `start` es el borde derecho del ancla.
        assertEquals(140, rtl.x)
    }

    @Test
    fun shiftClampsBothAxesWhenPopupWouldOverflow() {
        val result = position(
            anchor = IntRect(left = 280, top = 280, right = 300, bottom = 300),
            popup = IntSize(width = 80, height = 80),
            align = ReEndPopupAlign.End,
            sideOffsetPx = 20,
            marginPx = 8,
            flip = false,
        )
        assertEquals(IntOffset(212, 212), result)
    }

    @Test
    fun disabledFlipKeepsRequestedSideAndStillClamps() {
        val result = position(
            anchor = IntRect(left = 100, top = 250, right = 200, bottom = 290),
            popup = IntSize(width = 80, height = 40),
            sideOffsetPx = 4,
            flip = false,
        )
        // Se queda abajo (294) pero el shift lo recorta a 300 - 40.
        assertEquals(IntOffset(110, 260), result)
    }

    @Test
    fun oversizedPopupIsPinnedToTopLeftMargin() {
        val result = position(
            anchor = IntRect(left = 150, top = 150, right = 160, bottom = 160),
            popup = IntSize(width = 400, height = 400),
            marginPx = 8,
        )
        assertEquals(IntOffset(8, 8), result)
    }

    @Test
    fun pointAnchorWithStartAlignmentPlacesPanelAtPoint() {
        val point = IntOffset(120, 140)
        val result = ReEndPopupPositionProvider(
            anchor = IntRect(point.x, point.y, point.x, point.y),
            side = ReEndPopupSide.Bottom,
            align = ReEndPopupAlign.Start,
            marginPx = 8,
            flip = false,
        ).calculatePosition(
            anchorBounds = IntRect.Zero,
            windowSize = window,
            layoutDirection = LayoutDirection.Ltr,
            popupContentSize = IntSize(width = 100, height = 80),
        )
        assertEquals(IntOffset(120, 140), result)
    }

    @Test
    fun availableSpaceAccountsForOffsetAndMargin() {
        val anchor = IntRect(left = 20, top = 40, right = 120, bottom = 100)
        assertEquals(
            188,
            reEndAvailableSpace(
                side = ReEndPopupSide.Bottom,
                anchor = anchor,
                windowWidth = 300,
                windowHeight = 300,
                sideOffsetPx = 4,
                marginPx = 8,
            ),
        )
        assertEquals(
            28,
            reEndAvailableSpace(
                side = ReEndPopupSide.Top,
                anchor = anchor,
                windowWidth = 300,
                windowHeight = 300,
                sideOffsetPx = 4,
                marginPx = 8,
            ),
        )
    }
}
