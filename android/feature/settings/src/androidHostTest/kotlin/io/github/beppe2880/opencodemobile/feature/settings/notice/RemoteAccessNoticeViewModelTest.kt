package io.github.beppe2880.opencodemobile.feature.settings.notice

import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.RemoteAccessNoticeRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RemoteAccessNoticeViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val remote = ServerProfile("desk", "Desk", "http://192.168.1.5:4096", secret = "pw", credential = CredentialKind.Password, addedAt = 0)
    private val phone =
        ServerProfile(ThisDevice.SERVER_ID, "This device", ThisDevice.baseUrl(41873), secret = "", credential = CredentialKind.Password, addedAt = 0)
    private val notice = object : RemoteAccessNoticeRepository {
        override val visible = MutableStateFlow(true)
        override suspend fun check() = Unit
        override suspend fun dismiss() {
            visible.value = false
        }
    }

    @Test
    fun `the notice shows on a remote server`() = runTest(main.testDispatcher) {
        val vm = RemoteAccessNoticeViewModel(notice, Servers(remote))
        advanceUntilIdle()

        assertTrue(vm.state.value)
    }

    @Test
    fun `the notice is hidden while the server on this phone is active`() = runTest(main.testDispatcher) {
        val servers = Servers(phone)
        val vm = RemoteAccessNoticeViewModel(notice, servers)
        advanceUntilIdle()
        assertFalse(vm.state.value)

        servers.activeServer.value = remote
        advanceUntilIdle()
        assertTrue(vm.state.value)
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
