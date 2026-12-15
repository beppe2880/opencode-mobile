package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * What a chat showed at its end when the user left it: its newest rows, which the next visit
 * shows at once while the stored transcript is read and synced. It is a preview only. The
 * transcript, its paging and its sync never start from it: they read the stored transcript.
 *
 * [rows] are rows of the chat's own list, taken from its end, so they are exactly what the
 * whole transcript shows there (a footer still sums its whole turn). They come from at most
 * [RecentChats.PREVIEW_MESSAGES] messages and hold nothing else of the transcript: no message
 * list, no row before them, no image or file content.
 */
class RecentChat internal constructor(
    /** Oldest first. */
    val rows: List<ChatItem>,
    /** How many messages [rows] come from. */
    val messages: Int,
    /** About the bytes [rows] and [labels] hold in memory. */
    val weight: Long,
    /** The session's `time.updated` as known when the chat was left; the preview is of no use once it moved. */
    val updatedAt: Long?,
    val showReasoning: Boolean,
    val groupActivity: Boolean,
    val groupThoughts: Boolean,
    /** Names of the models of [rows], by [ModelRef.key]: the footers keep them until the catalog is read. */
    val labels: Map<String, ModelLabel>,
    val context: ContextUsage?,
) {
    /** True when [rows] are built the way the chat builds them now, for the session as it is known now. */
    fun isCurrent(updatedAt: Long?, showReasoning: Boolean, groupActivity: Boolean, groupThoughts: Boolean): Boolean =
        updatedAt != null && updatedAt == this.updatedAt && showReasoning == this.showReasoning &&
            groupActivity == this.groupActivity && groupThoughts == this.groupThoughts

    companion object {
        /**
         * The newest rows of [items] within the limits, or null when not even the newest row
         * fits: a single giant message, or one that carries the content of an image or file.
         * Rows are taken whole from the end until the next one would pass [maxMessages]
         * messages, [maxWeight] in all or [maxRowWeight] on its own.
         *
         * [messages] are those [items] were built from; only the models of the newest ones
         * are read, for [labels].
         */
        internal fun of(
            items: List<ChatItem>,
            showReasoning: Boolean,
            groupActivity: Boolean,
            groupThoughts: Boolean,
            updatedAt: Long? = null,
            messages: List<Message> = emptyList(),
            modelLabel: (ModelRef) -> ModelLabel? = { null },
            context: ContextUsage? = null,
            maxMessages: Int = RecentChats.PREVIEW_MESSAGES,
            maxWeight: Long = RecentChats.PREVIEW_MAX_WEIGHT,
            maxRowWeight: Long = RecentChats.PREVIEW_MAX_ROW_WEIGHT,
        ): RecentChat? {
            val ids = HashSet<String>()
            val ofRow = ArrayList<String>()
            val added = HashSet<String>()
            var weight = 0L
            var from = items.size
            for (index in items.indices.reversed()) {
                val item = items[index]
                val rowWeight = item.previewWeight()
                if (rowWeight < 0 || rowWeight > maxRowWeight || weight + rowWeight > maxWeight) break
                ofRow.clear()
                added.clear()
                item.messageIds(ofRow)
                for (id in ofRow) if (id !in ids) added += id
                if (ids.size + added.size > maxMessages) break
                ids += added
                weight += rowWeight
                from = index
            }
            if (from == items.size) return null
            // Copied: a view of the list would keep every row of the transcript in memory.
            val rows = ArrayList<ChatItem>(items.size - from)
            for (index in from until items.size) rows += items[index]
            val labels = HashMap<String, ModelLabel>()
            var left = ids.size
            for (index in messages.indices.reversed()) {
                if (left == 0) break
                val message = messages[index]
                if (message.id !in ids) continue
                left--
                if (message !is Message.Assistant || message.model.key in labels) continue
                val label = modelLabel(message.model) ?: continue
                val labelWeight = ROW_OVERHEAD + BYTES_PER_CHAR * (message.model.key.length + label.name.length + label.provider.length)
                // The rows come first: a name that no longer fits is left out, and shows once the catalog is read.
                if (weight + labelWeight > maxWeight) continue
                labels[message.model.key] = label
                weight += labelWeight
            }
            return RecentChat(rows, ids.size, weight, updatedAt, showReasoning, groupActivity, groupThoughts, labels, context)
        }
    }
}

