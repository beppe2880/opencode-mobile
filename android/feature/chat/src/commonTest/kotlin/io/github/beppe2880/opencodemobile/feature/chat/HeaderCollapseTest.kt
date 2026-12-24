package io.github.beppe2880.opencodemobile.feature.chat

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HeaderCollapseTest {
    @Test
    fun theHeaderHidesWhileTheScrollKeepsOneWayAndComesBackWhenItTurns() {
        val collapse = HeaderCollapse(thresholdPx = 10f, hideAgainPx = 40f)
        collapse.onUserScroll(-6f, allowed = true)
        assertFalse(collapse.hidden)
        collapse.onUserScroll(-6f, allowed = true)
        assertTrue(collapse.hidden)

        // Turning back shows it at once, however little.
        collapse.onUserScroll(1f, allowed = true)
        assertFalse(collapse.hidden)
        // Going on the new way hides it again, after a longer stretch.
        collapse.onUserScroll(30f, allowed = true)
        assertFalse(collapse.hidden)
        collapse.onUserScroll(10f, allowed = true)
        assertTrue(collapse.hidden)

        // Back the first way: shown, then hidden again the same way.
        collapse.onUserScroll(-1f, allowed = true)
        assertFalse(collapse.hidden)
        collapse.onUserScroll(-39f, allowed = true)
        assertTrue(collapse.hidden)
    }

    @Test
    fun aFirstScrollEitherWayHidesTheHeaderAfterTheThreshold() {
        val down = HeaderCollapse(thresholdPx = 10f)
        down.onUserScroll(12f, allowed = true)
        assertTrue(down.hidden)
    }

    @Test
    fun theHeaderStaysWhenItMustAndPicksTheDirectionAgainAfterwards() {
        val collapse = HeaderCollapse(thresholdPx = 10f)
        collapse.onUserScroll(20f, allowed = true)
        collapse.onUserScroll(20f, allowed = false)
        assertFalse(collapse.hidden)
        // The next scroll, either way, can hide it again.
        collapse.onUserScroll(-20f, allowed = true)
        assertTrue(collapse.hidden)
    }
}
