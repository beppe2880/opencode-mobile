package com.selios.reend.components.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndTabsStateTest {

    @Test
    fun `uncontrolled state starts at initial index and selects locally`() {
        val state = ReEndTabsState(initialIndex = 1)

        assertEquals(1, state.selectedIndex)

        state.select(2)

        assertEquals(2, state.selectedIndex)
    }

    @Test
    fun `uncontrolled state notifies every requested change`() {
        val requested = mutableListOf<Int>()
        val state = ReEndTabsState(
            initialIndex = 0,
            onSelectedChange = { requested += it },
        )

        state.select(1)
        state.select(2)

        assertEquals(listOf(1, 2), requested)
        assertEquals(2, state.selectedIndex)
    }

    @Test
    fun `selecting the current index does not notify`() {
        val requested = mutableListOf<Int>()
        val state = ReEndTabsState(
            initialIndex = 1,
            onSelectedChange = { requested += it },
        )

        state.select(1)

        assertEquals(emptyList<Int>(), requested)
        assertEquals(1, state.selectedIndex)
    }

    @Test
    fun `controlled state keeps the caller index and notifies the request`() {
        val requested = mutableListOf<Int>()
        val state = ReEndTabsState(
            initialIndex = 0,
            controlledIndex = 1,
            onSelectedChange = { requested += it },
        )

        state.select(2)

        // El estado no se mueve: el padre controla el valor real.
        assertEquals(1, state.selectedIndex)
        assertEquals(listOf(2), requested)
    }

    @Test
    fun `syncing a new controlled index updates the visible selection`() {
        val state = ReEndTabsState(initialIndex = 0, controlledIndex = 0)

        state.syncControlled(index = 2, onChange = null, value = null, onValueChange = null)

        assertEquals(2, state.selectedIndex)

        state.syncControlled(index = null, onChange = null, value = null, onValueChange = null)

        // Al volver a no controlado se conserva el último índice interno (0).
        assertEquals(0, state.selectedIndex)
    }

    @Test
    fun `negative requests clamp to the first tab`() {
        val state = ReEndTabsState(initialIndex = 2)

        state.select(-4)

        assertEquals(0, state.selectedIndex)
    }

    @Test
    fun `value selection follows the value instead of the composition order`() {
        val requested = mutableListOf<String>()
        val state = ReEndTabsState(
            initialValue = "alpha",
            onValueChange = { requested += it },
        )
        // Simula dos triggers cuyos valores se reordenaron: el índice 0 es "beta".
        state.valueByIndex[0] = "beta"
        state.valueByIndex[1] = "alpha"

        assertEquals("alpha", state.selectedValue)
        assertEquals(true, state.isSelected(1, "alpha"))
        assertEquals(false, state.isSelected(0, "beta"))

        state.select(0)

        assertEquals("beta", state.selectedValue)
        assertEquals(listOf("beta"), requested)
    }

    @Test
    fun `controlled value does not move until the caller updates it`() {
        val requested = mutableListOf<String>()
        val state = ReEndTabsState(
            controlledValue = "alpha",
            onValueChange = { requested += it },
        )
        state.valueByIndex[0] = "beta"

        state.select(0)

        assertEquals("alpha", state.selectedValue)
        assertEquals(listOf("beta"), requested)
    }

    @Test
    fun `selecting the same value does not notify`() {
        val requested = mutableListOf<String>()
        val state = ReEndTabsState(
            initialValue = "alpha",
            onValueChange = { requested += it },
        )

        state.selectValue("alpha")

        assertEquals(emptyList<String>(), requested)
    }
}
