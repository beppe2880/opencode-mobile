package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.ui.text.searchFold

/** The text of a row a [ChatSearchMatch] was found in. */
enum class SearchField { UserText, Text, Reasoning, ToolName, ToolInput, ToolOutput, ToolError, File, Error, Notice, ShellCommand, ShellOutput }

/**
 * One match of the "search in chat" query. [rowKey] is the key of the top-level [ChatItem] that
 * holds it (the key of the transcript row), [field] which text inside that row matched,
 * [fieldIndex] which of the row's texts (the 3rd tool of a group, the 2nd thought), [occurrence]
 * its 0-based index among the matches of that same text, [range] the character range in that
 * text and [reveal] the expansion keys that must be open for the match to be visible.
 */
data class ChatSearchMatch(
    val rowKey: String,
    val field: SearchField,
    val fieldIndex: Int,
    val occurrence: Int,
    val range: IntRange,
    val reveal: Set<String>,
)

/** Whether [other] is the same text of the same row, so the shown match survives a rebuild. */
internal fun ChatSearchMatch.sameMatch(other: ChatSearchMatch): Boolean =
    rowKey == other.rowKey && field == other.field && fieldIndex == other.fieldIndex && occurrence == other.occurrence

/** Shortest query that searches, in folded characters. */
private const val MIN_QUERY = 2

/** Most matches one search lists; the newest are kept and [ChatSearchResult.capped] says more exist. */
internal const val MAX_SEARCH_MATCHES = 9_999

/** The matches of a query, newest first, and whether the scan stopped at [MAX_SEARCH_MATCHES]. */
internal data class ChatSearchResult(val matches: List<ChatSearchMatch>, val capped: Boolean = false)

/**
 * Every match of [query] in [items], newest first: the rows in reverse order, and inside one row
 * its last match first. A query shorter than two characters finds nothing.
 *
 * Whitespace is ignored around the query, case and accents are not: [foldForSearch] strips both
 * from the text and the query, and since it keeps the length, [ChatSearchMatch.range] points into
 * the original text. The scan stops at [MAX_SEARCH_MATCHES] matches, so a live transcript is cheap
 * to search: the newest ones are kept and [ChatSearchResult.capped] reports the rest.
 */
internal fun findMatches(items: List<ChatItem>, query: String): ChatSearchResult {
    val needle = foldForSearch(query.trim())
    if (needle.length < MIN_QUERY) return ChatSearchResult(emptyList())
    val out = ArrayList<ChatSearchMatch>()
    for (item in items.asReversed()) {
        // Newest first inside the row too, so a cap keeps the newest matches of the transcript.
        val row = ArrayList<ChatSearchMatch>()
        item.matches(needle, row)
        row.reverse()
        val room = MAX_SEARCH_MATCHES - out.size
        if (row.size > room) {
            out.addAll(row.subList(0, room))
            return ChatSearchResult(out, capped = true)
        }
        out.addAll(row)
    }
    return ChatSearchResult(out, capped = false)
}

/** [text] folded like [searchFold]: a folded match index is an index of the original text. */
internal fun foldForSearch(text: String): String = searchFold(text)

/**
 * Counters keeping [ChatSearchMatch.fieldIndex] unique inside one row: a row can hold several
 * thoughts and several tools, and two tool groups of one activity both start at their first tool.
 */
private class Cursor {
    var tools = 0
    var thoughts = 0
    var files = 0
}