/**
 * The chats opened last, for as long as the app runs (one instance per app): at most
 * [maxChats] of them, the one on screen included, each with the [RecentChat] it left. Together
 * the previews stay within [maxWeight], whatever their number: room is made before a preview
 * is kept, starting from the chat used least recently, so the limit is never passed first.
 *
 * Chats are told apart by server and session: the same session id on two servers is two chats.
 * Nothing here is needed to show a chat correctly. A chat without a preview reads its stored
 * transcript as it always did, so a preview can be dropped at any time: when an event of its
 * session arrives or may have been missed ([onSessionEvent], [onConnected]) or when the system
 * is short of memory ([onMemoryPressure]).
 */
class RecentChats(private val maxChats: Int = MAX_CHATS, private val maxWeight: Long = MAX_WEIGHT) : SessionEventObserver {
    private data class Key(val serverId: String, val sessionId: String)

    private val lock = SynchronizedObject()

    // Least recently used first; a chat without a preview still counts as one.
    private val chats = LinkedHashMap<Key, RecentChat?>()
    private val awaitingRefresh = mutableSetOf<Key>()

    /** A known empty slot may be an invalidation. Do not revive it from older disk data. */
    fun contains(serverId: String, sessionId: String): Boolean = synchronized(lock) { Key(serverId, sessionId) in chats }
    private var weight = 0L

    /**
     * The chat is on screen: it becomes the most recent one, and the least recent one beyond
     * [maxChats] is forgotten. Returns the preview it left at its last visit, if still kept.
     * The preview is handed over: while the chat is open it has its whole transcript, and it
     * leaves a new preview when it closes ([keep]).
     */
    fun open(serverId: String, sessionId: String): RecentChat? = synchronized(lock) {
        val key = Key(serverId, sessionId)
        val pending = key in awaitingRefresh
        val kept = take(key)
        chats[key] = null
        trim(maxChats)
        kept.takeUnless { pending }
    }

    /**
     * The chat leaves the screen showing [preview] (null when it has nothing safe to show
     * again). A preview heavier than everything that may be kept is not kept at all.
     */
    fun keep(serverId: String, sessionId: String, preview: RecentChat?) {
        synchronized(lock) {
            val key = Key(serverId, sessionId)
            take(key)
            val kept = preview?.takeIf { it.weight <= maxWeight }
            if (kept != null) {
                // Before it is kept, so the total never passes the limit.
                lighten(maxWeight - kept.weight)
                weight += kept.weight
            }
            chats[key] = kept
            trim(maxChats)
        }
    }

    /** Keep the rows through a gap, but don't show them until the list has caught up. */
    override fun onConnected(serverId: String) {
        synchronized(lock) {
            for ((key, preview) in chats) if (key.serverId == serverId && preview != null) awaitingRefresh += key
        }
    }

    override fun onSessionsRead(serverId: String, sessions: List<Session>) {
        synchronized(lock) {
            // A filtered or paginated response says nothing about a missing session.
            for ((key, preview) in chats) {
                if (key.serverId != serverId || preview == null) continue
                val session = sessions.firstOrNull { it.id == key.sessionId } ?: continue
                awaitingRefresh.remove(key)
                if (session.updatedAt != preview.updatedAt || session.revertMessageId != null) {
                    weight -= preview.weight
                    chats[key] = null
                }
            }
        }
    }

