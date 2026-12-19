package io.github.beppe2880.opencodemobile.core.data.session

import io.github.beppe2880.opencodemobile.api.apis.SessionApi
import io.github.beppe2880.opencodemobile.api.models.LocationPublicRef
import io.github.beppe2880.opencodemobile.api.models.SessionCreateRequest
import io.github.beppe2880.opencodemobile.api.models.SessionForkRequest
import io.github.beppe2880.opencodemobile.api.models.SessionInboxDelivery
import io.github.beppe2880.opencodemobile.api.models.SessionMoveRequest
import io.github.beppe2880.opencodemobile.api.models.SessionUpdateRequest
import io.github.beppe2880.opencodemobile.api.models.SessionViewRequest
import io.github.beppe2880.opencodemobile.core.data.ConcurrentMap
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.ServerCall
import io.github.beppe2880.opencodemobile.core.data.cache.ListCache
import io.github.beppe2880.opencodemobile.core.data.cache.ListPage
import io.github.beppe2880.opencodemobile.core.data.cache.SessionListCodec
import io.github.beppe2880.opencodemobile.core.data.cache.SessionStore
import io.github.beppe2880.opencodemobile.core.data.connectionChanged
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.data.state.FlightKey
import io.github.beppe2880.opencodemobile.core.data.state.ReadKey
import io.github.beppe2880.opencodemobile.core.data.state.ReadTicket
import io.github.beppe2880.opencodemobile.core.data.state.SessionProjection
import io.github.beppe2880.opencodemobile.core.data.state.SessionWriter
import io.github.beppe2880.opencodemobile.core.data.state.SingleFlight
import io.github.beppe2880.opencodemobile.core.data.state.SingleFlight.Companion.runOrDirect
import io.github.beppe2880.opencodemobile.core.domain.AppVersion
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import io.github.beppe2880.opencodemobile.core.domain.SessionExportProgress
import io.github.beppe2880.opencodemobile.core.domain.SessionExportStage
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.UsageStats
import io.github.beppe2880.opencodemobile.core.network.MessageCodec
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import io.github.beppe2880.opencodemobile.core.network.mapping.toApi
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import io.github.beppe2880.opencodemobile.core.network.receivedCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlin.concurrent.Volatile
import kotlin.time.TimeSource

/**
 * Sessions from the active server. The unsearched lists are also kept per server on the device
 * (through [writer]) and the projects in [lists].
 *
 * Every session read or changed here goes through the shared [projection]: an answer is committed
 * with the ticket taken before its request and returned as reconciled, so what an event or a
 * write changed meanwhile is never undone, and a session deleted meanwhile is not listed again.
 * Equivalent reads made at the same time ([active], [get]) share one request ([flights]).
 */
