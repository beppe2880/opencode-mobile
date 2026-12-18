package io.github.beppe2880.opencodemobile.core.data.notice

import com.russhwolf.settings.MapSettings
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PreferencesRemoteAccessNoticeRepositoryTest {

    private val prefs = MapSettings()
    private val now = 100L * 24 * 60 * 60 * 1000
    private val hour = 60L * 60 * 1000

    private fun server(addedAt: Long, addresses: List<String> = emptyList()) = ServerProfile(
        id = "s$addedAt", name = "desk", baseUrl = "http://192.168.1.5:4096", secret = "pw",
        credential = CredentialKind.Password, addedAt = addedAt, addresses = addresses,
    )

    private fun repository(vararg saved: ServerProfile) =
        PreferencesRemoteAccessNoticeRepository(prefs, FakeServers(saved.toList()), now = { now })

    @Test
    fun showsOnceForSomeoneWhoUsedTheAppBefore() = runTest {
        val repo = repository(server(addedAt = now - 30 * 24 * hour))
        repo.check()
        assertTrue(repo.visible.value)

        // Next run of the app: already decided.
        val next = repository(server(addedAt = now - 30 * 24 * hour))
        next.check()
        assertFalse(next.visible.value)
    }

    @Test
    fun neverShowsToSomeoneWhoJustPairedTheFirstServer() = runTest {
        val repo = repository(server(addedAt = now - 5 * 60 * 1000))
        repo.check()
        assertFalse(repo.visible.value)

        val later = repository(server(addedAt = now - 5 * 60 * 1000))
        later.check()
        assertFalse(later.visible.value)
    }

    @Test
    fun skipsPeopleAlreadyUsingOpenTunnel() = runTest {
        val repo = repository(server(addedAt = now - 30 * 24 * hour, addresses = listOf("https://a.b.opentunnel.xyz")))
        repo.check()
        assertFalse(repo.visible.value)
    }

    @Test
    fun closingHidesIt() = runTest {
        val repo = repository(server(addedAt = now - 30 * 24 * hour))
        repo.check()
        repo.dismiss()
        assertFalse(repo.visible.value)
    }

    private fun thisPhone(addedAt: Long) = ServerProfile(
        id = ThisDevice.SERVER_ID, name = "This device", baseUrl = ThisDevice.baseUrl(41873), secret = "",
        credential = CredentialKind.Password, addedAt = addedAt,
    )

    @Test
    fun theServerOnThisPhoneNeverCountsAsUsedBefore() = runTest {
        // Active on a remote server added just now, with the phone's own server saved long ago.
        val repo = repository(server(addedAt = now - 5 * 60 * 1000), thisPhone(addedAt = now - 30 * 24 * hour))
        repo.check()
        assertFalse(repo.visible.value)
    }

    @Test
    fun onThisPhoneTheDecisionWaitsForARemoteServer() = runTest {
        val local = repository(thisPhone(addedAt = now - 30 * 24 * hour), server(addedAt = now - 30 * 24 * hour))
        local.check()
        assertFalse(local.visible.value)

        // Not decided yet: once a remote server is active, it shows.
        val remote = repository(server(addedAt = now - 30 * 24 * hour), thisPhone(addedAt = now - 30 * 24 * hour))
        remote.check()
        assertTrue(remote.visible.value)
    }

    private class FakeServers(saved: List<ServerProfile>) : ServerRepository {
        override val servers: StateFlow<List<ServerProfile>> = MutableStateFlow(saved)
        override val activeServer: StateFlow<ServerProfile?> = MutableStateFlow(saved.firstOrNull())
        override suspend fun probe(baseUrl: String, password: String?) = Result.success(ServerInfo("1", emptyList()))
        override suspend fun pair(baseUrl: String, code: String, name: String?) = Result.success(servers.value.first())
        override suspend fun addWithPassword(baseUrl: String, password: String, name: String?) = Result.success(servers.value.first())
        override suspend fun activate(serverId: String) = Unit
        override suspend fun rename(serverId: String, name: String) = Unit
        override suspend fun remove(serverId: String) = Unit
    }
}
