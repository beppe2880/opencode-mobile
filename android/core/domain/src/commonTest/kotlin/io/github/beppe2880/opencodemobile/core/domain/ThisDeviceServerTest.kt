package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThisDeviceServerTest {

    @Test
    fun startingConnectsAndActivatesWithTheFreshPassword() = runTest {
        val servers = Servers()
        val runtime = Runtime(started = LocalRuntimeState.Running(5000, "fresh"))

        val answer = ThisDeviceServer(runtime, servers, Settings(), betaAvailable = true).start("This device")

        assertTrue(answer.connection!!.isSuccess)
        assertEquals("fresh", servers.saved()?.secret)
        assertEquals(ThisDevice.SERVER_ID, servers.activeServer.value?.id)
    }

    @Test
    fun stoppingDropsThePasswordEvenWhileStillStopping() = runTest {
        val servers = Servers(saved(secret = "lease"))
        val runtime = Runtime(stopped = LocalRuntimeState.Stopping)

        ThisDeviceServer(runtime, servers, Settings(), betaAvailable = true).stop()

        assertEquals("", servers.saved()?.secret)
    }

    @Test
    fun aRejectedPasswordIsDroppedNotKept() = runTest {
        val servers = Servers(saved(secret = "old"), connectFails = true)
        val runtime = Runtime(status = LocalRuntimeState.Running(5001, "new"))

        val answer = ThisDeviceServer(runtime, servers, Settings(), betaAvailable = true).connect(null)

        assertTrue(answer.connection!!.isFailure)
        assertEquals("", servers.saved()?.secret)
    }

    @Test
    fun anOlderAnswerNeverOverwritesANewerOne() = runTest {
        val servers = Servers(saved(secret = ""))
        val gate = CompletableDeferred<LocalRuntimeState>()
        val runtime = Runtime(status = LocalRuntimeState.Stopped, startGate = gate)
        val server = ThisDeviceServer(runtime, servers, Settings(), betaAvailable = true)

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

        ThisDeviceServer(runtime, Servers(), Settings(), betaAvailable = true).sync()

        assertTrue(runtime.calls.isEmpty())
    }

    @Test
    fun syncTakesTheCurrentPortWithoutActivating() = runTest {
        val servers = Servers(saved(secret = ""))
        val runtime = Runtime(status = LocalRuntimeState.Running(5003, "now"))

        ThisDeviceServer(runtime, servers, Settings(), betaAvailable = true).sync()

        assertEquals("now", servers.saved()?.secret)
        assertEquals(ThisDevice.baseUrl(5003), servers.saved()?.baseUrl)
        assertNull(servers.activeServer.value)
    }

    @Test
    fun syncAsksAgainUntilTheCompanionSettles() = runTest {
        val servers = Servers(saved(secret = ""))
        val answers = ArrayDeque(listOf(LocalRuntimeState.NoAnswer, LocalRuntimeState.Starting, LocalRuntimeState.Running(5004, "late")))
        val runtime = object : LocalRuntime {
            override val supported = true
            override suspend fun status(): LocalRuntimeState = answers.removeFirst()
            override suspend fun start(): LocalRuntimeState = error("sync never starts the server")
            override suspend fun stop(): LocalRuntimeState = error("sync never stops the server")
        }

        ThisDeviceServer(runtime, servers, Settings(), betaAvailable = true).sync()

        assertEquals("late", servers.saved()?.secret)
        assertTrue(answers.isEmpty())
    }

    @Test
    fun syncResumesTheActiveServerOnceAndSaysItIsStarting() = runTest {
        val servers = Servers(saved(secret = ""))
        servers.activeServer.value = servers.saved()
        val calls = mutableListOf<String>()
        val statuses = ArrayDeque(listOf(LocalRuntimeState.Starting, LocalRuntimeState.Running(5005, "again")))
        val runtime = object : LocalRuntime {
            override val supported = true
            override suspend fun status(): LocalRuntimeState = statuses.removeFirst().also { calls += "status" }
            override suspend fun resume(): LocalRuntimeState = LocalRuntimeState.Starting.also { calls += "resume" }
            override suspend fun start(): LocalRuntimeState = error("only the companion decides to start")
            override suspend fun stop(): LocalRuntimeState = error("sync never stops the server")
        }
        val server = ThisDeviceServer(runtime, servers, Settings(), betaAvailable = true)

        val syncing = launch { server.sync() }
        runCurrent()
        assertTrue(server.starting.value)
        syncing.join()

        assertEquals(listOf("resume", "status", "status"), calls)
        assertEquals("again", servers.saved()?.secret)
        assertFalse(server.starting.value)
    }

    @Test
    fun releaseDropsThePasswordWithoutAskingTheCompanion() = runTest {
        val servers = Servers(saved(secret = "lease"))
        val runtime = Runtime()

        ThisDeviceServer(runtime, servers, Settings(), betaAvailable = true).release()

        assertEquals("", servers.saved()?.secret)
        assertTrue(runtime.calls.isEmpty())
    }

    private fun saved(secret: String) = ServerProfile(
        ThisDevice.SERVER_ID, "This device", ThisDevice.baseUrl(4000), secret = secret, credential = CredentialKind.Password, addedAt = 0,
    )

    @Test
    fun thisDeviceStaysHiddenUntilTheBetaFeaturesAreOn() = runTest {
        val settings = Settings()
        val shown = ThisDeviceServer(Runtime(), Servers(), settings, betaAvailable = true).shown

        assertFalse(shown.first())
        settings.update { it.copy(betaFeatures = true) }
        assertTrue(shown.first())
    }

    @Test
    fun buildsThatOfferNoBetaKeepThisDeviceHiddenEvenWithTheSwitchSavedOn() = runTest {
        val settings = Settings(AppSettings(betaFeatures = true))
        val servers = Servers()
        val shown = ThisDeviceServer(Runtime(), servers, settings, betaAvailable = false).shown

        assertFalse(shown.first())
        servers.servers.value = listOf(saved(secret = ""))
        assertTrue(shown.first())
    }

    @Test
    fun aServerAlreadySavedKeepsItsEntryWithoutTheBetaFeatures() = runTest {
        val servers = Servers(saved(secret = ""))
        val shown = ThisDeviceServer(Runtime(), servers, Settings(), betaAvailable = true).shown

        assertTrue(shown.first())
        servers.servers.value = emptyList()
        assertFalse(shown.first())
    }

    @Test
    fun theSavedServersAreReadBeforeHidingAnything() = runTest {
        val servers = Servers(saved(secret = ""), loaded = false)
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch { ThisDeviceServer(Runtime(), servers, Settings(), betaAvailable = true).shown.collect { seen += it } }
        runCurrent()
        assertTrue(seen.isEmpty())

        servers.loaded.value = true
        runCurrent()
        assertEquals(listOf(true), seen)
    }

    @Test
    fun buildsWithoutACompanionNeverShowThisDevice() = runTest {
        val settings = Settings(AppSettings(betaFeatures = true))

        assertFalse(ThisDeviceServer(LocalRuntime.None, Servers(saved(secret = "")), settings, betaAvailable = true).shown.first())
    }

    private class Settings(initial: AppSettings = AppSettings()) : SettingsRepository {
        override val settings = MutableStateFlow(initial)
        override suspend fun update(transform: (AppSettings) -> AppSettings) {
            settings.value = transform(settings.value)
        }
    }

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
    private class Servers(initial: ServerProfile? = null, private val connectFails: Boolean = false, loaded: Boolean = true) : ServerRepository {
        override val loaded = MutableStateFlow(loaded)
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