    /**
     * An event of a session, from the stream itself: it reaches here whichever screen is open.
     * All but those that leave the transcript as it is (a rename, archiving, a view mark).
     */
    override fun onSessionEvent(serverId: String, event: ServerEvent.SessionScoped) {
        when {
            event is ServerEvent.SessionChanged && event.deleted -> forget(serverId, event.sessionId)
            event is ServerEvent.Viewed -> Unit
            event is ServerEvent.SessionChanged && event.relocation == null && event.change.keepsTranscript() -> Unit
            else -> invalidate(serverId, event.sessionId)
        }
    }

    private fun ServerEvent.SessionChange?.keepsTranscript(): Boolean = this is ServerEvent.SessionChange.Renamed ||
        this == ServerEvent.SessionChange.Archived || this == ServerEvent.SessionChange.Unarchived || this == ServerEvent.SessionChange.Metadata

    /** Something changed the session, or may have: what it showed is not its end anymore. */
    fun invalidate(serverId: String, sessionId: String) {
        synchronized(lock) {
            val key = Key(serverId, sessionId)
            if (chats[key] == null) return
            weight -= chats[key]?.weight ?: 0L
            chats[key] = null
        }
    }

    /** The session was deleted: nothing of it is shown again. */
    fun forget(serverId: String, sessionId: String) {
        synchronized(lock) { take(Key(serverId, sessionId)) }
    }

    /** Only [serverIds] are saved servers: the chats of any other one are forgotten. */
    fun retainServers(serverIds: Set<String>) {
        synchronized(lock) { chats.keys.filter { it.serverId !in serverIds }.forEach(::take) }
    }

    /**
     * The system is short of memory. Every preview is dropped when it is [critical]; otherwise
     * those of the chats used least recently, down to half of the chats and of the weight. The
     * chats open from their stored transcripts, as they do without a preview.
     */
    fun onMemoryPressure(critical: Boolean) {
        synchronized(lock) {
            if (critical) {
                chats.clear()
                awaitingRefresh.clear()
                weight = 0L
            } else {
                trim(maxChats / PRESSURE_DIVISOR)
                lighten(maxWeight / PRESSURE_DIVISOR)
            }
        }
    }

    /** Chats remembered, how many of them have a preview, and the weight, messages and rows of those previews. */
    fun stats(): Stats = synchronized(lock) {
        val previews = chats.values.filterNotNull()
        Stats(chats.size, previews.size, weight, previews.sumOf { it.messages }, previews.sumOf { it.rows.size })
    }

    data class Stats(val chats: Int, val previews: Int, val weight: Long, val messages: Int, val rows: Int)

    /** Removes the chat and returns the preview it had. */
    private fun take(key: Key): RecentChat? {
        awaitingRefresh.remove(key)
        val kept = chats.remove(key)
        weight -= kept?.weight ?: 0L
        return kept
    }

    /** Forgets the chats used least recently beyond [count]. */
    private fun trim(count: Int) {
        while (chats.size > count) take(chats.keys.first())
    }

    /** Drops the previews of the chats used least recently until they weigh [limit] at most; the chats stay remembered. */
    private fun lighten(limit: Long) {
        if (weight <= limit) return
        for (entry in chats.entries) {
            val preview = entry.value ?: continue
            weight -= preview.weight
            entry.setValue(null)
            if (weight <= limit) return
        }
    }

    companion object {
        /** Chats remembered at most, the one on screen included. */
        const val MAX_CHATS = 10

        /**
         * Messages whose rows a preview holds at most. Measured for issue #433: eight fill a
         * phone screen also when the answers are short, where five fill about half of it; a
         * preview of eight ordinary messages holds 25 to 40 KiB.
         */
        const val PREVIEW_MESSAGES = 8

        /** Bytes one preview holds at most; with heavier newest rows the preview is shorter. */
        const val PREVIEW_MAX_WEIGHT = 128L * 1024

        /** A row above this is not kept, nor any row before it: a single giant message or tool group. */
        const val PREVIEW_MAX_ROW_WEIGHT = 96L * 1024

        /** Bytes all previews hold together at most. */
        const val MAX_WEIGHT = 1024L * 1024

        /** Under memory pressure that is not critical, the limits are divided by this. */
        const val PRESSURE_DIVISOR = 2
    }
}

