package io.github.beppe2880.opencodemobile.core.data.server

import io.github.beppe2880.opencodemobile.core.data.nowMillis
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.ConnectTarget
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerAddresses
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.network.BasicCredentials
import io.github.beppe2880.opencodemobile.core.network.ConnectLinkParser
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClientFactory
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.uuid.Uuid

/**
 * Saved servers backed by a [ServerStore]. Credentials are validated against the server before
 * anything is saved; saving a server whose address is already known updates that entry.
 * The store is read on [ioDispatcher] in [scope] (it may touch the Keystore); [loaded] turns true
 * when done and changes wait for it.
 *
 * Each server keeps every address it reports in `/api/info`. [reroute] probes them all at once
 * and moves the server to the address the user chose when it answers, then to a direct address
 * answering within [directGraceMillis], otherwise to its OpenTunnel relay as soon as it answers.
 * A server on a direct HTTPS address is never moved to a plain HTTP one the user did not choose.
 * Addresses on networks the phone is not on (per [localNetworks]) are skipped, and the route that
 * worked is remembered for each network.
 */
internal class StoredServerRepository(
    private val store: ServerStore,
    private val factory: OpenCodeClientFactory,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    scope: CoroutineScope = CoroutineScope(ioDispatcher),
    private val clock: () -> Long = ::nowMillis,
    private val newId: () -> String = { Uuid.random().toString() },
    /** Drops data kept for a removed server, such as cached transcripts. */
    private val onRemoved: suspend (serverId: String) -> Unit = {},
    private val localNetworks: LocalNetworks = LocalNetworks.Unknown,
    private val routeProbeTimeoutMillis: Long = ROUTE_PROBE_TIMEOUT_MILLIS,
    private val directGraceMillis: Long = DIRECT_GRACE_MILLIS,
    private val isRelay: (String) -> Boolean = ServerAddresses::isTunnel,
    /** Told when the server on this device lost its password, to close what still uses it. */
    private val onLeaseDropped: (serverId: String) -> Unit = {},
) : ServerRepository, ServerRoutes {

    private val mutex = Mutex()
    private val routeMutex = Mutex()

    @Volatile
    private var stored = StoredServers()

    // Counts every time the password of the server on this device was dropped (changed under [mutex]):
    // a connection validated before that must not bring it back.
    @Volatile
    private var lease = 0

    private val _servers = MutableStateFlow(emptyList<ServerProfile>())
    override val servers: StateFlow<List<ServerProfile>> = _servers.asStateFlow()

    private val _activeServer = MutableStateFlow<ServerProfile?>(null)
    override val activeServer: StateFlow<ServerProfile?> = _activeServer.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    override val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        scope.launch(ioDispatcher) {
            try {
                val saved = store.load().let { raw ->
                    raw.copy(activeId = raw.activeId?.takeIf { id -> raw.profiles.any { it.id == id } })
                }
                mutex.withLock { publish(saved) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // An unreadable store (for example a Keystore failure) must not keep
                // the app from starting; the user pairs again instead.
            } finally {
                _loaded.value = true
            }
        }
    }

    override suspend fun probe(baseUrl: String, password: String?): Result<ServerInfo> = probe(baseUrl, password, emptyMap())

    override suspend fun probe(baseUrl: String, password: String?, headers: Map<String, String>): Result<ServerInfo> = resultOf {
        val url = normalize(baseUrl)
        fetchInfo(url, password?.let { BasicCredentials(password = it) }, headersFor(url, headers))
    }

    override suspend fun pair(baseUrl: String, code: String, name: String?): Result<ServerProfile> = pair(baseUrl, code, name, emptyMap())

    override suspend fun pair(baseUrl: String, code: String, name: String?, headers: Map<String, String>): Result<ServerProfile> = resultOf {
        val url = normalize(baseUrl)
        val sent = headersFor(url, headers)
        val token = factory.redeemPairing(url, code.trim(), sent)
        val info = fetchInfo(url, BasicCredentials(password = token), sent)
        saveAndActivate(url, token, CredentialKind.PairingToken, name, info.urls, sent)
    }

    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?): Result<ServerProfile> =
        addWithPassword(baseUrl, password, name, emptyMap())

    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?, headers: Map<String, String>): Result<ServerProfile> = resultOf {
        val url = normalize(baseUrl)
        val sent = headersFor(url, headers)
        val info = fetchInfo(url, BasicCredentials(password = password), sent)
        saveAndActivate(url, password, CredentialKind.Password, name, info.urls, sent)
    }

    override suspend fun setHeaders(serverId: String, headers: Map<String, String>): Result<Unit> = resultOf {
        _loaded.first { it }
        val server = stored.profiles.firstOrNull { it.id == serverId } ?: throw OpenCodeError.NotFound("Server is no longer saved")
        // Removing needs no check: the server may have left Access, and a refusal then says so.
        if (headers.isNotEmpty()) {
            try {
                fetchInfo(server.baseUrl, BasicCredentials(server.username, server.secret), headers)
            } catch (_: OpenCodeError.Unauthorized) {
                // OpenCode itself answered, so Access accepted the token; its connection asks to sign in again.
            }
        }
        update { current ->
            current.copy(profiles = current.profiles.map { if (it.id == serverId) it.copy(headers = headers) else it })
        }
    }

    /**
     * The [typed] headers, or when none were typed those of the server saved at [baseUrl]: signing
     * in again or testing a saved server keeps its service token without asking for it again.
     */
    private suspend fun headersFor(baseUrl: String, typed: Map<String, String>): Map<String, String> {
        if (typed.isNotEmpty()) return typed
        _loaded.first { it }
        return stored.profiles.savedAt(baseUrl)?.headers.orEmpty()
    }

    override suspend fun connectThisDevice(port: Int, password: String, name: String?, activate: Boolean): Result<ServerProfile> = resultOf {
        if (!ThisDevice.isValidPort(port) || password.isEmpty()) throw OpenCodeError.Unreachable("Invalid server on this device")
        val url = ThisDevice.baseUrl(port)
        val validFor = lease
        fetchInfo(url, BasicCredentials(password = password), emptyMap())
        lateinit var saved: ServerProfile
        update { current ->
            if (lease != validFor) throw OpenCodeError.Unreachable(LEASE_CHANGED)
            val existing = current.profiles.firstOrNull { it.isThisDevice }
            // Only an explicit connection adds it: a refresh never brings back a removed server.
            if (existing == null && !activate) throw OpenCodeError.NotFound("The server on this device is not saved")
            // One entry whatever the port: only its address and password change.
            saved = existing?.copy(baseUrl = url, secret = password, credential = CredentialKind.Password, addresses = emptyList(), networkRoutes = emptyMap())
                ?: ServerProfile(
                    id = ThisDevice.SERVER_ID,
                    name = name?.trim()?.takeIf { it.isNotEmpty() } ?: url.substringAfter("://"),
                    baseUrl = url,
                    secret = password,
                    credential = CredentialKind.Password,
                    addedAt = clock(),
                )
            StoredServers(current.profiles.filterNot { it.id == saved.id } + saved, if (activate) saved.id else current.activeId)
        }
        saved
    }

    override suspend fun forgetThisDevice() {
        update { current -> current.withoutLease() }
        onLeaseDropped(ThisDevice.SERVER_ID)
    }

    override suspend fun activate(serverId: String) {
        var dropped = false
        update { current ->
            if (current.profiles.none { it.id == serverId }) return@update current
            // Switching to the server on this device: the password it had may be stale; the companion
            // is asked again (see ThisDeviceServer) before anything is sent.
            val switchingToThisDevice = serverId == ThisDevice.SERVER_ID && current.activeId != serverId
            dropped = switchingToThisDevice
            (if (switchingToThisDevice) current.withoutLease() else current).copy(activeId = serverId)
        }
        if (dropped) onLeaseDropped(ThisDevice.SERVER_ID)
    }

    /** Drops the password of the server on this device; called under [mutex]. */
    private fun StoredServers.withoutLease(): StoredServers {
        lease++
        return copy(profiles = profiles.map { if (it.isThisDevice && it.secret.isNotEmpty()) it.copy(secret = "") else it })
    }

    override suspend fun rename(serverId: String, name: String) = update { current ->
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@update current
        current.copy(profiles = current.profiles.map { if (it.id == serverId) it.copy(name = trimmed) else it })
    }

    override suspend fun remove(serverId: String) {
        update { current ->
            if (serverId == ThisDevice.SERVER_ID) lease++
            val remaining = current.profiles.filterNot { it.id == serverId }
            val activeId = current.activeId.takeIf { it != serverId } ?: remaining.maxByOrNull { it.addedAt }?.id
            StoredServers(remaining, activeId)
        }
        onRemoved(serverId)
    }

    override fun parseConnectTarget(raw: String): ConnectTarget? = ConnectLinkParser.parse(raw)

    override suspend fun reroute(serverId: String): Boolean = routeMutex.withLock {
        try {
            rerouteLocked(serverId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best effort, like refresh: a failed probe or save keeps the current address.
            false
        }
    }

    private suspend fun rerouteLocked(serverId: String): Boolean {
        _loaded.first { it }
        val server = stored.profiles.firstOrNull { it.id == serverId }?.takeUnless { it.isThisDevice } ?: return false
        val subnets = localNetworks.subnets()
        val network = networkKey(subnets)
        val chosenUrl = server.chosenOrHttpsUrl()
        val httpsOnly = chosenUrl != null && isHttps(chosenUrl)
        val candidates = (listOfNotNull(server.baseUrl, chosenUrl) + server.addresses).distinct()
            .filter { isRelay(it) || !httpsOnly || isHttps(it) }
            .filter { isRelay(it) || worthProbing(it, subnets, inUse = it == server.baseUrl || it == chosenUrl) }
        if (candidates.isEmpty() || candidates == listOf(server.baseUrl)) return false
        val remembered = network?.let { server.networkRoutes[it] }?.takeIf { it in candidates }
        val credentials = ServerCredentials(BasicCredentials(server.username, server.secret), server.headers)
        val chosen = chosenUrl?.takeIf { it in candidates }
        val best = bestRoute(server.baseUrl, chosen, remembered ?: server.baseUrl, candidates, credentials) ?: return false
        var changed = false
        update { current ->
            current.copy(
                profiles = current.profiles.map { profile ->
                    // Skip if the server was edited or re-paired meanwhile.
                    if (profile.id != serverId || !profile.connectsLike(server)) return@map profile
                    changed = best != profile.baseUrl
                    profile.copy(
                        baseUrl = best,
                        networkRoutes = network?.let { remember(profile.networkRoutes, it, best) } ?: profile.networkRoutes,
                        chosenUrl = profile.chosenUrl ?: chosenUrl,
                    )
                },
            )
        }
        return changed
    }

    override suspend fun refresh(serverId: String): ServerInfo? {
        val info = try {
            _loaded.first { it }
            // The server on this device is reached only on loopback, never on the addresses it reports.
            val server = stored.profiles.firstOrNull { it.id == serverId }?.takeUnless { it.isThisDevice } ?: return null
            fetchInfo(server.baseUrl, BasicCredentials(server.username, server.secret), server.headers)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best effort: the addresses known so far stay.
            return null
        }
        if (info.urls.isNotEmpty()) {
            try {
                update { current ->
                    current.copy(
                        profiles = current.profiles.map {
                            if (it.id == serverId) it.copy(addresses = knownAddresses(it.baseUrl, it.chosenUrl, info.urls)) else it
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A failed save keeps the addresses known so far; what the server reported is still true.
            }
        }
        return info
    }

    /**
     * Probes every address at once. The address the user [chosen] wins whenever it answers within
     * the full probe time; the rest is for when it does not. A [current] direct address that still
     * answers within the full probe time is kept (unless another route is remembered for this
     * network), so a slow but working route never flips back and forth. Otherwise a direct address answering within [directGraceMillis] wins, [preferred] (the route
     * remembered for this network) first; then the relay as soon as it answers, then a slower
     * direct address. Null when none answers: the current address stays.
     */
    private suspend fun bestRoute(
        current: String,
        chosen: String?,
        preferred: String,
        candidates: List<String>,
        credentials: ServerCredentials,
    ): String? = coroutineScope {
        val direct = candidates.filterNot { isRelay(it) || it == chosen }
        val first = async { chosen != null && answers(chosen, credentials) }
        val stay = async { preferred == current && current in direct && answers(current, credentials) }
        val usual = async { preferred != current && preferred in direct && answers(preferred, credentials) }
        val others = async { firstAnswering(direct - preferred - current, credentials) }
        val relay = async { firstAnswering(candidates.filter(isRelay), credentials) }
        val firstDirect: suspend () -> String? = { if (usual.await()) preferred else others.await() }
        val best = when {
            first.await() -> chosen
            stay.await() -> current
            else -> withTimeoutOrNull(directGraceMillis) { firstDirect() } ?: relay.await() ?: firstDirect()
        }
        listOf(first, stay, usual, others, relay).forEach { it.cancel() }
        best
    }

    private suspend fun firstAnswering(urls: List<String>, credentials: ServerCredentials): String? = channelFlow {
        urls.forEach { url -> launch { if (answers(url, credentials)) send(url) } }
    }.firstOrNull()

    /** [routes] with [network] mapped to [url], keeping the most recent [MAX_NETWORKS] networks. */
    private fun remember(routes: Map<String, String>, network: String, url: String): Map<String, String> =
        (routes - network + (network to url)).entries.toList().takeLast(MAX_NETWORKS).associate { it.key to it.value }

    /** Whether the same server answers on [url] with these credentials in time. */
    private suspend fun answers(url: String, credentials: ServerCredentials): Boolean = withTimeoutOrNull(routeProbeTimeoutMillis) {
        try {
            fetchInfo(url, credentials.basic, credentials.headers)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    } == true

    private suspend fun fetchInfo(baseUrl: String, credentials: BasicCredentials?, headers: Map<String, String>): ServerInfo {
        val client = factory.create(baseUrl, credentials, headers)
        return try {
            awaitBody { client.server.serverInfo() }.toDomain()
        } finally {
            client.close()
        }
    }

    /**
     * [baseUrl] and the [chosen] address first, then the [reported] ones usable from a phone: HTTPS,
     * or plain HTTP only towards a local or VPN host so the secret never crosses the internet
     * unencrypted.
     */
    private fun knownAddresses(baseUrl: String, chosen: String?, reported: List<String>): List<String> =
        (listOfNotNull(baseUrl, chosen) + reported.mapNotNull(ConnectLinkParser::normalizeBaseUrl).filterNot(ServerAddresses::isPublicCleartext))
            .distinct()

    /**
     * The server using [url] now, otherwise the one the user saved with it. The latter only for
     * HTTPS: the same plain HTTP address can be another server on another network.
     */
    private fun List<ServerProfile>.savedAt(url: String): ServerProfile? =
        firstOrNull { it.baseUrl == url } ?: firstOrNull { isHttps(url) && it.chosenUrl == url }

    /** The chosen address; for a server saved before it was kept, the direct HTTPS one in use. */
    private fun ServerProfile.chosenOrHttpsUrl(): String? = chosenUrl ?: baseUrl.takeIf { isHttps(it) && !isRelay(it) }

    private fun isHttps(url: String): Boolean = url.startsWith("https://", ignoreCase = true)

    private suspend fun saveAndActivate(
        baseUrl: String,
        secret: String,
        credential: CredentialKind,
        name: String?,
        reported: List<String>,
        headers: Map<String, String>,
    ): ServerProfile {
        lateinit var saved: ServerProfile
        val reachable = knownAddresses(baseUrl, null, reported)
        update { current ->
            // The relay address is unique to a server: pairing again through another route finds it.
            // A server added by hand stays apart from the one on this device, even on the same port.
            val candidates = current.profiles.filterNot { it.isThisDevice }
            val existing = candidates.savedAt(baseUrl)
                ?: candidates.firstOrNull { profile -> profile.addresses.any { isRelay(it) && it in reachable } }
            // The relay only stands in for the chosen address: signing in through it keeps that one.
            val chosen = if (isRelay(baseUrl)) existing?.chosenOrHttpsUrl() else baseUrl
            val addresses = knownAddresses(baseUrl, chosen, reported)
            val label = name?.trim()?.takeIf { it.isNotEmpty() }
            saved = existing?.copy(
                name = label ?: existing.name,
                baseUrl = baseUrl,
                secret = secret,
                credential = credential,
                addresses = addresses,
                headers = headers.ifEmpty { existing.headers },
                chosenUrl = chosen,
            )
                ?: ServerProfile(
                    id = newId(),
                    name = label ?: baseUrl.substringAfter("://"),
                    baseUrl = baseUrl,
                    secret = secret,
                    credential = credential,
                    addedAt = clock(),
                    addresses = addresses,
                    headers = headers,
                    chosenUrl = chosen,
                )
            StoredServers(current.profiles.filterNot { it.id == saved.id } + saved, saved.id)
        }
        return saved
    }

    private suspend fun update(transform: (StoredServers) -> StoredServers) {
        _loaded.first { it }
        mutex.withLock {
            val next = transform(stored)
            if (next == stored) return@withLock
            // Saved and published together, so a cancelled caller cannot leave them apart.
            withContext(NonCancellable) {
                withContext(ioDispatcher) { store.save(next.withoutTemporarySecrets()) }
                publish(next)
            }
        }
    }

    private fun publish(next: StoredServers) {
        stored = next
        _servers.value = next.sortedProfiles()
        _activeServer.value = next.activeProfile()
    }

    private fun normalize(baseUrl: String): String =
        ConnectLinkParser.normalizeBaseUrl(baseUrl) ?: throw OpenCodeError.Unreachable("Invalid server address")

    /** The password of the server on this device changes with every start: it is never stored. */
    private fun StoredServers.withoutTemporarySecrets() =
        copy(profiles = profiles.map { if (it.isThisDevice) it.copy(secret = "") else it })

    private fun StoredServers.sortedProfiles() = profiles.sortedByDescending { it.addedAt }
    private fun StoredServers.activeProfile() = profiles.firstOrNull { it.id == activeId }

    /** What a route probe sends: the sign-in and the custom headers of the server. */
    private class ServerCredentials(val basic: BasicCredentials, val headers: Map<String, String>)

    private companion object {
        const val ROUTE_PROBE_TIMEOUT_MILLIS = 3_000L
        const val DIRECT_GRACE_MILLIS = 1_000L
        const val MAX_NETWORKS = 8
        const val LEASE_CHANGED = "The server on this device changed meanwhile"
    }
}
