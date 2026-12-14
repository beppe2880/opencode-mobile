package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Characters of history texts a search keeps for the next query (about 8 MB); past it, it reads the pages again. */
internal const val MAX_HISTORY_CHARS = 4_000_000

/**
 * The part of the history "search in chat" read with its own pager ([ChatSearchPager]) and the
 * transcript does not show: for each message only its id, when it was written, its matches for the last query and, while they fit in [maxChars], the texts the transcript would show, so the next
 * query is searched without reading the pages again. No [Message] is kept, and the whole index is
 * dropped when the search closes.
 *
 * Not thread-safe: the caller reads and adds under one lock.
 */
internal class ChatSearchHistory(private val maxChars: Int = MAX_HISTORY_CHARS) {

    /**
     * One message of the history: its [texts] (null once over the budget) and its [matches] for
     * [needle], newest first like [ChatSearchEngine.search]. Without texts, [rows] keeps what the
     * list of matches shows for each match.
     */
    class Entry(
        val id: String,
        val createdAt: Long,
        val texts: List<Pair<SearchTarget, String>>?,
        val needle: String,
        val matches: List<ChatSearchMatch>,
        val rows: Map<ChatSearchMatch, SearchListRow>? = null,
    )

    /** Newest first, as the pager reads them. */
    private val entries = ArrayList<Entry>()
    private val ids = HashSet<String>()
    private var chars = 0L

    /** Some entries only kept their matches: another query has to read the history again. */
    var truncated = false
        private set

    val size: Int get() = entries.size

    /** What was read, by message id: entries do not change, so the list of matches reads it on the main thread. */
    fun snapshot(): Map<String, Entry> = entries.associateBy { it.id }

    /**
     * Adds a page read by the pager, newest message first, with its matches of [needle]. Messages
     * already read (a page that overlaps) are left out.
     */
    fun add(page: List<Entry>) {
        for (entry in page) {
            if (!ids.add(entry.id)) continue
            val size = entry.texts?.sumOf { it.second.length }?.toLong() ?: 0L
            entries += if (entry.texts != null && (truncated || chars + size > maxChars)) {
                truncated = true
                // Only the rows of its matches stay, for the list of matches.
                val texts = entry.texts.toMap()
                // Shared by its matches: each text is scanned once, not once per match.
                val ranges = HashMap<SearchTarget, List<IntRange>>()
                val rows = buildMap { for (match in entry.matches) searchListRow(texts, match, entry.needle, entry.createdAt, ranges)?.let { put(match, it) } }
                Entry(entry.id, entry.createdAt, null, entry.needle, entry.matches, rows)
            } else {
                chars += size
                entry
            }
        }
    }

    /**
     * Every match of [needle] in the history read so far that [hidden] says the transcript does
     * not show, newest first; null when entries without texts were read for another query, so the
     * history has to be read again.
     */
    suspend fun search(needle: String, hidden: (String) -> Boolean): List<ChatSearchMatch>? {
        val out = ArrayList<ChatSearchMatch>()
        for (i in entries.indices) {
            currentCoroutineContext().ensureActive()
            val entry = entries[i]
            if (!hidden(entry.id)) continue
            val matches = when {
                entry.needle == needle -> entry.matches
                entry.texts == null -> return null
                // A page received after the query was cleared was never searched. Only a
                // real search with no matches can rule out a longer query.
                entry.matches.isEmpty() && entry.needle.length >= MIN_QUERY && needle.contains(entry.needle) -> emptyList()
                else -> findMatches(entry.id, entry.texts, needle)
            }
            if (matches !== entry.matches) entries[i] = Entry(entry.id, entry.createdAt, entry.texts, needle, matches)
            out.addAll(matches)
        }
        return out
    }

    companion object {
        /** The entry of [message] for the history, with its texts as the transcript shows them. */
        fun entry(message: Message, needle: String, showReasoning: Boolean, directory: String): Entry {
            val texts = searchTexts(message, showReasoning, directory)
            return Entry(message.id, message.createdAt, texts, needle, findMatches(message.id, texts, needle))
        }
    }
}

/**
 * Every match of [needle] (folded) in [texts] of message [messageId], newest first: the last text
 * first, and inside one text its last match first.
 */
internal fun findMatches(messageId: String, texts: List<Pair<SearchTarget, String>>, needle: String, folded: Boolean = false): List<ChatSearchMatch> {
    if (needle.length < MIN_QUERY) return emptyList()
    val out = ArrayList<ChatSearchMatch>(0)
    for (index in texts.indices.reversed()) {
        val (target, raw) = texts[index]
        val text = if (folded) raw else foldForSearch(raw)
        var count = 0
        var from = 0
        while (true) {
            val at = text.indexOf(needle, from)
            if (at < 0) break
            count++
            from = at + needle.length
        }
        for (occurrence in count - 1 downTo 0) out += ChatSearchMatch(messageId, target, occurrence)
    }
    return out
}

/**
 * Reads the history for "search in chat" with its own cursor ([io.github.beppe2880.opencodemobile.core.domain.ChatRepository.historyPage]),
 * newest page first, apart from the transcript's paging. [complete] once the first message was read.
 */
internal class ChatSearchPager {
    var cursor: String? = null
        private set
    var started = false
        private set
    var complete = false
        private set

    /** Moves past a page read from [cursor]; [next] null means it was the first page of the history. */
    fun advance(next: String?) {
        started = true
        cursor = next
        complete = next == null
    }
}
