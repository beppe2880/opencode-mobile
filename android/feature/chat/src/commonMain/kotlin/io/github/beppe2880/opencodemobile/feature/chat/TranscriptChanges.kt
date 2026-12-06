package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus

/**
 * The files the agent's completed tools changed in [messages] (after the last prompt when
 * [lastTurn]), one entry per path in the order first edited. Several edits of a file add up:
 * their hunks follow each other, without the repeated file headers.
 */
internal fun transcriptChanges(messages: List<Message>, lastTurn: Boolean): List<FileDiff> {
    val turn = if (lastTurn) messages.drop(messages.indexOfLast { it is Message.User } + 1) else messages
    val byPath = LinkedHashMap<String, FileDiff>()
    turn.asSequence()
        .filterIsInstance<Message.Assistant>()
        .flatMap { it.parts }
        .filterIsInstance<Part.Tool>()
        .filter { it.status == ToolStatus.Completed }
        .flatMap { it.diffs }
        .filter { it.path.isNotBlank() }
        .forEach { diff ->
            val hunks = diff.hunks()
            byPath[diff.path] = byPath[diff.path]?.let { known ->
                known.copy(
                    additions = known.additions + diff.additions,
                    deletions = known.deletions + diff.deletions,
                    patch = listOf(known.patch, hunks).filter { it.isNotEmpty() }.joinToString("\n"),
                )
            } ?: diff.copy(patch = hunks)
        }
    return byPath.values.toList()
}

/** The patch from its first hunk on: `Index:`, `---` and `+++` headers would read as changed lines further down. */
private fun FileDiff.hunks(): String {
    val lines = patch.lines()
    val first = lines.indexOfFirst { it.startsWith("@@") }
    return if (first < 0) "" else lines.drop(first).joinToString("\n").trimEnd('\n')
}
