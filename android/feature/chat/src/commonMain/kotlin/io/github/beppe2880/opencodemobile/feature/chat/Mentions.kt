package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.domain.RecentMentionRepository
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.Skill
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** What an `@` suggestion names; the menu filters by one of them or shows all. */
enum class MentionKind { File, Agent, Skill, Session }

/** The `@` menu while a mention is being typed; [filter] null shows every kind. */
data class MentionMenu(val filter: MentionKind? = null, val searching: Boolean = false)

val Suggestion.mentionKind: MentionKind?
    get() = when (this) {
        is Suggestion.File -> MentionKind.File
        is Suggestion.Agent -> MentionKind.Agent
        is Suggestion.Skill -> MentionKind.Skill
        is Suggestion.Session -> MentionKind.Session
        is Suggestion.Slash -> null
    }

/** Ranks `@` suggestions of every kind for a query and groups them by kind. */
internal object MentionRanking {
    /** Items per kind when every kind shows; a filter shows up to [FILTERED_LIMIT]. */
    const val GROUP_LIMIT = 5
    const val FILTERED_LIMIT = 30
    private const val RECENT_LIMIT = 5
    private const val RECENT_BOOST = 150
    private const val SERVER_MATCH = 100
    private const val FILE_KEY = "file:"

    /**
     * How well [text] matches [query], higher is better, null for no match: the whole text, then
     * its start, the start of a word, anywhere, and the letters in order.
     */
    fun score(query: String, text: String): Int? {
        if (query.isEmpty()) return 0
        val q = query.lowercase()
        val t = text.lowercase()
        if (t == q) return 1000
        if (t.startsWith(q)) return 800 - (t.length - q.length).coerceAtMost(100)
        val index = t.indexOf(q)
        if (index > 0 && isWordStart(text, index)) return 600 - index.coerceAtMost(100)
        if (index > 0) return 400 - index.coerceAtMost(100)
        var gaps = 0
        var at = -1
        for (c in q) {
            val next = t.indexOf(c, at + 1)
            if (next < 0) return null
            if (at >= 0) gaps += next - at - 1
            at = next
        }
        return (200 - gaps).coerceAtLeast(1)
    }

    private fun isWordStart(text: String, index: Int): Boolean {
        val before = text[index - 1]
        return !before.isLetterOrDigit() || (before.isLowerCase() && text[index].isUpperCase())
    }

    private fun best(query: String, primary: String, secondary: List<String?>): Int? {
        val main = score(query, primary)
        // Descriptions only count when they contain the query as typed.
        val extra = secondary.filterNotNull().firstOrNull { query.isNotEmpty() && it.contains(query, ignoreCase = true) }?.let { 50 }
        return listOfNotNull(main, extra).maxOrNull()
    }

    private data class Ranked(val suggestion: Suggestion, val score: Int)

    /**
     * Suggestions for [query]: [files] as the server found them, the others matched here. Without
     * a query the [recent] keys come first, then each kind in its own order; with one, each kind
     * is ranked and the kinds are ordered by their best match.
     */
    fun rank(
        query: String,
        filter: MentionKind?,
        files: List<String>,
        agents: List<Agent>,
        skills: List<Skill>,
        sessions: List<Session>,
        recent: List<String>,
    ): List<Suggestion> {
        val boost = recent.withIndex().associate { (i, key) -> key to RECENT_BOOST - i * 10 }
        fun Ranked.boosted() = copy(score = score + (boost[suggestion.key] ?: 0))
        val groups = linkedMapOf<MentionKind, List<Ranked>>()
        if (filter == null || filter == MentionKind.File) {
            groups[MentionKind.File] = files.mapIndexed { i, path ->
                val name = path.substringAfterLast('/')
                // The server matched every path it returned; its order breaks ties.
                val matched = listOfNotNull(score(query, name), score(query, path)?.minus(50)).maxOrNull() ?: SERVER_MATCH
                Ranked(Suggestion.File(path), matched - i)
            }
        }
        if (filter == null || filter == MentionKind.Agent) {
            // References name the agent by its ID, which can differ from its display name.
            groups[MentionKind.Agent] = agents.mapNotNull { agent ->
                listOfNotNull(best(query, agent.id, listOf(agent.description)), score(query, agent.name)).maxOrNull()
                    ?.let { Ranked(Suggestion.Agent(agent.id, agent.description), it) }
            }
        }
        if (filter == null || filter == MentionKind.Skill) {
            groups[MentionKind.Skill] = skills.mapNotNull { skill ->
                val name = best(query, skill.name, listOf(skill.description))
                val id = score(query, skill.id)?.minus(10)
                listOfNotNull(name, id).maxOrNull()?.let { Ranked(Suggestion.Skill(skill.id, skill.name, skill.description), it) }
            }
        }
        if (filter == null || filter == MentionKind.Session) {
            groups[MentionKind.Session] = sessions.sortedByDescending { it.updatedAt }.mapIndexedNotNull { i, session ->
                val title = session.title.ifBlank { session.id }
                val matched = listOfNotNull(score(query, title), score(query, session.id)?.minus(100)).maxOrNull()
                // Newer sessions win ties.
                matched?.let { Ranked(Suggestion.Session(session.id, title, session.updatedAt), it - i.coerceAtMost(50) / 10) }
            }
        }
        val limit = if (filter == null) GROUP_LIMIT else FILTERED_LIMIT
        if (query.isEmpty()) {
            val all = groups.values.flatten().associateBy { it.suggestion.key }
            // A recent file is offered even when the server's first page of files does not hold it.
            val recents = recent.mapNotNull { key ->
                val known = all[key]?.suggestion
                val file = if (known == null && key.startsWith(FILE_KEY) && MentionKind.File in groups) Suggestion.File(key.removePrefix(FILE_KEY)) else null
                (known ?: file)?.asRecent()
            }.take(if (filter == null) RECENT_LIMIT else limit)
            val shown = recents.mapTo(HashSet()) { it.key }
            val rest = groups.values.flatMap { group -> group.filter { it.suggestion.key !in shown }.take(limit).map { it.suggestion } }
            return recents + rest
        }
        return groups.entries
            .map { (kind, items) -> kind to items.map { it.boosted() }.sortedByDescending { it.score }.take(limit) }
            .filter { it.second.isNotEmpty() }
            .sortedWith(compareByDescending<Pair<MentionKind, List<Ranked>>> { it.second.first().score }.thenBy { it.first.ordinal })
            .flatMap { (_, items) -> items.map { it.suggestion } }
    }

