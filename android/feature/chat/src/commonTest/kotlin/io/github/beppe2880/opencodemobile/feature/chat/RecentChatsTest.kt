package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.ToolFile
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RecentChatsTest {
    private val label: (ModelRef) -> ModelLabel = { ModelLabel("Claude Haiku", "Anthropic") }

    private fun rows(messages: List<Message>, grouped: Boolean = false): List<ChatItem> =
        ChatItemsBuilder.build(messages, running = false, showReasoning = true, modelLabel = label, groupActivity = grouped, groupThoughts = grouped)

    private fun preview(
        items: List<ChatItem>,
        grouped: Boolean = false,
        maxMessages: Int = RecentChats.PREVIEW_MESSAGES,
        maxWeight: Long = RecentChats.PREVIEW_MAX_WEIGHT,
        maxRowWeight: Long = RecentChats.PREVIEW_MAX_ROW_WEIGHT,
    ) = RecentChat.of(
        items,
        showReasoning = true,
        groupActivity = grouped,
        groupThoughts = grouped,
        updatedAt = 1,
        maxMessages = maxMessages,
        maxWeight = maxWeight,
        maxRowWeight = maxRowWeight,
    )

    private fun messagesOf(rows: List<ChatItem>): Set<String> = ArrayList<String>().also { ids -> rows.forEach { it.messageIds(ids) } }.toSet()

    /** A preview of [weight] that comes from one short row. */
    private fun weighing(weight: Long) = RecentChat(listOf(ChatItem.Text("m/text-0", "x", false)), 1, weight, 1, true, false, false, emptyMap(), null)

    @Test
    fun aPreviewIsTheEndOfTheRowsFromAtMostEightMessages() {
        for (grouped in listOf(false, true)) {
            val messages = TranscriptFixture.closedTurns(20)
            val items = rows(messages, grouped)

            val preview = assertNotNull(preview(items, grouped))

            assertEquals(items.takeLast(preview.rows.size), preview.rows)
            assertTrue(preview.rows.size < items.size)
            val from = messagesOf(preview.rows)
            assertEquals(from.size, preview.messages)
            assertTrue(preview.messages in 1..RecentChats.PREVIEW_MESSAGES)
            // The row before the first one would have passed the limit.
            val before = messagesOf(items.takeLast(preview.rows.size + 1))
            assertTrue(before.size > RecentChats.PREVIEW_MESSAGES)
            // Whole rows only: every message of a group is counted, none is cut out of it.
            assertTrue(messages.map { it.id }.containsAll(from))
        }
    }

    @Test
    fun theMessageLimitIsTheOneAsked() {
        val items = rows(TranscriptFixture.closedTurns(20))
        for (limit in listOf(1, 3, 5, 8, 12)) {
            val preview = assertNotNull(preview(items, maxMessages = limit))
            assertTrue(preview.messages <= limit)
            assertEquals(items.takeLast(preview.rows.size), preview.rows)
        }
    }

    @Test
    fun aShortChatIsKeptWhole() {
        val items = rows(TranscriptFixture.closedTurns(1))
        assertEquals(items, assertNotNull(preview(items)).rows)
        assertNull(preview(emptyList()))
    }

    @Test
    fun theRowsAreCopiedOutOfTheList() {
        val items = rows(TranscriptFixture.closedTurns(20))
        // As the chat holds them once older history is still to come: a view of a longer list.
        val view = items.subList(3, items.size)

        val preview = assertNotNull(preview(view))

        assertNotSame<List<ChatItem>>(view, preview.rows)
        assertTrue(preview.rows is ArrayList<ChatItem>)
        preview.rows.forEachIndexed { index, row -> assertSame(view[view.size - preview.rows.size + index], row) }
    }

    @Test
    fun aPreviewStaysWithinItsWeight() {
        // Tool results of 16,000 characters: eight messages would weigh far more than a preview may.
        val heavy = (1..3).flatMap { turn ->
            TranscriptFixture.turn(turn).map { message ->
                if (message !is Message.Assistant) return@map message
                message.copy(parts = message.parts.map { if (it is Part.Tool) it.copy(output = "o".repeat(16_000)) else it })
            }
        }
        val items = rows(heavy)

        val preview = assertNotNull(preview(items))

        assertTrue(preview.weight <= RecentChats.PREVIEW_MAX_WEIGHT)
        assertTrue(preview.messages < RecentChats.PREVIEW_MESSAGES)
        assertEquals(items.takeLast(preview.rows.size), preview.rows)
        // The weight counts two bytes a character, whatever the text.
        assertTrue(preview.weight >= 2L * preview.rows.sumOf { row -> if (row is ChatItem.Text) row.text.length else 0 })
    }

    @Test
    fun aGiantRowIsNotKeptNorAnythingBeforeIt() {
        val giant = ChatItem.Text("m2/text-0", "x".repeat(RecentChats.PREVIEW_MAX_ROW_WEIGHT.toInt()), false)
        val after = ChatItem.Text("m3/text-0", "short", false)
        val before = ChatItem.Text("m1/text-0", "short", false)

        assertEquals(listOf<ChatItem>(after), assertNotNull(preview(listOf(before, giant, after))).rows)
        // As the newest row, nothing is kept at all.
        assertNull(preview(listOf(before, giant)))
    }

    @Test
    fun contentOfImagesAndFilesIsNeverKept() {
        val text = ChatItem.Text("m3/text-0", "answer", false)
        val image = ImageAttachment("a.png", "image/png", "data:image/png;base64,AAAA")
        val inlineImage = ChatItem.User("m2", "look", pending = false, attachments = 1, images = listOf(image))
        val cachedImage = inlineImage.copy(images = listOf(ImageAttachment("a.png", "image/png", CachedMedia.uri("image/png", "/cache/a-4.png"))))
        val withoutContent = inlineImage.copy(images = listOf(ImageAttachment("a.png", "image/png", null)))
        val tool = Part.Tool("call", "read", ToolStatus.Completed, "{}", files = listOf(ToolFile("data:image/png;base64,AAAA", "image/png", "a.png")))
        val inlineFile = ChatItem.Tools("tools-m2/call", listOf(tool), owners = listOf("m2"))
        val storedFile = inlineFile.copy(tools = listOf(tool.copy(files = listOf(ToolFile("data:image/png;base64,", "image/png", "a.png")))))
        val storedGroup = ChatItem.Activity("tools-m2/call", listOf(storedFile))
        val inlineGroup = ChatItem.Activity("tools-m2/call", listOf(inlineFile))

        assertEquals(listOf<ChatItem>(text), assertNotNull(preview(listOf(inlineImage, text))).rows)
        assertEquals(listOf<ChatItem>(text), assertNotNull(preview(listOf(inlineFile, text))).rows)
        assertEquals(listOf<ChatItem>(text), assertNotNull(preview(listOf(inlineGroup, text))).rows)
        assertEquals(listOf(storedGroup, text), assertNotNull(preview(listOf(storedGroup, text))).rows)
        // A reference to the media cache or a missing payload is no content.
        assertEquals(2, assertNotNull(preview(listOf(cachedImage, text))).rows.size)
        assertEquals(2, assertNotNull(preview(listOf(withoutContent, text))).rows.size)
        assertEquals(2, assertNotNull(preview(listOf(storedFile, text))).rows.size)
    }

    @Test
    fun theNamesOfTheModelsShownAreKept() {
        val messages = TranscriptFixture.closedTurns(20)
        val asked = ArrayList<ModelRef>()

        val preview = assertNotNull(
            RecentChat.of(rows(messages), true, false, false, updatedAt = 1, messages = messages, modelLabel = { asked += it; label(it) }),
        )

        assertEquals(mapOf(TranscriptFixture.model.key to ModelLabel("Claude Haiku", "Anthropic")), preview.labels)
        // Only the newest messages are read for it, not the transcript.
        assertEquals(1, asked.size)
    }

    @Test
    fun theNamesCountInTheWeightAndNeverPassTheLimit() {
        val messages = TranscriptFixture.closedTurns(1)
        val items = rows(messages)
        val long = ModelLabel("n".repeat(2_000), "p".repeat(2_000))
        fun of(maxWeight: Long) = assertNotNull(
            RecentChat.of(items, true, false, false, updatedAt = 1, messages = messages, modelLabel = { long }, maxWeight = maxWeight),
        )
        val rowsOnly = assertNotNull(preview(items)).weight

        val named = of(RecentChats.PREVIEW_MAX_WEIGHT)
        assertEquals(mapOf(TranscriptFixture.model.key to long), named.labels)
        assertTrue(named.weight >= rowsOnly + 2L * 4_000)

        // The rows fit exactly: the name would pass the limit, so it is left out and the rows stay.
        for (limit in listOf(rowsOnly, rowsOnly + 1, named.weight - 1)) {
            val tight = of(limit)
            assertEquals(items, tight.rows)
            assertTrue(tight.labels.isEmpty())
            assertEquals(rowsOnly, tight.weight)
            assertTrue(tight.weight <= limit)
        }
        assertEquals(named.labels, of(named.weight).labels)
    }

    @Test
    fun aPreviewIsCurrentForTheSameSessionStateAndSettings() {
        val preview = assertNotNull(preview(rows(TranscriptFixture.closedTurns(2))))

        assertTrue(preview.isCurrent(1, showReasoning = true, groupActivity = false, groupThoughts = false))
        assertTrue(!preview.isCurrent(2, showReasoning = true, groupActivity = false, groupThoughts = false))
        assertTrue(!preview.isCurrent(null, showReasoning = true, groupActivity = false, groupThoughts = false))
        assertTrue(!preview.isCurrent(1, showReasoning = false, groupActivity = false, groupThoughts = false))
        assertTrue(!preview.isCurrent(1, showReasoning = true, groupActivity = true, groupThoughts = false))
        assertTrue(!preview.isCurrent(1, showReasoning = true, groupActivity = false, groupThoughts = true))
        // Without a known state of the session when it was left, it is never current.
        assertTrue(!weighing(1).let { RecentChat(it.rows, 1, 1, null, true, false, false, emptyMap(), null) }.isCurrent(null, true, false, false))
    }

    @Test
    fun theEleventhChatForgetsTheOneUsedLeastRecently() {
        val recent = RecentChats()
        for (chat in 1..10) {
            recent.open("s", "c$chat")
            recent.keep("s", "c$chat", weighing(100))
        }
        assertEquals(RecentChats.Stats(chats = 10, previews = 10, weight = 1_000, messages = 10, rows = 10), recent.stats())
        // Used again: the second one is now the least recent.
        assertNotNull(recent.open("s", "c1"))
        recent.keep("s", "c1", weighing(100))

        // The chat on screen counts as one of the ten, before it leaves anything.
        assertNull(recent.open("s", "c11"))

        assertEquals(RecentChats.Stats(chats = 10, previews = 9, weight = 900, messages = 9, rows = 9), recent.stats())
        assertNull(recent.open("s", "c2"))
        assertNotNull(recent.open("s", "c1"))
    }

    @Test
    fun theChatOnScreenTakesItsPreview() {
        val recent = RecentChats()
        val preview = weighing(100)
        recent.keep("s", "c", preview)

        assertSame(preview, recent.open("s", "c"))

        assertEquals(RecentChats.Stats(chats = 1, previews = 0, weight = 0, messages = 0, rows = 0), recent.stats())
        assertNull(recent.open("s", "c"))
        // It leaves a new one, or nothing.
        recent.keep("s", "c", null)
        assertNull(recent.open("s", "c"))
    }

    @Test
    fun roomIsMadeBeforeAPreviewIsKept() {
        val recent = RecentChats(maxChats = 10, maxWeight = 1_000)
        for (chat in 1..4) recent.keep("s", "c$chat", weighing(300))
        // The fourth did not fit beside three: the least recent one lost its preview, not its place.
        assertEquals(RecentChats.Stats(chats = 4, previews = 3, weight = 900, messages = 3, rows = 3), recent.stats())

        recent.keep("s", "c5", weighing(700))

        assertEquals(RecentChats.Stats(chats = 5, previews = 2, weight = 1_000, messages = 2, rows = 2), recent.stats())
        assertNull(recent.open("s", "c2"))
        assertNull(recent.open("s", "c3"))
        assertNotNull(recent.open("s", "c4"))
        assertNotNull(recent.open("s", "c5"))
    }

    @Test
    fun theWeightNeverPassesTheLimit() {
        val recent = RecentChats(maxChats = 10, maxWeight = 1_000)
        var seed = 433
        repeat(500) { step ->
            seed = seed * 1_103_515_245 + 12_345
            val chat = "c${(seed ushr 8) % 14}"
            val weight = ((seed ushr 12) % 1_300).toLong()
            when (step % 3) {
                0 -> recent.open("s", chat)
                else -> recent.keep("s", chat, weighing(weight))
            }
            val stats = recent.stats()
            assertTrue(stats.weight in 0..1_000, "weight ${stats.weight} at step $step")
            assertTrue(stats.chats <= 10)
            assertEquals(stats.previews, stats.messages)
        }
    }

    @Test
    fun aPreviewHeavierThanEverythingKeptIsNotKept() {
        val recent = RecentChats(maxChats = 10, maxWeight = 1_000)
        recent.keep("s", "c1", weighing(400))

        recent.keep("s", "c2", weighing(1_001))

        // The chat is remembered; what the other one left stays.
        assertEquals(RecentChats.Stats(chats = 2, previews = 1, weight = 400, messages = 1, rows = 1), recent.stats())
        assertNull(recent.open("s", "c2"))
    }

    @Test
    fun theSameSessionOnTwoServersIsTwoChats() {
        val recent = RecentChats()
        val first = weighing(100)
        val second = weighing(200)
        recent.keep("a", "ses_1", first)
        recent.keep("b", "ses_1", second)

        recent.invalidate("a", "ses_1")

        assertNull(recent.open("a", "ses_1"))
        assertSame(second, recent.open("b", "ses_1"))
    }

    @Test
    fun aChangedSessionLosesItsPreviewAndADeletedOneItsPlace() {
        val recent = RecentChats()
        for (chat in 1..3) recent.keep("s", "c$chat", weighing(100))

        recent.invalidate("s", "c1")
        recent.invalidate("s", "unknown")
        assertEquals(RecentChats.Stats(chats = 3, previews = 2, weight = 200, messages = 2, rows = 2), recent.stats())

        recent.forget("s", "c2")
        assertEquals(RecentChats.Stats(chats = 2, previews = 1, weight = 100, messages = 1, rows = 1), recent.stats())
    }

    @Test
    fun anEventOfASessionDropsWhatItLeftWhicheverScreenIsOpen() {
        val recent = RecentChats()
        fun kept(): Boolean {
            val had = recent.open("s", "c1") != null
            recent.keep("s", "c1", weighing(100))
            return had
        }
        recent.keep("s", "c1", weighing(100))
        recent.keep("other", "c1", weighing(100))

        // These leave the transcript as it is.
        recent.onSessionEvent("s", ServerEvent.Viewed("c1", 5))
        recent.onSessionEvent("s", ServerEvent.SessionChanged("c1", change = ServerEvent.SessionChange.Renamed("New title")))
        recent.onSessionEvent("s", ServerEvent.SessionChanged("c1", change = ServerEvent.SessionChange.Archived))
        recent.onSessionEvent("s", ServerEvent.SessionChanged("c1", change = ServerEvent.SessionChange.Metadata))
        recent.onSessionEvent("s", ServerEvent.StepStarted("c2", "m", "build", TranscriptFixture.model, 1))
        assertTrue(kept())

        val changes = listOf(
            ServerEvent.StepStarted("c1", "m", "build", TranscriptFixture.model, 1),
            ServerEvent.ExecutionStarted("c1"),
            ServerEvent.TranscriptChanged("c1", "session.compaction.ended"),
            ServerEvent.RevertChanged("c1", "msg_1"),
            ServerEvent.InboxEnqueued("c1", "inb_1", "queued", 1),
            ServerEvent.PermissionChanged("c1"),
            ServerEvent.SessionChanged("c1"),
            ServerEvent.SessionChanged("c1", relocation = ServerEvent.SessionLocation("/other", "p")),
        )
        for (event in changes) {
            recent.onSessionEvent("s", event)
            assertTrue(!kept(), "$event")
        }
        // The same session id on another server is another chat.
        assertEquals(RecentChats.Stats(chats = 2, previews = 2, weight = 200, messages = 2, rows = 2), recent.stats())

        recent.onSessionEvent("s", ServerEvent.SessionChanged("c1", deleted = true))
        assertEquals(RecentChats.Stats(chats = 1, previews = 1, weight = 100, messages = 1, rows = 1), recent.stats())
    }

    @Test
    fun reconnectKeepsUnchangedRowsButNotEditedOrRevertedOnes() {
        val recent = RecentChats()
        val session = Session("c1", null, "p", "Chat", "/repo", null, null, 0.0, TokenUsage(), null, 0, 1, null)
        val kept = weighing(100)
        recent.keep("a", "c1", kept)
        recent.keep("a", "c2", weighing(100))
        recent.keep("a", "c3", weighing(100))
        recent.keep("b", "c1", weighing(100))

        recent.onConnected("a")
        recent.onSessionsRead("a", listOf(session, session.copy(id = "c2", updatedAt = 2), session.copy(id = "c3", revertMessageId = "m")))

        assertSame(kept, recent.open("a", "c1"))
        assertNull(recent.open("a", "c2"))
        assertNull(recent.open("a", "c3"))
        assertNotNull(recent.open("b", "c1"))
    }

    @Test
    fun aFilteredRefreshDoesNotConfirmMissingSessions() {
        val recent = RecentChats()
        recent.keep("a", "c1", weighing(100))
        recent.keep("a", "c2", weighing(100))
        recent.keep("b", "c1", weighing(100))

        recent.onConnected("a")
        recent.onSessionsRead("a", emptyList())

        assertNull(recent.open("a", "c1"))
        assertNull(recent.open("a", "c2"))
        assertNotNull(recent.open("b", "c1"))
    }

    @Test
    fun aRemovedServerLeavesNothing() {
        val recent = RecentChats()
        recent.keep("a", "c1", weighing(100))
        recent.keep("b", "c1", weighing(100))

        recent.retainServers(setOf("b"))

        assertEquals(RecentChats.Stats(chats = 1, previews = 1, weight = 100, messages = 1, rows = 1), recent.stats())
        assertNull(recent.open("a", "c1"))
    }

    @Test
    fun memoryPressureDropsTheLeastRecentHalfOrEverything() {
        val recent = RecentChats(maxChats = 10, maxWeight = 1_000)
        for (chat in 1..10) recent.keep("s", "c$chat", weighing(100))

        recent.onMemoryPressure(critical = false)

        // Half of the chats and of the weight, the most recent ones.
        assertEquals(RecentChats.Stats(chats = 5, previews = 5, weight = 500, messages = 5, rows = 5), recent.stats())
        assertNotNull(recent.open("s", "c10"))
        assertNull(recent.open("s", "c5"))

        recent.onMemoryPressure(critical = true)

        assertEquals(RecentChats.Stats(chats = 0, previews = 0, weight = 0, messages = 0, rows = 0), recent.stats())
        // Afterwards it keeps previews again, within the same limits.
        recent.keep("s", "c1", weighing(100))
        assertNotNull(recent.open("s", "c1"))
    }

    @Test
    fun memoryPressureCountsWeightToo() {
        val recent = RecentChats(maxChats = 10, maxWeight = 1_000)
        recent.keep("s", "c1", weighing(300))
        recent.keep("s", "c2", weighing(300))
        recent.keep("s", "c3", weighing(300))

        recent.onMemoryPressure(critical = false)

        // Three chats are within half of ten, 900 is not within half of 1,000.
        assertEquals(RecentChats.Stats(chats = 3, previews = 1, weight = 300, messages = 1, rows = 1), recent.stats())
        assertNotNull(recent.open("s", "c3"))
    }
}
