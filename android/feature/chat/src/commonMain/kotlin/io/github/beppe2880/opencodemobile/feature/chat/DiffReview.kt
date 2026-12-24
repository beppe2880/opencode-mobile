package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLine
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineKind
import io.github.beppe2880.opencodemobile.core.ui.diff.UnifiedDiff
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet

/**
 * A comment on lines of the changes, kept on this device until it goes into the message box.
 * [lines] are the commented lines exactly as the diff showed them (hunk headers between them
 * included), so the excerpt and its old/new line numbers stay right when the diff changes later.
 */
@Immutable
data class ReviewNote(
    val id: String,
    /** The file as the server names it: files with the same name in different folders stay apart. */
    val path: String,
    /** The changes the note was written on; only a reload of the same scope can outdate it. */
    val scope: ChangesScope,
    val lines: List<DiffLine>,
    val comment: String,
    /** The last reload of [scope] no longer has [lines]: the note keeps its original excerpt. */
    val outdated: Boolean = false,
) {
    /** Line numbers in the old file, from the first to the last commented one; null for added lines only. */
    val oldLines: IntRange? get() = lines.oldSpan()

    /** Line numbers in the new file; null when every commented line was removed. */
    val newLines: IntRange? get() = lines.newSpan()
}

/** Lines picked in the diff of [path]: [anchor] was tapped first, [end] last; indices of [UnifiedDiff.parse] of [patch]. */
data class DiffSelection(val path: String, val scope: ChangesScope, val patch: String, val anchor: Int, val end: Int) {
    val range: IntRange get() = minOf(anchor, end)..maxOf(anchor, end)
    val single: Boolean get() = anchor == end
}

/** The comment being written: on new lines when [noteId] is null, otherwise an edit of that note. */
data class ReviewEditor(
    val noteId: String?,
    val path: String,
    val scope: ChangesScope,
    val lines: List<DiffLine>,
    val comment: String = "",
)

/** [path] relative to [directory], as the changes sheet shows it; absolute when outside it. */
internal fun relativePath(path: String, directory: String): String =
    if (directory.isNotEmpty()) path.removePrefix("$directory/") else path

private fun List<Int>.span(): IntRange? = if (isEmpty()) null else min()..max()

/** The first to the last old line number of these lines; null when none has one. */
internal fun List<DiffLine>.oldSpan(): IntRange? = mapNotNull { it.oldLine }.span()

/** The first to the last new line number of these lines; null when none has one. */
internal fun List<DiffLine>.newSpan(): IntRange? = mapNotNull { it.newLine }.span()

/** The lines of [range], which must start and end on a code line; null otherwise. */
internal fun List<DiffLine>.reviewLines(range: IntRange): List<DiffLine>? {
    val first = getOrNull(range.first) ?: return null
    val last = getOrNull(range.last) ?: return null
    if (first.kind == DiffLineKind.Hunk || last.kind == DiffLineKind.Hunk) return null
    return subList(range.first, range.last + 1).toList()
}

/** Where [snippet] starts in these lines, matching kinds, both line numbers and text; -1 when absent. */
internal fun List<DiffLine>.indexOfSnippet(snippet: List<DiffLine>): Int {
    if (snippet.isEmpty() || snippet.size > size) return -1
    for (start in 0..size - snippet.size) {
        if (snippet.indices.all { this[start + it] == snippet[it] }) return start
    }
    return -1
}

/**
 * Indices of these lines (the diff of [path]) that [notes] comment on. Outdated notes mark
 * nothing, even where another scope still shows their lines.
 */
internal fun List<DiffLine>.notedIndices(path: String, notes: List<ReviewNote>): Set<Int> {
    val noted = HashSet<Int>()
    for (note in notes) {
        if (note.path != path || note.outdated) continue
        val start = indexOfSnippet(note.lines)
        if (start >= 0) noted += start until start + note.lines.size
    }
    return noted
}

/** Notes by file, files in the order first commented, each file's notes from its top. */
internal fun List<ReviewNote>.ordered(): List<ReviewNote> {
    val files = map { it.path }.distinct()
    return sortedWith(
        compareBy<ReviewNote> { files.indexOf(it.path) }
            .thenBy { it.newLines?.first ?: it.oldLines?.first ?: 0 }
            .thenBy { it.oldLines?.first ?: 0 },
    )
}

/** Marks every note of [scope] whose lines [files] no longer show as outdated, and the others as current. */
internal fun List<ReviewNote>.checkedAgainst(scope: ChangesScope, files: List<FileDiff>): List<ReviewNote> = map { note ->
    if (note.scope != scope) return@map note
    val file = files.firstOrNull { it.path == note.path }
    val found = file != null && UnifiedDiff.parse(file.patch).indexOfSnippet(note.lines) >= 0
    if (note.outdated == !found) note else note.copy(outdated = !found)
}

/**
 * A tap on line [index] of [path]'s diff in the open changes: the first tap selects the line, a
 * tap on another line of the same file selects everything between, a tap on the only selected
 * line clears it, and a tap with a range selected starts again there. Hunk headers are not lines.
 */
