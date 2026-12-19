package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalRuntimeTest {

    @Test
    fun aRunningStateNeverPrintsItsPassword() {
        val running = LocalRuntimeState.Running(41_873, "s3cret-pass")

        assertFalse("s3cret-pass" in running.toString())
        assertEquals("http://127.0.0.1:41873", running.baseUrl)
    }

    @Test
    fun settlePollsWhileStartingUntilTheServerRuns() = runTest {
        val answers = ArrayDeque(listOf(LocalRuntimeState.Starting, LocalRuntimeState.Running(5000, "pw")))
        var polls = 0

        val state = LocalRuntimeState.Starting.settle(LocalRuntimeState.Starting, intervalMillis = 1_000, attempts = 10) {
            polls++
            answers.removeFirst()
        }

        assertEquals(LocalRuntimeState.Running(5000, "pw"), state)
        assertEquals(2, polls)
        assertEquals(2_000, currentTime)
    }

    @Test
    fun settleGivesUpAfterItsAttemptsAndNeverReportsRunning() = runTest {
        var polls = 0

        val state = LocalRuntimeState.Starting.settle(LocalRuntimeState.Starting, intervalMillis = 1_000, attempts = 3) {
            polls++
            LocalRuntimeState.Starting
        }

        assertEquals(LocalRuntimeState.Starting, state)
        assertEquals(3, polls)
    }

    @Test
    fun settleReturnsAFinalAnswerAtOnce() = runTest {
        var polls = 0

        val state = LocalRuntimeState.Failed.settle(LocalRuntimeState.Starting, intervalMillis = 1_000, attempts = 3) {
            polls++
            LocalRuntimeState.Running(1, "pw")
        }

        assertEquals(LocalRuntimeState.Failed, state)
        assertEquals(0, polls)
    }

    @Test
    fun loopbackAddressesAreRecognized() {
        assertTrue(ServerAddresses.isLoopback("http://127.0.0.1:4096"))
        assertTrue(ServerAddresses.isLoopback("http://localhost:4096"))
        assertTrue(ServerAddresses.isLoopback("http://[::1]:4096"))
        assertTrue(ServerAddresses.isLoopback("127.0.0.2:80"))
        assertFalse(ServerAddresses.isLoopback("http://192.168.1.2:4096"))
        assertFalse(ServerAddresses.isLoopback("http://127.0.0.1.evil.example"))
        assertFalse(ServerAddresses.isLoopback("https://x.opentunnel.xyz"))
    }

    @Test
    fun followingTheCompanionUpdatesTheSavedServerWithoutActivatingIt() = runTest {
        val servers = Servers(listOf(thisDevice(port = 4000, secret = "")))

        servers.followThisDevice(LocalRuntimeState.Running(5000, "new"))

        assertEquals(listOf(Triple(5000, "new", false)), servers.connected)
        assertEquals(0, servers.forgotten)
    }

    @Test
    fun aStoppedCompanionDropsThePassword() = runTest {
        val servers = Servers(listOf(thisDevice(port = 4000, secret = "old")))

        servers.followThisDevice(LocalRuntimeState.Stopped)
        servers.followThisDevice(LocalRuntimeState.Missing)

        assertEquals(2, servers.forgotten)
        assertTrue(servers.connected.isEmpty())
    }

    @Test
    fun anyAnswerButRunningDropsThePasswordSilenceIncluded() = runTest {
        listOf(LocalRuntimeState.Starting, LocalRuntimeState.Stopping, LocalRuntimeState.NoAnswer, LocalRuntimeState.Unsupported).forEach { state ->
            val servers = Servers(listOf(thisDevice(port = 4000, secret = "old")))

            servers.followThisDevice(state)

            assertEquals(1, servers.forgotten, "$state")
            assertTrue(servers.connected.isEmpty())
        }
    }

    @Test
    fun aServerWithoutPasswordIsNotForgottenAgain() = runTest {
        val servers = Servers(listOf(thisDevice(port = 4000, secret = "")))

        servers.followThisDevice(LocalRuntimeState.Stopped)

        assertEquals(0, servers.forgotten)
    }

    @Test
    fun aServerThatRejectsTheReportedPasswordLosesIt() = runTest {
        val servers = Servers(listOf(thisDevice(port = 4000, secret = "old")), connectFails = true)

        servers.followThisDevice(LocalRuntimeState.Running(5000, "new"))

        assertEquals(1, servers.forgotten)
    }

    @Test
    fun nothingIsAddedWhenTheServerOnThisDeviceIsNotSaved() = runTest {
        val servers = Servers(emptyList())

        servers.followThisDevice(LocalRuntimeState.Running(5000, "new"))
        servers.followThisDevice(LocalRuntimeState.Stopped)

        assertTrue(servers.connected.isEmpty())
        assertEquals(0, servers.forgotten)
    }

    @Test
    fun anUnchangedRunningServerIsNotAskedAgain() = runTest {
        val servers = Servers(listOf(thisDevice(port = 5000, secret = "same")))

        servers.followThisDevice(LocalRuntimeState.Running(5000, "same"))

        assertTrue(servers.connected.isEmpty())
    }

    private fun thisDevice(port: Int, secret: String) = ServerProfile(
        ThisDevice.SERVER_ID, "This device", ThisDevice.baseUrl(port), secret = secret, credential = CredentialKind.Password, addedAt = 0,
    )

    private class Servers(profiles: List<ServerProfile>, private val connectFails: Boolean = false) : ServerRepository {
        override val servers: StateFlow<List<ServerProfile>> = MutableStateFlow(profiles)
        override val activeServer: StateFlow<ServerProfile?> = MutableStateFlow(null)
        val connected = mutableListOf<Triple<Int, String, Boolean>>()
        var forgotten = 0

        override suspend fun connectThisDevice(port: Int, password: String, name: String?, activate: Boolean): Result<ServerProfile> {
            if (connectFails) return Result.failure(OpenCodeError.Unauthorized())
            connected += Triple(port, password, activate)
            return Result.success(servers.value.first())
        }

        override suspend fun forgetThisDevice() {
            forgotten++
        }

        override suspend fun probe(baseUrl: String, password: String?): Result<ServerInfo> = error("unused")
        override suspend fun pair(baseUrl: String, code: String, name: String?): Result<ServerProfile> = error("unused")
        override suspend fun addWithPassword(baseUrl: String, password: String, name: String?): Result<ServerProfile> = error("unused")
        override suspend fun activate(serverId: String) = Unit
        override suspend fun rename(serverId: String, name: String) = Unit
        override suspend fun remove(serverId: String) = Unit
    }
}
