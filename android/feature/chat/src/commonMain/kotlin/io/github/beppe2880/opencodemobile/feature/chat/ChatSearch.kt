package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.ui.text.searchFold
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Which text of a message a [ChatSearchMatch] was found in. */
enum class SearchField { UserText, Text, Reasoning, ToolName, ToolArgument, ToolOutput, ToolError, Error, Notice, ShellCommand, ShellOutput }

/**
 * One text the transcript shows. [key] is the key of the row that shows it (a prompt, an answer,
 * a thought, an error, a notice, a shell command) or, for a tool, `<message id>/<call id>`
 * ([toolTarget]): call ids are only unique inside one message.
 */
data class SearchTarget(val key: String, val field: SearchField)

/** The [field] of the tool [callId] of message [messageId]. */
fun toolTarget(messageId: String, callId: String, field: SearchField): SearchTarget = SearchTarget("$messageId/$callId", field)

/**
 * One match of "search in chat": the [occurrence]-th (0-based, left to right) match of the query in
 * [target], a text of message [messageId]. Identity, not position: it stays the same match while
 * new messages arrive or older pages are read, and it can point into history not on screen yet.
 */
data class ChatSearchMatch(val messageId: String, val target: SearchTarget, val occurrence: Int)

/** Where a match is shown: the transcript row [rowKey] and the folds ([reveal]) that must be open. */
data class SearchLocation(val rowKey: String, val reveal: Set<String>)

/** Shortest query that searches, in folded characters. */
internal const val MIN_QUERY = 2

/** Most matches one search lists; the newest are kept and [ChatSearchResult.capped] says more exist. */
internal const val MAX_SEARCH_MATCHES = 9_999

/** The matches of a query, newest first, and whether the scan stopped at [MAX_SEARCH_MATCHES]. */
internal data class ChatSearchResult(val matches: List<ChatSearchMatch>, val capped: Boolean = false)

/** [text] folded like [searchFold]: a folded match index is an index of the original text. */
internal fun foldForSearch(text: String): String = searchFold(text)

/** The folded form of a typed query; shorter than [MIN_QUERY] it finds nothing. */
internal fun searchNeedle(query: String): String = foldForSearch(query.trim())

/**
 * The argument a tool row shows next to its title: the first line of its main input field, with
 * the session folder left out of paths.
 */
internal fun toolArgument(input: String, directory: String): String? =
    ToolInfo.primaryArgument(input)?.let { arg ->
        if (directory.isNotEmpty() && arg.startsWith("$directory/")) arg.removePrefix("$directory/") else arg
    }

/** Whether a tool row shows its output (or error) when open: a tool that changed files shows its diffs instead. */
internal fun showsToolOutput(tool: Part.Tool): Boolean = tool.diffs.isEmpty() || tool.error != null

/** The output or error a tool row shows when open, and which of the two it is. */
internal fun toolBody(tool: Part.Tool): Pair<SearchField, String> =
    (if (tool.error != null) SearchField.ToolError else SearchField.ToolOutput) to (tool.error ?: tool.output).orEmpty().trimEnd()

/**
 * The texts of [message] the transcript shows, in display order. Only what a row draws with the
 * highlight is searched, so every match counted can be seen: the raw JSON input of a tool is not,
 * its title and the argument in its header are.
 *
 * Rows are built one message at a time like the transcript builds them: the texts of a message do
 * not depend on the messages around it, only the grouping of rows does ([searchLocations]).
 */
internal fun searchTexts(message: Message, showReasoning: Boolean, directory: String): List<Pair<SearchTarget, String>> {
    val out = ArrayList<Pair<SearchTarget, String>>()
    fun add(key: String, field: SearchField, text: String?) {
        if (!text.isNullOrEmpty()) out += SearchTarget(key, field) to text
    }
    val rows = ChatItemsBuilder.build(listOf(message), running = false, showReasoning = showReasoning, modelLabel = { NO_LABEL })
    for (row in rows) {
        when (row) {
            is ChatItem.User -> add(row.key, SearchField.UserText, row.text)
            is ChatItem.Text -> add(row.key, SearchField.Text, row.text)
            is ChatItem.Reasoning -> add(row.key, SearchField.Reasoning, row.text)
            is ChatItem.Tools -> row.tools.forEach { tool ->
                val key = toolTarget(message.id, tool.callId, SearchField.ToolName).key
                add(key, SearchField.ToolName, ToolInfo.title(tool.name))
                add(key, SearchField.ToolArgument, toolArgument(tool.input, directory))
                if (showsToolOutput(tool)) toolBody(tool).let { (field, text) -> add(key, field, text) }
            }
            is ChatItem.Error -> add(row.key, SearchField.Error, row.text)
            is ChatItem.Notice -> add(row.key, SearchField.Notice, row.text)
            is ChatItem.Shell -> {
                add(row.key, SearchField.ShellCommand, row.command)
                add(row.key, SearchField.ShellOutput, row.output.trimEnd())
            }
            is ChatItem.Thoughts, is ChatItem.Activity, is ChatItem.Footer, is ChatItem.Working -> Unit
        }
    }
    return out
}

private val NO_LABEL = ModelLabel("", "")

/**
 * Where each searchable text of [items] is shown: its top-level row and the folds that must be open
 * for it to be seen, from the outermost: an activity (`a:`), a run of thoughts (`t:`), one thought
 * (`r:`), a tool group (`g:`), one tool row (`o:`) and a compaction summary (`n:`).
 */
