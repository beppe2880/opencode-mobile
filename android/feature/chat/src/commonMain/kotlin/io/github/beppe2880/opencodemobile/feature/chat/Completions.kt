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

    /** `/name` being typed as the whole draft. */
    private val SLASH_PREFIX = Regex("/(\\S*)")

    private val SLASH_COMMAND = Regex("/(\\S+)(?:\\s+(.*))?", RegexOption.DOT_MATCHES_ALL)

    /** `@query` as the last word of the draft (start of text or after whitespace). */
    private val MENTION = Regex("(?:^|(?<=\\s))@(\\S*)$")

    /** The command of a `!command` draft, run in the session's shell; null for other drafts. */
    fun shell(text: String): String? =
        text.trim().takeIf { it.startsWith("!") }?.drop(1)?.trim()

    fun slash(text: String): Slash? =
        SLASH_COMMAND.matchEntire(text)?.let { Slash(it.groupValues[1], it.groupValues[2].trim()) }

    /** Built-in and server commands matching a draft that is only `/name`; null for other drafts. */
    fun slashSuggestions(draft: String, commands: List<Command>): List<Suggestion.Slash>? {
        val query = SLASH_PREFIX.matchEntire(draft)?.groupValues?.get(1) ?: return null
        val builtins = Builtin.entries.map { Suggestion.Slash(it.command, UiText.Resource(it.description)) }
        val server = commands.map { Suggestion.Slash(it.name, it.description?.let(UiText::Raw)) }
        return (builtins + server).filter { it.name.startsWith(query, ignoreCase = true) }
    }

    /** The file query of an `@mention` being typed at the end of [draft]. */
    fun mentionQuery(draft: String): String? = MENTION.find(draft)?.groupValues?.get(1)

    /** Replaces the `@mention` being typed with [path]; the file goes with the prompt as an attachment. */
    fun pickFile(draft: String, directory: String, path: String): Pair<String, PromptAttachment>? {
        val match = MENTION.find(draft) ?: return null
        val token = "@$path"
        val attachment = PromptAttachment(uri = "file://" + directory.trimEnd('/') + "/" + path, name = path, mention = token)
        return draft.substring(0, match.range.first) + token + " " to attachment
    }

    /** Replaces the `@mention` being typed with [token] (an agent, skill or session reference). */
    fun replaceMention(draft: String, token: String): String? {
        val match = MENTION.find(draft) ?: return null
        return draft.substring(0, match.range.first) + token + " "
    }
}
