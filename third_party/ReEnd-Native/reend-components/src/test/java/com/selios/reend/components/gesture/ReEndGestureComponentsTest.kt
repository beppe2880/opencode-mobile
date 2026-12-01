package com.selios.reend.components.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndGestureComponentsTest {

    @Test
    fun pullToRefresh_exposesAllFivePhases() {
        val phases = ReEndPullToRefreshPhase.entries
        assertEquals(5, phases.size)
        assertTrue(ReEndPullToRefreshPhase.Idle in phases)
        assertTrue(ReEndPullToRefreshPhase.Pulling in phases)
        assertTrue(ReEndPullToRefreshPhase.Threshold in phases)
        assertTrue(ReEndPullToRefreshPhase.Refreshing in phases)
        assertTrue(ReEndPullToRefreshPhase.Complete in phases)
    }

    @Test
    fun pullProgress_scalesAndClamps() {
        assertEquals(0f, pullProgress(0f, 60f), 0.001f)
        assertEquals(0.5f, pullProgress(30f, 60f), 0.001f)
        assertEquals(1f, pullProgress(60f, 60f), 0.001f)
        assertEquals(1f, pullProgress(200f, 60f), 0.001f)
        assertEquals(0f, pullProgress(10f, 0f), 0.001f)
    }

    @Test
    fun swipeAction_exposesThreeVariants() {
        assertEquals(3, ReEndSwipeActionVariant.entries.size)
    }

    @Test
    fun clampSwipe_blocksDirectionWhenActionMissing() {
        assertEquals(0f, clampSwipe(delta = -30f, maxSwipe = 200f, allowLeft = false, allowRight = true), 0.001f)
        assertEquals(0f, clampSwipe(delta = 30f, maxSwipe = 200f, allowLeft = true, allowRight = false), 0.001f)
        assertEquals(30f, clampSwipe(delta = 30f, maxSwipe = 200f, allowLeft = true, allowRight = true), 0.001f)
        assertEquals(200f, clampSwipe(delta = 500f, maxSwipe = 200f, allowLeft = true, allowRight = true), 0.001f)
        assertEquals(-200f, clampSwipe(delta = -500f, maxSwipe = 200f, allowLeft = true, allowRight = true), 0.001f)
    }

    @Test
    fun carousel_resolveIndex_clampsAndWraps() {
        // Sin loop: clamp a [0, count-1].
        assertEquals(0, resolveCarouselIndex(-1, 3, loop = false))
        assertEquals(2, resolveCarouselIndex(5, 3, loop = false))
        assertEquals(1, resolveCarouselIndex(1, 3, loop = false))
        // Con loop: envolvente.
        assertEquals(2, resolveCarouselIndex(-1, 3, loop = true))
        assertEquals(0, resolveCarouselIndex(3, 3, loop = true))
        assertEquals(1, resolveCarouselIndex(4, 3, loop = true))
        // Caso degenerado.
        assertEquals(0, resolveCarouselIndex(0, 0, loop = false))
    }

    @Test
    fun resizeHandle_exposesTwoDirections() {
        assertEquals(2, ReEndResizeDirection.entries.size)
    }
}
