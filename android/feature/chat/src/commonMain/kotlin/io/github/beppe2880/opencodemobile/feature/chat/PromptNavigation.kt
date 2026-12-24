package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.PromptSummary

/** A prompt of the index: [id] is also the key of its transcript row once that is loaded. */
data class PromptEntry(val id: String, val text: String, val createdAt: Long, val attachments: Int = 0)

/** The index of every prompt of the chat, open in a sheet. */
data class PromptIndexState(
    /** Oldest first. */
    val entries: List<PromptEntry> = emptyList(),
    /** Pages of prompts are still being read from the server. */
    val loading: Boolean = true,
    /** The server could not list every prompt: older ones may be missing until their history is loaded. */
    val partial: Boolean = false,
)

/** A move of the transcript to the prompt row [rowKey]; the transcript scrolls each time [seq] grows. */
data class PromptJump(val rowKey: String, val seq: Int)

/** Most characters of a prompt the index and the labels show: the start is what tells prompts apart. */
internal const val PROMPT_PREVIEW_CHARS = 160

/** The start of a prompt on one line, for the index and the labels; empty for a prompt with only attachments. */
internal fun promptPreview(text: String): String {
    val line = text.trim().replace(WHITESPACE, " ")
    return if (line.length > PROMPT_PREVIEW_CHARS) line.take(PROMPT_PREVIEW_CHARS).trimEnd() + "…" else line
}

private val WHITESPACE = Regex("\\s+")

/**
 * The prompts of the index: those [server] listed (oldest first) and those the transcript holds
 * ([local], which also has the ones sent since the server was read), each once, in the order
 * they were sent. Prompts at or after [revertedFrom] are undone and left out.
 */
internal fun mergePrompts(server: List<PromptSummary>, local: List<Message.User>, revertedFrom: String?): List<PromptEntry> {
    val byId = LinkedHashMap<String, PromptEntry>()
    for (prompt in server) {
        if (revertedFrom != null && prompt.id >= revertedFrom) continue
        byId[prompt.id] = PromptEntry(prompt.id, prompt.text, prompt.createdAt, prompt.attachments)
    }
    // The transcript's own copy wins: it is the newest, and the text the row shows.
    for (message in local) byId[message.id] = PromptEntry(message.id, message.text, message.createdAt, message.attachments)
    return byId.values.sortedWith(compareBy<PromptEntry> { it.createdAt }.thenBy { it.id })
}

/** Indices of the prompt rows of [items], in order. */
internal fun promptRows(items: List<ChatItem>): IntArray {
    var count = 0
    for (item in items) if (item is ChatItem.User) count++
    val out = IntArray(count)
    var i = 0
    items.forEachIndexed { index, item -> if (item is ChatItem.User) out[i++] = index }
    return out
}

/**
 * The row before which the previous prompt is looked for, given the first visible row
 * [firstIndex] scrolled by [firstOffset] pixels. A prompt whose start is scrolled out of view
 * by more than [slackPx] is itself the previous one: a tap brings its start back.
 */
internal fun promptBoundary(items: List<ChatItem>, firstIndex: Int, firstOffset: Int, slackPx: Int): Int =
    if (items.getOrNull(firstIndex) is ChatItem.User && firstOffset > slackPx) firstIndex + 1 else firstIndex

/** The last prompt row before [boundary] in [rows] (from [promptRows]); null when none is loaded. */
internal fun previousPromptRow(rows: IntArray, boundary: Int): Int? {
    val at = lastAtOrBefore(rows, boundary - 1)
    return if (at >= 0) rows[at] else null
}

/** The first prompt row after [firstIndex], the first visible row; null when none is below. */
internal fun nextPromptRow(rows: IntArray, firstIndex: Int): Int? {
    val at = lastAtOrBefore(rows, firstIndex) + 1
    return if (at < rows.size) rows[at] else null
}

/** The prompt row at or above [index], the prompt the row at [index] answers; null above the first prompt. */
internal fun promptRowAt(rows: IntArray, index: Int): Int? {
    val at = lastAtOrBefore(rows, index)
    return if (at >= 0) rows[at] else null
}

/** How many prompts start at or above the row [index]: the number of the prompt it belongs to, 0 above the first. */
internal fun promptsUpTo(rows: IntArray, index: Int): Int = lastAtOrBefore(rows, index) + 1

/**
 * The row whose prompt counts as the one being read: the [first] visible one or, at the latest
 * content ([atLatest]), the last prompt even while the end of an earlier reply shows above it.
 */
internal fun promptAnchor(rows: IntArray, first: Int, atLatest: Boolean): Int =
    if (atLatest && rows.isNotEmpty()) maxOf(first, rows.last()) else first

/** Position in [rows] (sorted) of the last value not above [value]; -1 when every value is above it. */
private fun lastAtOrBefore(rows: IntArray, value: Int): Int {
    var low = 0
    var high = rows.size - 1
    var found = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (rows[mid] <= value) {
            found = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return found
}

/**
 * How far through [total] rows the list is, from 0 (top) to 1 (bottom), for the fast scroll
 * handle: rows are counted rather than pixels, as rows not on screen have no known height. The
 * first visible row [firstIndex] counts by the part of it scrolled out ([firstOffset] of
 * [firstSize]); [visible] rows fit on screen, so the last position starts [visible] rows from the end.
 */
internal fun scrollFraction(firstIndex: Int, firstOffset: Int, firstSize: Int, visible: Int, total: Int): Float {
    val span = (total - visible).coerceAtLeast(1)
    val partial = if (firstSize > 0) (firstOffset.toFloat() / firstSize).coerceIn(0f, 1f) else 0f
    return ((firstIndex + partial) / span).coerceIn(0f, 1f)
}

/** Where a drag of the handle to [fraction] goes: the row and how far into it, by the same count as [scrollFraction]. */
internal fun scrollTarget(fraction: Float, visible: Int, total: Int): Pair<Int, Float> {
    if (total <= 0) return 0 to 0f
    val span = (total - visible).coerceAtLeast(1)
    val position = fraction.coerceIn(0f, 1f) * span
    val index = position.toInt().coerceIn(0, total - 1)
    return index to (position - index).coerceIn(0f, 1f)
}
