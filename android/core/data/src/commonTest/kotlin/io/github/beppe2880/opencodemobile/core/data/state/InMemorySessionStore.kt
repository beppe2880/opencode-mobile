package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.data.cache.ListPage
import io.github.beppe2880.opencodemobile.core.data.cache.SessionStore
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import kotlinx.coroutines.CompletableDeferred

/** A [SessionStore] in memory with the rules of the Room one, recording each transaction. */
internal class InMemorySessionStore : SessionStore {
    val sessions = mutableMapOf<Pair<String, String>, Session>()
    val lists = mutableMapOf<Pair<String, String>, List<String>>()
    private val limits = mutableMapOf<Pair<String, String>, Int>()

    /** Each [apply]: the updated and the deleted session ids. */
    val applied = mutableListOf<Pair<List<String>, List<String>>>()

    /** Each [writeList]: the server and the titles stored, in order. */
    val written = mutableListOf<Pair<String, List<String>>>()
    var failing = false

    /** Every [apply], also the refused ones. */
    var attempts = 0

    /** When set, the next [apply] waits for it after taking its turn. */
    var applyGate: CompletableDeferred<Unit>? = null

    override suspend fun readList(serverId: String, key: String): List<Session>? =
        lists[serverId to key]?.mapNotNull { sessions[serverId to it] }?.filter { it.archivedAt == null && SessionStore.holds(key, it.directory) }

    override suspend fun writeList(serverId: String, key: String, sessions: List<Session>, page: ListPage) {
        written += serverId to sessions.map { it.title }
        val stored = limits[serverId to key]
        val ids = sessions.map { it.id }
        val merging = !page.complete && stored != null && (page.limit in 1 until stored || page.lossy)
        val reach = page.reach.takeUnless { page.lossy }
        val kept = if (merging) {
            lists.getValue(serverId to key).filter { id ->
                id !in ids && (reach == null || (this.sessions[serverId to id]?.updatedAt ?: Long.MIN_VALUE) <= reach)
            }
        } else {
            emptyList()
        }
        sessions.forEach { this.sessions[serverId to it.id] = it }
        lists[serverId to key] = if (merging) (ids + kept).take(maxOf(stored!!, ids.size)) else ids
        limits[serverId to key] = if (merging || page.limit <= 0) stored ?: ids.size else page.limit
    }

    override suspend fun apply(serverId: String, updates: List<Session>, deletes: List<String>): Boolean {
        attempts++
        applyGate?.await()
        if (failing) return false
        applied += updates.map { it.id } to deletes
        deletes.forEach { id ->
            sessions.remove(serverId to id)
            lists.keys.filter { it.first == serverId }.forEach { key -> lists[key] = lists.getValue(key) - id }
        }
        for (update in updates) {
            val stored = sessions[serverId to update.id] ?: continue
            sessions[serverId to update.id] = update
            if (stored.directory == update.directory) continue
            lists.keys.filter { it.first == serverId && !SessionStore.holds(it.second, update.directory) }
                .forEach { key -> lists[key] = lists.getValue(key) - update.id }
        }
        return true
    }

    override suspend fun clearServer(serverId: String) {
        sessions.keys.removeAll { it.first == serverId }
        lists.keys.removeAll { it.first == serverId }
        limits.keys.removeAll { it.first == serverId }
    }
}

/** A full page of the server, asked with [limit]. */
internal fun fullPage(limit: Int = 100) = ListPage(limit = limit, complete = false)

/** A page that is all of the list. */
internal fun wholeList(limit: Int = 100) = ListPage(limit = limit, complete = true)

internal fun testSession(
    id: String,
    parentId: String? = null,
    directory: String = "/repo",
    title: String = id,
    updatedAt: Long = 10,
    idleAt: Long? = null,
    viewedAt: Long? = null,
    archivedAt: Long? = null,
) = Session(
    id = id,
    parentId = parentId,
    projectId = "p",
    title = title,
    directory = directory,
    agent = "build",
    model = ModelRef("m", "provider"),
    cost = 0.0,
    tokens = TokenUsage(),
    outcome = null,
    createdAt = 1,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
    idleAt = idleAt,
    viewedAt = viewedAt,
)
