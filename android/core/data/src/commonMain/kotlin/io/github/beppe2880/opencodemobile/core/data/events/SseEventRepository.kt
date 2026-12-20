package io.github.beppe2880.opencodemobile.core.data.events

import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.cache.ListCache
import io.github.beppe2880.opencodemobile.core.data.server.ServerRoutes
import io.github.beppe2880.opencodemobile.core.data.state.SessionProjection
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerAddresses
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClient
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * One shared `/api/event` connection for the active server while the app is visible (or
 * [keepAliveInBackground] is on) and at least one collector exists. Failed, stalled or closed streams reconnect with jittered
 * exponential backoff, cut short when a network becomes available; every successful
 * (re)connect emits [ServerEvent.Connected] so screens reload. A 401 sets
 * [ConnectionState.Unauthorized] and stops retrying until the active server, its address or
 * its secret changes (or the stream restarts, for example when the app returns to the foreground).
 * Every event is folded into the shared session state ([projection]) before any screen sees it,
 * whoever collects the stream: a session deleted elsewhere also leaves the stored lists, so it
 * does not come back at the next start. The projection is also told when the stream of a server
 * connects or stops, since what it knows is only kept current in between, and the `durable`
 * position of every payload in the order of the stream, where a jump hints at events that were missed.
 *
 * The server's address follows [routes]: checked when the stream starts, after each failure and
 * a few times after the network changes ([networkRecheckMillis]); a new address restarts the
 * stream on it. Each connection refreshes
 * the server's known addresses from `/api/info`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SseEventRepository(
    servers: ServerRepository,
    private val clients: OpenCodeClients,
    visibility: AppVisibility,
    private val network: NetworkMonitor,
    scope: CoroutineScope,
    private val backoff: Backoff = Backoff(),
    stopTimeoutMillis: Long = 5_000,
    private val readTimeoutMillis: Long = OpenCodeClient.STREAM_READ_TIMEOUT_MILLIS,
    private val lists: ListCache = ListCache.None,
    private val routes: ServerRoutes = ServerRoutes.None,
    /** When to check the routes after a network change, in milliseconds since the change. */
    private val networkRecheckMillis: List<Long> = NETWORK_RECHECK_MILLIS,
    /** Told of every connection and session event as it arrives, also when no screen handles it. */
    private val observer: SessionEventObserver = SessionEventObserver.None,
    private val projection: SessionProjection? = null,
    /** Whether an address is on this device, so it needs no network; tests stand a local mock server for a remote one. */
    private val onDevice: (String) -> Boolean = ServerAddresses::isLoopback,
) : EventRepository {

    private val _connection = MutableStateFlow(ConnectionState.Disconnected)
    override val connection: StateFlow<ConnectionState> = _connection.asStateFlow()

    private val streamConnection = MutableStateFlow<Pair<String, ConnectionState>?>(null)

    override fun connectionFor(serverId: String): Flow<ConnectionState> =
        streamConnection.map { current ->
            current?.takeIf { it.first == serverId }?.second ?: ConnectionState.Connecting
        }.distinctUntilChanged()

    private fun updateConnection(serverId: String, state: ConnectionState) {
        streamConnection.value = serverId to state
        _connection.value = state
        // Without the stream nothing keeps the shared state current: it stays, as provisional.
        if (state != ConnectionState.Connected) projection?.onStream(serverId, connected = false)
    }

    private val keepAlive = MutableStateFlow(false)

    override fun keepAliveInBackground(enabled: Boolean) {
        keepAlive.value = enabled
    }

    override val events: Flow<ServerEvent> =
        combine(servers.activeServer, visibility.isVisible, keepAlive) { server, visible, alive ->
            server?.takeIf { visible || alive }
        }
            .distinctUntilChanged(::sameConnection)
            .flatMapLatest { server -> if (server == null) emptyFlow() else reconnecting(server) }
            .shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis))

    private fun reconnecting(server: ServerProfile): Flow<ServerEvent> = channelFlow {
        if (server.isThisDevice && server.secret.isEmpty()) {
            // The server on this device stopped: nothing answers for it until the companion reports it
            // running again, and its old port may belong to another program by now.
            updateConnection(server.id, ConnectionState.Unauthorized)
            awaitCancellation()
        }
        // The gate collapses several network changes during one wait into the latest state.
        val serverNetwork = network.toward(server.baseUrl, onDevice)
        val gate = NetworkGate(serverNetwork)
        gate.start(this)
        // A switch of address restarts this stream (see sameConnection), so the result is not needed here.
        launch {
            routes.reroute(server.id)
            serverNetwork.connected.drop(1).filter { it }.collectLatest {
                // A network can report before its routes work (Wi-Fi just joined): check a few
                // times while it settles. A switch restarts this stream, which ends the checks.
                var waited = 0L
                for (at in networkRecheckMillis) {
                    delay(at - waited)
                    waited = at
                    routes.reroute(server.id)
                }
            }
        }
        var attempt = 0
        var refreshed = false
        try {
            if (!gate.online) updateConnection(server.id, ConnectionState.Disconnected)
            while (true) {
                gate.waitToAttempt()
                updateConnection(server.id, if (attempt == 0) ConnectionState.Connecting else ConnectionState.Reconnecting)
                var opened = false
                val failure = try {
                    connectOnce(server, onOpen = {
                        opened = true
                        attempt = 0
                        // Once per stream: a server that keeps dropping it must not get a request each time.
                        if (!refreshed) {
                            refreshed = true
                            launch { routes.refresh(server.id) }
                        }
                    }).collect { send(it) }
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e
                }
                if (failure is OpenCodeError.Unauthorized) {
                    updateConnection(server.id, ConnectionState.Unauthorized)
                    awaitCancellation()
                }
                // Any other failure, or the server closing the stream, schedules the next attempt.
                updateConnection(server.id, ConnectionState.Reconnecting)
                // A stream that opened proves the route works; only a failed connection looks for another.
                if (!opened && gate.online && routes.reroute(server.id)) awaitCancellation()
                gate.waitAfterFailure(backoff.delayMillis(attempt++))
            }
        } finally {
            gate.stop()
        }
    }.onCompletion { updateConnection(server.id, ConnectionState.Disconnected) }

    private fun connectOnce(server: ServerProfile, onOpen: () -> Unit): Flow<ServerEvent> = flow {
        var open = false
        clients.forProfile(server).streamItems(readTimeoutMillis).collect { item ->
            if (!open) {
                open = true
                onOpen()
                // Before anyone is told: a read started because of the connection is then asked after it.
                projection?.onStream(server.id, connected = true)
                updateConnection(server.id, ConnectionState.Connected)
                observer.onConnected(server.id)
                emit(ServerEvent.Connected)
            }
            // In the order of the stream, after the connection started its sequences over: a position is
            // compared with those of this connection only. Also of events this client does not know.
            item.position?.let { projection?.onSequence(server.id, it.aggregateId, it.seq) }
            val mapped = item.event?.toDomain()?.takeUnless { it == ServerEvent.Connected } ?: return@collect
            if (projection != null) {
                projection.onEvent(server.id, mapped)
            } else if (mapped is ServerEvent.SessionChanged && mapped.deleted) {
                lists.removeSession(server.id, mapped.sessionId)
            }
            if (mapped is ServerEvent.SessionScoped) observer.onSessionEvent(server.id, mapped)
            emit(mapped)
        }
    }

    private fun sameConnection(a: ServerProfile?, b: ServerProfile?): Boolean =
        a?.id == b?.id && a?.baseUrl == b?.baseUrl && a?.secret == b?.secret

    private companion object {
        val NETWORK_RECHECK_MILLIS = listOf(500L, 2_000L, 5_000L, 10_000L, 30_000L)
    }
}

/**
 * Exponential reconnect delay: [initialMillis] doubled per failed attempt, capped at [maxMillis],
 * with "equal jitter" (a random value between half and all of it) so clients do not retry in step.
 */
internal class Backoff(
    private val initialMillis: Long = 500,
    private val maxMillis: Long = 10_000,
    private val random: Random = Random.Default,
) {
    fun delayMillis(attempt: Int): Long {
        val base = (initialMillis shl attempt.coerceAtMost(MAX_SHIFT)).coerceAtMost(maxMillis)
        val half = base / 2
        return half + random.nextLong(base - half + 1)
    }

    private companion object {
        const val MAX_SHIFT = 16
    }
}
