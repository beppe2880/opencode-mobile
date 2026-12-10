package io.github.beppe2880.opencodemobile.feature.chat

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * Where the user left each chat, for as long as the app runs (one instance per app). The
 * anchor is the key of the first visible row (the oldest one on screen)
 * plus its pixel offset, so the place survives new messages arriving below it. No entry means
 * "at the bottom". The open "search in chat" of each chat is kept too, so the other layout of
 * the same chat (phone or two-pane) takes it up.
 */
class ScrollMemory {
    data class Anchor(val key: String, val offset: Int)

    /** An open search: its query and the match shown, null before one is. */
    data class Search(val query: String, val shown: ChatSearchMatch?)

    private val lock = SynchronizedObject()
    private val anchors = HashMap<String, Anchor>()
    private val searches = HashMap<String, Search>()

    fun get(sessionId: String): Anchor? = synchronized(lock) { anchors[sessionId] }

    /** Stores [anchor] for [sessionId]; null clears it (the user is at the bottom). */
    fun put(sessionId: String, anchor: Anchor?) {
        synchronized(lock) { if (anchor == null) anchors.remove(sessionId) else anchors[sessionId] = anchor }
    }

    fun search(sessionId: String): Search? = synchronized(lock) { searches[sessionId] }

    /** Stores the open search of [sessionId]; null when it is closed. */
    fun putSearch(sessionId: String, search: Search?) {
        synchronized(lock) { if (search == null) searches.remove(sessionId) else searches[sessionId] = search }
    }
}
