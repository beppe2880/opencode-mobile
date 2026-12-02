package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_btw_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_command_compact
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_command_fork
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_command_mcps
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_command_new
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_command_redo
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_command_undo
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_providers
import org.jetbrains.compose.resources.StringResource

/** `/` commands and `@` file mentions typed in the composer. */
internal object Completions {
    /** Commands the app runs itself, like the OpenCode TUI, instead of sending them. */
    enum class Builtin(val command: String, val description: StringResource) {
        New("new", Res.string.chat_command_new),
        Btw("btw", Res.string.chat_btw_title),
        Undo("undo", Res.string.chat_command_undo),
        Redo("redo", Res.string.chat_command_redo),
        Compact("compact", Res.string.chat_command_compact),
        Fork("fork", Res.string.chat_command_fork),
        Mcps("mcps", Res.string.chat_command_mcps),
        Connect("connect", Res.string.chat_providers),
        ;

        companion object {
            fun of(name: String?): Builtin? = entries.firstOrNull { it.command == name }
        }
    }

    /** A complete `/name arguments` prompt. */
    data class Slash(val name: String, val arguments: String)

    /** `/name` being typed as the whole draft. Kept for reference; parsing is manual for KMP metadata. */
    private val SLASH_PREFIX = Regex("/(\\S*)")

    private val SLASH_COMMAND = Regex("/(\\S+)(?:\\s+(.*))?")

    /** `@query` as the last word of the draft (start of text or after whitespace). */
    private val MENTION = Regex("(?:^|(?<=\\s))@(\\S*)$")

    /** The command of a `!command` draft, run in the session's shell; null for other drafts. */
    fun shell(text: String): String? =
        text.trim().takeIf { it.startsWith("!") }?.drop(1)?.trim()

    fun slash(text: String): Slash? {
        if (!text.startsWith("/")) return null
        val rest = text.drop(1)
        if (rest.isEmpty() || rest[0].isWhitespace()) return null
        val split = rest.indexOfFirst { it.isWhitespace() }
        return if (split == -1) {
            Slash(rest, "")
        } else {
            Slash(rest.substring(0, split), rest.substring(split + 1).trim())
        }
    }

    /** Built-in and server commands matching a draft that is only `/name`; null for other drafts. */
    fun slashSuggestions(draft: String, commands: List<Command>): List<Suggestion.Slash>? {
        if (!draft.startsWith("/")) return null
        val query = draft.drop(1)
        if (query.any { it.isWhitespace() }) return null
        val builtins = Builtin.entries.map { Suggestion.Slash(it.command, UiText.Resource(it.description)) }
        val server = commands.map { Suggestion.Slash(it.name, it.description?.let(UiText::Raw)) }
        return (builtins + server).filter { it.name.startsWith(query, ignoreCase = true) }
    }

    /** The file query of an `@mention` being typed at the end of [draft]. */
    fun mentionQuery(draft: String): String? = mentionRange(draft)?.let { draft.substring(it.first + 1, it.last + 1) }

    /** Replaces the `@mention` being typed with [path]; the file goes with the prompt as an attachment. */
    fun pickFile(draft: String, directory: String, path: String): Pair<String, PromptAttachment>? {
        val range = mentionRange(draft) ?: return null
        val token = "@$path"
        val attachment = PromptAttachment(uri = "file://" + directory.trimEnd('/') + "/" + path, name = path, mention = token)
        return draft.substring(0, range.first) + token + " " to attachment
    }

    /**
     * Range of the `@query` mention at the end of [draft], including the `@`.
     * Manual scan (no Regex find) for KMP metadata: last `@` preceded by start/whitespace,
     * followed only by non-whitespace until the end.
     */
    private fun mentionRange(draft: String): IntRange? {
        if (draft.isEmpty()) return null
        var at = draft.lastIndexOf('@')
        while (at >= 0) {
            val beforeOk = at == 0 || draft[at - 1].isWhitespace()
            if (beforeOk) {
                var end = at + 1
                while (end < draft.length && !draft[end].isWhitespace()) end++
                if (end == draft.length) return at..draft.length - 1
            }
            if (at == 0) break
            at = draft.lastIndexOf('@', at - 1)
        }
        return null
    }
}
