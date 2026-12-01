package com.selios.reend.components.content

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndMediaFrameTest {

    @Test
    fun `aspect ratios match the content-media tokens`() {
        assertEquals(16f / 9f, ReEndMediaAspectRatio.Video.ratio, 0.0001f)
        assertEquals(21f / 9f, ReEndMediaAspectRatio.Banner.ratio, 0.0001f)
        assertEquals(4f / 3f, ReEndMediaAspectRatio.Classic.ratio, 0.0001f)
        assertEquals(1f, ReEndMediaAspectRatio.Square.ratio, 0f)
        assertEquals(3f / 4f, ReEndMediaAspectRatio.Portrait.ratio, 0.0001f)
    }

    @Test
    fun `media states cover loading loaded and error`() {
        assertEquals(3, ReEndMediaState.entries.size)
        assertEquals(
            listOf(
                ReEndMediaState.Loading,
                ReEndMediaState.Loaded,
                ReEndMediaState.Error,
            ),
            ReEndMediaState.entries,
        )
    }
}
