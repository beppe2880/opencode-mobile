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
 * The list of matches of "search in chat", open while its sheet is. Each row is built from its
 * match, and only when it is drawn: from the transcript's message ([messages]) or from the light
 * index of the history the transcript does not show ([history]), never from raw pages. With
 * thousands of matches only the rows on screen are built; the texts of a message are built once and
 * kept while they are the same, shared with the list a newer count makes ([refresh]).
 *
 * Read on the main thread only, like the rows that draw it.
 */
@Stable
class ChatSearchList internal constructor(
    private val messages: Map<String, Message>,
    private val history: Map<String, ChatSearchHistory.Entry>,
    private val needle: String,
    private val showReasoning: Boolean,
    private val directory: String,
    private val cache: HashMap<String, MessageTexts> = HashMap(),
) {
    /** The texts of one message, kept while [owner] (its message, or its texts in the index) is the same. */
    internal class MessageTexts(val owner: Any, val texts: Map<SearchTarget, String>) {
        val ranges = HashMap<SearchTarget, List<IntRange>>()
    }

    /** The same list over newer [messages] and [history] (a streamed update, a page of history), keeping its work. */
    internal fun refresh(messages: Map<String, Message>, history: Map<String, ChatSearchHistory.Entry>): ChatSearchList {
        if (cache.size > MAX_CACHED) cache.keys.retainAll(messages.keys + history.keys)
        return ChatSearchList(messages, history, needle, showReasoning, directory, cache)
    }

    /** The row of [match]; null when its message or text is gone (the count is about to change). */
    internal fun row(match: ChatSearchMatch): SearchListRow? {
        val message = messages[match.messageId]
        if (message != null) {
            val entry = texts(match.messageId, message) { searchTexts(message, showReasoning, directory).toMap() }
            return searchListRow(entry.texts, match, needle, message.createdAt, entry.ranges)
        }
        val indexed = history[match.messageId] ?: return null
        indexed.rows?.let { return it[match] }
        val kept = indexed.texts ?: return null
        val entry = texts(match.messageId, kept) { kept.toMap() }
        return searchListRow(entry.texts, match, needle, indexed.createdAt, entry.ranges)
    }

    private fun texts(id: String, owner: Any, build: () -> Map<SearchTarget, String>): MessageTexts =
        cache[id]?.takeIf { it.owner === owner } ?: MessageTexts(owner, build()).also {
            if (cache.size >= MAX_CACHED) cache.clear()
            cache[id] = it
        }

    private companion object {
        /** Messages whose texts are kept; past it the oldest work is dropped. */
        const val MAX_CACHED = 256
    }
}

/**
 * The row of [match] in the list of matches, from the [texts] of its message written at [time];
 * null when its text is gone. [ranges] keeps the match ranges found per text between rows.
 */
internal fun searchListRow(
    texts: Map<SearchTarget, String>,
    match: ChatSearchMatch,
    needle: String,
    time: Long,
    ranges: HashMap<SearchTarget, List<IntRange>> = HashMap(),
): SearchListRow? {
    val text = texts[match.target] ?: return null
    val range = ranges.getOrPut(match.target) { searchRanges(text, needle) }.getOrNull(match.occurrence) ?: return null
    val field = match.target.field
    // Answers and thoughts are drawn as Markdown: their snippet shows the text, not the markup.
    val markdown = field == SearchField.Text || field == SearchField.Reasoning
    val (snippet, highlight) = searchSnippet(text, range.first, range.last - range.first + 1, markdown)
    val tool = if (field in TOOL_FIELDS) texts[SearchTarget(match.target.key, SearchField.ToolName)] else null
    return SearchListRow(kindOf(field), tool, snippet, highlight, time)
}

private val TOOL_FIELDS = setOf(SearchField.ToolName, SearchField.ToolArgument, SearchField.ToolOutput, SearchField.ToolError)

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
 * and line breaks becomes one space. With [markdown] the markup around the match is left out, as
 * the transcript draws the text without it. Returns the snippet and the match's range in it.
 */
internal fun searchSnippet(text: String, start: Int, length: Int, markdown: Boolean = false): Pair<String, IntRange> {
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
    var i = from
    while (i < to) {
        val c = text[i]
        val inMatch = i in start until end
        i++
        if (markdown && !inMatch) {
            // A link's target is left out whole, unless the match is in it.
            if (c == ']' && text.getOrNull(i) == '(') {
                val close = text.indexOf(')', i + 1)
                if (close in i until to && start !in i..close) i = close + 1
                continue
            }
            if (isMarkup(text, i - 1)) continue
        }
        if (c.isWhitespace() && !inMatch) {
            space = true
            continue
        }
        if (space && out.isNotEmpty() && out.last() != '…') out.append(' ')
        space = false
        if (i - 1 == start) first = out.length
        // Inside the match a line break still reads as a space.
        out.append(if (c.isWhitespace()) ' ' else c)
        if (i - 1 == end - 1) last = out.length - 1
    }
    if (to < text.length) out.append('…')
    if (first < 0) return out.toString() to IntRange.EMPTY
    return out.toString() to (first..last)
}

/**
 * Whether [text] at [index] is Markdown markup rather than text: emphasis, code and strike marks,
 * link brackets, an underscore at a word's edge (not inside `snake_case`), and heading and quote
 * marks at the start of a line.
 */
private fun isMarkup(text: String, index: Int): Boolean = when (text[index]) {
    '*', '`', '~', '[' -> true
    '_' -> text.getOrNull(index - 1)?.isLetterOrDigit() != true || text.getOrNull(index + 1)?.isLetterOrDigit() != true
    '#', '>' -> {
        var j = index - 1
        while (j >= 0 && text[j] != '\n' && (text[j] == '#' || text[j] == '>' || text[j] == ' ' || text[j] == '\t')) j--
        j < 0 || text[j] == '\n'
    }
    else -> false
}
