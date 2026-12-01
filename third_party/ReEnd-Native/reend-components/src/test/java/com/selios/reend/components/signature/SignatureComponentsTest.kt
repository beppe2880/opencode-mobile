package com.selios.reend.components.signature

import org.junit.Assert.assertEquals
import org.junit.Test

class SignatureComponentsTest {

    @Test
    fun progressIsClampedToValidRange() {
        assertEquals(0, clampProgress(-10))
        assertEquals(100, clampProgress(250))
        assertEquals(42, clampProgress(42))
    }

    @Test
    fun rarityIsClampedToOneToSix() {
        assertEquals(1, clampRarity(0))
        assertEquals(6, clampRarity(99))
        assertEquals(3, clampRarity(3))
    }

    @Test
    fun filledSegmentsRoundsToNearest() {
        assertEquals(5, filledSegments(50, 100, 10))
        assertEquals(0, filledSegments(0, 100, 10))
        assertEquals(10, filledSegments(100, 100, 10))
        assertEquals(0, filledSegments(50, 0, 10))
        assertEquals(0, filledSegments(50, 100, 0))
    }

    @Test
    fun countdownPartsSplitTotalMilliseconds() {
        val p = computeCountdownParts(90_061_000L)
        assertEquals(1, p.days)
        assertEquals(1, p.hours)
        assertEquals(1, p.minutes)
        assertEquals(1, p.seconds)
        assertEquals(90_061_000L, p.total)
    }

    @Test
    fun countdownPartsClampNegative() {
        val p = computeCountdownParts(-500L)
        assertEquals(0L, p.total)
        assertEquals(0, p.seconds)
    }

    @Test
    fun pad2PadsSingleDigit() {
        assertEquals("00", pad2(0))
        assertEquals("05", pad2(5))
        assertEquals("10", pad2(10))
        assertEquals("99", pad2(99))
    }

    @Test
    fun probabilityIsNormalized() {
        assertEquals(1f, normalizeProbability(3f), 0.0001f)
        assertEquals(0f, normalizeProbability(-1f), 0.0001f)
        assertEquals(0.25f, normalizeProbability(0.25f), 0.0001f)
    }

    @Test
    fun frequencySpeedDurationsAreStable() {
        assertEquals(1400, frequencyBarDurationMillis(ReEndFrequencyBarsSpeed.Slow))
        assertEquals(800, frequencyBarDurationMillis(ReEndFrequencyBarsSpeed.Medium))
        assertEquals(400, frequencyBarDurationMillis(ReEndFrequencyBarsSpeed.Fast))
    }

    @Test
    fun enumVariantsAreComplete() {
        assertEquals(5, ReEndMissionStatus.entries.size)
        assertEquals(4, ReEndMissionPriority.entries.size)
        assertEquals(2, ReEndOperatorCardSize.entries.size)
        assertEquals(4, ReEndStatColor.entries.size)
        assertEquals(4, ReEndStatusBarVariant.entries.size)
        assertEquals(3, ReEndStatusBarSize.entries.size)
        assertEquals(5, ReEndLogLevel.entries.size)
        assertEquals(3, ReEndCountdownSize.entries.size)
        assertEquals(3, ReEndTableCellAlign.entries.size)
        assertEquals(2, ReEndSortDirection.entries.size)
        assertEquals(5, ReEndFrequencyBarsColor.entries.size)
        assertEquals(3, ReEndFrequencyBarsSpeed.entries.size)
    }
}
