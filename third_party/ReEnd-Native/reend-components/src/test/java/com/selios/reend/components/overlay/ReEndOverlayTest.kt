package com.selios.reend.components.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndOverlayTest {

    @Test
    fun separatorVariant_hasFiveEntries() {
        assertEquals(5, ReEndSeparatorVariant.entries.size)
    }

    @Test
    fun separatorOrientation_hasTwoEntries() {
        assertEquals(2, ReEndSeparatorOrientation.entries.size)
    }

    @Test
    fun menuVariant_hasDefaultAndDanger() {
        assertEquals(2, ReEndMenuVariant.entries.size)
    }

    @Test
    fun filterCommandGroups_blankQueryReturnsAll() {
        val groups = listOf(
            ReEndCommandGroup("Actions", listOf(ReEndCommandItem("a", "Open"), ReEndCommandItem("b", "Save"))),
        )
        assertEquals(1, filterCommandGroups(groups, "   ").size)
        assertEquals(2, filterCommandGroups(groups, "").first().items.size)
    }

    @Test
    fun filterCommandGroups_matchesCaseInsensitive() {
        val groups = listOf(
            ReEndCommandGroup("G", listOf(ReEndCommandItem("a", "Open File"), ReEndCommandItem("b", "Save"))),
        )
        val result = filterCommandGroups(groups, "OPEN")
        assertEquals(1, result.size)
        assertEquals("Open File", result.first().items.first().label)
    }

    @Test
    fun filterCommandGroups_dropsEmptyGroups() {
        val groups = listOf(
            ReEndCommandGroup("G1", listOf(ReEndCommandItem("a", "Open"))),
            ReEndCommandGroup("G2", listOf(ReEndCommandItem("b", "Save"))),
        )
        assertTrue(filterCommandGroups(groups, "zzz").isEmpty())
    }

    @Test
    fun normalizeMenuGroups_itemsBecomesSingleGroup() {
        val result = normalizeMenuGroups(null, listOf(ReEndMenuItem("A"), ReEndMenuItem("B")))
        assertEquals(1, result.size)
        assertEquals(2, result.first().items.size)
        assertNull(result.first().label)
    }

    @Test
    fun normalizeMenuGroups_keepsExplicitGroups() {
        val groups = listOf(ReEndMenuGroup(label = "Group", items = listOf(ReEndMenuItem("A"))))
        assertEquals(groups, normalizeMenuGroups(groups, null))
    }

    @Test
    fun menuExpanded_controlledValueWinsOverInternal() {
        assertTrue(reEndMenuExpanded(expanded = true, internalExpanded = false))
        assertFalse(reEndMenuExpanded(expanded = false, internalExpanded = true))
    }

    @Test
    fun menuExpanded_uncontrolledUsesInternalState() {
        assertTrue(reEndMenuExpanded(expanded = null, internalExpanded = true))
        assertFalse(reEndMenuExpanded(expanded = null, internalExpanded = false))
    }

    @Test
    fun menuToggle_invertsTheCurrentState() {
        assertTrue(reEndMenuToggle(currentExpanded = false))
        assertFalse(reEndMenuToggle(currentExpanded = true))
    }
}
