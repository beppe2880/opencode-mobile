package com.selios.reend.foundation.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.tween
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndMotionTest {

    @Test
    fun durationIsPreservedWhenMotionIsAllowed() {
        assertEquals(150, reEndDurationFor(reduceMotion = false, durationMillis = 150))
        assertEquals(2000, reEndDurationFor(reduceMotion = false, durationMillis = 2000))
    }

    @Test
    fun durationCollapsesToZeroWithReducedMotion() {
        assertEquals(0, reEndDurationFor(reduceMotion = true, durationMillis = 150))
        assertEquals(0, reEndDurationFor(reduceMotion = true, durationMillis = 2000))
    }

    @Test
    fun finiteSpecIsUntouchedWhenMotionIsAllowed() {
        val spec = tween<Float>(durationMillis = 300)
        assertSame(spec, reEndSpecFor(reduceMotion = false, spec = spec))
    }

    @Test
    fun finiteSpecBecomesSnapWithReducedMotion() {
        val reduced = reEndSpecFor(reduceMotion = true, spec = tween<Float>(durationMillis = 300))
        assertTrue(reduced is SnapSpec<*>)
    }
}
