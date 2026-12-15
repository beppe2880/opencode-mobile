package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.ref.WeakReference
import java.lang.reflect.Modifier
import java.util.IdentityHashMap

/**
 * What a preview keeps alive, checked on the object graph: everything reachable from a
 * [RecentChat], and from the [RecentChats] that holds ten of them. A preview must not reach
 * the transcript it was cut from, through a list view, a message or a row before its first.
 */
class RecentChatRetentionTest {
    private val label: (ModelRef) -> ModelLabel = { ModelLabel("Claude Haiku", "Anthropic") }

    /** Every object reachable from [root] through fields, arrays, collections and maps. */
    private fun reachable(root: Any): Set<Any> {
        val seen = IdentityHashMap<Any, Boolean>()
        val pending = ArrayDeque<Any>()
        pending += root
        while (pending.isNotEmpty()) {
            val value = pending.removeLast()
            if (seen.put(value, true) != null) continue
            when {
                value is String || value is Number || value is Boolean || value is Char || value is Enum<*> -> Unit
                value is Array<*> -> value.forEach { if (it != null) pending += it }
                value.javaClass.isArray -> Unit
                // Read through their contract: the fields of the JDK's own classes are closed to reflection.
                value is Map<*, *> -> value.forEach { (key, element) ->
                    if (key != null) pending += key
                    if (element != null) pending += element
                }
                value is Iterable<*> -> value.forEach { if (it != null) pending += it }
                value.javaClass.name.startsWith("java.") -> Unit
                else -> {
                    var type: Class<*>? = value.javaClass
                    while (type != null && type != Any::class.java) {
                        for (field in type.declaredFields) {
                            if (Modifier.isStatic(field.modifiers) || field.type.isPrimitive) continue
                            field.isAccessible = true
                            field.get(value)?.let { pending += it }
                        }
                        type = type.superclass
                    }
                }
            }
        }
        return seen.keys
    }

    private fun rows(messages: List<Message>, grouped: Boolean) =
        ChatItemsBuilder.build(messages, running = false, showReasoning = true, modelLabel = label, groupActivity = grouped, groupThoughts = grouped)

    private fun allRows(items: List<ChatItem>): List<ChatItem> = items.flatMap { item ->
        when (item) {
            is ChatItem.Activity -> listOf(item) + allRows(item.entries)
            is ChatItem.Thoughts -> listOf(item) + item.thoughts
            else -> listOf(item)
        }
    }

    @Test
    fun `a preview reaches no message and no row before its first`() {
        for (grouped in listOf(false, true)) {
            val messages = TranscriptFixture.closedTurns(60)
            val items = rows(messages, grouped)
            // As the chat holds them while older history is still to come: a view of a longer list.
            val view = items.subList(2, items.size)
            val preview = requireNotNull(RecentChat.of(view, true, grouped, grouped, updatedAt = 1, messages = messages, modelLabel = label))

            val reached = reachable(preview)

            assertTrue(reached.none { it is Message })
            assertTrue(reached.none { it === items || it === view || it === messages })
            val own = IdentityHashMap<Any, Boolean>().apply { allRows(preview.rows).forEach { put(it, true) } }
            assertTrue(reached.filterIsInstance<ChatItem>().all { it in own })
            assertEquals(allRows(preview.rows).size, reached.filterIsInstance<ChatItem>().size)
            // Far fewer objects than the rows of the transcript, which are about ten for each message.
            assertTrue("${reached.size} objects", reached.size < 400)
        }
    }

    @Test
    fun `ten previews hold the newest messages of ten chats and nothing more`() {
        val recent = RecentChats()
        repeat(RecentChats.MAX_CHATS + 3) { chat ->
            val messages = TranscriptFixture.closedTurns(60)
            recent.open("s", "c$chat")
            recent.keep("s", "c$chat", RecentChat.of(rows(messages, grouped = true), true, true, true, updatedAt = 1, messages = messages, modelLabel = label))
        }

        val stats = recent.stats()
        val reached = reachable(recent)

        assertEquals(RecentChats.MAX_CHATS, stats.chats)
        assertEquals(RecentChats.MAX_CHATS, stats.previews)
        assertTrue(stats.messages <= RecentChats.MAX_CHATS * RecentChats.PREVIEW_MESSAGES)
        assertTrue(stats.weight <= RecentChats.MAX_WEIGHT)
        assertEquals(RecentChats.MAX_CHATS, reached.count { it is RecentChat })
        assertTrue(reached.none { it is Message })
        assertTrue("${reached.size} objects", reached.size < RecentChats.MAX_CHATS * 400)
    }

    @Test
    fun `the transcript a preview was cut from can be collected`() {
        var messages: List<Message>? = TranscriptFixture.closedTurns(60)
        var items: List<ChatItem>? = rows(messages!!, grouped = false)
        val firstMessage = WeakReference(messages[0])
        val firstRow = WeakReference(items!![0])
        val list = WeakReference(items)
        val preview = requireNotNull(RecentChat.of(items.subList(1, items.size), true, false, false, updatedAt = 1, messages = messages, modelLabel = label))
        @Suppress("UNUSED_VALUE")
        messages = null
        @Suppress("UNUSED_VALUE")
        items = null

        var tries = 0
        while ((firstMessage.get() != null || firstRow.get() != null || list.get() != null) && tries++ < 20) {
            System.gc()
            Thread.sleep(20)
        }

        assertEquals(null, firstMessage.get())
        assertEquals(null, firstRow.get())
        assertEquals(null, list.get())
        assertTrue(preview.rows.isNotEmpty())
    }
}
