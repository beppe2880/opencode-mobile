package com.selios.reend.foundation.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndStaggerTest {

    @Test
    fun delayIsIndexTimesStep() {
        assertEquals(0, reEndStaggerDelay(0))
        assertEquals(100, reEndStaggerDelay(1))
        assertEquals(300, reEndStaggerDelay(3))
        assertEquals(300, reEndStaggerDelay(index = 2, stepMillis = 150))
    }

    @Test
    fun negativeIndexAndStepAreNormalized() {
        assertEquals(0, reEndStaggerDelay(index = -2, stepMillis = 100))
        assertEquals(0, reEndStaggerDelay(index = 4, stepMillis = -50))
    }

    @Test
    fun specUsesCatalogDefault() {
        val spec = reEndStaggerSpec(index = 2)
        assertEquals(200, spec.delayMillis)
        assertEquals(400, spec.durationMillis)
        assertEquals(16.dp, spec.offsetY)
    }

    @Test
    fun reducedMotionProducesInstantSpec() {
        val spec = reEndStaggerSpec(index = 4, stepMillis = 150, reduceMotion = true)
        assertEquals(0, spec.delayMillis)
        assertEquals(0, spec.durationMillis)
        assertEquals(0.dp, spec.offsetY)
    }

    @Test
    fun customStepAndDurationAreKept() {
        val spec = reEndStaggerSpec(
            index = 3,
            stepMillis = 150,
            durationMillis = 250,
            offsetY = 8.dp,
        )
        assertEquals(450, spec.delayMillis)
        assertEquals(250, spec.durationMillis)
        assertEquals(8.dp, spec.offsetY)
    }
}
