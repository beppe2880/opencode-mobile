package com.selios.reend.foundation.content

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndTimingTest {

    @Test
    fun budgetsMatchTheDocumentedRules() {
        assertEquals(300, ReEndTiming.searchDebounceMillis)
        assertEquals(150, ReEndTiming.resizeDebounceMillis)
        assertEquals(16, ReEndTiming.scrollThrottleMillis)
        assertEquals(2000, ReEndTiming.autosaveDebounceMillis)
        assertEquals(300, ReEndTiming.validationDebounceMillis)
    }

    @Test
    fun debounceKeepsTheLastValue() = runBlocking {
        val result = flowOf(1, 2, 3).reEndDebounce(10).toList()
        assertEquals(listOf(3), result)
    }
}
