package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.api.apis.AgentApi
import io.github.beppe2880.opencodemobile.api.apis.CommandApi
import io.github.beppe2880.opencodemobile.api.apis.ConfigApi
import io.github.beppe2880.opencodemobile.api.apis.CredentialApi
import io.github.beppe2880.opencodemobile.api.apis.FilesystemApi
import io.github.beppe2880.opencodemobile.api.apis.IntegrationApi
import io.github.beppe2880.opencodemobile.api.apis.LocationApi
import io.github.beppe2880.opencodemobile.api.apis.McpApi
import io.github.beppe2880.opencodemobile.api.apis.ModelApi
import io.github.beppe2880.opencodemobile.api.apis.PermissionApi
import io.github.beppe2880.opencodemobile.api.apis.ProjectApi
import io.github.beppe2880.opencodemobile.api.apis.ProviderApi
import io.github.beppe2880.opencodemobile.api.apis.PtyApi
import io.github.beppe2880.opencodemobile.api.apis.ServerApi
import io.github.beppe2880.opencodemobile.api.apis.SessionApi
import io.github.beppe2880.opencodemobile.api.apis.ShellApi
import io.github.beppe2880.opencodemobile.api.apis.SkillApi
import io.github.beppe2880.opencodemobile.api.apis.VcsApi
import io.github.beppe2880.opencodemobile.api.apis.WorktreeApi
import io.github.beppe2880.opencodemobile.api.infrastructure.wrap
import io.github.beppe2880.opencodemobile.api.models.OpenCodeEvent
import io.github.beppe2880.opencodemobile.api.models.OpenCodeEventSerializer
import io.github.beppe2880.opencodemobile.api.models.SessionMessagesResponse
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.exclude
import io.ktor.client.plugins.onDownload
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.WebSocketException
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.appendPathSegments
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.readBuffer
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.readByteArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.time.TimeSource