internal fun ChatState.selectDiffLine(path: String, index: Int): ChatState {
    val panel = changes ?: return this
    val file = panel.files?.firstOrNull { it.path == path } ?: return this
    val line = UnifiedDiff.parse(file.patch).getOrNull(index) ?: return this
    if (line.kind == DiffLineKind.Hunk) return this
    val current = diffSelection?.takeIf { it.path == path && it.scope == panel.scope && it.patch == file.patch }
    val next = when {
        current == null -> DiffSelection(path, panel.scope, file.patch, index, index)
        current.single && current.anchor == index -> null
        current.single -> current.copy(end = index)
        else -> DiffSelection(path, panel.scope, file.patch, index, index)
    }
    return copy(diffSelection = next)
}

/**
 * Opens the editor on the selected lines; on the note already written on exactly them in the same
 * scope, if any. An outdated note, or one written in another scope, is never taken up: the
 * selection starts a new note.
 */
internal fun ChatState.commentOnSelection(): ChatState {
    val selection = diffSelection ?: return this
    val lines = UnifiedDiff.parse(selection.patch).reviewLines(selection.range) ?: return copy(diffSelection = null)
    val existing = review.firstOrNull {
        it.path == selection.path && it.scope == selection.scope && !it.outdated && it.lines == lines
    }
    return copy(reviewEditor = ReviewEditor(existing?.id, selection.path, selection.scope, lines, existing?.comment.orEmpty()))
}

/** Keeps the selection only while its file still has the same diff in the loaded [files]. */
internal fun DiffSelection.keptIn(scope: ChangesScope, files: List<FileDiff>): DiffSelection? =
    takeIf { it.scope == scope && files.any { file -> file.path == path && file.patch == patch } }

/**
 * The review as one message for the agent: each note's file, its old and new line numbers, the
 * exact excerpt in a diff block and the comment. The text never starts with `/` or `!`.
 */
internal fun reviewPrompt(notes: List<ReviewNote>, directory: String): String = buildString {
    append("Review comments on the changes:")
    notes.ordered().forEachIndexed { i, note ->
        append("\n\n")
        append(i + 1).append(". ").append(codeSpan(relativePath(note.path, directory))).append(' ').append(note.location())
        if (note.outdated) append(" (the diff has changed since)")
        append('\n')
        val diff = note.lines.joinToString("\n") { it.diffText() }
        val fence = fenceFor(diff)
        append(fence).append("diff\n").append(diff).append('\n').append(fence).append('\n')
        append(note.comment.trim())
    }
}

/** "old lines 10-11, new lines 12-14"; "old line 30 (removed)" when no line remains in the new file. */
internal fun ReviewNote.location(): String {
    fun span(range: IntRange) = if (range.first == range.last) "line ${range.first}" else "lines ${range.first}-${range.last}"
    val old = oldLines?.let { "old ${span(it)}" }
    val new = newLines?.let { "new ${span(it)}" }
    return when {
        new == null -> "$old (removed)"
        old == null -> new
        else -> "$old, $new"
    }
}

/**
 * The prompt of a draft [text] with the [review] attached to it: the review always comes last, so
 * the transcript can show it again as a card under the text. A draft with a review is always sent
 * as a prompt, even when its text looks like a `/command` or a `!shell` line.
 */
internal fun withReview(text: String, review: String): String =
    if (text.isBlank()) review else "${text.trimEnd()}\n\n$review"

/** A review comment read back from a sent prompt, to show it as a card in the transcript. */
@Immutable
data class SentReviewNote(val path: String, val lines: List<DiffLine>, val comment: String, val outdated: Boolean)

/** A prompt that ends with a review: the [text] typed before it and its [notes]. */
@Immutable
data class ReviewMessage(val text: String, val notes: List<SentReviewNote>)

private const val REVIEW_HEADER = "Review comments on the changes:"
private const val OUTDATED_SUFFIX = " (the diff has changed since)"
private val NOTE_HEADER = Regex("""^\d+\. (`+) ?(.+?) ?\1 (.+)$""")
private val NOTE_FENCE = Regex("""^(`{3,})diff$""")
private val OLD_START = Regex("""old lines? (\d+)""")
private val NEW_START = Regex("""new lines? (\d+)""")

/**
 * Reads back a prompt written by [withReview] and [reviewPrompt]; null when [text] holds no review
 * or it does not have that shape, so the message shows as plain text.
 */
