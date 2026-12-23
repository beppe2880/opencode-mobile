package io.github.beppe2880.opencodemobile.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeSetupTest {

    private val fresh = RuntimeScreenState(debianUsable = true)

    @Test
    fun `the setup lasts until debian is there and claude agent is installed or skipped`() {
        assertTrue(fresh.setup)
        val debian = fresh.copy(debianInstalled = true)
        assertTrue(debian.setup)
        assertTrue(debian.copy(claude = ClaudeAgentState.Downloading(1, 2)).setup)
        assertFalse(debian.copy(claude = ClaudeAgentState.Installed).setup)
        assertFalse(debian.copy(claudeSkipped = true).setup)
        assertTrue(fresh.copy(claudeSkipped = true).setup)
    }

    @Test
    fun `who chose the native engine or cannot run the service sees no setup`() {
        assertFalse(fresh.copy(nativeChosen = true).setup)
        assertFalse(fresh.copy(status = RuntimeStatus.Unavailable).setup)
    }
}
