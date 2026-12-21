package io.github.beppe2880.opencodemobile.navigation

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SessionDrawerStateTest {
    private val clock = BroadcastFrameClock()
    private var now = 0L

    private fun TestScope.drawer() = SessionDrawerState(CoroutineScope(backgroundScope.coroutineContext + clock)).apply { resize(WIDTH) }

    /** Plays frames until [done], and returns the milliseconds they took. */
    private fun TestScope.playUntil(done: () -> Boolean): Long {
        runCurrent()
        val start = now
        while (!done() && now - start < 2_000) {
            now += FRAME_MS
            clock.sendFrame(now * 1_000_000)
            runCurrent()
        }
        return now - start
    }

    @Test
    fun theDrawerFollowsTheFinger() = runTest {
        val drawer = drawer()
        drawer.drag(120f)
        assertEquals(120f, drawer.position)
        drawer.drag(-50f)
        assertEquals(70f, drawer.position)
    }

    @Test
    fun aClosedDrawerStopsTakingTouchesSoon() = runTest {
        val drawer = drawer()
        drawer.open()
        playUntil { drawer.isOpen }
        assertTrue(drawer.isOpen)

        drawer.close()
        val took = playUntil { !drawer.visible }

        assertFalse(drawer.visible)
        assertTrue(took <= 450, "took $took ms")
    }

    @Test
    fun withReducedMotionItOpensAndClosesAtOnce() = runTest {
        val drawer = drawer()
        drawer.reducedMotion = true
        drawer.open()
        assertTrue(drawer.isOpen)
        drawer.close()
        assertFalse(drawer.visible)
    }

    private companion object {
        const val WIDTH = 1_000f
        const val FRAME_MS = 16L
    }
}