internal fun searchLocations(items: List<ChatItem>): Map<SearchTarget, SearchLocation> {
    val out = HashMap<SearchTarget, SearchLocation>()
    fun put(key: String, field: SearchField, row: String, reveal: Set<String> = emptySet()) {
        out[SearchTarget(key, field)] = SearchLocation(row, reveal)
    }
    fun tools(row: String, group: ChatItem.Tools, outer: Set<String>) {
        group.tools.forEachIndexed { position, tool ->
            val key = toolTarget(group.owner(position), tool.callId, SearchField.ToolName).key
            val inGroup = outer + "g:${group.key}"
            put(key, SearchField.ToolName, row, inGroup)
            put(key, SearchField.ToolArgument, row, inGroup)
            val open = inGroup + "o:${group.key}#$position"
            put(key, SearchField.ToolOutput, row, open)
            put(key, SearchField.ToolError, row, open)
        }
    }
    fun thoughts(row: String, item: ChatItem, outer: Set<String>) {
        when (item) {
            is ChatItem.Reasoning -> put(item.key, SearchField.Reasoning, row, outer + "r:${item.key}")
            is ChatItem.Thoughts -> item.thoughts.forEach { put(it.key, SearchField.Reasoning, row, outer + "t:${item.key}" + "r:${it.key}") }
            else -> Unit
        }
    }
    for (item in items) {
        val row = item.key
        when (item) {
            is ChatItem.User -> put(row, SearchField.UserText, row)
            is ChatItem.Text -> put(row, SearchField.Text, row)
            is ChatItem.Reasoning, is ChatItem.Thoughts -> thoughts(row, item, emptySet())
            is ChatItem.Tools -> tools(row, item, emptySet())
            is ChatItem.Activity -> item.entries.forEach { entry ->
                if (entry is ChatItem.Tools) tools(row, entry, setOf("a:$row")) else thoughts(row, entry, setOf("a:$row"))
            }
            is ChatItem.Error -> put(row, SearchField.Error, row)
            // Only a completed compaction folds its text behind its summary.
            is ChatItem.Notice -> put(row, SearchField.Notice, row, if (item.kind == NoticeKind.Compaction) setOf("n:$row") else emptySet())
            is ChatItem.Shell -> {
                put(row, SearchField.ShellCommand, row)
                put(row, SearchField.ShellOutput, row)
            }
            is ChatItem.Footer, is ChatItem.Working -> Unit
        }
    }
    return out
}

/**
 * Searches messages for "search in chat", keeping work between searches so typing and streaming
 * stay cheap on long chats:
 * - each message's texts are folded once and kept while the message is the same instance;
 * - each message's matches are kept for the last query, so a streamed update only scans the
 *   message that changed and a new page only its own messages;
 * - a query that extends the previous one ("zeb" → "zebr") skips the messages that did not match.
 *
 * Not thread-safe: one search at a time, which the caller guarantees by waiting for the previous
 * search to end before starting the next. Searches check for cancellation between messages.
 */
internal class ChatSearchEngine {
    private class Folded(val message: Message, val texts: List<Pair<SearchTarget, String>>)
    private class Hits(val message: Message, val needle: String, val matches: List<ChatSearchMatch>)

    private val folded = HashMap<String, Folded>()
    private val hits = HashMap<String, Hits>()
    private var options: Pair<Boolean, String>? = null

    /**
     * Every match of [needle] (already folded, at least [MIN_QUERY] long) in [messages] (oldest
     * first), newest first: the newest message first, and inside one message its last match first.
     * [showReasoning] and [directory] are the transcript's, so the texts are those on screen.
     */
    suspend fun search(messages: List<Message>, needle: String, showReasoning: Boolean, directory: String): ChatSearchResult {
        if (options != (showReasoning to directory)) {
            options = showReasoning to directory
            folded.clear()
            hits.clear()
        }
        val out = ArrayList<ChatSearchMatch>()
        for (i in messages.indices.reversed()) {
            currentCoroutineContext().ensureActive()
            val found = matches(messages[i], needle, showReasoning, directory)
            val room = MAX_SEARCH_MATCHES - out.size
            if (found.size > room) {
                out.addAll(found.subList(0, room))
                return ChatSearchResult(out, capped = true)
            }
            out.addAll(found)
        }
        // Messages gone from the chat (reverted, compacted) are forgotten.
        if (folded.size > messages.size + PRUNE_SLACK) {
            val ids = messages.mapTo(HashSet()) { it.id }
            folded.keys.retainAll(ids)
            hits.keys.retainAll(ids)
        }
        return ChatSearchResult(out, capped = false)
    }

    private fun matches(message: Message, needle: String, showReasoning: Boolean, directory: String): List<ChatSearchMatch> {
        val previous = hits[message.id]?.takeIf { it.message === message }
        if (previous != null) {
            if (previous.needle == needle) return previous.matches
            // Narrowing: a message without the shorter query cannot hold the longer one.
            if (previous.matches.isEmpty() && needle.contains(previous.needle)) {
                hits[message.id] = Hits(message, needle, emptyList())
                return emptyList()
            }
        }
        val texts = folded[message.id]?.takeIf { it.message === message }?.texts
            ?: searchTexts(message, showReasoning, directory)
                .map { (target, text) -> target to foldForSearch(text) }
                .also { folded[message.id] = Folded(message, it) }
        val out = ArrayList<ChatSearchMatch>(0)
        for (index in texts.indices.reversed()) {
            val (target, text) = texts[index]
            val starts = ArrayList<Int>(0)
            var from = 0
            while (true) {
                val at = text.indexOf(needle, from)
                if (at < 0) break
                starts += at
                from = at + needle.length
            }
            for (occurrence in starts.indices.reversed()) out += ChatSearchMatch(message.id, target, occurrence)
        }
        hits[message.id] = Hits(message, needle, out)
        return out
    }

    private companion object {
        const val PRUNE_SLACK = 64
    }
}
