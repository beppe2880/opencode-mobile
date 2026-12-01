package com.selios.reend.components.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndVideoPlayerTest {

    @Test
    fun `progress is clamped to zero and one`() {
        assertEquals(0f, reEndVideoClampProgress(-1f), 0f)
        assertEquals(0f, reEndVideoClampProgress(0f), 0f)
        assertEquals(0.5f, reEndVideoClampProgress(0.5f), 0f)
        assertEquals(1f, reEndVideoClampProgress(1f), 0f)
        assertEquals(1f, reEndVideoClampProgress(2f), 0f)
        assertEquals(0f, reEndVideoClampProgress(Float.NaN), 0f)
    }

    @Test
    fun `seek fraction maps pointer position to progress`() {
        assertEquals(0f, reEndVideoProgressFraction(0f, 200f), 0f)
        assertEquals(0.25f, reEndVideoProgressFraction(50f, 200f), 0f)
        assertEquals(1f, reEndVideoProgressFraction(200f, 200f), 0f)
        assertEquals(1f, reEndVideoProgressFraction(300f, 200f), 0f)
        assertEquals(0f, reEndVideoProgressFraction(-10f, 200f), 0f)
    }

    @Test
    fun `seek fraction is safe with invalid widths`() {
        assertEquals(0f, reEndVideoProgressFraction(50f, 0f), 0f)
        assertEquals(0f, reEndVideoProgressFraction(50f, -1f), 0f)
        assertEquals(0f, reEndVideoProgressFraction(50f, Float.NaN), 0f)
        assertEquals(0f, reEndVideoProgressFraction(Float.NaN, 200f), 0f)
    }

    @Test
    fun `active states are playing and buffering`() {
        assertTrue(reEndVideoIsActive(ReEndVideoPlayerState.Playing))
        assertTrue(reEndVideoIsActive(ReEndVideoPlayerState.Buffering))
        assertFalse(reEndVideoIsActive(ReEndVideoPlayerState.Idle))
        assertFalse(reEndVideoIsActive(ReEndVideoPlayerState.Paused))
        assertFalse(reEndVideoIsActive(ReEndVideoPlayerState.Ended))
        assertFalse(reEndVideoIsActive(ReEndVideoPlayerState.Error))
    }

    @Test
    fun `play pause labels follow the controlled state`() {
        assertEquals("Play video", reEndVideoPlayPauseLabel(ReEndVideoPlayerState.Idle))
        assertEquals("Play video", reEndVideoPlayPauseLabel(ReEndVideoPlayerState.Paused))
        assertEquals("Pause video", reEndVideoPlayPauseLabel(ReEndVideoPlayerState.Playing))
        assertEquals("Pause video", reEndVideoPlayPauseLabel(ReEndVideoPlayerState.Buffering))
        assertEquals("Replay video", reEndVideoPlayPauseLabel(ReEndVideoPlayerState.Ended))
        assertEquals("Retry video", reEndVideoPlayPauseLabel(ReEndVideoPlayerState.Error))
    }

    @Test
    fun `keyboard seek steps clamp at both ends`() {
        assertEquals(0f, reEndVideoSeekBy(0.02f, -ReEndVideoSeekStep), 0.0001f)
        assertEquals(1f, reEndVideoSeekBy(0.98f, ReEndVideoSeekStep), 0.0001f)
        assertEquals(0.55f, reEndVideoSeekBy(0.5f, ReEndVideoSeekStep), 0.0001f)
    }

    @Test
    fun `state descriptions are announced in English`() {
        assertEquals("Ready", reEndVideoStateDescription(ReEndVideoPlayerState.Idle))
        assertEquals("Playing", reEndVideoStateDescription(ReEndVideoPlayerState.Playing))
        assertEquals("Paused", reEndVideoStateDescription(ReEndVideoPlayerState.Paused))
        assertEquals("Buffering", reEndVideoStateDescription(ReEndVideoPlayerState.Buffering))
        assertEquals("Ended", reEndVideoStateDescription(ReEndVideoPlayerState.Ended))
        assertEquals("Error", reEndVideoStateDescription(ReEndVideoPlayerState.Error))
    }
}
