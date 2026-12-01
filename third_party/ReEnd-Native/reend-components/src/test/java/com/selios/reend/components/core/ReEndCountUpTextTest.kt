package com.selios.reend.components.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndCountUpTextTest {

    @Test
    fun progressIsLinearAndClamped() {
        assertEquals(0f, reEndCountUpProgress(elapsedMillis = -10, durationMillis = 1500), 0.0001f)
        assertEquals(0f, reEndCountUpProgress(elapsedMillis = 0, durationMillis = 1500), 0.0001f)
        assertEquals(0.5f, reEndCountUpProgress(elapsedMillis = 750, durationMillis = 1500), 0.0001f)
        assertEquals(1f, reEndCountUpProgress(elapsedMillis = 1500, durationMillis = 1500), 0.0001f)
        assertEquals(1f, reEndCountUpProgress(elapsedMillis = 4000, durationMillis = 1500), 0.0001f)
    }

    @Test
    fun zeroDurationIsAlreadyComplete() {
        assertEquals(1f, reEndCountUpProgress(elapsedMillis = 0, durationMillis = 0), 0.0001f)
    }

    @Test
    fun valueInterpolatesFromTo() {
        assertEquals(0.0, reEndCountUpValue(from = 0.0, to = 1337.0, progress = 0f), 0.0001)
        assertEquals(668.5, reEndCountUpValue(from = 0.0, to = 1337.0, progress = 0.5f), 0.0001)
        assertEquals(1337.0, reEndCountUpValue(from = 0.0, to = 1337.0, progress = 1f), 0.0001)
    }

    @Test
    fun valueSupportsCountingDownAndClampsProgress() {
        assertEquals(500.0, reEndCountUpValue(from = 1000.0, to = 0.0, progress = 0.5f), 0.0001)
        assertEquals(1000.0, reEndCountUpValue(from = 1000.0, to = 0.0, progress = -1f), 0.0001)
        assertEquals(0.0, reEndCountUpValue(from = 1000.0, to = 0.0, progress = 2f), 0.0001)
    }

    @Test
    fun defaultFormatterMatchesWebStyle() {
        assertEquals("1337", reEndCountUpFormat(1337.0))
        assertEquals("0", reEndCountUpFormat(0.0))
        assertEquals("42.5", reEndCountUpFormat(42.456, decimals = 1))
        assertEquals("42.46", reEndCountUpFormat(42.456, decimals = 2))
    }

    @Test
    fun durationConstantMatchesSpec() {
        assertEquals(1500, ReEndCountUpDurationMillis)
    }
}
