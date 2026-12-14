package io.github.beppe2880.opencodemobile.core.data.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * A stored transcript entry, decoded once: what a sync needs to know of it and the message the
 * transcript shows ([message], null for entries that show nothing). Media still refer to the
 * media cache by name ([media]); they are pointed at their files each time the transcript is
 * returned, as those files can be evicted at any time.
 */
internal class TranscriptEntry(
    val id: String,
    /** The server no longer changes it ([io.github.beppe2880.opencodemobile.core.network.MessageCodec.isSettled]). */
    val settled: Boolean,
    /** The idle marker that closes a turn. */
    val idle: Boolean,
    val message: Message?,
    val media: List<String>,
    /** Characters of its stored JSON: about what it holds in memory. */
    val weight: Int,
)

/**
 * The stored transcript of one session as [MessageCache][io.github.beppe2880.opencodemobile.core.data.cache.MessageCache]
 * held it at [revision]. [entries] is null when an entry no longer decodes.
 */
internal class DecodedTranscript(
    val serverId: String,
    val sessionId: String,
    val revision: Long?,
    val entries: List<TranscriptEntry>?,
    val olderCursor: String?,
    val updatedAt: Double?,
) {
    val weight: Long = entries?.sumOf { it.weight.toLong() } ?: 0L
}

/**
 * The decoded transcript of the chat on screen, so that a sync decodes only what it fetched
 * instead of every stored entry again.
 *
 * What is kept is bounded on purpose. One transcript at most: that of the chat opened last
 * ([open]); another chat opening, another server becoming active or the server being removed
 * drops it. It never holds more than the stored transcript (the cache's message cap) and
 * nothing at all above [maxWeight] characters of stored JSON; such a chat is decoded on every
 * sync, as before. It is only handed out for the exact revision of the stored transcript it
 * was decoded from, so it cannot outlive a change of the store it did not see.
 */
internal class OpenTranscript(private val maxWeight: Long = DEFAULT_MAX_WEIGHT) {
    private val lock = SynchronizedObject()
    private var opened: Pair<String, String>? = null
    private var kept: DecodedTranscript? = null

    /** How much work the transcripts took so far; for tests and measurements. */
    private var reads = 0L
    private var decoded = 0L
    private var mapped = 0L

    /** The chat of [sessionId] on [serverId] starts showing its transcript: only its transcript is kept from now on. */
    fun open(serverId: String, sessionId: String) = synchronized(lock) {
        opened = serverId to sessionId
        if (kept?.isOf(serverId, sessionId) == false) kept = null
    }

    /** The kept transcript of the session when it is the stored one at [revision]; null otherwise. */
    fun get(serverId: String, sessionId: String, revision: Long?): DecodedTranscript? = synchronized(lock) {
        kept?.takeIf { revision != null && it.revision == revision && it.isOf(serverId, sessionId) }
    }

    /**
     * Keeps [transcript] when it is the open chat's, readable, of a known revision and within
     * [maxWeight]. Otherwise what was kept of that session is dropped: it is older than
     * [transcript]. Whether it is still what is stored is checked when it is asked for ([get]).
     */
    fun keep(transcript: DecodedTranscript) = synchronized(lock) {
        val current = opened == (transcript.serverId to transcript.sessionId)
        val usable = transcript.entries != null && transcript.revision != null && transcript.weight <= maxWeight
        if (current && usable) {
            kept = transcript
        } else if (kept?.isOf(transcript.serverId, transcript.sessionId) == true) {
            kept = null
        }
    }

    fun forget(serverId: String, sessionId: String) = synchronized(lock) {
        if (kept?.isOf(serverId, sessionId) == true) kept = null
    }

    /** The server was removed: nothing of it stays in memory. */
    fun forgetServer(serverId: String) = synchronized(lock) {
        if (kept?.serverId == serverId) kept = null
        if (opened?.first == serverId) opened = null
    }

    /** [serverId] is the active server: a transcript kept from another one is dropped. */
    fun activeServer(serverId: String) = synchronized(lock) {
        if (kept != null && kept?.serverId != serverId) kept = null
        if (opened != null && opened?.first != serverId) opened = null
    }

    fun counted(reads: Int = 0, decoded: Int = 0, mapped: Int = 0) = synchronized(lock) {
        this.reads += reads
        this.decoded += decoded
        this.mapped += mapped
    }

    /** Entries and weight kept right now, and the work counted so far. */
    fun stats(): Stats = synchronized(lock) {
        Stats(kept?.entries?.size ?: 0, kept?.weight ?: 0L, reads, decoded, mapped)
    }

    /**
     * [keptEntries] and [keptWeight] are what is in memory now. The others count work since the
     * start: [reads] of a whole stored transcript, stored entries [decoded] from their JSON, and
     * entries (stored or fetched) [mapped] to messages.
     */
    data class Stats(val keptEntries: Int, val keptWeight: Long, val reads: Long, val decoded: Long, val mapped: Long)

    private fun DecodedTranscript.isOf(serverId: String, sessionId: String) = this.serverId == serverId && this.sessionId == sessionId

    companion object {
        /** About 16 MiB of text; a transcript of 1,000 ordinary messages is a few MiB. */
        const val DEFAULT_MAX_WEIGHT = 16L * 1024 * 1024
    }
}
