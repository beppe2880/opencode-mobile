package io.github.beppe2880.opencodemobile.core.data.cache

/** One stored transcript entry: the server message id and its wire JSON. */
internal data class CachedEntry(val id: String, val json: String)

/**
 * The stored part of a transcript: the newest [entries], oldest first, and the server cursor
 * to the history before them ([olderCursor], null when the history is complete or when older
 * entries were dropped at the cap; the repository then reads older history without the cache).
 */
internal data class CachedTranscript(
    val entries: List<CachedEntry> = emptyList(),
    val olderCursor: String? = null,
    /** The session's `time.updated` when [entries] were last synced; null when unknown. */
    val updatedAt: Double? = null,
    /**
     * Names exactly this stored content for as long as the process lives: the store gives the
     * same revision again only while nothing of the session changed ([MessageCache.revision]).
     * Null when the store cannot tell, e.g. the session changed while it was read.
     */
    val revision: Long? = null,
)

/** Local copy of session transcripts, scoped by saved server. */
internal interface MessageCache {
    /** Stored transcript of [sessionId] on [serverId]; empty when never synced. */
    suspend fun read(serverId: String, sessionId: String): CachedTranscript

    /** A bounded suffix of an existing disk snapshot, oldest first, without changing its revision. */
    suspend fun preview(serverId: String, sessionId: String, updatedAt: Long, limit: Int): List<CachedEntry> = emptyList()

    /** Characters of JSON stored for the session: about what a [read] takes in memory. */
    suspend fun weight(serverId: String, sessionId: String): Long = 0L

    /**
     * The [CachedTranscript.revision] a [read] would return now, without reading anything.
     * Null when it is unknown: never read or written in this process, dropped, or while
     * something is being stored for the session's server. A caller holding content of that
     * revision can use it instead of reading the session again.
     */
    fun revision(serverId: String, sessionId: String): Long?

    /**
     * Keeps the entries up to and including [keepThrough] (none when null), appends [newer]
     * after them and stores [olderCursor] and [updatedAt]. Beyond [max] entries the oldest are
     * dropped and the cursor is cleared, so the history ends there.
     *
     * Returns the revision of what is stored now when that is exactly the entries kept through
     * [keepThrough] followed by [newer]; null when [keepThrough] was not stored (the session
     * then holds only [newer]), the write failed or the session changed meanwhile.
     */
    suspend fun write(
        serverId: String,
        sessionId: String,
        keepThrough: String?,
        newer: List<CachedEntry>,
        olderCursor: String?,
        max: Int,
        updatedAt: Double? = null,
    ): Long?

    /**
     * Adds [older] (oldest first) before the stored entries, within [max] like [write]. Returns
     * the revision of the result, or null when the session was not stored anymore (it then
     * holds only [older]), the write failed or the session changed meanwhile.
     */
    suspend fun prepend(serverId: String, sessionId: String, older: List<CachedEntry>, olderCursor: String?, max: Int): Long?

    /** Forgets every transcript of [serverId], e.g. when the server is removed. */
    suspend fun clearServer(serverId: String)
}