/** Adds every match of [needle] in the texts of this row, oldest first. */
private fun ChatItem.matches(needle: String, out: MutableList<ChatSearchMatch>) {
    val cursor = Cursor()
    when (this) {
        is ChatItem.User -> {
            out.found(key, SearchField.UserText, 0, text, needle, emptySet())
            files.forEachIndexed { index, file -> out.found(key, SearchField.File, index, file, needle, emptySet()) }
        }
        is ChatItem.Text -> out.found(key, SearchField.Text, 0, text, needle, emptySet())
        is ChatItem.Reasoning -> out.found(key, SearchField.Reasoning, cursor.thoughts++, text, needle, setOf("r:$key"))
        is ChatItem.Thoughts -> thoughts.forEach { thought ->
            val index = cursor.thoughts++
            out.found(key, SearchField.Reasoning, index, thought.text, needle, setOf("t:$key", "r:${thought.key}"))
        }
        is ChatItem.Tools -> out.foundTools(key, tools, key, emptySet(), needle, cursor)
        is ChatItem.Activity -> entries.forEach { entry ->
            when (entry) {
                is ChatItem.Reasoning ->
                    out.found(key, SearchField.Reasoning, cursor.thoughts++, entry.text, needle, setOf("a:$key", "r:${entry.key}"))
                is ChatItem.Thoughts -> entry.thoughts.forEach { thought ->
                    val index = cursor.thoughts++
                    out.found(
                        key,
                        SearchField.Reasoning,
                        index,
                        thought.text,
                        needle,
                        setOf("a:$key", "t:${entry.key}", "r:${thought.key}"),
                    )
                }
                is ChatItem.Tools -> out.foundTools(key, entry.tools, entry.key, setOf("a:$key"), needle, cursor)
                else -> Unit
            }
        }
        is ChatItem.Error -> out.found(key, SearchField.Error, 0, text, needle, emptySet())
        // Only a completed compaction folds its text behind its summary.
        is ChatItem.Notice -> out.found(key, SearchField.Notice, 0, text, needle, if (kind == NoticeKind.Compaction) setOf("n:$key") else emptySet())
        is ChatItem.Shell -> {
            out.found(key, SearchField.ShellCommand, 0, command, needle, emptySet())
            out.found(key, SearchField.ShellOutput, 0, output, needle, emptySet())
        }
        is ChatItem.Footer, is ChatItem.Working -> Unit
    }
}

/**
 * The matches of the tools of [groupKey] (the key of the [ChatItem.Tools] row): their title,
 * input, output, error and returned file paths. [outer] are the keys of the rows above the tool
 * group that must be open too (an [ChatItem.Activity]).
 */
private fun MutableList<ChatSearchMatch>.foundTools(
    rowKey: String,
    tools: List<Part.Tool>,
    groupKey: String,
    outer: Set<String>,
    needle: String,
    cursor: Cursor,
) {
    tools.forEachIndexed { position, tool ->
        val index = cursor.tools++
        // The group's summary lists the titles, so a title needs no row open; its input and output do.
        val reveal = outer + setOf("g:$groupKey", "o:$groupKey#$position")
        found(rowKey, SearchField.ToolName, index, ToolInfo.title(tool.name), needle, outer)
        found(rowKey, SearchField.ToolInput, index, tool.input, needle, reveal)
        found(rowKey, SearchField.ToolOutput, index, tool.output, needle, reveal)
        found(rowKey, SearchField.ToolError, index, tool.error, needle, reveal)
        toolPaths(tool).forEach { path -> found(rowKey, SearchField.File, cursor.files++, path, needle, reveal) }
    }
}

/** Paths of the files the tool changed and of the files it returned, in display order. */
private fun toolPaths(tool: Part.Tool): List<String> =
    tool.diffs.map { it.path } + tool.files.mapNotNull { it.serverPath ?: it.name }

/** Adds the non-overlapping matches of [needle] in [text], left to right, numbered from 0. */
private fun MutableList<ChatSearchMatch>.found(
    rowKey: String,
    field: SearchField,
    fieldIndex: Int,
    text: String?,
    needle: String,
    reveal: Set<String>,
) {
    if (text.isNullOrEmpty()) return
    val folded = foldForSearch(text)
    var occurrence = 0
    var from = 0
    while (true) {
        val at = folded.indexOf(needle, from)
        if (at < 0) return
        add(ChatSearchMatch(rowKey, field, fieldIndex, occurrence++, at until at + needle.length, reveal))
        from = at + needle.length
    }
}
