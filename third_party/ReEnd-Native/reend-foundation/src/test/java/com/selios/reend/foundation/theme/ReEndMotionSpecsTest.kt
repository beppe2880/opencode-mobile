package com.selios.reend.foundation.theme

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.KeyframesSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndMotionSpecsTest {

    @Test
    fun `catalog contains all 25 documented keyframes`() {
        assertEquals(25, ReEndMotionSpecs.catalog.size)
        assertEquals(25, ReEndKeyframe.entries.toSet().size)
    }

    @Test
    fun `catalog preserves documented durations`() {
        val expected = mapOf(
            ReEndKeyframe.FadeIn to 300,
            ReEndKeyframe.FadeOut to 200,
            ReEndKeyframe.FadeInUp to 400,
            ReEndKeyframe.FadeInDown to 400,
            ReEndKeyframe.SlideInRight to 400,
            ReEndKeyframe.ScaleIn to 300,
            ReEndKeyframe.Rotate to 1000,
            ReEndKeyframe.LoadingDot to 1400,
            ReEndKeyframe.Glitch to 3000,
            ReEndKeyframe.CursorBlink to 1000,
            ReEndKeyframe.PulseGlow to 2000,
            ReEndKeyframe.SkeletonShimmer to 1500,
            ReEndKeyframe.SlideDown to 300,
            ReEndKeyframe.DiamondSpin to 800,
            ReEndKeyframe.SwitchThumbSpin to 350,
            ReEndKeyframe.Shrink to 5000,
            ReEndKeyframe.CountUp to 400,
            ReEndKeyframe.DialogIn to 300,
            ReEndKeyframe.AccordionDown to 250,
            ReEndKeyframe.AccordionUp to 200,
            ReEndKeyframe.Shake to 400,
            ReEndKeyframe.SlideUp to 300,
            ReEndKeyframe.ParticleDrift to 3000,
            ReEndKeyframe.ScanLine to 2000,
            ReEndKeyframe.FrequencyBar to 800,
        )
        assertEquals(25, expected.size)
        expected.forEach { (keyframe, duration) ->
            assertEquals("$keyframe duration", duration, keyframe.durationMillis)
        }
    }

    @Test
    fun `catalog uses canonical easings`() {
        assertSame(ReEndEasing.cssEase, ReEndKeyframe.FadeIn.easing)
        assertSame(ReEndEasing.sharp, ReEndKeyframe.FadeOut.easing)
        assertSame(ReEndEasing.default, ReEndKeyframe.FadeInUp.easing)
        assertSame(ReEndEasing.default, ReEndKeyframe.FadeInDown.easing)
        assertSame(ReEndEasing.default, ReEndKeyframe.SlideInRight.easing)
        assertSame(ReEndEasing.default, ReEndKeyframe.ScaleIn.easing)
        assertSame(LinearEasing, ReEndKeyframe.Rotate.easing)
        assertSame(ReEndEasing.inOut, ReEndKeyframe.LoadingDot.easing)
        assertSame(ReEndEasing.cssEase, ReEndKeyframe.SkeletonShimmer.easing)
        assertSame(ReEndEasing.bounce, ReEndKeyframe.SwitchThumbSpin.easing)
        assertSame(ReEndEasing.accordionDown, ReEndKeyframe.AccordionDown.easing)
        assertSame(ReEndEasing.accordionUp, ReEndKeyframe.AccordionUp.easing)
        assertSame(ReEndEasing.sharp, ReEndKeyframe.Shake.easing)
        assertSame(ReEndEasing.sharp, ReEndKeyframe.SlideUp.easing)
        assertSame(ReEndEasing.inOut, ReEndKeyframe.FrequencyBar.easing)
    }

    @Test
    fun `catalog separates finite loops and alternate loops`() {
        val once = ReEndMotionSpecs.catalog.filter { it.repeat == ReEndMotionRepeat.Once }
        val infinite = ReEndMotionSpecs.catalog.filter { it.repeat == ReEndMotionRepeat.Infinite }
        val alternate = ReEndMotionSpecs.catalog.filter { it.repeat == ReEndMotionRepeat.Alternate }

        assertEquals(15, once.size)
        assertEquals(9, infinite.size)
        assertEquals(listOf(ReEndKeyframe.FrequencyBar), alternate)
    }

    @Test
    fun `finite specs use token duration and easing`() {
        val fadeIn = ReEndMotionSpecs.fadeIn<Float>() as TweenSpec<Float>
        assertEquals(300, fadeIn.durationMillis)
        assertSame(ReEndEasing.cssEase, fadeIn.easing)

        val fadeInUp = ReEndMotionSpecs.fadeInUp<Float>() as TweenSpec<Float>
        assertEquals(400, fadeInUp.durationMillis)
        assertSame(ReEndEasing.default, fadeInUp.easing)

        val fadeOut = ReEndMotionSpecs.fadeOut<Float>() as TweenSpec<Float>
        assertEquals(200, fadeOut.durationMillis)
        assertSame(ReEndEasing.sharp, fadeOut.easing)

        val dialog = ReEndMotionSpecs.dialogIn<Float>() as TweenSpec<Float>
        assertEquals(300, dialog.durationMillis)
        assertSame(ReEndEasing.cssEase, dialog.easing)

        val accordionDown = ReEndMotionSpecs.accordionDown<Float>() as TweenSpec<Float>
        assertEquals(250, accordionDown.durationMillis)
        assertSame(ReEndEasing.accordionDown, accordionDown.easing)
    }

    @Test
    fun `loop specs repeat with the documented mode`() {
        val rotate = ReEndMotionSpecs.rotate() as InfiniteRepeatableSpec<Float>
        assertEquals(RepeatMode.Restart, rotate.repeatMode)
        val rotateTween = rotate.animation as TweenSpec<Float>
        assertEquals(1000, rotateTween.durationMillis)
        assertSame(LinearEasing, rotateTween.easing)

        val loadingDot = ReEndMotionSpecs.loadingDot(delayMillis = 150) as InfiniteRepeatableSpec<Float>
        assertEquals(RepeatMode.Restart, loadingDot.repeatMode)
        val dotTween = loadingDot.animation as TweenSpec<Float>
        assertEquals(1400, dotTween.durationMillis)
        assertEquals(150, dotTween.delay)
        assertSame(ReEndEasing.inOut, dotTween.easing)

        val frequency = ReEndMotionSpecs.frequencyBar() as InfiniteRepeatableSpec<Float>
        assertEquals(RepeatMode.Reverse, frequency.repeatMode)
        val frequencyTween = frequency.animation as TweenSpec<Float>
        assertEquals(800, frequencyTween.durationMillis)
        assertSame(ReEndEasing.inOut, frequencyTween.easing)

        assertEquals(
            1400,
            ((ReEndMotionSpecs.frequencyBar(
                durationMillis = ReEndMotionSpecs.frequencyBarSlowMillis,
            ) as InfiniteRepeatableSpec<Float>).animation as TweenSpec<Float>).durationMillis,
        )
    }

    @Test
    fun `cursor blink uses hard keyframes`() {
        val cursor = ReEndMotionSpecs.cursorBlink() as InfiniteRepeatableSpec<Float>
        assertEquals(RepeatMode.Restart, cursor.repeatMode)
        assertTrue(cursor.animation is KeyframesSpec<*>)
    }

    @Test
    fun `shake and particle drift expose documented keyframes`() {
        val shake = ReEndMotionSpecs.shake(amplitude = 8f)
        assertTrue(shake is KeyframesSpec<*>)

        val drift = ReEndMotionSpecs.particleDrift() as InfiniteRepeatableSpec<Float>
        assertEquals(3000, (drift.animation as TweenSpec<Float>).durationMillis)
        assertSame(ReEndEasing.inOut, (drift.animation as TweenSpec<Float>).easing)
    }

    @Test
    fun `reduce motion turns finite and loop specs into snap`() {
        assertTrue(ReEndMotionSpecs.fadeIn<Float>(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.fadeInUp<Float>(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.slideUp<Float>(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.rotate(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.loadingDot(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.cursorBlink(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.frequencyBar(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.shake(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.pulseAlpha(reduceMotion = true) is SnapSpec<*>)
        assertTrue(ReEndMotionSpecs.transition<Float>(reduceMotion = true) is SnapSpec<*>)
    }

    @Test
    fun `generic transition uses token duration and easing`() {
        val default = ReEndMotionSpecs.transition<Float>() as TweenSpec<Float>
        assertEquals(ReEndDuration.normal, default.durationMillis)
        assertSame(ReEndEasing.default, default.easing)

        val hover = ReEndMotionSpecs.transition<Float>(
            durationMillis = ReEndDuration.fast,
            easing = ReEndEasing.sharp,
        ) as TweenSpec<Float>
        assertEquals(ReEndDuration.fast, hover.durationMillis)
        assertSame(ReEndEasing.sharp, hover.easing)

        val exit = ReEndMotionSpecs.transition<Float>(
            durationMillis = ReEndDuration.instant,
            easing = ReEndEasing.cssEase,
        ) as TweenSpec<Float>
        assertEquals(ReEndDuration.instant, exit.durationMillis)
        assertSame(ReEndEasing.cssEase, exit.easing)
    }

    @Test
    fun `pulse alpha mirrors the tailwind two second cycle`() {
        val pulse = ReEndMotionSpecs.pulseAlpha() as InfiniteRepeatableSpec<Float>
        assertEquals(RepeatMode.Reverse, pulse.repeatMode)
        val tween = pulse.animation as TweenSpec<Float>
        assertEquals(ReEndKeyframe.PulseGlow.durationMillis / 2, tween.durationMillis)
        assertSame(ReEndEasing.pulse, tween.easing)

        val urgent = ReEndMotionSpecs.pulseAlpha(
            durationMillis = ReEndDuration.slow,
            easing = ReEndEasing.inOut,
        ) as InfiniteRepeatableSpec<Float>
        assertEquals(ReEndDuration.slow, (urgent.animation as TweenSpec<Float>).durationMillis)
        assertSame(ReEndEasing.inOut, (urgent.animation as TweenSpec<Float>).easing)
    }

    @Test
    fun `geometry matches the documented keyframes`() {
        assertEquals(16.dp, ReEndMotionSpecs.fadeInUpOffsetY)
        assertEquals((-16).dp, ReEndMotionSpecs.fadeInDownOffsetY)
        assertEquals((-24).dp, ReEndMotionSpecs.slideInRightOffsetX)
        assertEquals(8.dp, ReEndMotionSpecs.countUpOffsetY)
        assertEquals(0.92f, ReEndMotionSpecs.scaleInInitialScale, 0f)
        assertEquals(0.96f, ReEndMotionSpecs.dialogInitialScale, 0f)
        assertEquals(4.dp, ReEndMotionSpecs.shakeAmplitude)
        assertEquals(3.dp, ReEndMotionSpecs.particleDriftAmplitude)
    }

    @Test
    fun `loading dot delays follow the stagger contract`() {
        assertEquals(listOf(0, 150, 300), ReEndMotionSpecs.loadingDotDelays(3))
        assertEquals(listOf(0, 200, 400), ReEndMotionSpecs.loadingDotDelays(3, stepMillis = 200))
        assertTrue(ReEndMotionSpecs.loadingDotDelays(0).isEmpty())
    }

    @Test
    fun `page transition durations mirror view transitions`() {
        assertEquals(300, ReEndPageEnterDurationMillis)
        assertEquals(200, ReEndPageExitDurationMillis)
    }
}