/** What a row costs to keep beside its text: its object, its key and the list slot. */
private const val ROW_OVERHEAD = 64L

/** A character takes one byte or two in memory, by its script: two are counted, so the limits hold for any text. */
private const val BYTES_PER_CHAR = 2L

private fun String?.bytes(): Long = if (this == null) 0L else BYTES_PER_CHAR * length

/** A `data:` URI that carries its content; what the media cache holds is referred to by name. */
private fun String?.carriesContent(): Boolean {
    if (this == null || !startsWith("data:", ignoreCase = true)) return false
    val comma = indexOf(',')
    return comma >= 0 && comma < length - 1
}

private fun ImageAttachment.previewWeight(): Long = if (dataUri.carriesContent()) -1 else name.bytes() + mime.bytes() + dataUri.bytes()

private fun Part.Tool.previewWeight(): Long {
    var weight = ROW_OVERHEAD + callId.bytes() + name.bytes() + input.bytes() + output.bytes() + error.bytes()
    for ((key, value) in metadata) weight += key.bytes() + value.bytes()
    for (diff in diffs) weight += ROW_OVERHEAD + diff.path.bytes() + diff.status.bytes() + diff.patch.bytes()
    for (file in files) {
        if (file.hasInlinePayload) return -1
        weight += ROW_OVERHEAD + file.uri.bytes() + file.mime.bytes() + file.name.bytes()
    }
    return weight
}

/**
 * About the bytes the row holds in memory; negative when it carries the content of an image
 * or file, which is never kept between visits.
 */
internal fun ChatItem.previewWeight(): Long {
    var weight = ROW_OVERHEAD + key.bytes()
    when (this) {
        is ChatItem.User -> {
            weight += text.bytes()
            for (file in files) weight += file.bytes()
            for (image in images) weight += image.previewWeight().also { if (it < 0) return -1 }
        }
        is ChatItem.Text -> weight += text.bytes()
        is ChatItem.Reasoning -> weight += text.bytes()
        is ChatItem.Thoughts -> for (thought in thoughts) weight += thought.previewWeight()
        is ChatItem.Tools -> {
            for (tool in tools) weight += tool.previewWeight().also { if (it < 0) return -1 }
            for (owner in owners) weight += owner.bytes()
            // Their files are those of the tools, counted above.
            weight += media.size * ROW_OVERHEAD
        }
        is ChatItem.Error -> weight += text.bytes()
        is ChatItem.Notice -> weight += text.bytes()
        is ChatItem.Shell -> weight += command.bytes() + output.bytes() + status.bytes() + exit.bytes()
        is ChatItem.Footer -> weight += agent.bytes() + model.bytes() + provider.bytes() + copyText.bytes()
        is ChatItem.Working -> Unit
        is ChatItem.Activity -> for (entry in entries) weight += entry.previewWeight().also { if (it < 0) return -1 }
    }
    return weight
}

/** Adds the ids of the messages the row comes from to [into]; a group names each of its messages. */
internal fun ChatItem.messageIds(into: MutableList<String>) {
    when (this) {
        is ChatItem.User, is ChatItem.Notice, is ChatItem.Shell -> into += key
        is ChatItem.Text, is ChatItem.Reasoning -> into += key.substringBeforeLast('/')
        is ChatItem.Thoughts -> thoughts.forEach { it.messageIds(into) }
        is ChatItem.Tools -> if (owners.isEmpty()) into += key.removePrefix("tools-").substringBefore('/') else into += owners
        is ChatItem.Error -> into += key.removeSuffix("/error")
        is ChatItem.Footer -> into += key.removePrefix("footer-")
        is ChatItem.Working -> Unit
        is ChatItem.Activity -> entries.forEach { it.messageIds(into) }
    }
}
