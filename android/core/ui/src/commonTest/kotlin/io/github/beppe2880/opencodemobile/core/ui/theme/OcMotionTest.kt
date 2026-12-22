package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OcMotionTest {
    private fun FiniteAnimationSpec<Float>.millis(from: Float, to: Float): Long {
        val converter = Float.VectorConverter
        val zero = converter.convertToVector(0f)
        return vectorize(converter).getDurationNanos(converter.convertToVector(from), converter.convertToVector(to), zero) / 1_000_000
    }

    @Test
    fun standardMotionIsTheComposeDefault() {
        val motion = OcMotion.Standard
        // Compared as text, which lists every spec: equality also compares lambdas by identity.
        assertEquals((fadeIn() + expandVertically()).toString(), motion.expand().toString())
        assertEquals((fadeOut() + shrinkVertically()).toString(), motion.collapse().toString())
        assertEquals((fadeIn() + scaleIn()).toString(), motion.popIn().toString())
    }

    @Test
    fun aStifferSpringEndsSooner() {
        val fast = OcMotion(stiffness = 900f, pageOutMs = 60, pageInMs = 140)
        assertTrue(fast.settleSpec.millis(0f, 500f) < OcMotion.Standard.settleSpec.millis(0f, 500f))
        assertTrue(fast.settleSpec.millis(0f, 500f) < 350)
    }

    @Test
    fun reducedMotionOnlyFades() {
        val reduced = OcMotion(stiffness = 900f, pageOutMs = 60, pageInMs = 140, reduced = true)
        assertEquals(reduced.fadeIn, reduced.popIn())
        assertEquals(reduced.fadeOut, reduced.popOut())
        assertEquals(ExitTransition.None, reduced.collapse())
    }
}