    private fun Suggestion.asRecent(): Suggestion = when (this) {
        is Suggestion.File -> copy(recent = true)
        is Suggestion.Agent -> copy(recent = true)
        is Suggestion.Skill -> copy(recent = true)
        is Suggestion.Session -> copy(recent = true)
        is Suggestion.Slash -> this
    }
}

/**
 * Loads what `@` can name in one folder of one server: files found by the server, agents that
 * can be asked for help, skills, and the other root sessions of the folder. A source that fails
 * (for example a server without a skill list) is left out instead of failing the menu.
 */
internal class MentionSource(
    private val catalog: CatalogRepository,
    private val sessions: SessionRepository,
    private val recents: RecentMentionRepository,
    private val clock: () -> Long,
) {
    private var sessionList: Triple<String, Long, List<Session>>? = null

    suspend fun suggest(serverId: String, directory: String, sessionId: String, query: String, filter: MentionKind?): List<Suggestion> =
        coroutineScope {
            fun wants(kind: MentionKind) = filter == null || filter == kind
            val files = async {
                if (!wants(MentionKind.File)) return@async emptyList()
                catalog.findFiles(directory, query, limit = if (filter == null) FILE_LIMIT else FILTERED_FILE_LIMIT).getOrNull()?.paths.orEmpty()
            }
            val agents = async {
                if (!wants(MentionKind.Agent)) return@async emptyList()
                catalog.agents(directory).getOrNull().orEmpty().filter { !it.hidden && it.mode != AgentMode.Primary }
            }
            val skills = async { if (wants(MentionKind.Skill)) catalog.skills(directory).getOrNull().orEmpty() else emptyList() }
            val others = async {
                if (!wants(MentionKind.Session)) return@async emptyList()
                sessionsOf(directory).filter { it.id != sessionId && it.parentId == null && it.archivedAt == null }
            }
            MentionRanking.rank(query, filter, files.await(), agents.await(), skills.await(), others.await(), recents.recent(serverId, directory))
        }

    fun used(serverId: String, directory: String, suggestion: Suggestion) = recents.used(serverId, directory, suggestion.key)

    /** The folder's sessions, read once per [SESSIONS_TTL_MS] while the menu is used. */
    private suspend fun sessionsOf(directory: String): List<Session> {
        sessionList?.let { (folder, at, list) -> if (folder == directory && clock() - at < SESSIONS_TTL_MS) return list }
        val list = sessions.list(directory = directory, limit = SESSION_LIMIT).getOrNull() ?: return emptyList()
        sessionList = Triple(directory, clock(), list)
        return list
    }

    private companion object {
        const val FILE_LIMIT = 20
        const val FILTERED_FILE_LIMIT = 50
        const val SESSION_LIMIT = 100
        const val SESSIONS_TTL_MS = 30_000L
    }
}

/**
 * The text a prompt carries for references the server cannot take. Sessions always go as their
 * title and ID; agents and skills only when the server refused them as references. It is
 * written in English for the model, like the prompt structure, and never holds messages.
 */
internal object ReferenceText {
    const val HEADER = "Referenced with @ (names and IDs only, not their content):"

    /** References written as text when [native] references are accepted or not. */
    fun textOnly(references: List<PromptReference>, native: Boolean): List<PromptReference> =
        if (native) references.filterIsInstance<PromptReference.Session>() else references

    /** References sent as server references. */
    fun nativeOnly(references: List<PromptReference>, native: Boolean): List<PromptReference> =
        if (native) references.filter { it !is PromptReference.Session } else emptyList()

    /** The block added to the end of the prompt; null when every reference is sent natively. */
    fun block(references: List<PromptReference>, native: Boolean): String? {
        val lines = textOnly(references, native).distinctBy { it.mention }.map { reference ->
            when (reference) {
                is PromptReference.Session -> "- session \"${reference.title}\" (${reference.id})"
                is PromptReference.Agent -> "- agent \"${reference.name}\""
                is PromptReference.Skill -> "- skill \"${reference.name}\" (${reference.id})"
            }
        }
        if (lines.isEmpty()) return null
        return (listOf(HEADER) + lines).joinToString("\n")
    }

    /** [text] with [block] after a blank line. */
    fun append(text: String, references: List<PromptReference>, native: Boolean): String =
        block(references, native)?.let { if (text.isEmpty()) it else "$text\n\n$it" } ?: text
}

/** The `@` text of a session reference: its title, shortened. */
internal fun sessionMention(title: String): String = "@" + title.trim().replace(Regex("\\s+"), " ").take(SESSION_MENTION_LENGTH).trimEnd()

private const val SESSION_MENTION_LENGTH = 40
