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
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClient
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.random.Random
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * One `/api/event` connection per connected saved server. The active server is connected while
 * the app is visible (or [keepAliveInBackground] is on) and at least one collector of [events]
 * exists; while the app is visible and in use, up to [limit] servers in all stay connected: the
 * active one and the most [recent] others. Swiping back to one of them reuses its live stream.
 *
 * Each connection is on its own: failed, stalled or closed streams reconnect with jittered
 * exponential backoff, cut short when a network becomes available, and a 401 sets
 * [ConnectionState.Unauthorized] (Cloudflare Access refusing the service token
 * [ConnectionState.AccessBlocked]) and stops retrying until the server's address or credentials change
 * (or the stream restarts, for example when the app returns to the foreground or at [reconnect]). A server going
 * offline or changing route never touches the others. Every successful (re)connect of the active
 * server emits [ServerEvent.Connected] on [events] so screens reload, and so does a switch to a
 * server whose stream was already connected.
 *
 * Every event of every server is folded into the shared session state ([projection]) before any
 * screen sees it, whoever collects the stream: a session deleted elsewhere also leaves the stored
 * lists, so it does not come back at the next start. The projection is also told when the stream
 * of a server connects or stops, since what it knows is only kept current in between, and the
 * `durable` position of every payload in the order of the stream, where a jump hints at events that
 * were missed. Only the active server's events reach [events].
 *
 * A return to the foreground starts over on new connections, also when a stream was kept alive in the
 * background: a connection that died while the phone slept gives no sign of it, so whatever used it
 * would wait for its read timeout, one dead connection after another, showing old state meanwhile.
 *
 * An open stream also starts again on a new network.
 *
 * The server's address follows [routes]: checked when its stream starts, after each failure and
 * a few times after the network changes ([networkRecheckMillis]); a new address restarts the
 * stream on it. A connection refreshes the server's known addresses and its version from
 * `/api/info` (at most once per [infoIntervalMillis]): servers may run different versions.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SseEventRepository(
    private val servers: ServerRepository,
    private val clients: OpenCodeClients,
    visibility: AppVisibility,
    private val network: NetworkMonitor,
    private val scope: CoroutineScope,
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
    /** How many saved servers stay connected in the foreground, the active one included. */
    limit: Flow<Int> = flowOf(1),
    /** Saved server ids, the most recently active first: which others stay connected. */
    recent: Flow<List<String>> = flowOf(emptyList()),
    private val infoIntervalMillis: Long = INFO_INTERVAL_MILLIS,
    /** Whether an address is on this device, so it needs no network; tests stand a local mock server for a remote one. */
    private val onDevice: (String) -> Boolean = ServerAddresses::isLoopback,
) : EventRepository {

    /** The connection to one server; replaced as a whole when its address or secret changes. */
    private class Link(val server: ServerProfile) {
        val events = MutableSharedFlow<ServerEvent>(extraBufferCapacity = EVENT_BUFFER)

        @Volatile
        var open = false

        var job: Job? = null
        var infoReadAt: TimeMark? = null
    }

    private val lock = SynchronizedObject()
    private val pool = MutableStateFlow<Map<String, Link>>(emptyMap())

    private val _connection = MutableStateFlow(ConnectionState.Disconnected)
    override val connection: StateFlow<ConnectionState> = _connection.asStateFlow()

    /** The last state of every server that had a connection, connected now or not. */
    private val states = MutableStateFlow<Map<String, ConnectionState>>(emptyMap())

    private val _links = MutableStateFlow<Map<String, ServerLink>>(emptyMap())
    override val links: StateFlow<Map<String, ServerLink>> = _links.asStateFlow()

    override fun connectionFor(serverId: String): Flow<ConnectionState> =
        states.map { it[serverId] ?: ConnectionState.Connecting }.distinctUntilChanged()

    private val keepAlive = MutableStateFlow(false)

    override fun keepAliveInBackground(enabled: Boolean) {
        keepAlive.value = enabled
    }

    /** Whether [events] is collected: the connections are only kept while the app uses them. */
    private val demanded = MutableStateFlow(false)

    override val events: Flow<ServerEvent> = channelFlow {
        demanded.value = true
        try {
            servers.activeServer.map { it?.id }.distinctUntilChanged().collectLatest { id ->
                if (id == null) return@collectLatest
                pool.map { it[id] }.distinctUntilChanged().collectLatest { link ->
                    // A stream that is already open said Connected before this screen listened: it is said again.
                    link?.events?.onSubscription { if (link.open) emit(ServerEvent.Connected) }?.collect { send(it) }
                }
            }
        } finally {
            demanded.value = false
        }
    }.shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis))

    init {
        scope.launch {
            servers.activeServer.map { it?.id }.distinctUntilChanged().collect { id ->
                _connection.value = id?.let { states.value[it] } ?: ConnectionState.Disconnected
            }
        }
        scope.launch {
            var shown: Boolean? = null
            combine(
                combine(servers.servers, servers.activeServer, ::Pair),
                combine(visibility.isVisible, keepAlive, demanded, ::Triple),
                combine(limit, recent, ::Pair),
            ) { (saved, active), (visible, _, used), (max, order) ->
                // Read now: turned on just before the app left, its change may arrive after that one.
                visible to wanted(saved, active, visible, keepAlive.value, used, max, order)
            }.collect { (visible, targets) ->
                val changed = shown != null && shown != visible
                if (changed && visible) stopAll()
                connect(targets)
                if (changed && !visible) clients.dropIdleConnections()
                shown = visible
            }
        }
    }

    private fun wanted(
        saved: List<ServerProfile>,
        active: ServerProfile?,
        visible: Boolean,
        alive: Boolean,
        used: Boolean,
        max: Int,
        recent: List<String>,
    ): List<ServerProfile> {
        if (active == null || !used || !(visible || alive)) return emptyList()
        // In the background only the active server is kept, for the notifications.
        if (!visible || max <= 1) return listOf(active)
        val byId = saved.associateBy { it.id }
        val others = (recent.mapNotNull(byId::get) + saved).distinctBy { it.id }.filter { it.id != active.id }
        return listOf(active) + others.take(max - 1)
    }

    /** Starts the connections to [targets] that are missing or out of date, and stops the others. */
    private fun connect(targets: List<ServerProfile>) = synchronized(lock) {
        val current = pool.value
        val next = HashMap<String, Link>()
        val started = mutableListOf<Link>()
        for (server in targets) {
            val existing = current[server.id]
            next[server.id] = if (existing != null && sameConnection(existing.server, server)) {
                existing
            } else {
                Link(server).also(started::add)
            }
        }
        // Published before the old ones stop, so a stopping link can tell it was replaced.
        pool.value = next
        current.values.filter { next[it.server.id] !== it }.forEach { it.job?.cancel() }
        started.forEach(::start)
    }

    override fun reconnect(serverId: String) = synchronized(lock) {
        val refused = states.value[serverId].let { it == ConnectionState.Unauthorized || it == ConnectionState.AccessBlocked }
        val link = pool.value[serverId]
        if (refused && link != null) {
            val next = Link(link.server)
            pool.value += serverId to next
            link.job?.cancel()
            start(next)
        }
    }

    private fun start(link: Link) {
        link.job = scope.launch { reconnecting(link).collect { link.events.emit(it) } }
    }

    /** Ends every connection and closes the idle ones, so whatever starts next opens its own. */
    private suspend fun stopAll() {
        val stopped = synchronized(lock) { pool.value.values.toList().also { pool.value = emptyMap() } }
        // Ended before the pool is emptied: a connection still in use would stay in it.
        stopped.forEach { it.job?.cancelAndJoin() }
        clients.dropIdleConnections()
    }

    private fun isCurrent(link: Link): Boolean = pool.value[link.server.id] === link

    private fun updateConnection(link: Link, state: ConnectionState, stopped: Boolean = false) {
        val serverId = link.server.id
        // A link that was replaced by a newer one leaves its server to it.
        val replaced = pool.value[serverId]?.let { it !== link } == true
        if (replaced) return
        states.update { it + (serverId to state) }
        _links.update { links ->
            if (stopped) links - serverId else links + (serverId to (links[serverId]?.copy(connection = state) ?: ServerLink(state)))
        }
        if (servers.activeServer.value?.id == serverId) _connection.value = state
        // Without the stream nothing keeps the shared state current: it stays, as provisional.
        if (state != ConnectionState.Connected) projection?.onStream(serverId, connected = false)
    }

    private fun updateVersion(link: Link, version: String) {
        if (!isCurrent(link)) return
        _links.update { links -> links[link.server.id]?.let { links + (link.server.id to it.copy(version = version)) } ?: links }
    }

    private fun reconnecting(link: Link): Flow<ServerEvent> = channelFlow {
        val server = link.server
        if (server.isThisDevice && server.secret.isEmpty()) {
            // The server on this device stopped: nothing answers for it until the companion reports it
            // running again, and its old port may belong to another program by now.
            updateConnection(link, ConnectionState.Unauthorized)
            awaitCancellation()
        }
        // The gate collapses several network changes during one wait into the latest state.
        val serverNetwork = network.toward(server.baseUrl, onDevice)
        val gate = NetworkGate(serverNetwork)
        gate.start(this)
        val newNetwork = Channel<Unit>(Channel.CONFLATED)
        // A switch of address restarts this stream (see sameConnection), so the result is not needed here.
        launch {
            routes.reroute(server.id)
            serverNetwork.connected.drop(1).filter { it }.collectLatest {
                newNetwork.trySend(Unit)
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
        try {
            if (!gate.online) updateConnection(link, ConnectionState.Disconnected)
            while (true) {
                gate.waitToAttempt()
                updateConnection(link, if (attempt == 0) ConnectionState.Connecting else ConnectionState.Reconnecting)
                var opened = false
                // The connections of the previous network may lead nowhere now, without a sign of it.
                if (newNetwork.tryReceive().isSuccess) clients.dropIdleConnections()
                val failure = try {
                    val stream = connectOnce(link, onOpen = {
                        opened = true
                        attempt = 0
                        // Not at every reconnect: a server that keeps dropping the stream must not get a request each time.
                        val last = link.infoReadAt
                        if (last == null || last.elapsedNow().inWholeMilliseconds >= infoIntervalMillis) {
                            link.infoReadAt = TimeSource.Monotonic.markNow()
                            launch { routes.refresh(server.id)?.let { updateVersion(link, it.version) } }
                        }
                    })
                    coroutineScope {
                        val reading = launch { stream.collect { send(it) } }
                        val switching = launch {
                            newNetwork.receive()
                            // Seen again before the next attempt.
                            newNetwork.trySend(Unit)
                            reading.cancel()
                        }
                        reading.join()
                        switching.cancel()
                    }
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e
                }
                link.open = false
                if (failure is OpenCodeError.Unauthorized || failure is OpenCodeError.AccessBlocked) {
                    updateConnection(link, if (failure is OpenCodeError.AccessBlocked) ConnectionState.AccessBlocked else ConnectionState.Unauthorized)
                    awaitCancellation()
                }
                // Any other failure, or the server closing the stream, schedules the next attempt.
                updateConnection(link, ConnectionState.Reconnecting)
                // A stream that opened proves the route works; only a failed connection looks for another.
                if (!opened && gate.online && routes.reroute(server.id)) awaitCancellation()
                gate.waitAfterFailure(backoff.delayMillis(attempt++))
            }
        } finally {
            link.open = false
            gate.stop()
        }
    }.onCompletion { updateConnection(link, ConnectionState.Disconnected, stopped = true) }

    private fun connectOnce(link: Link, onOpen: () -> Unit): Flow<ServerEvent> = flow {
        val server = link.server
        var open = false
        clients.forProfile(server).streamItems(readTimeoutMillis).collect { item ->
            if (!open) {
                open = true
                onOpen()
                // Before anyone is told: a read started because of the connection is then asked after it.
                projection?.onStream(server.id, connected = true)
                updateConnection(link, ConnectionState.Connected)
                observer.onConnected(server.id)
                link.open = true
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

    private fun sameConnection(a: ServerProfile, b: ServerProfile): Boolean =
        a.id == b.id && a.connectsLike(b)

    private companion object {
        val NETWORK_RECHECK_MILLIS = listOf(500L, 2_000L, 5_000L, 10_000L, 30_000L)

        /** How often a connection reads `/api/info` again when its stream reconnects. */
        const val INFO_INTERVAL_MILLIS = 60_000L

        /** Events of the active server waiting for a slow screen; the others have no listener and keep none. */
        const val EVENT_BUFFER = 64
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
