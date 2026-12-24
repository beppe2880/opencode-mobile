package io.github.beppe2880.opencodemobile.core.data.files

import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.network.FileBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/** A file of the server, one ranged request per piece. */
internal class RemoteFileReader private constructor(
    override val size: Long,
    override val mime: String,
    private val etag: String?,
    private val fetch: suspend (position: Long, maxBytes: Int) -> FileBytes,
) : FileReader {

    override suspend fun read(position: Long, maxBytes: Int): ByteArray {
        if (position >= size) return ByteArray(0)
        val read = resultOf { fetch(position, maxBytes) }.getOrThrow()
        // Pieces of two versions would play as a damaged file.
        if (read.size != size || read.etag != etag) throw OpenCodeError.NotFound("The file changed while it was open")
        if (read.bytes.isEmpty()) throw OpenCodeError.Unreachable("The file was cut short")
        return read.bytes
    }

    companion object {
        /** Asks for the first byte, which tells the size, the type and the version of the file. */
        suspend fun open(fetch: suspend (position: Long, maxBytes: Int) -> FileBytes): RemoteFileReader {
            val head = fetch(0, 1)
            return RemoteFileReader(head.size, head.mime.orEmpty(), head.etag, fetch)
        }
    }
}

/** A file on this device, such as one of the media cache. */
internal class LocalFileReader(private val path: Path, override val mime: String) : FileReader {
    override val size: Long = SystemFileSystem.metadataOrNull(path)?.size ?: throw OpenCodeError.NotFound("The file is no longer on this device")

    override suspend fun read(position: Long, maxBytes: Int): ByteArray {
        if (position >= size) return ByteArray(0)
        return withContext(Dispatchers.IO) {
            SystemFileSystem.source(path).buffered().use { source ->
                source.skip(position)
                source.readByteArray(minOf(maxBytes.toLong(), size - position).toInt())
            }
        }
    }
}

/** Content already in memory, such as an inline `data:` URI. */
internal class BytesFileReader(private val bytes: ByteArray, override val mime: String) : FileReader {
    override val size: Long get() = bytes.size.toLong()

    override suspend fun read(position: Long, maxBytes: Int): ByteArray {
        if (position >= size) return ByteArray(0)
        return bytes.copyOfRange(position.toInt(), minOf(size, position + maxBytes).toInt())
    }
}
