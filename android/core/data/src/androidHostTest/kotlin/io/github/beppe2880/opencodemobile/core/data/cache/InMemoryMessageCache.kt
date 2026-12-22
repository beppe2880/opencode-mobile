package io.github.beppe2880.opencodemobile.core.data.cache

import java.util.IdentityHashMap

/**
 * [MessageCache] with the same keep/append/prepend/trim semantics as the Room implementation.
 * Tests may put transcripts in [sessions] directly: a revision names one stored object, so any
 * replacement of it is a new revision.
 */
internal class InMemoryMessageCache : MessageCache {
    val sessions = mutableMapOf<Pair<String, String>, CachedTranscript>()
    private val revisions = IdentityHashMap<CachedTranscript, Long>()
    private var last = 0L

    /** How many times a whole transcript was read. */
    var reads = 0
        private set

    override suspend fun read(serverId: String, sessionId: String): CachedTranscript {
        reads++
        val stored = sessions[serverId to sessionId] ?: return CachedTranscript()
        return stored.copy(revision = revisionOf(stored))
    }

    override suspend fun preview(serverId: String, sessionId: String, updatedAt: Long, limit: Int): List<CachedEntry> =
        sessions[serverId to sessionId]?.takeIf { it.updatedAt?.toLong() == updatedAt }?.entries.orEmpty().takeLast(limit)

    override suspend fun weight(serverId: String, sessionId: String): Long =
        sessions[serverId to sessionId]?.entries.orEmpty().sumOf { it.json.length.toLong() }

    override fun revision(serverId: String, sessionId: String): Long? = sessions[serverId to sessionId]?.let(::revisionOf)

    private fun revisionOf(stored: CachedTranscript): Long = revisions.getOrPut(stored) { ++last }

    override suspend fun write(
        serverId: String,
        sessionId: String,
        keepThrough: String?,
        newer: List<CachedEntry>,
        olderCursor: String?,
        max: Int,
        updatedAt: Double?,
    ): Long? {
        val current = sessions[serverId to sessionId]?.entries.orEmpty()
        val anchor = keepThrough?.let { id -> current.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
        val kept = anchor?.let { current.take(it + 1) }.orEmpty()
        val all = kept + newer
        val stored = CachedTranscript(
            entries = all.takeLast(max),
            olderCursor = olderCursor.takeIf { all.size <= max },
            updatedAt = updatedAt,
        )
        sessions[serverId to sessionId] = stored
        return revisionOf(stored).takeIf { keepThrough == null || anchor != null }
    }

    override suspend fun prepend(serverId: String, sessionId: String, older: List<CachedEntry>, olderCursor: String?, max: Int): Long? {
        val before = sessions[serverId to sessionId]
        val current = before ?: CachedTranscript()
        val kept = older.takeLast((max - current.entries.size).coerceAtLeast(0))
        val stored = CachedTranscript(
            entries = kept + current.entries,
            olderCursor = olderCursor.takeIf { kept.size == older.size },
            updatedAt = current.updatedAt,
        )
        sessions[serverId to sessionId] = stored
        return revisionOf(stored).takeIf { before != null }
    }

    override suspend fun clearServer(serverId: String) {
        sessions.keys.removeAll { it.first == serverId }
    }
}
