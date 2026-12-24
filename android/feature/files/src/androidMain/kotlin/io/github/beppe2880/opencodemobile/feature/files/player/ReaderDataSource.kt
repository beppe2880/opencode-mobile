package io.github.beppe2880.opencodemobile.feature.files.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.io.InterruptedIOException

/** Feeds the player from a [FileReader], one chunk in memory at a time. */
@OptIn(UnstableApi::class)
internal class ReaderDataSource(private val reader: FileReader, private val chunkBytes: Int = PLAYER_CHUNK_BYTES) : BaseDataSource(true) {
    private var uri: Uri? = null
    private var position = 0L
    private var remaining = 0L
    private var chunk = ByteArray(0)
    private var chunkOffset = 0
    private var started = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        if (dataSpec.position > reader.size) throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        position = dataSpec.position
        remaining = reader.size - position
        if (dataSpec.length != C.LENGTH_UNSET.toLong()) remaining = minOf(remaining, dataSpec.length)
        started = true
        transferStarted(dataSpec)
        return if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        if (chunkOffset == chunk.size) fill()
        val count = minOf(length, chunk.size - chunkOffset)
        chunk.copyInto(buffer, offset, chunkOffset, chunkOffset + count)
        chunkOffset += count
        remaining -= count
        bytesTransferred(count)
        return count
    }

    /** Called on the player's loading thread, which it interrupts to cancel a read. */
    private fun fill() {
        chunk = try {
            runBlocking { reader.read(position, minOf(remaining, chunkBytes.toLong()).toInt()) }
        } catch (e: InterruptedException) {
            throw InterruptedIOException().apply { initCause(e) }
        } catch (e: Exception) {
            throw e as? IOException ?: IOException(e)
        }
        if (chunk.isEmpty()) throw IOException("The file ended early")
        chunkOffset = 0
        position += chunk.size
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        chunk = ByteArray(0)
        chunkOffset = 0
        if (started) {
            started = false
            transferEnded()
        }
    }

    class Factory(private val reader: FileReader) : DataSource.Factory {
        override fun createDataSource(): DataSource = ReaderDataSource(reader)
    }
}
