package com.selios.reend.components.core

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReEndRovingFocusTest {

    // ── Teclas ──────────────────────────────────────────────────────────────

    @Test
    fun `vertical orientation maps up and down`() {
        assertEquals(
            ReEndRovingAction.Previous,
            reEndRovingAction(Key.DirectionUp, ReEndRovingOrientation.Vertical),
        )
        assertEquals(
            ReEndRovingAction.Next,
            reEndRovingAction(Key.DirectionDown, ReEndRovingOrientation.Vertical),
        )
        assertNull(reEndRovingAction(Key.DirectionLeft, ReEndRovingOrientation.Vertical))
        assertNull(reEndRovingAction(Key.DirectionRight, ReEndRovingOrientation.Vertical))
    }

    @Test
    fun `horizontal orientation maps left and right`() {
        assertEquals(
            ReEndRovingAction.Previous,
            reEndRovingAction(Key.DirectionLeft, ReEndRovingOrientation.Horizontal),
        )
        assertEquals(
            ReEndRovingAction.Next,
            reEndRovingAction(Key.DirectionRight, ReEndRovingOrientation.Horizontal),
        )
        assertNull(reEndRovingAction(Key.DirectionUp, ReEndRovingOrientation.Horizontal))
        assertNull(reEndRovingAction(Key.DirectionDown, ReEndRovingOrientation.Horizontal))
    }

    @Test
    fun `both orientation maps every arrow`() {
        assertEquals(
            ReEndRovingAction.Next,
            reEndRovingAction(Key.DirectionDown, ReEndRovingOrientation.Both),
        )
        assertEquals(
            ReEndRovingAction.Next,
            reEndRovingAction(Key.DirectionRight, ReEndRovingOrientation.Both),
        )
        assertEquals(
            ReEndRovingAction.Previous,
            reEndRovingAction(Key.DirectionUp, ReEndRovingOrientation.Both),
        )
        assertEquals(
            ReEndRovingAction.Previous,
            reEndRovingAction(Key.DirectionLeft, ReEndRovingOrientation.Both),
        )
    }

    @Test
    fun `home and end always map to first and last`() {
        ReEndRovingOrientation.entries.forEach { orientation ->
            assertEquals(ReEndRovingAction.First, reEndRovingAction(Key.MoveHome, orientation))
            assertEquals(ReEndRovingAction.Last, reEndRovingAction(Key.MoveEnd, orientation))
        }
        assertNull(reEndRovingAction(Key.Tab, ReEndRovingOrientation.Both))
        assertNull(reEndRovingAction(Key.Enter, ReEndRovingOrientation.Both))
    }

    // ── Índice siguiente / anterior ─────────────────────────────────────────

    @Test
    fun `next and previous move one position`() {
        assertEquals(1, reEndRovingIndex(0, 3, step = 1))
        assertEquals(2, reEndRovingIndex(1, 3, step = 1))
        assertEquals(1, reEndRovingIndex(2, 3, step = -1))
        assertEquals(0, reEndRovingIndex(1, 3, step = -1))
    }

    @Test
    fun `wrap cycles at both ends`() {
        assertEquals(0, reEndRovingIndex(2, 3, step = 1, wrap = true))
        assertEquals(2, reEndRovingIndex(0, 3, step = -1, wrap = true))
    }

    @Test
    fun `without wrap the edge index is kept`() {
        assertEquals(2, reEndRovingIndex(2, 3, step = 1, wrap = false))
        assertEquals(0, reEndRovingIndex(0, 3, step = -1, wrap = false))
    }

    @Test
    fun `disabled items are skipped in both directions`() {
        val enabled = { index: Int -> index != 1 }

        assertEquals(2, reEndRovingIndex(0, 3, step = 1, isEnabled = enabled))
        assertEquals(0, reEndRovingIndex(2, 3, step = -1, isEnabled = enabled))
    }

    @Test
    fun `disabled current index enters from the corresponding edge`() {
        val enabled = { index: Int -> index != 0 }

        assertEquals(1, reEndRovingIndex(0, 3, step = 1, isEnabled = enabled))
        assertEquals(2, reEndRovingIndex(0, 3, step = -1, isEnabled = enabled))
    }

    @Test
    fun `empty and fully disabled groups have no target`() {
        assertEquals(-1, reEndRovingIndex(0, 0, step = 1))
        assertEquals(-1, reEndRovingIndex(0, 3, step = 1, isEnabled = { false }))
        assertEquals(-1, reEndRovingEdgeIndex(0, fromEnd = false))
        assertEquals(-1, reEndRovingEdgeIndex(3, fromEnd = true, isEnabled = { false }))
    }

    @Test
    fun `step zero keeps an enabled current index`() {
        assertEquals(2, reEndRovingIndex(2, 4, step = 0))
        assertEquals(1, reEndRovingIndex(0, 4, step = 0, isEnabled = { it != 0 }))
    }

    // ── Home / End ──────────────────────────────────────────────────────────

    @Test
    fun `edges skip disabled items`() {
        val enabled = { index: Int -> index != 0 && index != 4 }

        assertEquals(1, reEndRovingEdgeIndex(5, fromEnd = false, isEnabled = enabled))
        assertEquals(3, reEndRovingEdgeIndex(5, fromEnd = true, isEnabled = enabled))
    }

    @Test
    fun `initial index falls back to the first enabled item`() {
        assertEquals(2, reEndRovingInitialIndex(4, preferredIndex = 2))
        assertEquals(1, reEndRovingInitialIndex(4, preferredIndex = 0, isEnabled = { it != 0 }))
        assertEquals(0, reEndRovingInitialIndex(4, preferredIndex = 9))
        assertEquals(-1, reEndRovingInitialIndex(0, preferredIndex = 0))
        assertEquals(-1, reEndRovingInitialIndex(3, preferredIndex = 0, isEnabled = { false }))
    }
}
