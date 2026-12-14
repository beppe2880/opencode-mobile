package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef

/**
 * Turn boundaries of a transcript, oldest first: [message] is how many messages come before
 * the boundary and [count] how many rows they make. The rows before a boundary depend only on
 * the messages before it (and on how the rows are built), never on what follows.
 */
internal class TurnBoundaries {
    var size = 0
        private set
    private var messages = IntArray(8)
    private var counts = IntArray(8)

    fun message(position: Int): Int = messages[position]
    fun count(position: Int): Int = counts[position]

    fun add(message: Int, count: Int) {
        if (size == messages.size) {
            messages = messages.copyOf(size * 2)
            counts = counts.copyOf(size * 2)
        }
        messages[size] = message
        counts[size] = count
        size++
    }

    /** Keeps the oldest [kept] boundaries. */
    fun truncate(kept: Int) {
        size = kept
    }

    fun clear() = truncate(0)
}

/**
 * The rows of one chat, built again whenever its transcript changes. While an answer streams,
 * only the open turn changes: the rows of the turns closed before it are kept from the build
 * before, so one delta costs the open turn and not the whole conversation.
 *
 * Nothing is assumed about what changed. Every build compares the messages with those of the
 * build before, and keeps the rows up to the last turn boundary before the first difference;
 * the rest goes through [ChatItemsBuilder]. A change of an old message (a sync, an undo, an
 * older page, images arriving), of a setting or of the model names builds everything again. The
 * result always equals [ChatItemsBuilder.build] on the same input.
 *
 * Not thread-safe: one chat builds its rows from one thread.
 */
class ChatItemsMemo {
    private var messages: List<Message> = emptyList()
    private var items: List<ChatItem> = emptyList()
    private val boundaries = TurnBoundaries()
    private val found = TurnBoundaries()
    private var showReasoning = false
    private var groupActivity = false
    private var groupThoughts = false
    private var legacyTurns = false
    private var labels: Any? = null

    /** Messages whose rows the last [build] kept from the build before; zero when it built everything. */
    var reusedMessages = 0
        private set

    /**
     * Same result as [ChatItemsBuilder.build]. [labels] is what [modelLabel] reads its names
     * from: rows built with other [labels] are not kept, as their footers name the models.
     *
     * [messages] is kept to compare the next transcript with, so it must not change after the
     * call. The same list passed again could have: it is built entirely.
     */
    fun build(
        messages: List<Message>,
        running: Boolean,
        showReasoning: Boolean,
        modelLabel: (ModelRef) -> ModelLabel,
        labels: Any?,
        groupActivity: Boolean = false,
        groupThoughts: Boolean = false,
    ): List<ChatItem> {
        val legacyTurns = ChatItemsBuilder.legacyTurns(messages)
        val sameRules = showReasoning == this.showReasoning && groupActivity == this.groupActivity &&
            groupThoughts == this.groupThoughts && legacyTurns == this.legacyTurns && labels == this.labels
        val kept = if (sameRules && messages !== this.messages) lastUnchangedBoundary(messages, legacyTurns) else -1
        val from = if (kept < 0) 0 else boundaries.message(kept)
        val keptRows = if (kept < 0) 0 else boundaries.count(kept)
        val before = items

        found.clear()
        val rows = ChatItemsBuilder.buildRows(
            messages = messages,
            running = running,
            showReasoning = showReasoning,
            modelLabel = modelLabel,
            from = from,
            before = if (keptRows > 0) before[keptRows - 1] else null,
            legacyTurns = legacyTurns,
            boundaries = found,
        )

        val out = ArrayList<ChatItem>(keptRows + rows.size)
        for (i in 0 until keptRows) out += before[i]
        boundaries.truncate(kept + 1)
        // A boundary ends on a row no grouping merges with the next one, so the rows between
        // two boundaries group on their own exactly as they do in the whole list.
        var start = 0
        for (i in 0 until found.size) {
            val end = found.count(i)
            group(rows, start, end, groupActivity, groupThoughts, out)
            start = end
            // A session without idle markers passes the kept boundary again at its first message.
            if (found.message(i) > from) boundaries.add(found.message(i), out.size)
        }
        group(rows, start, rows.size, groupActivity, groupThoughts, out)

        this.messages = messages
        this.items = out
        this.showReasoning = showReasoning
        this.groupActivity = groupActivity
        this.groupThoughts = groupThoughts
        this.legacyTurns = legacyTurns
        this.labels = labels
        reusedMessages = from
        return out
    }

    /**
     * The newest boundary with only unchanged messages before it, or -1. Messages are the same
     * when they are the same object or equal; an equal message makes equal rows.
     */
    private fun lastUnchangedBoundary(messages: List<Message>, legacyTurns: Boolean): Int {
        if (boundaries.size == 0) return -1
        val old = this.messages
        // Nothing after the newest boundary is kept, so nothing after it needs comparing.
        val limit = minOf(old.size, messages.size, boundaries.message(boundaries.size - 1))
        var same = 0
        while (same < limit) {
            val a = old[same]
            val b = messages[same]
            if (a !== b && a != b) break
            same++
        }
        var position = boundaries.size - 1
        while (position >= 0) {
            val index = boundaries.message(position)
            // Without idle markers a turn only closes where a prompt follows it.
            val closed = !legacyTurns || messages.getOrNull(index).let { it is Message.User || it is Message.Synthetic }
            if (index <= same && closed) return position
            position--
        }
        return -1
    }

    private fun group(
        rows: List<ChatItem>,
        start: Int,
        end: Int,
        groupActivity: Boolean,
        groupThoughts: Boolean,
        out: MutableList<ChatItem>,
    ) {
        if (start >= end) return
        if (!groupActivity && !groupThoughts) {
            for (i in start until end) out += rows[i]
            return
        }
        val segment = rows.subList(start, end)
        val thoughts = if (groupThoughts) ChatItemsBuilder.groupThoughts(segment) else segment
        out += if (groupActivity) ChatItemsBuilder.groupActivity(thoughts) else thoughts
    }
}