internal fun parseReviewMessage(text: String): ReviewMessage? {
    val lines = text.lines()
    val start = lines.indexOf(REVIEW_HEADER)
    if (start < 0) return null
    fun noteAt(i: Int) = NOTE_HEADER.find(lines[i])?.takeIf { i + 1 < lines.size && NOTE_FENCE.matches(lines[i + 1]) }
    val notes = ArrayList<SentReviewNote>()
    var i = start + 1
    while (i < lines.size) {
        if (lines[i].isBlank()) {
            i++
            continue
        }
        val header = noteAt(i) ?: return null
        val fence = NOTE_FENCE.find(lines[i + 1])!!.groupValues[1]
        val close = (i + 2 until lines.size).firstOrNull { lines[it] == fence } ?: return null
        var end = close + 1
        while (end < lines.size && noteAt(end) == null) end++
        val location = header.groupValues[3]
        notes += SentReviewNote(
            path = header.groupValues[2],
            lines = excerptLines(location, lines.subList(i + 2, close)),
            comment = lines.subList(close + 1, end).joinToString("\n").trim(),
            outdated = location.endsWith(OUTDATED_SUFFIX),
        )
        i = end
    }
    if (notes.isEmpty()) return null
    // A prefix of [text], so search matches in it stay where they are.
    return ReviewMessage(lines.subList(0, start).joinToString("\n").trimEnd(), notes)
}

/** The excerpt [diff] lines numbered again from the first old and new line of [location]. */
private fun excerptLines(location: String, diff: List<String>): List<DiffLine> {
    val old = OLD_START.find(location)?.groupValues?.get(1) ?: "1"
    val new = NEW_START.find(location)?.groupValues?.get(1) ?: "1"
    return UnifiedDiff.parse("@@ -$old +$new @@\n" + diff.joinToString("\n")).drop(1)
}

/** The current notes of [path] by the index of their last line in these lines; the others are left out. */
internal fun List<DiffLine>.notesByEnd(path: String, notes: List<ReviewNote>): Map<Int, List<ReviewNote>> =
    notes.filter { it.path == path && !it.outdated }
        .mapNotNull { note -> indexOfSnippet(note.lines).takeIf { it >= 0 }?.let { it + note.lines.size - 1 to note } }
        .groupBy({ it.first }, { it.second })

private fun DiffLine.diffText(): String = when (kind) {
    DiffLineKind.Hunk -> text
    DiffLineKind.Added -> "+$text"
    DiffLineKind.Removed -> "-$text"
    DiffLineKind.Context -> " $text"
}

/** A code fence longer than any backtick run in [content]. */
private fun fenceFor(content: String): String {
    val longest = Regex("`+").findAll(content).maxOfOrNull { it.value.length } ?: 0
    return "`".repeat(maxOf(3, longest + 1))
}

private fun codeSpan(text: String): String {
    val longest = Regex("`+").findAll(text).maxOfOrNull { it.value.length } ?: 0
    val ticks = "`".repeat(longest + 1)
    return if (longest == 0) "$ticks$text$ticks" else "$ticks $text $ticks"
}

/**
 * The review notes of each chat for as long as the app runs (one instance per app), so a chat
 * opened again or shown in the other layout finds them. Chats are told apart by server and
 * session: the same session id on two servers is two chats.
 */
class DiffReviewMemory {
    private val notes = ChatNotes()
    private val attached = ChatNotes()
    private val ids = MutableStateFlow(0)

    fun get(serverId: String, sessionId: String): List<ReviewNote> = notes.get(serverId to sessionId)

    fun observe(serverId: String, sessionId: String): Flow<List<ReviewNote>> = notes.observe(serverId to sessionId)

    /** Applies [transform] to the chat's notes and returns them. */
    fun update(serverId: String, sessionId: String, transform: (List<ReviewNote>) -> List<ReviewNote>): List<ReviewNote> =
        notes.update(serverId to sessionId, transform)

    /** The notes added to the chat's message box, sent with its next prompt. */
    fun attached(serverId: String, sessionId: String): List<ReviewNote> = attached.get(serverId to sessionId)

    fun observeAttached(serverId: String, sessionId: String): Flow<List<ReviewNote>> = attached.observe(serverId to sessionId)

    fun updateAttached(serverId: String, sessionId: String, transform: (List<ReviewNote>) -> List<ReviewNote>): List<ReviewNote> =
        attached.update(serverId to sessionId, transform)

    fun newId(): String = "note-${ids.updateAndGet { it + 1 }}"

    /** Only [serverIds] are saved servers: the notes in the chats of any other one are forgotten. */
    fun retainServers(serverIds: Set<String>) {
        notes.retainServers(serverIds)
        attached.retainServers(serverIds)
    }
}

/** Notes by chat (server and session). */
private class ChatNotes {
    private val all = MutableStateFlow<Map<Pair<String, String>, List<ReviewNote>>>(emptyMap())

    fun get(key: Pair<String, String>): List<ReviewNote> = all.value[key].orEmpty()

    fun observe(key: Pair<String, String>): Flow<List<ReviewNote>> = all.map { it[key].orEmpty() }.distinctUntilChanged()

    fun update(key: Pair<String, String>, transform: (List<ReviewNote>) -> List<ReviewNote>): List<ReviewNote> {
        var result = emptyList<ReviewNote>()
        all.update { chats ->
            result = transform(chats[key].orEmpty())
            if (result.isEmpty()) chats - key else chats + (key to result)
        }
        return result
    }

    fun retainServers(serverIds: Set<String>) {
        all.update { chats -> chats.filterKeys { it.first in serverIds } }
    }
}
