package io.github.beppe2880.opencodemobile.runtime

import io.github.beppe2880.opencodemobile.core.domain.LocalRuntimeState
import org.junit.Assert.assertEquals
import org.junit.Test

/** How the companion's answers are read: only a complete running answer counts as running. */
class RuntimeProtocolTest {

    @Test
    fun `every state of the companion is read`() {
        assertEquals(LocalRuntimeState.Unavailable, RuntimeProtocol.parse("unavailable", null, null))
        assertEquals(LocalRuntimeState.Stopped, RuntimeProtocol.parse("stopped", null, null))
        assertEquals(LocalRuntimeState.Starting, RuntimeProtocol.parse("starting", null, null))
        assertEquals(LocalRuntimeState.Stopping, RuntimeProtocol.parse("stopping", null, null))
        assertEquals(LocalRuntimeState.Failed, RuntimeProtocol.parse("error", null, null))
        assertEquals(LocalRuntimeState.Running(41_873, "pw"), RuntimeProtocol.parse("running", 41_873, "pw"))
    }

    @Test
    fun `a running answer without a usable port or password is not trusted`() {
        assertEquals(LocalRuntimeState.Unsupported, RuntimeProtocol.parse("running", null, "pw"))
        assertEquals(LocalRuntimeState.Unsupported, RuntimeProtocol.parse("running", 0, "pw"))
        assertEquals(LocalRuntimeState.Unsupported, RuntimeProtocol.parse("running", 70_000, "pw"))
        assertEquals(LocalRuntimeState.Unsupported, RuntimeProtocol.parse("running", 4096, null))
        assertEquals(LocalRuntimeState.Unsupported, RuntimeProtocol.parse("running", 4096, ""))
    }

    @Test
    fun `unknown or missing states mean an incompatible companion`() {
        assertEquals(LocalRuntimeState.Unsupported, RuntimeProtocol.parse(null, null, null))
        assertEquals(LocalRuntimeState.Unsupported, RuntimeProtocol.parse("RUNNING", 4096, "pw"))
        assertEquals(LocalRuntimeState.Unsupported, RuntimeProtocol.parse("paused", null, null))
    }

    @Test
    fun `the contract names match the companion`() {
        assertEquals(1, RuntimeProtocol.STATUS)
        assertEquals(2, RuntimeProtocol.START)
        assertEquals(3, RuntimeProtocol.STOP)
        assertEquals(4, RuntimeProtocol.RESUME)
        assertEquals(
            "io.github.beppe2880.opencodemobile.runtime.debug.permission.CONTROL",
            RuntimeProtocol.controlPermission("io.github.beppe2880.opencodemobile.runtime.debug"),
        )
        assertEquals("io.github.beppe2880.opencodemobile.runtime.RuntimeService", RuntimeProtocol.SERVICE_CLASS)
    }
}
