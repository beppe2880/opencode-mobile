package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThisDeviceServerTest {

    @Test
    fun startingConnectsAndActivatesWithTheFreshPassword() = runTest {
        val servers = Servers()
        val runtime = Runtime(started = LocalRuntimeState.Running(5000, "fresh"))

        val answer = ThisDeviceServer(runtime, servers).start("This device")

        assertTrue(answer.connection!!.isSuccess)
        assertEquals("fresh", servers.saved()?.secret)
        assertEquals(ThisDevice.SERVER_ID, servers.activeServer.value?.id)
    }

    @Test
    fun stoppingDropsThePasswordEvenWhileStillStopping() = runTest {
        val servers = Servers(saved(secret = "lease"))
        val runtime = Runtime(stopped = LocalRuntimeState.Stopping)

        ThisDeviceServer(runtime, servers).stop()

        assertEquals("", servers.saved()?.secret)
    }

    @Test
    fun aRejectedPasswordIsDroppedNotKept() = runTest {
        val servers = Servers(saved(secret = "old"), connectFails = true)
        val runtime = Runtime(status = LocalRuntimeState.Running(5001, "new"))

        val answer = ThisDeviceServer(runtime, servers).connect(null)

        assertTrue(answer.connection!!.isFailure)
        assertEquals("", servers.saved()?.secret)
    }

    @Test
    fun anOlderAnswerNeverOverwritesANewerOne() = runTest {
        val servers = Servers(saved(secret = ""))
        val gate = CompletableDeferred<LocalRuntimeState>()
        val runtime = Runtime(status = LocalRuntimeState.Stopped, startGate = gate)
        val server = ThisDeviceServer(runtime, servers)

        launch { server.start(null) }
        runCurrent()
        launch { server.refresh() }
        runCurrent()
        // The refresh waits for the start: the companion is not asked meanwhile.
        assertEquals(listOf("start"), runtime.calls)

        gate.complete(LocalRuntimeState.Running(5002, "started"))
        runCurrent()

        assertEquals(listOf("start", "status"), runtime.calls)
        // The refresh answered after the start, so its "stopped" is the latest word.
        assertEquals("", servers.saved()?.secret)
    }

    @Test
    fun syncAsksNothingWithoutTheServerSaved() = runTest {
        val runtime = Runtime()

        ThisDeviceServer(runtime, Servers()).sync()

        assertTrue(runtime.calls.isEmpty())
    }

    @Test
    fun syncTakesTheCurrentPortWithoutActivating() = runTest {
        val servers = Servers(saved(secret = ""))
        val runtime = Runtime(status = LocalRuntimeState.Running(5003, "now"))

        ThisDeviceServer(runtime, servers).sync()

        assertEquals("now", servers.saved()?.secret)
        assertEquals(ThisDevice.baseUrl(5003), servers.saved()?.baseUrl)
        assertNull(servers.activeServer.value)
    }

    @Test
    fun releaseDropsThePasswordWithoutAskingTheCompanion() = runTest {
        val servers = Servers(saved(secret = "lease"))
        val runtime = Runtime()

        ThisDeviceServer(runtime, servers).release()

        assertEquals("", servers.saved()?.secret)
        assertTrue(runtime.calls.isEmpty())
    }

    private fun saved(secret: String) = ServerProfile(
        ThisDevice.SERVER_ID, "This device", ThisDevice.baseUrl(4000), secret = secret, credential = CredentialKind.Password, addedAt = 0,
    )

    private class Runtime(
        val status: LocalRuntimeState = LocalRuntimeState.Stopped,
        val started: LocalRuntimeState = LocalRuntimeState.Failed,
        val stopped: LocalRuntimeState = LocalRuntimeState.Stopped,
        val startGate: CompletableDeferred<LocalRuntimeState>? = null,
    ) : LocalRuntime {
        val calls = mutableListOf<String>()
        override val supported = true
        override suspend fun status(): LocalRuntimeState = status.also { calls += "status" }
        override suspend fun start(): LocalRuntimeState {
            calls += "start"
            return startGate?.await() ?: started
        }
        override suspend fun stop(): LocalRuntimeState = stopped.also { calls += "stop" }
    }

    /** Keeps the server on this device like the real repository, without the network. */
    private class Servers(initial: ServerProfile? = null, private val connectFails: Boolean = false) : ServerRepository {
        override val servers = MutableStateFlow(listOfNotNull(initial))
        override val activeServer: MutableStateFlow<ServerProfile?> = MutableStateFlow(null)

        fun saved(): ServerProfile? = servers.value.firstOrNull { it.isThisDevice }

        override suspend fun connectThisDevice(port: Int, password: String, name: String?, activate: Boolean): Result<ServerProfile> {
            if (connectFails) return Result.failure(OpenCodeError.Unauthorized())
            val existing = saved()
            if (existing == null && !activate) return Result.failure(OpenCodeError.NotFound("not saved"))
            val profile = (existing ?: saved(port, name)).copy(baseUrl = ThisDevice.baseUrl(port), secret = password)
            servers.value = servers.value.filterNot { it.isThisDevice } + profile
            if (activate) activeServer.value = profile
            return Result.success(profile)
        }

        private fun saved(port: Int, name: String?) = ServerProfile(
            ThisDevice.SERVER_ID, name ?: "local", ThisDevice.baseUrl(port), secret = "", credential = CredentialKind.Password, addedAt = 0,
        )

        override suspend fun forgetThisDevice() {
            servers.value = servers.value.map { if (it.isThisDevice) it.copy(secret = "") else it }
        }

        override suspend fun probe(baseUrl: String, password: String?): Result<ServerInfo> = error("unused")
        override suspend fun pair(baseUrl: String, code: String, name: String?): Result<ServerProfile> = error("unused")
        override suspend fun addWithPassword(baseUrl: String, password: String, name: String?): Result<ServerProfile> = error("unused")
        override suspend fun activate(serverId: String) = Unit
        override suspend fun rename(serverId: String, name: String) = Unit
        override suspend fun remove(serverId: String) = Unit
    }
}