/** Authenticated access to one OpenCode server. Create through [OpenCodeClientFactory]. */
class OpenCodeClient internal constructor(
    val baseUrl: String,
    private val http: HttpClient,
    /** Offset of the server clock, from this client's responses. */
    val clock: ServerClock = ServerClock(),
) {
    val server: ServerApi = ServerApi(baseUrl, http)
    val sessions: SessionApi = SessionApi(baseUrl, http)
    val permissions: PermissionApi = PermissionApi(baseUrl, http)
    val agents: AgentApi = AgentApi(baseUrl, http)
    val models: ModelApi = ModelApi(baseUrl, http)
    val providers: ProviderApi = ProviderApi(baseUrl, http)
    val integrations: IntegrationApi = IntegrationApi(baseUrl, http)

    // A 307/308 must never forward imported tokens to another endpoint or downgrade TLS.
    private val credentialHttp = http.config { followRedirects = false }
    val credentials: CredentialApi = CredentialApi(baseUrl, credentialHttp)
    val projects: ProjectApi = ProjectApi(baseUrl, http)
    val commands: CommandApi = CommandApi(baseUrl, http)
    val skills: SkillApi = SkillApi(baseUrl, http)
    val config: ConfigApi = ConfigApi(baseUrl, http)
    val mcps: McpApi = McpApi(baseUrl, http)
    val files: FilesystemApi = FilesystemApi(baseUrl, http)
    val locations: LocationApi = LocationApi(baseUrl, http)
    val pty: PtyApi = PtyApi(baseUrl, http)
    val shells: ShellApi = ShellApi(baseUrl, http)
    val vcs: VcsApi = VcsApi(baseUrl, http)
    val worktrees: WorktreeApi = WorktreeApi(baseUrl, http)

    /**
     * The generated request with a call-local download listener; no global callback to leak
     * progress between sessions. The short-lived child shares the authenticated HTTP engine.
     * Ktor reports received bytes while saving the response, before [onDownloaded] and JSON decoding.
     */
    suspend fun downloadSessionExport(
        sessionId: String,
        onDownload: suspend (Long, Long?) -> Unit,
        onDownloaded: suspend () -> Unit,
    ): JsonObject {
        var reported = false
        var receivedBytes = 0L
        var totalBytes: Long? = null
        var reportedBytes = -1L
        var lastUpdate = TimeSource.Monotonic.markNow()
        val tracked = http.config {
            install(
                createClientPlugin("SessionExportDownload") {
                    onRequest { request, _ ->
                        request.onDownload { received, total ->
                            receivedBytes = received
                            totalBytes = total?.takeIf { it > 0 && received <= it }
                            // Keep fast packet streams from queuing hundreds of UI updates.
                            if (!reported || lastUpdate.elapsedNow().inWholeMilliseconds >= 50 || (total != null && received == total)) {
                                onDownload(received, totalBytes)
                                reportedBytes = received
                                reported = true
                                lastUpdate = TimeSource.Monotonic.markNow()
                            }
                        }
                    }
                },
            )
        }
        return try {
            val response = SessionApi(baseUrl, tracked).experimentalSessionExport(sessionId, SessionApi.SanitizeExperimentalSessionExport.FALSE)
            if (reportedBytes != receivedBytes) onDownload(receivedBytes, totalBytes)
            onDownloaded()
            awaitBody { response.response.wrap<JsonObject>() }
        } finally {
            tracked.close()
        }
    }

    /**
     * Cold WebSocket stream of PTY [ptyId], authenticated like every other call. The server
     * replays its kept output from [cursor] (all of it when null), then sends a
     * [PtyFrame.Cursor] and live output. Each [input] chunk is sent as one binary frame.
     * Pings (see [OpenCodeClientFactory]) detect a dead connection; the PTY may stay silent
     * for hours, so there is no read timeout.
     *
     * Completes when the shell exits, fails with [OpenCodeError.NotFound] when the PTY is gone and
     * with [OpenCodeError] on HTTP or transport errors, a connection cut without a close frame included.
     */
    fun ptyConnect(ptyId: String, directory: String?, cursor: Long?, input: Flow<ByteArray>): Flow<PtyFrame> = channelFlow {
        val url = URLBuilder(baseUrl).apply {
            protocol = if (protocol == URLProtocol.HTTPS) URLProtocol.WSS else URLProtocol.WS
            appendPathSegments("api", "pty", ptyId, "connect")
            directory?.let { parameters.append("location[directory]", it) }
            cursor?.let { parameters.append("cursor", it.toString()) }
        }.build()
        val frames = this
        // Closing with the error, rather than throwing, delivers the frames already received first.
        val failure = try {
            http.webSocket(
                request = {
                    url(url)
                    exclude(ContentType.Application.Json)
                    timeout {
                        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                        socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                    }
                },
            ) {
                val sending = launch { input.collect { send(Frame.Binary(true, it)) } }
                // Read inside the session: the call ends with this block, buffered frames included.
                for (frame in incoming) {
                    when (frame) {
                        is Frame.Text -> frames.send(PtyFrame.Output(frame.readText()))
                        is Frame.Binary -> decodePtyControl(frame.data)?.let { frames.send(it) }
                        else -> Unit
                    }
                }
                sending.cancel()
                val reason = closeReason.await()
                when (val code = reason?.code?.toInt()) {
                    // The server closes with 1000 when the shell exits.
                    NORMAL_CLOSURE -> Unit
                    PTY_GONE -> throw OpenCodeError.NotFound(reason.message.ifEmpty { "Terminal not found" })
                    // No close frame: the connection was cut (network loss, server or proxy restart),
                    // and the shell may still be there. If it is not, the retry ends with PTY_GONE.
                    null -> throw OpenCodeError.Unreachable("Terminal connection lost")
                    // Server restarts and proxies: the shell may still be there.
                    else -> throw OpenCodeError.Unreachable("Terminal connection closed ($code)")
                }
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: OpenCodeError) {
            e
        } catch (e: Exception) {
            val status = handshakeStatus(e)
            when {
                // Some engines (OkHttp) drop the headers of a refused handshake: ask again over plain HTTP.
                status != null && status in ACCESS_STATUSES && refusedByAccess() -> OpenCodeError.AccessBlocked()
                status != null -> httpError(status, null)
                else -> e.toOpenCodeError()
            }
        }
        if (failure != null) close(failure)
    }.buffer(Channel.UNLIMITED)

    /**
     * The first [maxBytes] of [path], relative to [directory]. The generated client cannot
     * address `/api/fs/read/{path}` (its path is a wildcard), so the request is built here.
     * Fails with [OpenCodeError.NotFound] when the file does not exist.
     */
    suspend fun readFile(directory: String, path: String, maxBytes: Int): FileBytes = readRange(fileUrl(directory, path), 0, maxBytes)

    /**
     * Up to [maxBytes] of [path] from [position], see [readFile]. The server answers any single
     * range, so a file can be read in pieces; a server or proxy that ignores the range fails.
     */
    suspend fun readFileRange(directory: String, path: String, position: Long, maxBytes: Int): FileBytes =
        readRange(fileUrl(directory, path), position, maxBytes)

    private suspend fun readRange(url: Url, position: Long, maxBytes: Int): FileBytes = try {
        http.prepareGet(url) {
            header(HttpHeaders.Range, "bytes=$position-${position + maxBytes - 1}")
            exclude(ContentType.Application.Json)
        }.execute { response ->
            if (position > 0 && response.status == HttpStatusCode.OK) {
                throw OpenCodeError.Server(RANGE_NOT_SATISFIABLE, null, "The server cannot read part of a file")
            }
            response.toFileBytes(maxBytes)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: OpenCodeError) {
        throw e
    } catch (e: IOException) {
        throw e.toOpenCodeError()
    }

    /**
     * Streams the bytes of blob [blobId] (`/api/experimental/blob/{blobID}/content`) into [spool]
     * and returns the name it was kept under, with the media type the server sent. A binary
     * body has no generated model, so the request is built here. Fails with
     * [OpenCodeError.NotFound] when the blob is gone and with [OpenCodeError.TooLarge] above
     * [maxBytes].
     */
    suspend fun downloadBlob(blobId: String, spool: MediaSpool, maxBytes: Long): Pair<String, String?> =
        download(URLBuilder(baseUrl).apply { appendPathSegments("api", "experimental", "blob", blobId, "content") }.build(), spool, maxBytes) { _, _ -> }

    /**
     * Streams the whole of [path], relative to [directory], into [spool] like [downloadBlob], telling
     * [onProgress] the bytes received and the size of the file, when known.
     */
    suspend fun downloadFile(
        directory: String,
        path: String,
        spool: MediaSpool,
        maxBytes: Long,
        onProgress: (Long, Long?) -> Unit = { _, _ -> },
    ): Pair<String, String?> = download(fileUrl(directory, path), spool, maxBytes, onProgress)

    private fun fileUrl(directory: String, path: String): Url = URLBuilder(baseUrl).apply {
        appendPathSegments(listOf("api", "fs", "read") + path.split('/').filter { it.isNotEmpty() })
        parameters.append("location[directory]", directory)
    }.build()

    private suspend fun download(url: Url, spool: MediaSpool, maxBytes: Long, onProgress: (Long, Long?) -> Unit): Pair<String, String?> = try {
        http.prepareGet(url) {
            exclude(ContentType.Application.Json)
            timeout { requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS }
        }.execute { response ->
            if (!response.status.isSuccess()) throw httpError(response.status.value, response.readBounded())
            val length = response.contentLength()?.takeIf { it >= 0 }
            if (length != null && length > maxBytes) throw OpenCodeError.TooLarge(length)
            val channel = response.bodyAsChannel()
            // The spool writes files: blocking IO.
            val name = withContext(Dispatchers.IO) {
                val sink = spool.begin()
                try {
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = channel.readAvailable(buffer, 0, buffer.size)
                        if (read < 0) break
                        total += read
                        if (total > maxBytes) throw OpenCodeError.TooLarge()
                        if (read > 0) {
                            sink.write(buffer, 0, read)
                            onProgress(total, length)
                        }
                    }
                    sink.commit()
                } catch (e: Throwable) {
                    sink.discard()
                    throw e
                }
            }
            name to response.headers[HttpHeaders.ContentType]?.substringBefore(';')?.trim()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: OpenCodeError) {
        throw e
    } catch (e: Exception) {
        throw e.toOpenCodeError()
    }

    /**
     * One page of `/api/session/{id}/message`, as [SessionApi.sessionMessageList] returns it but
     * streamed: the generated call holds the whole body in memory, and a page of up to 200
     * messages with images can be tens of megabytes. Base64 payloads go to [media] while the body
     * is read (see [MediaExtractor]), and the messages refer to them by [CachedMedia] URIs.
     */
    suspend fun messagePage(
        sessionId: String,
        media: MediaSpool,
        limit: Int? = null,
        cursor: String? = null,
        order: SessionApi.OrderSessionMessageList? = null,
        type: SessionApi.TypeSessionMessageList? = null,
    ): SessionMessagesResponse {
        val url = URLBuilder(baseUrl).apply {
            appendPathSegments("api", "session", sessionId, "message")
            limit?.let { parameters.append("limit", it.toString()) }
            order?.let { parameters.append("order", it.value) }
            cursor?.let { parameters.append("cursor", it) }
            type?.let { parameters.append("type", it.value) }
        }.build()
        return try {
            http.prepareGet(url).execute { response ->
                if (!response.status.isSuccess()) throw httpError(response.status.value, response.readBounded())
                TolerantPages.messages(OpenCodeJson, response.bodyAsChannel().extractMedia(media))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e.toOpenCodeError()
        }
    }

    private suspend fun HttpResponse.toFileBytes(maxBytes: Int): FileBytes = when {
        // An empty file has no byte to start the range at.
        status.value == RANGE_NOT_SATISFIABLE -> FileBytes(ByteArray(0), null, 0)
        !status.isSuccess() -> throw httpError(status.value, readBounded())
        else -> {
            val bytes = bodyAsChannel().readBuffer(maxBytes.toLong()).readByteArray()
            // `Content-Range: bytes 0-1023/52341` carries the whole size of a partial read.
            val size = headers[HttpHeaders.ContentRange]?.substringAfterLast('/')?.toLongOrNull()
                ?: contentLength()?.takeIf { it >= 0 }
                ?: bytes.size.toLong()
            FileBytes(bytes, headers[HttpHeaders.ContentType]?.substringBefore(';')?.trim(), size, headers[HttpHeaders.ETag])
        }
    }

    /**
     * Cold stream of `/api/event`. Each collection opens one HTTP call that is cancelled with
     * the collector. Unknown event types are skipped. Completes when the server closes the
     * stream and fails with [OpenCodeError] on HTTP or transport errors.
     *
     * The server sends a heartbeat comment every 15 s, so a read that stalls for
     * [readTimeoutMillis] means a dead connection and fails with [OpenCodeError.Unreachable].
     */
    fun events(readTimeoutMillis: Long = STREAM_READ_TIMEOUT_MILLIS): Flow<OpenCodeEvent> =
        streamItems(readTimeoutMillis).mapNotNull { it.event }

    /**
     * [events] with the `durable` position of each payload, in the order the server sent them.
     * Payloads of event types this client does not know are items too, without an event: their
     * position is still a step of its sequence, so a hole in what the collector sees is a hole in
     * the stream and not in what the client understands.
     */
    fun streamItems(readTimeoutMillis: Long = STREAM_READ_TIMEOUT_MILLIS): Flow<StreamItem> = channelFlow {
        try {
            http.prepareGet(baseUrl.trimEnd('/') + "/api/event") {
                header(HttpHeaders.Accept, "text/event-stream")
                exclude(ContentType.Application.Json)
                timeout {
                    requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                    socketTimeoutMillis = readTimeoutMillis
                }
            }.execute { response ->
                if (!response.status.isSuccess()) throw httpError(response.status.value, response.readBounded())
                val reader = SseReader(response.bodyAsChannel())
                while (true) {
                    val payload = reader.next() ?: break
                    // `send`, not `emit`: engines such as Darwin run this block in another coroutine.
                    decodeStreamItem(payload)?.let { send(it) }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw e.toOpenCodeError()
        }
    }

    /** Whether Cloudflare Access refuses a plain request to the server (see [CloudflareAccessGuard]). */
    private suspend fun refusedByAccess(): Boolean = try {
        awaitSuccess { server.serverInfo() }
        false
    } catch (e: CancellationException) {
        throw e
    } catch (e: OpenCodeError) {
        e is OpenCodeError.AccessBlocked
    }

    /** Releases this client; the shared engine and its connections stay open for the others. */
    fun close() {
        credentialHttp.close()
        http.close()
    }

    companion object {
        /** Three missed server heartbeats (sent every 15 s). */
        const val STREAM_READ_TIMEOUT_MILLIS: Long = 45_000

        private const val NORMAL_CLOSURE = 1000
        private const val RANGE_NOT_SATISFIABLE = 416

        /** Close code the server uses when the PTY does not exist or has exited. */
        private const val PTY_GONE = 4404
    }
}

/** Bytes read from a file of the server; [size] is the whole file, [bytes] may be only a part; [etag] names its version. */
class FileBytes(val bytes: ByteArray, val mime: String?, val size: Long, val etag: String? = null)

/** One message of the PTY WebSocket. */
sealed interface PtyFrame {
    /** Terminal output; its [String.length] advances the cursor. */
    class Output(val text: String) : PtyFrame

    /** Absolute output position after the replay; resume from it on the next connection. */
    data class Cursor(val value: Long) : PtyFrame
}

/** Binary frames are control frames: a 0x00 byte followed by `{"cursor":N}`. */
internal fun decodePtyControl(bytes: ByteArray): PtyFrame.Cursor? {
    if (bytes.size < 2 || bytes[0] != 0.toByte()) return null
    val json = runCatching { OpenCodeJson.parseToJsonElement(bytes.decodeToString(1, bytes.size)) as? JsonObject }.getOrNull()
    return json?.get("cursor")?.jsonPrimitive?.longOrNull?.let(PtyFrame::Cursor)
}

/**
 * The status of a refused WebSocket handshake: Ktor reports "... expected status code 101 but was
 * 401", OkHttp "Expected HTTP 101 response but was '302 Found'". Null for other failures.
 */
internal fun handshakeStatus(e: Throwable): Int? {
    if (e !is WebSocketException && e !is IOException) return null
    return e.message?.let { Regex("""101 .*but was '?(\d{3})""", RegexOption.IGNORE_CASE).find(it) }?.groupValues?.get(1)?.toIntOrNull()
}

/** Handshake statuses that may be Cloudflare Access (a login redirect or 403); a 401 stays the server's own. */
private val ACCESS_STATUSES = setOf(301, 302, 303, 307, 308, 403)

/**
 * One payload of the event stream: its [event] when this client knows the type, and where the
 * payload is in the durable sequence of its aggregate (a session) when it has a place there.
 */
class StreamItem(val event: OpenCodeEvent?, val position: DurablePosition?)

/** [seq] counts the durable events of [aggregateId], from 0. */
data class DurablePosition(val aggregateId: String, val seq: Long)

/**
 * Decodes one SSE payload with its durable position; null when it is neither an event this client
 * knows nor a step of a sequence. The payload is parsed once: the event serializer reads the same
 * tree it would build itself, so this costs a streamed delta nothing more.
 */
internal fun decodeStreamItem(payload: String): StreamItem? {
    val element = try {
        OpenCodeJson.parseToJsonElement(payload) as? JsonObject ?: return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    val event = try {
        OpenCodeJson.decodeFromJsonElement(OpenCodeEventSerializer, element)
    } catch (_: IllegalArgumentException) {
        // Also covers SerializationException: unknown `type` discriminators or malformed payloads.
        null
    }
    val position = durablePosition(element)
    return if (event == null && position == null) null else StreamItem(event, position)
}

/** The `durable` object of an event payload, read as JSON: only a top-level one with both fields counts. */
internal fun durablePosition(payload: JsonObject): DurablePosition? {
    val durable = payload["durable"] as? JsonObject ?: return null
    val aggregate = (durable["aggregateID"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    val seq = (durable["seq"] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull?.takeIf { it >= 0 } ?: return null
    return DurablePosition(aggregate, seq)
}

/** Decodes one SSE payload; returns null for event types this client version does not know. */
internal fun decodeEvent(payload: String): OpenCodeEvent? = try {
    OpenCodeJson.decodeFromString(OpenCodeEventSerializer, payload)
} catch (_: IllegalArgumentException) {
    // Also covers SerializationException: unknown `type` discriminators or malformed payloads.
    null
}
