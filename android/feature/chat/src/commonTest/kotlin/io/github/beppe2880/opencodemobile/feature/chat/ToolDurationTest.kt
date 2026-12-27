package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ToolDurationTest {
    private fun tool(status: ToolStatus, startedAt: Long? = 100_000, completedAt: Long? = null) =
        Part.Tool("c1", "shell", status, "{}", startedAt = startedAt, completedAt = completedAt)

    @Test
    fun `a pending or running tool counts on the server clock`() {
        for (status in listOf(ToolStatus.Streaming, ToolStatus.Running)) {
            assertEquals(15_000L, toolDurationMs(tool(status), deviceNow = 98_000, offsetMs = 17_000))
            assertEquals(0L, toolDurationMs(tool(status), deviceNow = 98_000, offsetMs = 0))
        }
    }

    @Test
    fun `a finished or failed tool stays at end minus start`() {
        for (status in listOf(ToolStatus.Completed, ToolStatus.Error)) {
            assertEquals(65_000L, toolDurationMs(tool(status, completedAt = 165_000), deviceNow = 999_999, offsetMs = 17_000))
        }
    }

    @Test
    fun `a tool without its times shows none`() {
        assertNull(toolDurationMs(tool(ToolStatus.Running, startedAt = null), deviceNow = 200_000, offsetMs = 0))
        assertNull(toolDurationMs(tool(ToolStatus.Completed), deviceNow = 200_000, offsetMs = 0))
    }

    @Test
    fun `durations read as compact units`() {
        assertEquals("850ms", formatToolDuration(850, live = false))
        assertEquals("0s", formatToolDuration(850, live = true))
        assertEquals("12s", formatToolDuration(12_900, live = true))
        assertEquals("1m 00s", formatToolDuration(60_000, live = true))
        assertEquals("1m 05s", formatToolDuration(65_000, live = false))
        assertEquals("1h 02m", formatToolDuration(3_723_000, live = false))
    }
}
