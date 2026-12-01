package com.selios.reend.components.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndSelectionStateTest {

    private val ordered = listOf("a", "b", "c", "d")

    @Test
    fun multipleToggleAddsAndRemoves() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Multiple)
        val selected = state.withToggle("b", ordered)
        assertTrue(selected.isSelected("b"))
        assertEquals(setOf("b"), selected.selectedIds)

        val deselected = selected.withToggle("b", ordered)
        assertFalse(deselected.isSelected("b"))
        assertEquals(emptySet<String>(), deselected.selectedIds)
    }

    @Test
    fun singleAlwaysReplacesAndCannotBeDeselectedByToggle() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Single)
        val first = state.withToggle("a", ordered)
        assertEquals(setOf("a"), first.selectedIds)

        val second = first.withToggle("c", ordered)
        assertEquals(setOf("c"), second.selectedIds)
        assertEquals("c", second.anchorId)

        val repeated = second.withToggle("c", ordered)
        assertEquals(setOf("c"), repeated.selectedIds)
    }

    @Test
    fun shiftRangeExtendsFromAnchor() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Multiple)
            .withToggle("b", ordered)

        val ranged = state.withToggle("d", ordered, extendRange = true)
        assertEquals(setOf("b", "c", "d"), ranged.selectedIds)
        // El ancla original se conserva para reajustar el rango con otro Shift.
        assertEquals("b", ranged.anchorId)

        val shrunk = ranged.withToggle("c", ordered, extendRange = true)
        assertEquals(setOf("b", "c", "d"), shrunk.selectedIds)
        assertEquals("b", shrunk.anchorId)
    }

    @Test
    fun shiftRangeWithoutAnchorFallsBackToToggle() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Multiple)
        val ranged = state.withToggle("c", ordered, extendRange = true)
        assertEquals(setOf("c"), ranged.selectedIds)
        assertEquals("c", ranged.anchorId)
    }

    @Test
    fun rangeWithUnknownIdFallsBackToToggle() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Multiple)
            .withToggle("b", ordered)
        val ranged = state.withRange("b", "missing", ordered)
        assertEquals(setOf("b", "missing"), ranged.selectedIds)
    }

    @Test
    fun selectAllAndClear() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Multiple)
        val all = state.withSelectAll(ordered)
        assertEquals(ordered.toSet(), all.selectedIds)
        assertTrue(all.allSelected(ordered))
        assertFalse(all.someSelected(ordered))

        val cleared = all.withClear()
        assertEquals(emptySet<String>(), cleared.selectedIds)
        assertNull(cleared.anchorId)
        assertFalse(cleared.allSelected(ordered))
        assertFalse(cleared.someSelected(ordered))
    }

    @Test
    fun partialSelectionIsIndeterminate() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Multiple)
            .withToggle("b", ordered)
        assertTrue(state.someSelected(ordered))
        assertFalse(state.allSelected(ordered))
    }

    @Test
    fun emptyCollectionIsNeverAllSelected() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Multiple)
        assertFalse(state.allSelected(emptyList()))
        assertFalse(state.someSelected(emptyList()))
    }

    @Test
    fun selectAllInSingleModeSelectsFirstItem() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Single)
            .withSelectAll(ordered)
        assertEquals(setOf("a"), state.selectedIds)
        assertEquals("a", state.anchorId)
    }

    @Test
    fun replacingSelectionNormalizesSingleModeAndAnchor() {
        val state = ReEndSelectionState(mode = ReEndSelectionMode.Single)
            .withSelectedIds(listOf("b", "d"))
        assertEquals(setOf("b"), state.selectedIds)
        assertEquals("b", state.anchorId)

        val multiple = state.withMode(ReEndSelectionMode.Multiple)
            .withSelectedIds(listOf("a", "c"))
        assertEquals(setOf("a", "c"), multiple.selectedIds)
        assertEquals("c", multiple.anchorId)
    }

    @Test
    fun selectedInOrderRespectsVisibleOrder() {
        val state = ReEndSelectionState(selectedIds = setOf("d", "a"))
        assertEquals(listOf("a", "d"), state.selectedInOrder(ordered))
    }
}
