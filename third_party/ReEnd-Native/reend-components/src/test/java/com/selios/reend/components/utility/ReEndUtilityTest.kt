package com.selios.reend.components.utility

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndUtilityTest {

    @Test
    fun scrollProgressFraction_zeroAtStart() {
        assertEquals(0f, scrollProgressFraction(0f, 100f), 0f)
    }

    @Test
    fun scrollProgressFraction_halfAtMiddle() {
        assertEquals(0.5f, scrollProgressFraction(50f, 100f), 0f)
    }

    @Test
    fun scrollProgressFraction_clampedToFull() {
        assertEquals(1f, scrollProgressFraction(150f, 100f), 0f)
    }

    @Test
    fun scrollProgressFraction_handlesNoOverflow() {
        assertEquals(0f, scrollProgressFraction(10f, 0f), 0f)
    }
}
