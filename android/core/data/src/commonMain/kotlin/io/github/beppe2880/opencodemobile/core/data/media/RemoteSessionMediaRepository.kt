package io.github.beppe2880.opencodemobile.core.data.media

import io.github.beppe2880.opencodemobile.api.models.SessionAssetOrder
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.files.fileLocation
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaIndex
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaItem
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRef
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRepository
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/**
 * The media of a session: the server's index where it has one (`experimental.session.asset`,
 * behind its `session_asset` flag), and the content of each item read into the media cache
 * shared with the transcripts, so what was read once opens again without the server.
 */
internal class RemoteSessionMediaRepository(
    private val clients: OpenCodeClients,
    private val chat: ChatRepository,
    private val media: FileMediaCache,
) : SessionMediaRepository {

    override suspend fun serverMedia(sessionId: String): Result<List<SessionMediaItem>?> = resultOf {
        val api = clients.active().sessions
        val items = ArrayList<SessionMediaItem>()
        var cursor: String? = null
        repeat(MAX_PAGES) {
            val response = try {
                awaitBody { api.experimentalSessionAsset(sessionId, order = SessionAssetOrder.ASC, limit = PAGE_SIZE.toString(), cursor = cursor) }
            } catch (e: OpenCodeError) {
                // An older server has no such route (404), and a newer one answers 503 while the
                // index is turned off: the transcript is read instead. Only a lost connection or
                // rejected credentials are failures. A page failing after the first one would leave
                // the older media out, so the transcript is read then too.
                if (e is OpenCodeError.Unreachable || e is OpenCodeError.Unauthorized || e is OpenCodeError.AccessBlocked) throw e
                return@resultOf null
            }
            response.`data`.mapTo(items) { it.toDomain() }
            cursor = response.cursor.next ?: return@resultOf items
        }
        // More pages than read: an incomplete index would hide media the transcript still shows.
        null
    }

    override suspend fun content(sessionId: String, directory: String, item: SessionMediaItem): Result<String?> = resultOf {
        if (item.isLocal) return@resultOf item.uri
        when (val ref = item.ref) {
            null, is SessionMediaRef.Web -> null
            is SessionMediaRef.Prompt -> chat.messageImages(sessionId, item.messageId).getOrThrow().getOrNull(ref.index)
            is SessionMediaRef.Tool -> chat.toolFileData(sessionId, directory, item.messageId, ref.callId).getOrThrow().getOrNull(ref.index)
                ?: item.path?.let { readFile(directory, it, item.mime) }
            is SessionMediaRef.Blob -> try {
                readBlob(ref.blobId, item.mime)
            } catch (e: OpenCodeError.NotFound) {
                // The blob is gone: the file it was read from may still be there.
                ref.path?.let { readFile(directory, it, item.mime) } ?: throw e
            }
            is SessionMediaRef.ServerFile -> readFile(directory, ref.path, item.mime)
        }
    }

    private suspend fun readBlob(blobId: String, mime: String): String? {
        val (name, type) = clients.active().downloadBlob(blobId, media, MAX_BYTES)
        return cached(name, mime.ifBlank { type.orEmpty() })
    }

    /** A file of the server, whole, into the media cache; null when it is larger than [MAX_FILE_BYTES]. */
    private suspend fun readFile(directory: String, path: String, mime: String): String? {
        val (location, relative) = fileLocation(directory, path)
        val read = clients.active().readFile(location, relative, MAX_FILE_BYTES)
        if (read.size > read.bytes.size || read.bytes.isEmpty()) return null
        val name = withContext(Dispatchers.IO) {
            val sink = media.begin()
            try {
                sink.write(read.bytes, 0, read.bytes.size)
                sink.commit()
            } catch (e: Throwable) {
                sink.discard()
                throw e
            }
        }
        val type = mime.ifBlank { read.mime.orEmpty().takeUnless { it == "application/octet-stream" } ?: SessionMediaIndex.mimeOf(path) }
        return cached(name, type)
    }

    /** The cache file [name] as a [CachedMedia] URI with its absolute path, recorded so it is kept and evicted like the others. */
    private suspend fun cached(name: String, mime: String): String? {
        media.settle()
        val path = media.resolve(listOf(name))[name] ?: return null
        return CachedMedia.uri(mime, path)
    }

    private companion object {
        const val PAGE_SIZE = 200
        const val MAX_PAGES = 25

        /** Videos can be long: a blob is streamed to the cache up to this size. */
        const val MAX_BYTES = 200L * 1024 * 1024

        /** The file API is read into memory first. */
        const val MAX_FILE_BYTES = 32 * 1024 * 1024
    }
}
