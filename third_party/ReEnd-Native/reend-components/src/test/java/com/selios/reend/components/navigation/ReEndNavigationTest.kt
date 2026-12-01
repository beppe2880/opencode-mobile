package com.selios.reend.components.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndNavigationTest {

    // ── Pagination: reEndPageRange ──────────────────────────────────────────

    @Test
    fun pageRange_smallTotal_returnsAllPages() {
        assertEquals(listOf(1, 2, 3, 4, 5), reEndPageRange(current = 3, total = 5, siblings = 1))
    }

    @Test
    fun pageRange_largeTotal_usesEllipsis() {
        assertEquals(
            listOf(1, null, 4, 5, 6, null, 10),
            reEndPageRange(current = 5, total = 10, siblings = 1),
        )
    }

    @Test
    fun pageRange_firstPage_noLeftEllipsis() {
        assertEquals(
            listOf(1, 2, null, 10),
            reEndPageRange(current = 1, total = 10, siblings = 1),
        )
    }

    @Test
    fun pageRange_lastPage_noRightEllipsis() {
        assertEquals(
            listOf(1, null, 9, 10),
            reEndPageRange(current = 10, total = 10, siblings = 1),
        )
    }

    @Test
    fun pageRange_totalUnderSeven_neverEllipsis() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), reEndPageRange(current = 4, total = 7, siblings = 1))
    }

    // ── Stepper: reEndStepState ─────────────────────────────────────────────

    @Test
    fun stepState_classifiesCompleteCurrentUpcoming() {
        assertEquals(ReEndStepState.Complete, reEndStepState(0, 2))
        assertEquals(ReEndStepState.Complete, reEndStepState(1, 2))
        assertEquals(ReEndStepState.Current, reEndStepState(2, 2))
        assertEquals(ReEndStepState.Upcoming, reEndStepState(3, 2))
    }

    @Test
    fun stepState_zeroBased_firstStepIsCurrent() {
        assertEquals(ReEndStepState.Current, reEndStepState(0, 0))
        assertEquals(ReEndStepState.Upcoming, reEndStepState(1, 0))
    }
}
