package io.github.beppe2880.opencodemobile.feature.chat

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * Where the user left each chat, for as long as the app runs (one instance per app). The
 * anchor is the key of the first visible row (the oldest one on screen)
 * plus its pixel offset, so the place survives new messages arriving below it. No entry means
 * "at the bottom". The open "search in chat" of each chat is kept too, so the other layout of
 * the same chat (phone or two-pane) takes it up.
 *
 * Chats are told apart by server and session: the same session id on two servers is two chats.
 */
class ScrollMemory {
    data class Anchor(val key: String, val offset: Int)

    /** An open search: its query and the match shown, null before one is. */
    data class Search(val query: String, val shown: ChatSearchMatch?)

    private val lock = SynchronizedObject()
    private val anchors = HashMap<Pair<String, String>, Anchor>()
    private val searches = HashMap<Pair<String, String>, Search>()

    fun get(serverId: String, sessionId: String): Anchor? = synchronized(lock) { anchors[serverId to sessionId] }

    /** Stores [anchor] for the chat; null clears it (the user is at the bottom). */
    fun put(serverId: String, sessionId: String, anchor: Anchor?) {
        val key = serverId to sessionId
        synchronized(lock) { if (anchor == null) anchors.remove(key) else anchors[key] = anchor }
    }

    fun search(serverId: String, sessionId: String): Search? = synchronized(lock) { searches[serverId to sessionId] }

    /** Stores the open search of the chat; null when it is closed. */
    fun putSearch(serverId: String, sessionId: String, search: Search?) {
        val key = serverId to sessionId
        synchronized(lock) { if (search == null) searches.remove(key) else searches[key] = search }
    }

    /** Only [serverIds] are saved servers: the places in the chats of any other one are forgotten. */
    fun retainServers(serverIds: Set<String>) {
        synchronized(lock) {
            anchors.keys.retainAll { it.first in serverIds }
            searches.keys.retainAll { it.first in serverIds }
        }
    }
}
