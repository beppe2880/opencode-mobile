package io.github.beppe2880.opencodemobile.core.data.events

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LoopbackNetworkTest {

    private class Monitor(override val connected: Flow<Boolean>) : NetworkMonitor

    @Test
    fun `a server on this device stays reachable with no network`() = runTest {
        val offline = Monitor(MutableStateFlow(false))
        val gate = NetworkGate(offline.toward("http://127.0.0.1:41873")).also { it.start(backgroundScope) }

        assertTrue(gate.online)
    }

    @Test
    fun `other servers still wait for a network`() = runTest {
        val offline = Monitor(MutableStateFlow(false))
        val gate = NetworkGate(offline.toward("http://192.168.1.9:4096")).also { it.start(backgroundScope) }

        assertFalse(gate.online)
        assertSame(offline, offline.toward(null))
    }
}
