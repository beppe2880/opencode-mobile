package io.github.beppe2880.opencodemobile.core.data.cache

import kotlinx.io.files.Path
import java.nio.file.Files

internal class InMemoryMediaIndex : MediaIndex {
    val files = linkedMapOf<String, MediaFileEntity>()

    override suspend fun add(files: List<MediaFileEntity>) = files.forEach { this.files[it.name] = it }
    override suspend fun touch(names: List<String>, now: Long) = names.forEach { name -> files[name]?.let { files[name] = it.copy(usedAt = now) } }
    override suspend fun totalBytes(): Long = files.values.sumOf { it.bytes }
    override suspend fun leastRecentlyUsed(limit: Int): List<MediaFileEntity> = files.values.sortedBy { it.usedAt }.take(limit)
    override suspend fun names(): Set<String> = files.keys.toSet()
    override suspend fun remove(names: List<String>) = names.forEach { files.remove(it) }
}

/** A media cache in a new temporary folder. */
internal fun testMediaCache(
    index: MediaIndex = InMemoryMediaIndex(),
    maxBytes: Long = FileMediaCache.DEFAULT_MAX_BYTES,
    clock: () -> Long = { 0L },
): FileMediaCache = FileMediaCache(Path(Files.createTempDirectory("media").toString()), index, maxBytes, clock)
