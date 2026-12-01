package com.selios.reend.foundation.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.PI

class ReEndBackgroundsTest {

    @Test
    fun `topographic contours are deterministic for the same inputs`() {
        val first = reEndTopoContours(width = 320f, height = 180f, seed = 7)
        val second = reEndTopoContours(width = 320f, height = 180f, seed = 7)

        assertEquals(first, second)
        assertTrue(first.isNotEmpty())
        assertTrue(first.all { it.points.size >= 4 })
    }

    @Test
    fun `topographic seed and phase change the geometry`() {
        val base = reEndTopoContours(width = 320f, height = 180f, seed = 1)
        val otherSeed = reEndTopoContours(width = 320f, height = 180f, seed = 2)
        val shifted = reEndTopoContours(width = 320f, height = 180f, seed = 1, phase = 1.2f)

        assertNotEquals(base, otherSeed)
        assertNotEquals(base, shifted)
        assertEquals(
            reEndTopoContours(width = 320f, height = 180f, seed = 1, phase = 0f),
            base,
        )
    }

    @Test
    fun `topographic phase loops without a reset`() {
        val base = reEndTopoContours(width = 320f, height = 180f, seed = 3)
        val looped = reEndTopoContours(
            width = 320f,
            height = 180f,
            seed = 3,
            phase = (2.0 * PI).toFloat(),
        )
        val half = reEndTopoContours(
            width = 320f,
            height = 180f,
            seed = 3,
            phase = PI.toFloat(),
        )

        assertEquals(base, looped)
        assertNotEquals(base, half)
    }

    @Test
    fun `topographic defaults to sixteen elevation levels`() {
        val contours = reEndTopoContours(width = 600f, height = 300f)

        assertEquals(ReEndDecorativeTokens.topographicLevels, contours.map { it.level }.distinct().size)
        assertEquals(16, contours.map { it.level }.max() + 1)
    }

    @Test
    fun `topographic marks every fourth level as major`() {
        val contours = reEndTopoContours(width = 600f, height = 300f, bands = 16)

        assertTrue(contours.any { it.major })
        assertTrue(contours.any { !it.major })
        assertEquals(setOf(0, 4, 8, 12), contours.filter { it.major }.map { it.level }.toSet())
        contours.forEach { contour ->
            assertEquals(contour.level % 4 == 0, contour.major)
        }
    }

    @Test
    fun `topographic contours expose finite anchors and centers`() {
        val contours = reEndTopoContours(width = 320f, height = 180f, seed = 7, bands = 8)

        assertTrue(contours.isNotEmpty())
        contours.forEach { contour ->
            assertTrue(contour.points.size >= 4)
            assertTrue(contour.points.all { it.x.isFinite() && it.y.isFinite() })
            assertTrue(contour.center.x.isFinite() && contour.center.y.isFinite())
            // La rejilla puede muestrear hasta un paso más allá del borde.
            assertTrue(contour.points.all { it.x in -1f..326f && it.y in -1f..186f })
        }
    }

    @Test
    fun `topographic spacing controls the sampling grid`() {
        val fine = reEndTopoContours(width = 240f, height = 160f, spacing = 6f)
        val coarse = reEndTopoContours(width = 240f, height = 160f, spacing = 12f)

        assertNotEquals(fine, coarse)
    }

    @Test
    fun `topographic returns empty for invalid dimensions`() {
        assertTrue(reEndTopoContours(width = 0f, height = 100f).isEmpty())
        assertTrue(reEndTopoContours(width = 100f, height = -1f).isEmpty())
        assertTrue(reEndTopoContours(width = 100f, height = 100f, spacing = 0f).isEmpty())
        assertTrue(reEndTopoContours(width = 100f, height = 100f, bands = 0).isEmpty())
        assertTrue(reEndTopoContours(width = 100f, height = 100f, centers = 0).isEmpty())
    }

    @Test
    fun `diagonal segments stay inside the bounds and keep the spacing`() {
        val segments = reEndDiagonalLineSegments(width = 200f, height = 120f, spacing = 8f)
        assertTrue(segments.isNotEmpty())
        segments.forEach { segment ->
            assertTrue(segment.start.x in -0.01f..200.01f)
            assertTrue(segment.start.y in -0.01f..120.01f)
            assertTrue(segment.end.x in -0.01f..200.01f)
            assertTrue(segment.end.y in -0.01f..120.01f)
        }
        // Las líneas interiores consecutivas están separadas por el periodo exacto.
        val interior = segments.filter {
            reEndSegmentLength(it) > 30f
        }
        assertTrue(interior.size >= 2)
        assertEquals(8f, reEndSegmentDistance(interior[0], interior[1]), 0.05f)
    }

    @Test
    fun `diagonal segments follow the requested angle`() {
        val segments = reEndDiagonalLineSegments(width = 200f, height = 200f, angleDegrees = -45f)
        val angles = segments.map { segment ->
            Math.toDegrees(
                atan2(
                    (segment.end.y - segment.start.y).toDouble(),
                    (segment.end.x - segment.start.x).toDouble(),
                ),
            )
        }
        angles.forEach { angle ->
            val normalized = ((angle + 180.0) % 180.0 + 180.0) % 180.0
            assertEquals(135.0, normalized, 0.5)
        }
    }

    @Test
    fun `diagonal offset shifts the pattern`() {
        val base = reEndDiagonalLineSegments(width = 120f, height = 80f, spacing = 8f)
        val shifted = reEndDiagonalLineSegments(width = 120f, height = 80f, spacing = 8f, offset = 4f)
        assertNotEquals(base, shifted)
    }

    @Test
    fun `diagonal returns empty for invalid dimensions`() {
        assertTrue(reEndDiagonalLineSegments(width = 0f, height = 10f).isEmpty())
        assertTrue(reEndDiagonalLineSegments(width = 10f, height = 0f).isEmpty())
        assertTrue(reEndDiagonalLineSegments(width = 10f, height = 10f, spacing = 0f).isEmpty())
    }

    @Test
    fun `corner brackets default to top-left and bottom-right`() {
        val segments = reEndCornerBracketSegments(
            width = 100f,
            height = 60f,
            length = 24f,
            inset = 1f,
        )
        assertEquals(4, segments.size)
        assertEquals(ReEndPoint(-1f, -1f), segments[0].start)
        assertEquals(ReEndPoint(23f, -1f), segments[0].end)
        assertEquals(ReEndPoint(-1f, -1f), segments[1].start)
        assertEquals(ReEndPoint(-1f, 23f), segments[1].end)
        assertEquals(ReEndPoint(101f, 61f), segments[2].start)
        assertEquals(ReEndPoint(77f, 61f), segments[2].end)
    }

    @Test
    fun `corner brackets support all four corners`() {
        val segments = reEndCornerBracketSegments(
            width = 100f,
            height = 60f,
            length = 20f,
            corners = ReEndCorner.entries.toSet(),
        )
        assertEquals(8, segments.size)
    }

    @Test
    fun `corner bracket length is clamped to the smallest side`() {
        val segments = reEndCornerBracketSegments(
            width = 12f,
            height = 8f,
            length = 24f,
            corners = setOf(ReEndCorner.TopLeft),
        )
        val horizontal = segments.first()
        assertEquals(8f, abs(horizontal.end.x - horizontal.start.x), 0.001f)
    }
}
