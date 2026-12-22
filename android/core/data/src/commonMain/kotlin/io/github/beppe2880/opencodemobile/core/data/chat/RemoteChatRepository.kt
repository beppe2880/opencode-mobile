package io.github.beppe2880.opencodemobile.core.data.chat

import io.github.beppe2880.opencodemobile.api.apis.SessionApi
import io.github.beppe2880.opencodemobile.api.models.FormReply
import io.github.beppe2880.opencodemobile.api.models.PermissionReply
import io.github.beppe2880.opencodemobile.api.models.SessionCommandRequest
import io.github.beppe2880.opencodemobile.api.models.SessionCompactRequest
import io.github.beppe2880.opencodemobile.api.models.SessionGenerateRequest
import io.github.beppe2880.opencodemobile.api.models.SessionInboxDelivery
import io.github.beppe2880.opencodemobile.api.models.SessionInboxUpdateRequest
import io.github.beppe2880.opencodemobile.api.models.SessionMessageInfo
import io.github.beppe2880.opencodemobile.api.models.SessionPermissionReplyRequest
import io.github.beppe2880.opencodemobile.api.models.SessionPromptRequest
import io.github.beppe2880.opencodemobile.api.models.SessionRevertStageRequest
import io.github.beppe2880.opencodemobile.api.models.SessionShellRequest
import io.github.beppe2880.opencodemobile.api.models.SessionSwitchAgentRequest
import io.github.beppe2880.opencodemobile.api.models.SessionSwitchModelRequest
import io.github.beppe2880.opencodemobile.core.data.ConcurrentMap
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.ServerCall
import io.github.beppe2880.opencodemobile.core.data.cache.CachedEntry
import io.github.beppe2880.opencodemobile.core.data.cache.CachedTranscript
import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.MessageCache
import io.github.beppe2880.opencodemobile.core.data.connectionChanged
import io.github.beppe2880.opencodemobile.core.data.files.fileLocation
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.data.state.FlightKey
import io.github.beppe2880.opencodemobile.core.data.state.ReadKey
import io.github.beppe2880.opencodemobile.core.data.state.ReadTicket
import io.github.beppe2880.opencodemobile.core.data.state.SessionProjection
import io.github.beppe2880.opencodemobile.core.data.state.SingleFlight
import io.github.beppe2880.opencodemobile.core.data.state.SingleFlight.Companion.runOrDirect
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.FormAnswer
import io.github.beppe2880.opencodemobile.core.domain.HistoryPage
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.PromptPage
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.domain.PromptSummary
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import io.github.beppe2880.opencodemobile.core.domain.RunningCommand
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.ShellOutput
import io.github.beppe2880.opencodemobile.core.network.MessageCodec
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClient
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import io.github.beppe2880.opencodemobile.core.network.isTimeout
import io.github.beppe2880.opencodemobile.core.network.mapping.agentsToApi
import io.github.beppe2880.opencodemobile.core.network.mapping.skillsToApi
import io.github.beppe2880.opencodemobile.core.network.mapping.toApi
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import io.github.beppe2880.opencodemobile.core.network.mapping.toJson
import io.github.beppe2880.opencodemobile.core.network.mapping.toQueuedPrompt
import io.github.beppe2880.opencodemobile.core.network.receivedCount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.io.encoding.Base64

/**
 * Chat operations on the active server. Transcripts are mirrored in [cache]; [maxMessages]
 * bounds how much history one session keeps. Message pages are streamed, their inline images
 * moved to [media] while they are read; cached messages refer to those files.
 *
 * The transcript of the chat on screen also stays decoded in [open], so its syncs decode the
 * messages they fetch and not the stored ones again.
 */
