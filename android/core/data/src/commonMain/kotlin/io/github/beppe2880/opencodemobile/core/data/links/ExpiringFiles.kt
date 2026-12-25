package io.github.beppe2880.opencodemobile.core.data.links

import io.github.beppe2880.opencodemobile.core.data.nowMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/** Small answers kept in the cache folder [directory], each with the time it should be asked again. */
internal class ExpiringFiles(private val directory: Path, private val clock: () -> Long = ::nowMillis) {
    /** An empty [bytes] remembers that there is nothing. */
    class Entry(val bytes: ByteArray, val fresh: Boolean)

    suspend fun read(name: String): Entry? = quietly {
        val path = Path(directory, name)
        if (!SystemFileSystem.exists(path)) return@quietly null
        SystemFileSystem.source(path).buffered().use { source ->
            val expires = source.readLong()
            Entry(source.readByteArray(), clock() < expires)
        }
    }

    suspend fun write(name: String, bytes: ByteArray, lifetimeMs: Long) {
        quietly {
            SystemFileSystem.createDirectories(directory)
            val files = SystemFileSystem.list(directory)
            // The folder only holds what can be asked again: past the limit it starts over.
            if (files.size >= MAX_FILES) files.forEach { SystemFileSystem.delete(it, mustExist = false) }
            val partial = Path(directory, "$name.tmp")
            SystemFileSystem.sink(partial).buffered().use { sink ->
                sink.writeLong(clock() + lifetimeMs)
                sink.write(bytes)
            }
            SystemFileSystem.atomicMove(partial, Path(directory, name))
        }
    }

    /** A failing disk only costs a new request. */
    private suspend fun <T> quietly(block: () -> T): T? = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val MAX_FILES = 600
    }
}
