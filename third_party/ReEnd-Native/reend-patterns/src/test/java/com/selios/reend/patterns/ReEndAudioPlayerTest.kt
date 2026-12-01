package com.selios.reend.patterns

import org.junit.Assert.assertEquals
import org.junit.Test

/** Contrato puro del reproductor: formato de tiempo, fracción y búsquedas. */
class ReEndAudioPlayerTest {

    @Test
    fun `formats minutes and seconds with two digits`() {
        assertEquals("00:00", reEndFormatAudioTime(0))
        assertEquals("01:24", reEndFormatAudioTime(84_000))
        assertEquals("04:07", reEndFormatAudioTime(247_000))
        assertEquals("59:59", reEndFormatAudioTime(3_599_000))
    }

    @Test
    fun `formats hours only when the track reaches one hour`() {
        assertEquals("1:00:00", reEndFormatAudioTime(3_600_000))
        assertEquals("1:02:03", reEndFormatAudioTime(3_723_000))
    }

    @Test
    fun `negative times clamp to zero`() {
        assertEquals("00:00", reEndFormatAudioTime(-9_000))
    }

    @Test
    fun `progress label uses current and total`() {
        assertEquals("02:06 / 05:32", reEndAudioProgressLabel(126_000, 332_000))
    }

    @Test
    fun `fraction is clamped and safe with an unknown duration`() {
        assertEquals(0.5f, reEndAudioFraction(5_000, 10_000), 0.0001f)
        assertEquals(0f, reEndAudioFraction(5_000, 0))
        assertEquals(0f, reEndAudioFraction(-5_000, 10_000), 0.0001f)
        assertEquals(1f, reEndAudioFraction(20_000, 10_000), 0.0001f)
    }

    @Test
    fun `seek to fraction clamps to the duration`() {
        assertEquals(5_000L, reEndAudioSeekTo(0.5f, 10_000))
        assertEquals(0L, reEndAudioSeekTo(-1f, 10_000))
        assertEquals(10_000L, reEndAudioSeekTo(2f, 10_000))
        assertEquals(0L, reEndAudioSeekTo(0.5f, 0))
    }

    @Test
    fun `seek by offset clamps at both ends`() {
        assertEquals(0L, reEndAudioSeekBy(1_000, 10_000, -5_000))
        assertEquals(10_000L, reEndAudioSeekBy(9_000, 10_000, 5_000))
        assertEquals(5_000L, reEndAudioSeekBy(0, 10_000, 5_000))
        assertEquals(0L, reEndAudioSeekBy(5_000, 0, 5_000))
    }

    @Test
    fun `keyboard actions use five second steps and the boundaries`() {
        assertEquals(0L, reEndAudioSeekForAction(2_000, 10_000, ReEndAudioSeekAction.Rewind))
        assertEquals(7_000L, reEndAudioSeekForAction(2_000, 10_000, ReEndAudioSeekAction.Forward))
        assertEquals(0L, reEndAudioSeekForAction(7_000, 10_000, ReEndAudioSeekAction.Start))
        assertEquals(10_000L, reEndAudioSeekForAction(7_000, 10_000, ReEndAudioSeekAction.End))
    }

    @Test
    fun `volume clamps and formats as a percentage`() {
        assertEquals(0f, reEndAudioClampVolume(-1f), 0.0001f)
        assertEquals(1f, reEndAudioClampVolume(2f), 0.0001f)
        assertEquals(0.7f, reEndAudioClampVolume(0.7f), 0.0001f)
        assertEquals(0f, reEndAudioClampVolume(Float.NaN), 0.0001f)
        assertEquals(0, reEndAudioVolumePercent(0f))
        assertEquals(70, reEndAudioVolumePercent(0.7f))
        assertEquals(100, reEndAudioVolumePercent(1f))
        assertEquals("70%", reEndAudioVolumeLabel(0.7f))
    }

    @Test
    fun `volume keyboard step clamps at both ends`() {
        assertEquals(0f, reEndAudioVolumeBy(0.02f, -0.05f), 0.0001f)
        assertEquals(1f, reEndAudioVolumeBy(0.98f, 0.05f), 0.0001f)
        assertEquals(0.55f, reEndAudioVolumeBy(0.5f, 0.05f), 0.0001f)
    }

    @Test
    fun `track keeps its metadata`() {
        val track = ReEndAudioTrack(
            title = "Endfield — Main Theme",
            subtitle = "Arknights: Endfield OST",
            durationMs = 332_000,
        )
        assertEquals("Endfield — Main Theme", track.title)
        assertEquals("Arknights: Endfield OST", track.subtitle)
        assertEquals(332_000L, track.durationMs)
    }
}
