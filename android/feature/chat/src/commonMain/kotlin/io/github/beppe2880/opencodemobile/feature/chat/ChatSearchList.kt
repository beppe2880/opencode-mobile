package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Stable
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.ui.text.searchRanges

/** Who or what wrote the text of a match, the label of its row in the list of matches. */
internal enum class SearchRowKind { User, Assistant, Thought, Tool, Error, Notice, Shell }

/**
 * One row of the list of matches: [kind] (and the [tool] title for a tool), a one-line [snippet]
 * around the match with the match at [highlight], and when its message was written ([time]).
 */
internal data class SearchListRow(
    val kind: SearchRowKind,
    val tool: String?,
    val snippet: String,
    val highlight: IntRange,
    val time: Long,
)

/**
 * The list of matches of "search in chat", open while its sheet is: the messages the search read
 * (shown or not yet) so each row can be built from its match, and only when it is drawn. With
 * thousands of matches only the rows on screen are built; the texts of a message are built once
 * and kept while it is the same instance, shared with the list a newer count makes ([refresh]).
 *
 * Read on the main thread only, like the rows that draw it.
 */
@Stable
class ChatSearchList internal constructor(
    private val messages: Map<String, Message>,
    private val needle: String,
    private val showReasoning: Boolean,
    private val directory: String,
    private val cache: HashMap<String, MessageTexts> = HashMap(),
) {
    internal class MessageTexts(val message: Message, val texts: Map<SearchTarget, String>) {
        val ranges = HashMap<SearchTarget, List<IntRange>>()
    }

    /** The same list over newer [messages] (a streamed update, a page of history), keeping its work. */
    internal fun refresh(messages: Map<String, Message>): ChatSearchList {
        if (cache.size > MAX_CACHED) cache.keys.retainAll(messages.keys)
        return ChatSearchList(messages, needle, showReasoning, directory, cache)
    }

    /** The row of [match]; null when its message or text is gone (the count is about to change). */
    internal fun row(match: ChatSearchMatch): SearchListRow? {
        val message = messages[match.messageId] ?: return null
        val entry = cache[message.id]?.takeIf { it.message === message }
            ?: MessageTexts(message, searchTexts(message, showReasoning, directory).toMap()).also {
                if (cache.size >= MAX_CACHED) cache.clear()
                cache[message.id] = it
            }
        val text = entry.texts[match.target] ?: return null
        val range = entry.ranges.getOrPut(match.target) { searchRanges(text, needle) }.getOrNull(match.occurrence) ?: return null
        val (snippet, highlight) = searchSnippet(text, range.first, range.last - range.first + 1)
        val field = match.target.field
        val tool = if (field in TOOL_FIELDS) entry.texts[SearchTarget(match.target.key, SearchField.ToolName)] else null
        return SearchListRow(kindOf(field), tool, snippet, highlight, message.createdAt)
    }

    private companion object {
        /** Messages whose texts are kept; past it the oldest work is dropped. */
        const val MAX_CACHED = 256
        val TOOL_FIELDS = setOf(SearchField.ToolName, SearchField.ToolArgument, SearchField.ToolOutput, SearchField.ToolError)
    }
}

private fun kindOf(field: SearchField): SearchRowKind = when (field) {
    SearchField.UserText -> SearchRowKind.User
    SearchField.Text -> SearchRowKind.Assistant
    SearchField.Reasoning -> SearchRowKind.Thought
    SearchField.ToolName, SearchField.ToolArgument, SearchField.ToolOutput, SearchField.ToolError -> SearchRowKind.Tool
    SearchField.Error -> SearchRowKind.Error
    SearchField.Notice -> SearchRowKind.Notice
    SearchField.ShellCommand, SearchField.ShellOutput -> SearchRowKind.Shell
}

/** Characters of context kept before a match in its snippet. */
internal const val SNIPPET_BEFORE = 32

/** Characters of context kept after a match in its snippet; the row cuts it to its width. */
internal const val SNIPPET_AFTER = 120

/**
 * A one-line snippet of [text] around the match at [start] of [length] characters: a little context
 * before it (from a word start, "…" when cut), the match, then what follows; every run of spaces
 * and line breaks becomes one space. Returns the snippet and the match's range in it.
 */
internal fun searchSnippet(text: String, start: Int, length: Int): Pair<String, IntRange> {
    val end = (start + length).coerceAtMost(text.length)
    var from = (start - SNIPPET_BEFORE).coerceAtLeast(0)
    if (from > 0) {
        // Start at a word: after the first space of the cut context, when there is one.
        val space = (from until start).firstOrNull { text[it].isWhitespace() }
        if (space != null) from = space + 1
    }
    val to = (end + SNIPPET_AFTER).coerceAtMost(text.length)
    val out = StringBuilder(to - from + 2)
    if (from > 0) out.append('…')
    var first = -1
    var last = -1
    var space = false
    for (i in from until to) {
        val c = text[i]
        val inMatch = i in start until end
        if (c.isWhitespace() && !inMatch) {
            space = true
            continue
        }
        if (space && out.isNotEmpty() && out.last() != '…') out.append(' ')
        space = false
        if (i == start) first = out.length
        // Inside the match a line break still reads as a space.
        out.append(if (c.isWhitespace()) ' ' else c)
        if (i == end - 1) last = out.length - 1
    }
    if (to < text.length) out.append('…')
    if (first < 0) return out.toString() to IntRange.EMPTY
    return out.toString() to (first..last)
}
