package io.github.beppe2880.opencodemobile.feature.settings.notice

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntime
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntimeState
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceNoticePreferences
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceServer
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ThisDeviceNoticeViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val remote = ServerProfile("desk", "Desk", "http://192.168.1.5:4096", secret = "pw", credential = CredentialKind.Password, addedAt = 0)
    private val phone =
        ServerProfile(ThisDevice.SERVER_ID, "This device", ThisDevice.baseUrl(41873), secret = "", credential = CredentialKind.Password, addedAt = 0)
    private val preferences = Preferences()
    private val settings = Settings()

    private fun vm(servers: ServerRepository, runtime: LocalRuntime = Runtime) =
        ThisDeviceNoticeViewModel(ThisDeviceServer(runtime, servers, settings, betaAvailable = true), preferences)

    @Test
    fun `closing the notice hides it for good`() = runTest(main.testDispatcher) {
        val vm = vm(Servers(remote))
        advanceUntilIdle()
        assertTrue(vm.state.value)

        vm.onEvent(ThisDeviceNoticeEvent.Dismiss)
        advanceUntilIdle()
        assertFalse(vm.state.value)

        val next = vm(Servers(remote))
        advanceUntilIdle()
        assertFalse(next.state.value)
    }

    @Test
    fun `opening it shows This device on the connect screen and keeps the notice`() = runTest(main.testDispatcher) {
        val vm = vm(Servers(remote))
        advanceUntilIdle()

        vm.onEvent(ThisDeviceNoticeEvent.Open)
        assertEquals(OpenThisDevice, vm.effect.first())
        assertTrue(settings.settings.value.betaFeatures)
        assertTrue(vm.state.value)
    }

    @Test
    fun `it is not for people already using this phone, nor for builds that cannot`() = runTest(main.testDispatcher) {
        val onPhone = vm(Servers(phone))
        val unsupported = vm(Servers(remote), LocalRuntime.None)
        advanceUntilIdle()

        assertFalse(onPhone.state.value)
        assertFalse(unsupported.state.value)
    }

    private class Preferences(override var dismissed: Boolean = false) : ThisDeviceNoticePreferences

    private object Runtime : LocalRuntime {
        override val supported = true
        override suspend fun status(): LocalRuntimeState = LocalRuntimeState.Missing
        override suspend fun start(): LocalRuntimeState = LocalRuntimeState.Missing
        override suspend fun stop(): LocalRuntimeState = LocalRuntimeState.Missing
    }

    private class Settings : SettingsRepository {
        override val settings = MutableStateFlow(AppSettings())
        override suspend fun update(transform: (AppSettings) -> AppSettings) {
            settings.value = transform(settings.value)
        }
    }

    private class Servers(active: ServerProfile) : ServerRepository {
        override val servers = MutableStateFlow(listOf(active))
        override val activeServer = MutableStateFlow<ServerProfile?>(active)
        override suspend fun probe(baseUrl: String, password: String?) = Result.success(ServerInfo("1", emptyList()))
        override suspend fun pair(baseUrl: String, code: String, name: String?) = Result.success(activeServer.value!!)
        override suspend fun addWithPassword(baseUrl: String, password: String, name: String?) = Result.success(activeServer.value!!)
        override suspend fun activate(serverId: String) = Unit
        override suspend fun rename(serverId: String, name: String) = Unit
        override suspend fun remove(serverId: String) = Unit
    }
}
