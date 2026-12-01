package com.selios.reend.foundation.theme

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndParticlesTest {

    @Test
    fun `particle seeds reproduce the web formula`() {
        val seeds = reEndParticleSeeds(12)
        assertEquals(12, seeds.size)
        assertEquals(seeds, reEndParticleSeeds(12))

        seeds.forEachIndexed { index, seed ->
            val expectedX = (10 + (index * 7) % 80) / 100f
            val expectedY = (15 + (index * 13) % 70) / 100f
            assertEquals("x[$index]", expectedX, seed.x, 0.0001f)
            assertEquals("y[$index]", expectedY, seed.y, 0.0001f)
            assertTrue("x=${seed.x}", seed.x in 0.10f..0.89f)
            assertTrue("y=${seed.y}", seed.y in 0.15f..0.84f)
        }
        assertTrue(reEndParticleSeeds(0).isEmpty())
        assertTrue(reEndParticleSeeds(-3).isEmpty())
    }

    @Test
    fun `connections are computed inside the logical 320x128 viewBox`() {
        val seeds = reEndParticleSeeds(12)
        val lines = reEndParticleLines(seeds)

        // La demo web conecta 35 de los 66 pares con el umbral de 100.
        assertEquals(35, lines.size)

        lines.forEach { line ->
            assertTrue("x1=${line.start.x}", line.start.x in 0f..ReEndParticleLogicalWidth)
            assertTrue("y1=${line.start.y}", line.start.y in 0f..ReEndParticleLogicalHeight)
            assertTrue("x2=${line.end.x}", line.end.x in 0f..ReEndParticleLogicalWidth)
            assertTrue("y2=${line.end.y}", line.end.y in 0f..ReEndParticleLogicalHeight)
            assertTrue(
                "distance=${(line.start - line.end).getDistance()}",
                (line.start - line.end).getDistance() < ReEndParticleConnectionThreshold,
            )
        }

        // Primer par web: (10%,15%) → (17%,28%) en 320×128.
        val first = lines.first()
        assertEquals(32f, first.start.x, 0.0001f)
        assertEquals(19.2f, first.start.y, 0.0001f)
        assertEquals(54.4f, first.end.x, 0.0001f)
        assertEquals(35.84f, first.end.y, 0.0001f)

        // Ningún par por encima del umbral debe dibujarse.
        val connectedPairs = lines.map { line -> setOf(line.start, line.end) }
        fun logicalPoint(index: Int) = Offset(
            seeds[index].x * ReEndParticleLogicalWidth,
            seeds[index].y * ReEndParticleLogicalHeight,
        )
        assertFalse(connectedPairs.contains(setOf(logicalPoint(0), logicalPoint(11))))
        assertTrue(connectedPairs.contains(setOf(logicalPoint(0), logicalPoint(1))))
    }

    @Test
    fun `logical line geometry matches the web SVG`() {
        assertEquals(320f, ReEndParticleLogicalWidth, 0f)
        assertEquals(128f, ReEndParticleLogicalHeight, 0f)
        assertEquals(100f, ReEndParticleConnectionThreshold, 0f)
        assertEquals(0.5f, ReEndParticleLineStrokeWidth, 0f)
        assertEquals(4f, ReEndParticleDiamondSizeDp, 0f)
        assertEquals(2f, ReEndParticleDriftAmplitudeX, 0f)
        assertEquals(3f, ReEndParticleDriftAmplitudeY, 0f)
        assertEquals(300L, ReEndParticleDelayStepMillis)
    }

    @Test
    fun `particle alphas follow 030 045 060`() {
        assertEquals(0.30f, reEndParticleAlpha(0), 0.0001f)
        assertEquals(0.45f, reEndParticleAlpha(1), 0.0001f)
        assertEquals(0.60f, reEndParticleAlpha(2), 0.0001f)
        assertEquals(0.30f, reEndParticleAlpha(3), 0.0001f)
        assertEquals(0.45f, reEndParticleAlpha(4), 0.0001f)
        assertEquals(0.60f, reEndParticleAlpha(5), 0.0001f)

        // minAlpha/maxAlpha se conservan al 0/50/100 % del recorrido.
        assertEquals(0.10f, reEndParticleAlpha(0, 0.10f, 0.30f), 0.0001f)
        assertEquals(0.20f, reEndParticleAlpha(1, 0.10f, 0.30f), 0.0001f)
        assertEquals(0.30f, reEndParticleAlpha(2, 0.10f, 0.30f), 0.0001f)
    }

    @Test
    fun `per particle durations and delays match the web`() {
        assertEquals(2500, reEndParticleDurationMillis(0))
        assertEquals(3500, reEndParticleDurationMillis(1))
        assertEquals(4500, reEndParticleDurationMillis(2))
        assertEquals(2500, reEndParticleDurationMillis(3))
        assertEquals(3500, reEndParticleDurationMillis(4))
        assertEquals(4500, reEndParticleDurationMillis(5))

        assertEquals(0L, reEndParticleDelayMillis(0))
        assertEquals(300L, reEndParticleDelayMillis(1))
        assertEquals(600L, reEndParticleDelayMillis(2))
        assertEquals(3300L, reEndParticleDelayMillis(11))

        assertEquals(4500, ReEndParticleSpeed.Slow.durationMillis)
        assertEquals(3500, ReEndParticleSpeed.Medium.durationMillis)
        assertEquals(2500, ReEndParticleSpeed.Fast.durationMillis)
    }

    @Test
    fun `speed scales the web durations`() {
        // Slow (4.5 s) es la referencia exacta de la demo.
        assertEquals(2500, reEndParticleDurationMillis(0, ReEndParticleSpeed.Slow.durationMillis))
        assertEquals(3500, reEndParticleDurationMillis(1, ReEndParticleSpeed.Slow.durationMillis))
        assertEquals(4500, reEndParticleDurationMillis(2, ReEndParticleSpeed.Slow.durationMillis))

        // Las otras velocidades mantienen la proporción 2.5/3.5/4.5.
        assertEquals(2500, reEndParticleDurationMillis(2, ReEndParticleSpeed.Fast.durationMillis))
        assertEquals(1944, reEndParticleDurationMillis(1, ReEndParticleSpeed.Fast.durationMillis))
        assertEquals(1388, reEndParticleDurationMillis(0, ReEndParticleSpeed.Fast.durationMillis))
    }

    @Test
    fun `each particle keeps its delay before advancing its own phase`() {
        // Partícula 0: sin delay, duración 2.5 s.
        assertEquals(0f, reEndParticlePhase(0L, 0, 2500), 0.0001f)
        assertEquals(0.5f, reEndParticlePhase(1250L, 0, 2500), 0.0001f)
        assertEquals(0f, reEndParticlePhase(2500L, 0, 2500), 0.0001f)

        // Partícula 1: delay 300 ms, duración 3.5 s.
        assertEquals(0f, reEndParticlePhase(299L, 1, 3500), 0.0001f)
        assertEquals(0f, reEndParticlePhase(300L, 1, 3500), 0.0001f)
        assertEquals(0.5f, reEndParticlePhase(2050L, 1, 3500), 0.0001f)

        // Partícula 2: delay 600 ms, duración 4.5 s.
        assertEquals(0f, reEndParticlePhase(599L, 2, 4500), 0.0001f)
        assertEquals(0.5f, reEndParticlePhase(600L + 2250L, 2, 4500), 0.0001f)

        // Las fases no son globales: a 1.25 s cada partícula va distinta.
        assertEquals(0.5f, reEndParticlePhase(1250L, 0, 2500), 0.0001f)
        assertEquals(950f / 3500f, reEndParticlePhase(1250L, 1, 3500), 0.0001f)
        assertEquals(650f / 4500f, reEndParticlePhase(1250L, 2, 4500), 0.0001f)
    }

    @Test
    fun `particle drift follows the documented keyframes`() {
        assertEquals(0f, reEndParticleDrift(0f), 0.0001f)
        assertEquals(-1f, reEndParticleDrift(0.33f), 0.0001f)
        assertEquals(2f / 3f, reEndParticleDrift(0.66f), 0.0001f)
        assertEquals(0f, reEndParticleDrift(0.999f), 0.01f)
        // El ciclo se reinicia en 1.
        assertEquals(0f, reEndParticleDrift(1f), 0.0001f)

        assertEquals(0f, reEndParticleDriftX(0f), 0.0001f)
        assertEquals(1f, reEndParticleDriftX(0.33f), 0.0001f)
        assertEquals(-1f, reEndParticleDriftX(0.66f), 0.0001f)
        assertEquals(0f, reEndParticleDriftX(1f), 0.0001f)

        val first = reEndParticleDriftOffset(0.33f)
        assertEquals(1f, first.x, 0.0001f)
        assertEquals(-1f, first.y, 0.0001f)
        // Con las amplitudes web: translate(+2, -3).
        assertEquals(2f, first.x * ReEndParticleDriftAmplitudeX, 0.0001f)
        assertEquals(-3f, first.y * ReEndParticleDriftAmplitudeY, 0.0001f)
        val second = reEndParticleDriftOffset(0.66f)
        assertEquals(-1f, second.x, 0.0001f)
        assertEquals(2f / 3f, second.y, 0.0001f)
        // Con las amplitudes web: translate(-2, +2).
        assertEquals(-2f, second.x * ReEndParticleDriftAmplitudeX, 0.0001f)
        assertEquals(2f, second.y * ReEndParticleDriftAmplitudeY, 0.0001f)

        // Fuera de rango se envuelve igual que un ciclo infinito.
        val wrapped = reEndParticleDriftOffset(-0.34f)
        assertEquals(reEndParticleDriftOffset(0.66f).x, wrapped.x, 0.0001f)
        assertEquals(reEndParticleDriftOffset(0.66f).y, wrapped.y, 0.0001f)
        assertEquals(0f, reEndParticleDriftOffset(2f).x, 0.0001f)
        assertEquals(0f, reEndParticleDriftOffset(2f).y, 0.0001f)
    }


    @Test
    fun dynamicParticlesStayInsideAndMoveOverTime() {
        val seeds = reEndParticleSeeds(18)
        seeds.forEachIndexed { index, seed ->
            val start = reEndDynamicParticlePosition(index, seed, 0L, 3500)
            val later = reEndDynamicParticlePosition(index, seed, 1200L, 3500)
            assertTrue("x[$index]", start.x in 0.03f..0.97f)
            assertTrue("y[$index]", start.y in 0.03f..0.97f)
            assertTrue("debe moverse[$index]", start != later)
        }
        // Semilla 0 en (0.10, 0.15): la órbita no debe salir del canvas.
        val seed = seeds.first()
        repeat(20) { step ->
            val p = reEndDynamicParticlePosition(0, seed, step * 500L, 4500)
            assertTrue(p.x in 0.03f..0.97f)
            assertTrue(p.y in 0.03f..0.97f)
        }
    }

    @Test
    fun dynamicConnectionAlphaFadesWithDistance() {
        assertEquals(0f, reEndParticleConnectionAlpha(100f, 100f, 0.12f), 0f)
        assertEquals(0f, reEndParticleConnectionAlpha(150f, 100f, 0.12f), 0f)
        assertEquals(0f, reEndParticleConnectionAlpha(0f, 0f, 0.12f), 0f)
        val near = reEndParticleConnectionAlpha(10f, 100f, 0.12f)
        val far = reEndParticleConnectionAlpha(80f, 100f, 0.12f)
        assertTrue(near > far)
        assertTrue(near <= 0.12f)
    }

    @Test
    fun dynamicPulseStaysInVisibleRange() {
        repeat(24) { step ->
            val pulse = reEndParticlePulse(step % 18, step * 250L, 3500)
            assertTrue("pulse=$pulse", pulse in 0.85f..1.2f)
        }
    }
}