internal class RemoteChatRepository(
    private val clients: OpenCodeClients,
    private val cache: MessageCache,
    private val media: FileMediaCache,
    private val maxMessages: Int = 1_000,
    private val open: OpenTranscript = OpenTranscript(),
    /** The shared session state: pending requests, forms and commands read or changed here reach every screen. */
    private val projection: SessionProjection = SessionProjection(),
    private val flights: SingleFlight? = null,
) : ChatRepository {

    /**
     * Runs a read of the shared state once for callers asking together, pinned to the server and
     * connection [to] names. An answer for a server removed or re-paired meanwhile is neither
     * kept nor returned.
     */
    private suspend fun <T> shared(key: ReadKey, to: () -> ServerCall = clients::activeCall, read: suspend (OpenCodeClient, ReadTicket) -> T): Result<T> {
        val call = resultOf { to() }.getOrElse { return Result.failure(it) }
        return flights.runOrDirect(FlightKey(call, key), projection.version(call.serverId, key)) {
            resultOf {
                val ticket = projection.begin(call.serverId, call.generation)
                val result = read(call.client, ticket)
                if (!clients.isCurrent(call) || !projection.accepts(ticket)) throw connectionChanged()
                result
            }
        }
    }

    /** [permissions], [forms] and [runningShells] of saved server [serverId], whichever server is active. */
    suspend fun permissionsOn(serverId: String, sessionId: String) = readPermissions(sessionId) { clients.callTo(serverId) }
    suspend fun formsOn(serverId: String, sessionId: String) = readForms(sessionId) { clients.callTo(serverId) }
    suspend fun runningShellsOn(serverId: String, directory: String) = readShells(directory) { clients.callTo(serverId) }

    override suspend fun generate(sessionId: String, prompt: String, serverId: String?): Result<String> = resultOf {
        val api = (serverId?.let(clients::forServer) ?: clients.active()).sessions
        awaitBody { api.sessionGenerate(sessionId, SessionGenerateRequest(prompt = prompt)) }.data.text.orEmpty()
    }

    /**
     * Per server and session, where [olderMessages] continues once the cache is full. It is
     * relative to what that call returned, so it is reset by [cachedMessages], which a chat
     * calls when it starts showing a transcript again.
     */
    private val beyondCache = ConcurrentMap<Pair<String, String>, Beyond>()

    override suspend fun cachedPreview(serverId: String, sessionId: String, updatedAt: Long, limit: Int): List<Message> = resultOf {
        if (limit <= 0 || serverId != clients.activeProfile().id) return@resultOf emptyList<Message>()
        if (open.get(serverId, sessionId, cache.revision(serverId, sessionId)) != null) return@resultOf emptyList()
        withContext(Dispatchers.Default) {
            val entries = cache.preview(serverId, sessionId, updatedAt, limit)
            if (entries.sumOf { it.json.length.toLong() } > 128 * 1024) return@withContext emptyList()
            val tail = entries.decodeOrNull() ?: return@withContext emptyList()
            if (tail.any { !it.settled }) return@withContext emptyList()
            // A partial turn would give a misleading footer. Start at a turn boundary.
            val start = tail.indexOfFirst { it.idle }
            val complete = when {
                tail.firstOrNull()?.message is Message.User -> tail
                start >= 0 -> tail.drop(start + 1)
                else -> tail.dropWhile { it.message !is Message.User }
            }
            complete.toTranscript()
        }
    }.getOrDefault(emptyList())

    override suspend fun cachedMessages(sessionId: String): List<Message> = try {
        withContext(Dispatchers.Default) {
            val serverId = clients.activeProfile().id
            beyondCache.remove(serverId to sessionId)
            // A chat calls this when it starts showing its transcript: that one is kept decoded.
            open.activeServer(serverId)
            open.open(serverId, sessionId)
            syncOf(serverId, sessionId).transcript(serverId, sessionId).first.entries.orEmpty().toTranscript()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyList()
    }

    /**
     * Brings the newest part of the cached transcript up to date and returns the cached
     * transcript. Entries up to the newest settled one (all older than any running step) no
     * longer change, so only newer messages are fetched, newest first, until a settled entry
     * shows up: the newest one, or an older one when a revert removed those after it. Without
     * a usable cache, or when no settled entry is found within [maxMessages], the cache
     * restarts from the newest page and [olderMessages] fills in the history.
     *
     * An unchanged, idle session returns the cached transcript without reading any message:
     * the stored `time.updated` matches the session's, the newest entry is final and no step
     * runs. `time.updated` does not move while a step streams, so a running session, or one
     * whose last entry is still being written, has to be fetched.
     */
    override suspend fun messages(
        sessionId: String,
        updatedAt: Long?,
        running: Boolean?,
    ): Result<List<Message>> = resultOf {
        val serverId = clients.activeProfile().id
        open.activeServer(serverId)
        val sync = syncOf(serverId, sessionId)
        val transcript = sync.newer.withLock {
            val (stored, version) = sync.transcript(serverId, sessionId)
            val cached = stored.entries
            // Read before fetching: a change that lands during the fetch then leaves a newer
            // value on the server, and the next open fetches again instead of missing it.
            val known = updatedAt ?: sessionUpdatedAt(sessionId)?.toLong()
            if (unchanged(cached, stored.updatedAt, known, running)) return@withLock cached!!
            val settled = cached.orEmpty().takeWhile { it.settled }
            val fetched = fetchNewer(sessionId, settled.mapTo(HashSet()) { it.id })
            val newer = fetched.newestFirst.asReversed()
            val added = newer.map { it.toEntry() }
            open.counted(mapped = added.size)
            val max = maxOf(maxMessages, newer.size)
            sync.store.withLock store@{
                // Older pages stored while the newer messages were read stay, with their cursor.
                val current = if (sync.holds(serverId, sessionId, stored.revision, version)) stored else current(serverId, sessionId)
                val entries = if (current === stored) settled else current.entries.orEmpty()
                val anchor = fetched.anchor?.let { anchor -> entries.indexOfFirst { it.id == anchor } }
                // The stored transcript was dropped meanwhile (a failed write): the next sync starts over.
                if (anchor == -1) {
                    open.forget(serverId, sessionId)
                    return@store added.takeLast(max)
                }
                val kept = anchor?.let { entries.take(it + 1) }.orEmpty()
                val olderCursor = if (fetched.anchor != null) current.olderCursor else fetched.olderCursor
                val revision = cache.write(serverId, sessionId, kept.lastOrNull()?.id, newer.toEntries(), olderCursor, max, known?.toDouble())
                sync.writes++
                val all = kept + added
                // What the store holds now, as it trims: the next sync starts from this without reading it.
                all.takeLast(max).also { result ->
                    open.keep(DecodedTranscript(serverId, sessionId, revision, result, olderCursor.takeIf { all.size <= max }, known?.toDouble()))
                }
            }
        }
        media.settle()
        transcript.toTranscript()
    }

    /**
     * A bounded [messages] for a chat that is not open: the stored transcript follows the same
     * rules, but nothing of it is returned. A chat never read gets its newest messages only. One
     * with more new messages than [READ_AHEAD_PAGE] and a page after it, or a stored transcript
     * too heavy to decode for a guess, is left to the chat itself.
     */
    override suspend fun readAhead(sessionId: String, updatedAt: Long): Result<Unit> = resultOf {
        val serverId = clients.activeProfile().id
        val sync = syncOf(serverId, sessionId)
        sync.newer.withLock newer@{
            // The usual case first, without reading the transcript: nothing changed.
            val last = cache.preview(serverId, sessionId, updatedAt, 1).lastOrNull()
            if (last != null && MessageCodec.decode(last.json)?.let(MessageCodec::isIdle) == true) return@newer
            if (cache.weight(serverId, sessionId) > READ_AHEAD_MAX_WEIGHT) return@newer
            val (stored, version) = sync.transcript(serverId, sessionId)
            val settled = stored.entries.orEmpty().takeWhile { it.settled }
            val fetched = fetchNewer(sessionId, settled.mapTo(HashSet()) { it.id }, READ_AHEAD_PAGE, maxMessages = READ_AHEAD_PAGE + 1)
            // Too far behind to join what is stored: the chat pages through it when it opens.
            if (fetched.anchor == null && settled.isNotEmpty()) return@newer
            sync.store.withLock store@{
                // Older pages stored meanwhile stay, with their cursor, as in [messages].
                val current = if (sync.holds(serverId, sessionId, stored.revision, version)) stored else current(serverId, sessionId)
                val entries = current.entries.orEmpty()
                val anchor = fetched.anchor?.let { anchor -> entries.indexOfFirst { it.id == anchor } }
                if (anchor == -1) return@store
                val olderCursor = if (fetched.anchor != null) current.olderCursor else fetched.olderCursor
                val newer = fetched.newestFirst.asReversed()
                val revision = cache.write(serverId, sessionId, fetched.anchor, newer.toEntries(), olderCursor, maxMessages, updatedAt.toDouble())
                sync.writes++
                // Of use to the chat opened last only: that one opens again without decoding everything.
                val all = anchor?.let { entries.take(it + 1) }.orEmpty() + newer.map { it.toEntry() }
                val kept = all.takeLast(maxMessages)
                open.keep(DecodedTranscript(serverId, sessionId, revision, kept, olderCursor.takeIf { all.size <= maxMessages }, updatedAt.toDouble()))
            }
        }
        media.settle()
    }

    /**
     * How the requests of one session share its stored transcript: [newer] serializes the syncs
     * of the newest messages (and prefetches), [older] the older pages, and [store] guards each
     * read and write of the cache. Only [store] is held around the cache, never across a request,
     * so the user can page back while a long sync catches up. [writes] counts the changes: an
     * operation that read the cache before its request reads it again when it changed meanwhile.
     */
    private class SessionSync {
        val newer = Mutex()
        val older = Mutex()
        val store = Mutex()
        var writes = 0
    }

    private val syncs = ConcurrentMap<Pair<String, String>, SessionSync>()

    private fun syncOf(serverId: String, sessionId: String) = syncs.getOrPut(serverId to sessionId) { SessionSync() }

    /**
     * The stored transcript, decoded, and the [SessionSync.writes] it reflects. The one kept in
     * [open] is used when it is still what is stored; otherwise the session is read, and decoded
     * outside the lock, which only guards the store.
     */
    private suspend fun SessionSync.transcript(serverId: String, sessionId: String): Pair<DecodedTranscript, Int> {
        val (stored, version) = store.withLock {
            open.get(serverId, sessionId, cache.revision(serverId, sessionId))?.let { return it to writes }
            read(serverId, sessionId) to writes
        }
        return decode(serverId, sessionId, stored) to version
    }

    /** As [transcript], for a caller that already holds [SessionSync.store]. */
    private suspend fun current(serverId: String, sessionId: String): DecodedTranscript =
        open.get(serverId, sessionId, cache.revision(serverId, sessionId)) ?: decode(serverId, sessionId, read(serverId, sessionId))

    /**
     * What paging needs of the stored transcript and the [SessionSync.writes] it reflects: the
     * ids and the cursor, without decoding any entry.
     */
    private suspend fun SessionSync.index(serverId: String, sessionId: String): Pair<StoredIndex, Int> =
        store.withLock { currentIndex(serverId, sessionId) to writes }

    /** As [index], for a caller that already holds [SessionSync.store]. */
    private suspend fun currentIndex(serverId: String, sessionId: String): StoredIndex {
        val kept = open.get(serverId, sessionId, cache.revision(serverId, sessionId))
        val entries = kept?.entries
        if (kept != null && entries != null) return StoredIndex(entries.map { it.id }, kept.olderCursor, kept.revision, kept)
        val stored = read(serverId, sessionId)
        return StoredIndex(stored.entries.map { it.id }, stored.olderCursor, stored.revision, null)
    }

    private suspend fun read(serverId: String, sessionId: String): CachedTranscript {
        open.counted(reads = 1)
        return cache.read(serverId, sessionId)
    }

    /** Decodes [stored]; the open chat's transcript is kept for its next sync. */
    private fun decode(serverId: String, sessionId: String, stored: CachedTranscript): DecodedTranscript {
        val entries = stored.entries.decodeOrNull()
        open.counted(decoded = stored.entries.size, mapped = entries?.size ?: 0)
        return DecodedTranscript(serverId, sessionId, stored.revision, entries, stored.olderCursor, stored.updatedAt).also(open::keep)
    }

    /**
     * True when the session is still as it was read at [revision] and [version]: this
     * repository stored nothing since ([SessionSync.writes]) and the store vouches for the same
     * revision. When the store cannot tell, the caller reads the session again.
     */
    private fun SessionSync.holds(serverId: String, sessionId: String, revision: Long?, version: Int): Boolean =
        writes == version && revision != null && cache.revision(serverId, sessionId) == revision

    /** The ids of the stored entries, oldest first; [decoded] when they came from the kept transcript. */
    private class StoredIndex(val ids: List<String>, val olderCursor: String?, val revision: Long?, val decoded: DecodedTranscript?)

    /**
     * True when the cache already holds the session's final state: the server has not moved
     * since the stored sync, no step runs, and the newest stored entry is the idle marker
     * that closes the turn. The server writes that marker just after the last `time.updated`
     * move, so a fetch can land before it: a transcript ending anywhere else is fetched again.
     */
    private fun unchanged(cached: List<TranscriptEntry>?, stored: Double?, updatedAt: Long?, running: Boolean?): Boolean =
        !cached.isNullOrEmpty() && running == false && updatedAt != null &&
            stored?.toLong() == updatedAt && cached.last().idle

    /** The session's `time.updated`, or null when the session cannot be read; the caller then fetches. */
    private suspend fun sessionUpdatedAt(sessionId: String): Double? = try {
        awaitBody { clients.active().sessions.sessionGet(sessionId) }.data.time.updated
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    override suspend fun messageImages(sessionId: String, messageId: String): Result<List<String?>> = resultOf {
        val api = clients.active().sessions
        val user = awaitBody { api.sessionMessageGet(sessionId, messageId) }.data.toDomain() as? Message.User
        // One entry per attachment so callers can index by prompt position.
        user?.images.orEmpty().map { it.dataUri }
    }

    override suspend fun toolFileData(
        sessionId: String,
        directory: String,
        messageId: String,
        callId: String,
    ): Result<List<String?>> = resultOf {
        val client = clients.active()
        val assistant = awaitBody { client.sessions.sessionMessageGet(sessionId, messageId) }.data.toDomain() as? Message.Assistant
        val tool = assistant?.parts?.firstOrNull { it is Part.Tool && it.callId == callId } as? Part.Tool
        tool?.files.orEmpty().map { file ->
            when {
                file.hasInlinePayload -> file.uri.takeIf { (file.inlineBytes ?: 0L) <= MAX_TOOL_FILE_BYTES }
                file.isDataUri || file.isWebUrl || !file.baseMime.startsWith("image/") -> null
                else -> file.serverPath?.let { path -> readImage(directory, path, file.baseMime) }
            }
        }
    }

    /** An image on the server as a `data:` URI; null when it is missing, too large or not an image. */
    private suspend fun readImage(directory: String, path: String, mime: String): String? {
        val (location, relative) = fileLocation(directory, path)
        val read = try {
            clients.active().readFile(location, relative, MAX_SERVER_IMAGE_BYTES)
        } catch (e: OpenCodeError) {
            return null
        }
        if (read.size > read.bytes.size || read.bytes.isEmpty()) return null
        val type = read.mime?.substringBefore(';')?.trim()?.lowercase()?.takeIf { it.startsWith("image/") } ?: mime
        return "data:$type;base64," + Base64.encode(read.bytes)
    }

    /**
     * Loads the page before what was returned so far; null once the history is complete.
     * Pages are stored while the cache has room. Beyond [maxMessages] they are only returned,
     * and the cursor to the rest is kept in memory ([beyondCache]) for this chat.
     */
    override suspend fun olderMessages(sessionId: String): Result<List<Message>?> = resultOf {
        val serverId = clients.activeProfile().id
        open.activeServer(serverId)
        val sync = syncOf(serverId, sessionId)
        sync.older.withLock older@{
            val key = serverId to sessionId
            val (stored, version) = sync.index(serverId, sessionId)
            val cursor = stored.olderCursor
            if (cursor == null) {
                // A cache below the cap without a cursor holds the complete history.
                if (stored.ids.size < maxMessages) return@older null
                return@older olderBeyondCache(sessionId, key, stored.ids)
            }
            val page = page(sessionId, PAGE_SIZE, cursor)
            val fetched = page.data.asReversed().map { it.toStored() }
            val next = page.cursor.next.takeIf { page.data.receivedCount == PAGE_SIZE }
            val older = sync.store.withLock store@{
                val current = if (sync.holds(serverId, sessionId, stored.revision, version)) stored else currentIndex(serverId, sessionId)
                // A sync started the cache over or dropped its history meanwhile: the page is only shown.
                if (current.olderCursor != cursor) return@store fetched.map { it.toEntry() }
                val known = current.ids.toHashSet()
                val older = fetched.filter { it.id !in known }
                val revision = cache.prepend(serverId, sessionId, older.toEntries(), next, maxMessages)
                sync.writes++
                // Did not fit entirely: what follows is read without the cache.
                if (current.ids.size + older.size > maxMessages) beyondCache[key] = Beyond(next) else beyondCache.remove(key)
                val added = older.map { it.toEntry() }
                val decoded = current.decoded
                val entries = decoded?.entries
                if (decoded == null || entries == null) {
                    open.forget(serverId, sessionId)
                } else {
                    // As the store did: the page goes before the kept transcript, as far as it fits.
                    val fitting = added.takeLast((maxMessages - entries.size).coerceAtLeast(0))
                    val cursorAfter = next.takeIf { fitting.size == added.size }
                    open.keep(DecodedTranscript(serverId, sessionId, revision, fitting + entries, cursorAfter, decoded.updatedAt))
                }
                added
            }
            open.counted(mapped = older.size)
            media.settle()
            older.toTranscript()
        }
    }

    /** A page of the history from the server for "search in chat": no cache, no transcript cursor. */
    override suspend fun historyPage(sessionId: String, cursor: String?): Result<HistoryPage> = resultOf {
        val page = page(sessionId, PAGE_SIZE, cursor)
        val next = page.cursor.next.takeIf { page.data.receivedCount == PAGE_SIZE }
        media.settle()
        HistoryPage(page.data.asReversed().mapNotNull { it.toDomain() }.resolveMedia(), next)
    }

    /** The server filters the prompts before paging, so a page holds no replies; images are not fetched. */
    override suspend fun promptPage(sessionId: String, cursor: String?): Result<PromptPage> = resultOf {
        val page = page(sessionId, PAGE_SIZE, cursor, type = SessionApi.TypeSessionMessageList.USER)
        val next = page.cursor.next.takeIf { page.data.receivedCount == PAGE_SIZE }
        media.settle()
        val prompts = page.data.asReversed().mapNotNull { info ->
            (info.toDomain() as? Message.User)?.let { PromptSummary(it.id, it.text.take(PROMPT_SUMMARY_CHARS), it.createdAt, it.attachments) }
        }
        PromptPage(prompts, next)
    }

    /**
     * History older than a full cache. The first time, the cursor before the oldest cached
     * entry is found by paging from the newest message (the cache cap was reached by a sync,
     * which only keeps the newest entries).
     */
    private suspend fun olderBeyondCache(sessionId: String, key: Pair<String, String>, cached: List<String>): List<Message>? {
        beyondCache[key]?.let { beyond ->
            val cursor = beyond.cursor ?: return null
            val page = page(sessionId, PAGE_SIZE, cursor)
            beyondCache[key] = Beyond(page.cursor.next.takeIf { page.data.receivedCount == PAGE_SIZE })
            media.settle()
            return page.data.asReversed().map { it.toStored() }.toMessages()
        }
        val oldestCached = cached.firstOrNull() ?: return null
        var cursor: String? = null
        repeat(cached.size / PAGE_SIZE + 2) {
            val page = page(sessionId, PAGE_SIZE, cursor)
            val more = page.data.receivedCount == PAGE_SIZE && page.cursor.next != null
            val newestFirst = page.data.map { it.toStored() }
            val index = newestFirst.indexOfFirst { it.id == oldestCached }
            if (index >= 0) {
                beyondCache[key] = Beyond(page.cursor.next.takeIf { more })
                media.settle()
                return newestFirst.drop(index + 1).asReversed().toMessages()
            }
            if (!more) return null
            cursor = page.cursor.next
        }
        return null
    }

    /** Where history older than a full cache continues; a null [cursor] means it is complete. */
    private class Beyond(val cursor: String?)

    /**
     * Stores the last [lastMessages] of sessions that have less than that cached (and are not
     * complete), so they open with content.
     */
    override suspend fun prefetch(sessionIds: List<String>, lastMessages: Int) {
        val serverId = resultOf { clients.activeProfile().id }.getOrNull() ?: return
        open.activeServer(serverId)
        for (sessionId in sessionIds) {
            resultOf {
                val sync = syncOf(serverId, sessionId)
                sync.newer.withLock newer@{
                    val (stored, version) = sync.index(serverId, sessionId)
                    val complete = stored.ids.isNotEmpty() && stored.olderCursor == null
                    if (stored.ids.size >= lastMessages || complete) return@newer
                    val page = page(sessionId, lastMessages)
                    val next = page.cursor.next.takeIf { page.data.receivedCount == lastMessages }
                    sync.store.withLock store@{
                        // Older pages were stored meanwhile: the cache already has more than this.
                        if (sync.writes != version) return@store
                        cache.write(serverId, sessionId, null, page.data.asReversed().map { it.toStored() }.toEntries(), next, maxMessages)
                        sync.writes++
                        // The stored transcript was replaced: what is kept of it is of no use.
                        open.forget(serverId, sessionId)
                    }
                    media.settle()
                }
            }
        }
    }

    private class Stored(val id: String, val json: String, val info: SessionMessageInfo)

    /**
     * [anchor] is the newest cached message found again, null when none was; [olderCursor]
     * then continues before [newestFirst].
     */
    private class Fetched(val newestFirst: List<Stored>, val anchor: String?, val olderCursor: String? = null)

    /**
     * Pages newest-first (the server default). Without [known] messages only the newest page is
     * read; otherwise paging continues until one of them or [maxMessages].
     */
    private suspend fun fetchNewer(
        sessionId: String,
        known: Set<String>,
        firstPage: Int = NEWEST_PAGE_SIZE,
        maxMessages: Int = this.maxMessages,
    ): Fetched {
        val newestFirst = mutableListOf<Stored>()
        var cursor: String? = null
        var pageSize = firstPage
        var more: Boolean
        do {
            val page = page(sessionId, pageSize, cursor)
            for (info in page.data) {
                val stored = info.toStored()
                if (stored.id in known) return Fetched(newestFirst, anchor = stored.id)
                newestFirst += stored
            }
            cursor = page.cursor.next
            more = page.data.receivedCount == pageSize && cursor != null
            pageSize = PAGE_SIZE
        } while (known.isNotEmpty() && more && newestFirst.size < maxMessages)
        return Fetched(newestFirst, anchor = null, olderCursor = cursor.takeIf { more })
    }

    /** A message page, newest first unless [order] says otherwise, its images moved to [media]. */
    private suspend fun page(
        sessionId: String,
        limit: Int,
        cursor: String? = null,
        order: SessionApi.OrderSessionMessageList? = null,
        type: SessionApi.TypeSessionMessageList? = null,
    ) = clients.active().messagePage(sessionId, media, limit, cursor, order, type)

    private fun SessionMessageInfo.toStored(): Stored = MessageCodec.encode(this).let { Stored(it.id, it.json, this) }

    private fun List<Stored>.toEntries(): List<CachedEntry> = map { CachedEntry(it.id, it.json) }

    private fun Stored.toEntry(): TranscriptEntry = entry(id, json.length, info)

    private fun entry(id: String, weight: Int, info: SessionMessageInfo): TranscriptEntry {
        val message = info.toDomain()
        val media = message?.cachedMediaNames().orEmpty().ifEmpty { emptyList() }
        return TranscriptEntry(id, MessageCodec.isSettled(info), MessageCodec.isIdle(info), message, media, weight)
    }

    /** Null when any entry no longer decodes; the caller then starts the cache over. */
    private fun List<CachedEntry>.decodeOrNull(): List<TranscriptEntry>? = map { entry ->
        entry(entry.id, entry.json.length, MessageCodec.decode(entry.json) ?: return null)
    }

    private suspend fun List<Stored>.toMessages(): List<Message> = mapNotNull { it.info.toDomain() }.resolveMedia()

    /**
     * The messages of the entries, their media pointed at the cached files and marked as just
     * used. Entries without media give the same message object every time.
     */
    private suspend fun List<TranscriptEntry>.toTranscript(): List<Message> {
        val names = ArrayList<String>()
        for (entry in this) names += entry.media
        val paths = if (names.isEmpty()) emptyMap() else media.resolve(names)
        val messages = ArrayList<Message>(size)
        for (entry in this) {
            val message = entry.message ?: continue
            messages += if (entry.media.isEmpty()) message else message.withMediaPaths(paths)
        }
        return messages
    }

    /** Points the messages at their cached media files, marking those as just used. */
    private suspend fun List<Message>.resolveMedia(): List<Message> {
        val names = flatMap { it.cachedMediaNames() }
        if (names.isEmpty()) return this
        val paths = media.resolve(names)
        return map { it.withMediaPaths(paths) }
    }

    override suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
    ): Result<Unit> = prompt(sessionId, text, delivery, attachments, emptyList())

    override suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
        references: List<PromptReference>,
    ): Result<Unit> = resultOf {
        val api = clients.active().sessions
        val request = SessionPromptRequest(
            text = text,
            files = attachments.toApi(text),
            agents = references.agentsToApi(text),
            skills = references.skillsToApi(text),
            delivery = delivery.toApi(),
        )
        awaitSuccess { api.sessionPrompt(sessionId, request) }
    }

    override suspend fun command(
        sessionId: String,
        name: String,
        arguments: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
    ): Result<Unit> = command(sessionId, name, arguments, delivery, attachments, emptyList())

    override suspend fun command(
        sessionId: String,
        name: String,
        arguments: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
        references: List<PromptReference>,
    ): Result<Unit> = resultOf {
        val api = clients.active().sessions
        val request = SessionCommandRequest(
            name = name,
            text = arguments,
            files = attachments.toApi(arguments),
            agents = references.agentsToApi(arguments),
            skills = references.skillsToApi(arguments),
            delivery = delivery.toApi(),
        )
        awaitSuccess { api.sessionCommand(sessionId, request) }
    }

    /**
     * The server answers once the command exits. A command that outlasts the read timeout is
     * not stopped by it: the server keeps it running and the transcript shows its output.
     */
    override suspend fun shellOutput(directory: String, shellId: String, cursor: Long): Result<ShellOutput> = resultOf {
        val api = clients.active().shells
        val page = awaitBody { api.shellOutput(shellId, locationDirectory = directory, cursor = cursor.toString()) }.data
        ShellOutput(page.output.orEmpty(), page.cursor)
    }

    override suspend fun runningShells(directory: String): Result<List<RunningCommand>> = readShells(directory, clients::activeCall)

    private suspend fun readShells(directory: String, to: () -> ServerCall): Result<List<RunningCommand>> =
        shared(ReadKey.Shells(ServerPaths.normalize(directory)), to) { client, ticket -> listShells(client, ticket, directory) }

    private suspend fun listShells(client: OpenCodeClient, ticket: ReadTicket, directory: String): List<RunningCommand> {
        val api = client.shells
        val listed = awaitBody { api.shellList(locationDirectory = directory) }.data.map { shell ->
            RunningCommand(
                id = shell.id,
                command = shell.command.orEmpty(),
                directory = directory,
                startedAt = shell.time.started.toLong(),
                sessionId = (shell.metadata["sessionID"] as? JsonPrimitive)?.contentOrNull,
            )
        }
        return projection.shellsRead(ticket, directory, listed)
    }

    // No active server, or the server on this device without its password: no clock to compare with.
    override fun serverClockOffsetMs(): Long = if (clients.activeIdOrNull() == null) 0L else runCatching { clients.active().clock.offsetMs }.getOrDefault(0L)

    override suspend fun stopShell(directory: String, shellId: String): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.shells
        awaitSuccess { api.shellRemove(shellId, locationDirectory = directory) }
        // Gone for every screen at once; a list of commands still on its way does not bring it back.
        if (clients.isCurrent(call)) projection.shellStopped(call.serverId, shellId)
    }

    override suspend fun shellTail(directory: String, shellId: String): Result<String> = resultOf {
        val api = clients.active().shells
        val size = awaitBody { api.shellOutput(shellId, locationDirectory = directory, limit = "1") }.data.propertySize
        awaitBody {
            api.shellOutput(shellId, locationDirectory = directory, cursor = (size - 8_192).coerceAtLeast(0).toString(), limit = "8192")
        }.data.output.orEmpty().lineSequence().toList().takeLast(12).joinToString("\n")
    }

    override suspend fun shell(sessionId: String, command: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        try {
            awaitSuccess { api.sessionShell(sessionId, SessionShellRequest(command = command)) }
        } catch (e: OpenCodeError.Unreachable) {
            if (!e.isTimeout) throw e
        }
    }

    override suspend fun inbox(sessionId: String): Result<List<QueuedPrompt>> = resultOf {
        val api = clients.active().sessions
        awaitBody { api.sessionInboxList(sessionId) }.data.mapNotNull { it.toQueuedPrompt() }
    }

    override suspend fun cancelQueued(sessionId: String, inboxId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.sessionInboxCancel(sessionId, inboxId) }
    }

    override suspend fun steerQueued(sessionId: String, inboxId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.sessionInboxUpdate(sessionId, inboxId, SessionInboxUpdateRequest(SessionInboxDelivery.STEER)) }
    }

    override suspend fun interrupt(sessionId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.sessionInterrupt(sessionId) }
    }

    override suspend fun background(sessionId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.sessionBackground(sessionId) }
    }

    override suspend fun compact(sessionId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.sessionCompact(sessionId, SessionCompactRequest()) }
    }

    override suspend fun awaitIdle(sessionId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.experimentalSessionWait(sessionId) }
    }

    override suspend fun forms(sessionId: String): Result<List<Form>> = readForms(sessionId, clients::activeCall)

    private suspend fun readForms(sessionId: String, to: () -> ServerCall): Result<List<Form>> = shared(ReadKey.Forms(sessionId), to) { client, ticket ->
        val api = client.sessions
        projection.formsRead(ticket, sessionId, awaitBody { api.sessionFormList(sessionId) }.data.map { it.toDomain() })
    }

    override suspend fun replyForm(sessionId: String, formId: String, answers: Map<String, FormAnswer>): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        awaitSuccess { api.sessionFormReply(sessionId, formId, FormReply(answers.mapValues { it.value.toJson() })) }
        if (clients.isCurrent(call)) projection.formSettled(call.serverId, sessionId, formId)
    }

    override suspend fun cancelForm(sessionId: String, formId: String): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        awaitSuccess { api.sessionFormCancel(sessionId, formId) }
        if (clients.isCurrent(call)) projection.formSettled(call.serverId, sessionId, formId)
    }

    override suspend fun revert(sessionId: String, messageId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.sessionRevertStage(sessionId, SessionRevertStageRequest(messageID = messageId)) }
    }

    /** Message ids sort by creation, so the prompts are paged newest first until one is older. */
    override suspend fun previousPrompt(sessionId: String, beforeMessageId: String?): Result<Message.User?> = resultOf {
        var cursor: String? = null
        repeat(MAX_PROMPT_PAGES) {
            val page = page(sessionId, PROMPT_PAGE_SIZE, cursor, SessionApi.OrderSessionMessageList.DESC, SessionApi.TypeSessionMessageList.USER)
            media.settle()
            page.data.mapNotNull { it.toDomain() as? Message.User }
                .firstOrNull { beforeMessageId == null || it.id < beforeMessageId }
                ?.let { return@resultOf listOf(it).resolveMedia().single() as Message.User }
            cursor = page.cursor.next.takeIf { page.data.receivedCount == PROMPT_PAGE_SIZE } ?: return@resultOf null
        }
        null
    }

    override suspend fun clearRevert(sessionId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.sessionRevertClear(sessionId) }
    }

    override suspend fun commitRevert(sessionId: String): Result<Unit> = resultOf {
        val api = clients.active().sessions
        awaitSuccess { api.sessionRevertCommit(sessionId) }
    }

    /**
     * The newest turn is the server default; the whole session runs from the turn of the first
     * prompt through that of the last one.
     */
    override suspend fun changes(sessionId: String, scope: ChangesScope): Result<List<FileDiff>> = resultOf {
        val api = clients.active().sessions
        val range = when (scope) {
            ChangesScope.Session -> {
                val first = firstUserMessage(sessionId, SessionApi.OrderSessionMessageList.ASC) ?: return@resultOf emptyList()
                first to firstUserMessage(sessionId, SessionApi.OrderSessionMessageList.DESC)
            }
            ChangesScope.LastTurn -> null
            // The folder is not the session's: VcsRepository.workingChanges reads it.
            ChangesScope.Folder -> throw IllegalArgumentException("Folder changes are read from the VCS")
        }
        awaitBody { api.sessionDiff(sessionId, from = range?.first, to = range?.second, context = DIFF_CONTEXT_LINES.toString()) }
            .data.map { it.toDomain() }
    }

    private suspend fun firstUserMessage(sessionId: String, order: SessionApi.OrderSessionMessageList): String? {
        val page = page(sessionId, 1, order = order, type = SessionApi.TypeSessionMessageList.USER)
        media.settle()
        return page.data.firstOrNull()?.toDomain()?.id
    }

    private fun PromptDelivery.toApi(): SessionInboxDelivery = when (this) {
        PromptDelivery.Steer -> SessionInboxDelivery.STEER
        PromptDelivery.Queue -> SessionInboxDelivery.QUEUE
    }

    override suspend fun switchAgent(sessionId: String, agent: String): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        awaitSuccess { api.sessionSwitchAgent(sessionId, SessionSwitchAgentRequest(agent)) }
        if (clients.isCurrent(call)) projection.selected(call.serverId, sessionId, agent = agent)
    }

    override suspend fun switchModel(sessionId: String, model: ModelRef): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.sessions
        awaitSuccess { api.sessionSwitchModel(sessionId, SessionSwitchModelRequest(model.toApi())) }
        if (clients.isCurrent(call)) projection.selected(call.serverId, sessionId, model = model)
    }

    override suspend fun permissions(sessionId: String): Result<List<PermissionRequest>> = readPermissions(sessionId, clients::activeCall)

    private suspend fun readPermissions(sessionId: String, to: () -> ServerCall): Result<List<PermissionRequest>> = shared(ReadKey.Permissions(sessionId), to) {
            client,
            ticket,
        ->
        val api = client.permissions
        projection.permissionsRead(ticket, sessionId, awaitBody { api.sessionPermissionList(sessionId) }.data.map { it.toDomain() })
    }

    override suspend fun replyPermission(
        sessionId: String,
        requestId: String,
        decision: PermissionDecision,
        message: String?,
    ): Result<Unit> = resultOf {
        val call = clients.activeCall()
        val api = call.client.permissions
        val reply = when (decision) {
            PermissionDecision.Once -> PermissionReply.ONCE
            PermissionDecision.Always -> PermissionReply.ALWAYS
            PermissionDecision.Reject -> PermissionReply.REJECT
        }
        awaitSuccess {
            api.sessionPermissionReply(sessionId, requestId, SessionPermissionReplyRequest(reply, message?.takeIf { it.isNotBlank() }))
        }
        if (clients.isCurrent(call)) projection.permissionAnswered(call.serverId, sessionId, requestId)
    }

    private companion object {
        /** Server maximum for one message page. */
        const val PAGE_SIZE = 200

        /** First page of every sync: enough to fill the screen, and usually all that is new. */
        const val NEWEST_PAGE_SIZE = 50

        /** First page of a chat read ahead: fills the screen, for a chat that may never be opened. */
        const val READ_AHEAD_PAGE = 20

        /** Characters of stored JSON above which a chat is not read ahead: decoding it is only worth it for a chat that opens. */
        const val READ_AHEAD_MAX_WEIGHT = 4L * 1024 * 1024

        /** Unchanged lines around each hunk; without them the server sends whole files. */
        const val DIFF_CONTEXT_LINES = 3

        const val PROMPT_PAGE_SIZE = 50
        const val MAX_PROMPT_PAGES = 20

        /** What the prompt index keeps of a prompt: enough for its preview, not a pasted log. */
        const val PROMPT_SUMMARY_CHARS = 400

        /** The server's own limit for media a tool reads (`MAX_MEDIA_INGEST_BYTES`). */
        const val MAX_TOOL_FILE_BYTES = 20L * 1024 * 1024

        /** Images read by path, as the file viewer reads them. */
        const val MAX_SERVER_IMAGE_BYTES = 8 * 1024 * 1024
    }
}
