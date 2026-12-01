package com.selios.reend.components.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ReEndPanelGroupTest {

    private val tolerance = 0.0001f

    @Test
    fun normalize_equalWeightsStayEqual() {
        assertEquals(listOf(0.5f, 0.5f), normalizePanelWeights(listOf(1f, 1f)))
    }

    @Test
    fun normalize_arbitraryWeightsBecomeFractions() {
        assertEquals(listOf(0.25f, 0.75f), normalizePanelWeights(listOf(1f, 3f)))
    }

    @Test
    fun normalize_invalidWeightsFallBackToEqualShare() {
        val result = normalizePanelWeights(listOf(0f, -2f, Float.NaN))
        assertEquals(3, result.size)
        result.forEach { assertEquals(1f / 3f, it, tolerance) }
    }

    @Test
    fun resize_movesFractionBetweenNeighbours() {
        val result = resizePanelWeights(listOf(0.5f, 0.5f), index = 0, deltaFraction = 0.2f)
        assertEquals(0.7f, result[0], tolerance)
        assertEquals(0.3f, result[1], tolerance)
        assertEquals(1f, result.sum(), tolerance)
    }

    @Test
    fun resize_respectsMinAndMax() {
        val weights = listOf(0.5f, 0.5f)
        val mins = listOf(0.2f, 0.2f)
        val maxs = listOf(0.8f, 0.8f)

        val atMin = resizePanelWeights(weights, 0, -1f, mins, maxs)
        assertEquals(0.2f, atMin[0], tolerance)
        assertEquals(0.8f, atMin[1], tolerance)

        val atMax = resizePanelWeights(weights, 0, 1f, mins, maxs)
        assertEquals(0.8f, atMax[0], tolerance)
        assertEquals(0.2f, atMax[1], tolerance)
    }

    @Test
    fun resize_invalidSeparatorOrDeltaReturnsSameList() {
        val weights = listOf(0.5f, 0.5f)
        assertSame(weights, resizePanelWeights(weights, 1, 0.1f))
        assertSame(weights, resizePanelWeights(weights, 0, Float.NaN))
        assertSame(weights, resizePanelWeights(weights, 0, 0f))
    }

    @Test
    fun state_resizeReportsChanges() {
        val state = ReEndPanelGroupState(
            initialWeights = listOf(0.5f, 0.5f),
            initialMinWeights = listOf(0f, 0f),
            initialMaxWeights = listOf(1f, 1f),
        )
        assertEquals(true, state.resize(0, 0.1f))
        assertEquals(0.6f, state.weights[0], tolerance)
        // Mover más allá del 100 % deja el primer panel en su máximo y no cambia nada más.
        assertEquals(true, state.resize(0, 1f))
        assertEquals(1f, state.weights[0], tolerance)
        assertEquals(false, state.resize(0, 1f))
    }

    @Test
    fun config_defaultsRemainCompatibleWithEqualPanels() {
        val config = ReEndPanelConfig()
        assertEquals(1f, config.weight, tolerance)
        assertEquals(0f, config.minWeight, tolerance)
        assertEquals(1f, config.maxWeight, tolerance)
    }
}
