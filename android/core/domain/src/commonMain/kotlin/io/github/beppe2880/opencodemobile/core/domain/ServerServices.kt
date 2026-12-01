package io.github.beppe2880.opencodemobile.core.domain

/**
 * Server model configuration as stored on the OpenCode host. The document is returned
 * pretty-printed, so unknown and plugin-defined keys survive a read.
 */
interface ServerConfigRepository {
    suspend fun modelConfig(directory: String? = null): Result<String>
}

/** A skill the server discovered on disk or in a plugin. */
data class SkillSummary(
    val id: String,
    val name: String,
    val path: String?,
    val description: String?,
    val autoinvoke: Boolean,
    val content: String,
)

interface SkillRepository {
    suspend fun list(directory: String? = null): Result<List<SkillSummary>>
}

/** One location the server has loaded and may evict. */
data class ServerLocation(val directory: String?, val sessions: Long?)

/** Diagnostics exposed by the CLI under `debug`. */
data class HeapDump(val path: String?, val pid: Long, val usedBytes: Long, val totalBytes: Long)

interface DiagnosticsRepository {
    suspend fun heapDump(directory: String? = null): Result<HeapDump>
    suspend fun locations(): Result<List<ServerLocation>>
    suspend fun evictLocation(directory: String? = null): Result<Unit>
}