internal class RemoteSessionRepository(
    private val clients: OpenCodeClients,
    private val lists: ListCache = ListCache.None,
    private val observer: SessionEventObserver = SessionEventObserver.None,
    private val store: SessionStore = SessionStore.None,
    private val projection: SessionProjection = SessionProjection(),
    private val flights: SingleFlight? = null,
    /** Serializes the store's writes with those of the shared state; null writes to [store] directly. */
    private val writer: SessionWriter? = null,
) : SessionRepository {

    /** Archiving, with the archived list, exists since OpenCode 2.1.0. */
    private val archiveSince = requireNotNull(AppVersion.parse("2.1.0"))

    /** The temp folder each server reported, "" when it reported none; it does not change while the server runs. */
    private val temporaryDirectories = ConcurrentMap<String, String>()

    override fun cached(sessionId: String): Session? =
        clients.activeIdOrNull()?.let { projection.session(it, sessionId) }

    @Volatile
    private var browseOrder: List<String> = emptyList()

    override fun browseOrder(): List<String> = browseOrder

    override fun setBrowseOrder(sessionIds: List<String>) {
        browseOrder = sessionIds
    }

    /** Stores a list read through [call]; nothing when the server was removed or re-paired since. */
    private suspend fun storeList(call: ServerCall, directory: String?, sessions: List<Session>, page: ListPage) =
        storeList(call.serverId, directory, sessions, page) { clients.isCurrent(call) }

    private suspend fun storeList(serverId: String, directory: String?, sessions: List<Session>, page: ListPage, current: () -> Boolean) {
        val key = SessionStore.key(directory)
        if (writer != null) {
            writer.writeList(serverId, key, sessions, page, current)
        } else if (current()) {
            store.writeList(serverId, key, sessions, page)
        }
    }

    /**
     * Commits what [read] returns for a request made through [call]. An answer for a server that
     * was removed, or whose address or secret changed while it was on its way, is neither kept
     * nor returned: it fails like the dropped connection it came through.
     */
    private inline fun <T> committed(call: ServerCall, ticket: ReadTicket, read: () -> T): T {
        val result = read()
        if (!clients.isCurrent(call) || !projection.accepts(ticket)) throw connectionChanged()
        return result
    }

    private fun begin(call: ServerCall): ReadTicket = projection.begin(call.serverId, call.generation)

    private fun archivedParam(archived: Boolean?) =
        archived?.let { if (it) SessionApi.ArchivedSessionList.TRUE else SessionApi.ArchivedSessionList.FALSE }

    override suspend fun list(search: String?, directory: String?, limit: Int, archived: Boolean?): Result<List<Session>> = resultOf {
        // Resolved once, so a server switch during the request never files the list under the new server.
        val call = clients.activeCall()
        val api = call.client.sessions
        val query = search?.trim()?.takeIf { it.isNotEmpty() }
        val ticket = begin(call)
        val page = awaitBody {
            api.sessionList(
                limit = limit.toString(),
                order = SessionApi.OrderSessionList.DESC,
                search = query,
                parentID = ROOT_SESSIONS,
                archived = archivedParam(archived),
                directory = directory,
            )
        }
        val read = page.data.map { it.toDomain() }
        val sessions = committed(call, ticket) { projection.sessionsRead(ticket, read) }
        observer.onSessionsRead(call.serverId, sessions)
        if (query == null && archived != true) {
            // What the page says of the list is read from its rows as the server sent them.
            storeList(call, directory, sessions, ListPage.of(read, limit, received = page.data.receivedCount, hasMore = page.cursor.next != null))
        }
        sessions
    }

    override suspend fun listUntil(
        search: String?,
        directory: String?,
        limit: Int,
        archived: Boolean?,
        notBefore: Long,
    ): Result<List<Session>> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        val query = search?.trim()?.takeIf { it.isNotEmpty() }
        val pageSize = minOf(limit, PAGE_SIZE)
        val ticket = begin(call)
        val seen = HashSet<String>()
        val sessions = mutableListOf<Session>()
        var cursor: String? = null
        var pages = 0
        var undecoded = 0
        var lastReceived: Int
        do {
            val page = awaitBody {
                api.sessionList(
                    limit = pageSize.toString(),
                    order = SessionApi.OrderSessionList.DESC,
                    search = query,
                    parentID = ROOT_SESSIONS,
                    archived = archivedParam(archived),
                    directory = directory,
                    cursor = cursor,
                )
            }
            val batch = page.data.map { it.toDomain() }
            // A server without cursor support repeats the first page; the ids show when to stop.
            val added = batch.filter { seen.add(it.id) }
            sessions += added
            lastReceived = page.data.receivedCount
            undecoded += lastReceived - batch.size
            cursor = page.cursor.next
            pages++
        } while (
            added.isNotEmpty() && cursor != null && sessions.size < limit && pages < MAX_PAGES &&
            batch.lastOrNull()?.updatedAt?.let { it >= notBefore } == true
        )
        val read = sessions.take(limit)
        val result = committed(call, ticket) { projection.sessionsRead(ticket, read) }
        observer.onSessionsRead(call.serverId, result)
        if (query == null && archived != true) {
            // All of the list only when the server ended it: a last page short of its size and no cursor to more.
            val ended = cursor == null && lastReceived < pageSize && read.size == sessions.size
            val described = ListPage.of(read, limit = maxOf(pageSize, read.size), received = read.size + undecoded, hasMore = !ended)
            storeList(call, directory, result, described.copy(complete = ended && !described.lossy))
        }
        result
    }

    /**
     * Stored rows, each as memory knows it now: memory is never older than the device. A session
     * that moved to another folder or was archived since is no row of this list any more.
     */
    override suspend fun cachedList(serverId: String, directory: String?): List<Session>? {
        val key = SessionStore.key(directory)
        val stored = store.readList(serverId, key) ?: return null
        return projection.restored(serverId, stored).filter { it.archivedAt == null && SessionStore.holds(key, it.directory) }
    }

    /** The rows are stored as memory knows each session when they are written, without those deleted meanwhile. */
    override suspend fun cacheList(serverId: String, directory: String?, sessions: List<Session>) {
        if (!clients.isSaved(serverId)) return
        val key = SessionStore.key(directory)
        val rows = projection.restored(serverId, sessions).filter { SessionStore.holds(key, it.directory) }
        storeList(serverId, directory, rows, ListPage.Rows) { clients.isSaved(serverId) }
    }

    override suspend fun cachedProjects(serverId: String): List<Project>? {
        val raw = lists.read(serverId, ListCache.PROJECTS_KEY) ?: return null
        return withContext(Dispatchers.Default) { SessionListCodec.decodeProjects(raw) }
    }

    override suspend fun active(): Result<Set<String>> = active(clients::activeCall)

    /** The running sessions of saved server [serverId], whichever server is active when the answer arrives. */
    suspend fun activeOn(serverId: String): Result<Set<String>> = active { clients.callTo(serverId) }

    private suspend fun active(to: () -> ServerCall): Result<Set<String>> {
        val call = resultOf { to() }.getOrElse { return Result.failure(it) }
        return flights.runOrDirect(FlightKey(call, ReadKey.Active), projection.version(call.serverId, ReadKey.Active)) {
            resultOf {
                val api = call.client.sessions
                val ticket = begin(call)
                val ids = awaitBody { api.sessionActive() }.data.keys
                committed(call, ticket) { projection.activeRead(ticket, ids) }
            }
        }
    }

    override suspend fun get(sessionId: String): Result<Session> {
        val call = resultOf { clients.activeCall() }.getOrElse { return Result.failure(it) }
        val key = ReadKey.Session(sessionId)
        return flights.runOrDirect(FlightKey(call, key), projection.version(call.serverId, key)) {
            resultOf {
                val api = call.client.sessions
                val ticket = begin(call)
                val read = try {
                    awaitBody { api.sessionGet(sessionId) }.data.toDomain()
                } catch (e: OpenCodeError.NotFound) {
                    committed(call, ticket) { projection.sessionGone(ticket, sessionId) }
                    throw e
                }
                // Deleted while the answer was on its way: it is as gone as the server will say next.
                committed(call, ticket) { projection.sessionRead(ticket, read) } ?: throw OpenCodeError.NotFound("Session was deleted")
            }
        }
    }

    override suspend fun create(directory: String, agent: String?, model: ModelRef?): Result<Session> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        val request = SessionCreateRequest(location = LocationPublicRef(directory), agent = agent, model = model?.toApi())
        val ticket = begin(call)
        val created = awaitBody { api.sessionCreate(request) }.data.toDomain()
        committed(call, ticket) { projection.sessionRead(ticket, created) } ?: created
    }

    override suspend fun move(serverId: String, sessionId: String, directory: String): Result<Unit> = resultOf {
        val api = clients.forServer(serverId).sessions
        awaitSuccess { api.sessionMove(sessionId, SessionMoveRequest(directory, SessionInboxDelivery.QUEUE)) }
    }

    override suspend fun rename(sessionId: String, title: String): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        awaitSuccess { api.sessionUpdate(sessionId, SessionUpdateRequest(title = title)) }
        if (clients.isCurrent(call)) projection.renamed(call.serverId, sessionId, title)
    }

    override suspend fun delete(sessionId: String): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        awaitSuccess { api.sessionRemove(sessionId) }
        // Also takes it out of every stored list, before anything else waiting to be stored.
        if (clients.isCurrent(call)) projection.removed(call.serverId, sessionId)
    }

    override suspend fun setArchived(sessionId: String, archived: Boolean): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        awaitSuccess { api.sessionUpdate(sessionId, SessionUpdateRequest(archived = archived)) }
        // Stored lists leave archived sessions out when they are read.
        if (clients.isCurrent(call)) projection.archived(call.serverId, sessionId, archived)
    }

    override suspend fun archiveSupported(): Boolean = serverInfo()
        .map { info -> AppVersion.parse(info.version)?.let { it >= archiveSince } ?: true }
        .getOrDefault(true)

    override suspend fun temporaryDirectory(): String? {
        val serverId = clients.activeIdOrNull() ?: return null
        temporaryDirectories[serverId]?.let { return it.ifEmpty { null } }
        return serverInfo().getOrNull()?.tmp
    }

    /** Reads `/api/info` of the active server and remembers its temp folder ("" when not reported). */
    private suspend fun serverInfo(): Result<ServerInfo> = resultOf {
        val profile = clients.activeProfile()
        awaitBody { clients.forProfile(profile).server.serverInfo() }.toDomain()
            .also { temporaryDirectories[profile.id] = it.tmp.orEmpty() }
    }

    override suspend fun markViewed(sessionId: String, idleAt: Long): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        // The server ignores an idle it no longer has and never moves `viewed` backwards.
        awaitSuccess { api.sessionView(sessionId, SessionViewRequest(idle = idleAt.toDouble())) }
        if (clients.isCurrent(call)) projection.viewed(call.serverId, sessionId, idleAt)
    }

    override suspend fun fork(sessionId: String, beforeMessageId: String?): Result<Session> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        val ticket = begin(call)
        val fork = awaitBody { api.sessionFork(sessionId, SessionForkRequest(before = beforeMessageId)) }.data.toDomain()
        committed(call, ticket) { projection.sessionRead(ticket, fork) } ?: fork
    }

    override suspend fun projects(): Result<List<Project>> = resultOf {
        val profile = clients.activeProfile()
        val api = clients.forProfile(profile).projects
        awaitBody { api.projectList() }.map { it.toDomain() }.sortedByDescending { it.updatedAt }
            .also { lists.write(profile.id, ListCache.PROJECTS_KEY, SessionListCodec.encodeProjects(it)) }
    }

    override suspend fun export(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit): Result<List<Message>> = resultOf {
        val document = downloadNativeExport(sessionId, onProgress)
        val messages = document["messages"] as JsonArray
        val result = mutableListOf<Message>()
        var lastUpdate = TimeSource.Monotonic.markNow()
        onProgress(SessionExportProgress(SessionExportStage.PreparingMessages, 0, messages.size.toLong()))
        messages.forEachIndexed { index, element ->
            MessageCodec.decode(element)?.toDomain()?.let(result::add)
            if (index == messages.lastIndex || lastUpdate.elapsedNow().inWholeMilliseconds >= 50) {
                onProgress(SessionExportProgress(SessionExportStage.PreparingMessages, index + 1L, messages.size.toLong()))
                lastUpdate = TimeSource.Monotonic.markNow()
            }
        }
        result
    }

    override suspend fun exportJson(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit): Result<String> = resultOf {
        val document = downloadNativeExport(sessionId, onProgress)
        onProgress(SessionExportProgress(SessionExportStage.Preparing))
        document.toString()
    }

    private suspend fun downloadNativeExport(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit): JsonObject {
        onProgress(SessionExportProgress(SessionExportStage.WaitingForServer))
        // Decode only the envelope so native metadata and future message kinds survive.
        val body = clients.active().downloadSessionExport(
            sessionId,
            onDownload = { received, total -> onProgress(SessionExportProgress(SessionExportStage.Downloading, received, total)) },
            onDownloaded = { onProgress(SessionExportProgress(SessionExportStage.Decoding)) },
        )
        val data = body["data"] as? JsonObject
        if (data == null || data["info"] !is JsonObject || data["messages"] !is JsonArray) {
            throw OpenCodeError.Server(status = 0, tag = null, message = "Invalid session export document")
        }
        return data
    }

    override suspend fun usage(from: Long, to: Long, timeZone: String): Result<UsageStats> = resultOf {
        val api = clients.active().sessions
        awaitBody {
            api.experimentalSessionStats(
                from = from.toString(),
                to = to.toString(),
                timezone = timeZone,
                tools = SessionApi.ToolsExperimentalSessionStats.NONE,
            )
        }.data.toDomain()
    }

    private companion object {
        /** `parentID=null` asks the server for root sessions only. */
        const val ROOT_SESSIONS = "null"

        /** Sessions read per page while filling a date range. */
        const val PAGE_SIZE = 200

        /** A server that ignores the cursor would repeat a page; the id check stops first. */
        const val MAX_PAGES = 10
    }
}
