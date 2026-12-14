package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import io.github.beppe2880.opencodemobile.core.domain.TranscriptReducer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [ChatItemsMemo] against [ChatItemsBuilder]: every step of every scenario goes through both,
 * with every combination of the display settings, and all rows must be equal (keys, footers,
 * token counts, durations, copied text).
 */
class ChatItemsMemoTest {

    private val model = TranscriptFixture.model
    private val names = mapOf("haiku" to ModelLabel("Claude Haiku", "Anthropic"))

    private class Settings(val showReasoning: Boolean, val groupActivity: Boolean, val groupThoughts: Boolean)

    /** One memo per combination of the settings, fed the same steps. */
    private inner class Replay(var labels: Map<String, ModelLabel> = names) {
        private val memos = (0 until 8).map { Settings(it and 1 != 0, it and 2 != 0, it and 4 != 0) to ChatItemsMemo() }

        /** Messages the memo kept in the last step, at least: the smallest over the settings. */
        var reused = 0
            private set

        fun check(transcript: List<Message>, running: Boolean): List<ChatItem> {
            // As in the chat, every build gets a list of its own.
            val messages = transcript.toList()
            val label: (ModelRef) -> ModelLabel = { labels[it.id] ?: ModelLabel(it.id, it.providerId) }
            var plain = emptyList<ChatItem>()
            reused = Int.MAX_VALUE
            for ((settings, memo) in memos) {
                val expected = ChatItemsBuilder.build(messages, running, settings.showReasoning, label, settings.groupActivity, settings.groupThoughts)
                val actual = memo.build(messages, running, settings.showReasoning, label, labels, settings.groupActivity, settings.groupThoughts)
                val where = "reasoning=${settings.showReasoning} activity=${settings.groupActivity} thoughts=${settings.groupThoughts}"
                assertEquals(expected.map { it.key }, actual.map { it.key }, where)
                for (i in expected.indices) assertEquals(expected[i], actual[i], "$where row $i")
                assertEquals(actual.map { it.key }.distinct().size, actual.size, "row keys are unique")
                reused = minOf(reused, memo.reusedMessages)
                if (settings.showReasoning && !settings.groupActivity && !settings.groupThoughts) plain = actual
            }
            return plain
        }
    }

    private fun user(id: String, at: Long, text: String = "prompt", pending: Boolean = false) = Message.User(id, at, text, pending = pending)

    private fun tool(id: String, status: ToolStatus = ToolStatus.Completed) = Part.Tool(id, "read", status, """{"filePath":"/a/$id"}""", output = "out $id")

    private fun assistant(id: String, at: Long, parts: List<Part>, completed: Long? = at + 1_000, error: String? = null) =
        Message.Assistant(id, at, "build", model, parts, completedAt = completed, error = error, cost = 0.01, tokens = TokenUsage(output = 10))

    private fun idle(id: String, at: Long, outcome: SessionOutcome = SessionOutcome.Succeeded, error: String? = null) =
        Message.Idle(id, at, outcome, error)

    /** Applies [events] one by one, checking after each. */
    private fun Replay.stream(start: List<Message>, events: List<ServerEvent.SessionScoped>, running: Boolean = true): List<Message> {
        var messages = start
        for (event in events) {
            messages = TranscriptReducer.reduce(messages, event)
            check(messages, running)
        }
        return messages
    }

    @Test
    fun `a streamed answer after closed turns keeps their rows and equals a full build at every event`() {
        val replay = Replay()
        val closed = TranscriptFixture.closedTurns(5)
        var messages = closed + user(TranscriptFixture.id(6, 0), 600_000)
        replay.check(messages, running = true)

        messages = replay.stream(messages, TranscriptFixture.streamingStep(turn = 6, deltas = 40))
        // Only the open turn was built again.
        assertEquals(closed.size, replay.reused)

        val ended = ServerEvent.ExecutionEnded(TranscriptFixture.SESSION, SessionOutcome.Succeeded, TranscriptFixture.id(6, 5), 660_000)
        messages = TranscriptReducer.reduce(messages, ended)
        val rows = replay.check(messages, running = false)
        assertEquals(6, rows.count { it is ChatItem.Footer })
        // The turn is closed now: the next build keeps it too.
        replay.check(messages, running = false)
        assertEquals(messages.size, replay.reused)
    }

    @Test
    fun `a prompt steered into the running execution still gets one footer`() {
        // Without an idle marker of its own, the open turn alone looks like a session of an
        // older server, where every prompt closes the turn before it.
        val replay = Replay()
        var messages = TranscriptFixture.closedTurns(1) + listOf(
            user("msg_0002_0", 200_000, "go"),
            assistant("msg_0002_1", 200_100, listOf(Part.Text(0, "first step"))),
            user("msg_0002_2", 200_500, "also this"),
        )
        replay.check(messages, running = true)
        val events = listOf(
            ServerEvent.StepStarted(TranscriptFixture.SESSION, "msg_0002_3", "build", model, 201_200),
            ServerEvent.TextStarted(TranscriptFixture.SESSION, "msg_0002_3", 0),
            ServerEvent.TextDelta(TranscriptFixture.SESSION, "msg_0002_3", 0, "second "),
            ServerEvent.TextDelta(TranscriptFixture.SESSION, "msg_0002_3", 0, "step"),
        )
        messages = replay.stream(messages, events)
        assertEquals(TranscriptFixture.closedTurns(1).size, replay.reused)
        val streaming = replay.check(messages, running = true)
        assertEquals(1, streaming.count { it is ChatItem.Footer })

        messages = replay.stream(
            messages,
            listOf(
                ServerEvent.TextEnded(TranscriptFixture.SESSION, "msg_0002_3", 0, "second step"),
                ServerEvent.StepEnded(TranscriptFixture.SESSION, "msg_0002_3", "stop", 0.0, TokenUsage(output = 5), 202_000),
            ),
        )
        messages = TranscriptReducer.reduce(messages, ServerEvent.ExecutionEnded(TranscriptFixture.SESSION, SessionOutcome.Succeeded, "msg_0002_4", 202_100))
        val done = replay.check(messages, running = false)
        assertEquals(2, done.count { it is ChatItem.Footer })
        assertEquals("first step\n\nsecond step", (done.last { it is ChatItem.Footer } as ChatItem.Footer).copyText)
    }

    @Test
    fun `sessions without idle markers keep the turns before the last prompt`() {
        val replay = Replay()
        val closed = TranscriptFixture.closedTurns(4, idle = false)
        var messages = closed + user(TranscriptFixture.id(5, 0), 500_000)
        replay.check(messages, running = true)
        messages = replay.stream(messages, TranscriptFixture.streamingStep(turn = 5, deltas = 10))
        assertEquals(closed.size, replay.reused)
        replay.check(messages, running = false)

        // The first idle marker changes how every turn before it is read.
        messages = TranscriptReducer.reduce(messages, ServerEvent.ExecutionEnded(TranscriptFixture.SESSION, SessionOutcome.Succeeded, "msg_0005_5", 560_000))
        val rows = replay.check(messages, running = false)
        assertEquals(0, replay.reused)
        assertEquals(1, rows.count { it is ChatItem.Footer })
    }

    @Test
    fun `tool ids repeated in every step keep unique rows`() {
        val replay = Replay()
        val closed = (1..3).flatMap { turn -> TranscriptFixture.turn(turn, callIds = { "call_$it" }) }
        var messages = closed + user(TranscriptFixture.id(4, 0), 400_000)
        replay.check(messages, running = true)
        messages = replay.stream(messages, TranscriptFixture.streamingStep(turn = 4, deltas = 5))
        assertEquals(closed.size, replay.reused)
        replay.check(messages, running = false)
    }

    @Test
    fun `errors and interrupted turns are kept like any closed turn`() {
        val replay = Replay()
        val closed = listOf(
            user("m01", 1_000),
            assistant("m02", 1_100, listOf(tool("t1", ToolStatus.Error)), error = "boom"),
            idle("m03", 2_500, SessionOutcome.Failed, error = "Rate limited"),
            user("m04", 3_000),
            assistant("m05", 3_100, listOf(Part.Reasoning(0, "hm", startedAt = 3_100, completedAt = 3_600), Part.Text(0, "partial"))),
            idle("m06", 4_500, SessionOutcome.Interrupted),
            // A step that never completed, then the execution ended: no footer, the turn ends on tool rows.
            user("m07", 5_000),
            assistant("m08", 5_100, listOf(tool("t2")), completed = null),
            idle("m09", 6_000, SessionOutcome.Interrupted),
            user("m10", 7_000),
            assistant(
                "m11",
                7_100,
                listOf(Part.Reasoning(0, "", startedAt = 7_100, completedAt = 7_200), Part.Reasoning(1, "tail", startedAt = 7_200, completedAt = 7_210)),
            ),
        )
        for (size in 1..closed.size) replay.check(closed.take(size), running = size % 2 == 0)
        var messages = closed + idle("m12", 8_000) + user("m13", 9_000)
        replay.check(messages, running = true)
        messages = replay.stream(messages, TranscriptFixture.streamingStep(turn = 9, deltas = 5))
        assertTrue(replay.reused > 0)
    }

    @Test
    fun `an older page inserted before the transcript builds everything again`() {
        val replay = Replay()
        val all = TranscriptFixture.closedTurns(6)
        val newest = all.drop(14)
        replay.check(newest, running = false)
        // The page ends in the middle of a turn: its head joins the rows that were first.
        replay.check(all.drop(8), running = false)
        assertEquals(0, replay.reused)
        replay.check(all, running = false)
        replay.check(all, running = false)
        assertEquals(all.size, replay.reused)
    }

    @Test
    fun `a sync replacing an earlier message rebuilds from the turn it is in`() {
        val replay = Replay()
        val turns = TranscriptFixture.closedTurns(5)
        val streaming = turns + user(TranscriptFixture.id(6, 0), 600_000)
        replay.check(streaming, running = true)

        // Reloaded from the server: equal messages in new objects keep their rows.
        val reloaded = streaming.map {
            when (it) {
                is Message.Assistant -> it.copy(parts = it.parts.toList())
                is Message.User -> it.copy(text = it.text + "")
                else -> it
            }
        }
        replay.check(reloaded, running = true)
        assertEquals(turns.size, replay.reused)

        // The third turn's answer changed on the server.
        val edited = reloaded.toMutableList()
        val target = edited[2 * 6 + 4] as Message.Assistant
        edited[2 * 6 + 4] = target.copy(parts = target.parts.dropLast(1) + Part.Text(0, "edited answer"))
        val rows = replay.check(edited, running = true)
        assertEquals(2 * 6, replay.reused)
        assertEquals("edited answer", (rows.filterIsInstance<ChatItem.Footer>()[2]).copyText)

        // A part of an old message deleted, then a whole old message.
        edited[3] = (edited[3] as Message.Assistant).let { it.copy(parts = it.parts.drop(1)) }
        replay.check(edited, running = true)
        assertEquals(0, replay.reused)
        edited.removeAt(8)
        replay.check(edited, running = true)
        assertEquals(6, replay.reused)
    }

    @Test
    fun `undo hides the newest turns and redo shows them again`() {
        val replay = Replay()
        val all = TranscriptFixture.closedTurns(5)
        replay.check(all, running = false)
        // A staged revert cuts the transcript at any prompt; redo brings the turns back.
        for (cut in all.indices.reversed()) replay.check(all.subList(0, cut), running = false)
        for (cut in all.indices) replay.check(all.subList(0, cut + 1), running = false)
        replay.check(all.subList(0, 12), running = false)
        assertEquals(12, replay.reused)
        // A new prompt commits the revert: the hidden turns are gone and another one follows.
        var messages = all.subList(0, 12) + user(TranscriptFixture.id(9, 0), 900_000, pending = true)
        replay.check(messages, running = false)
        messages = replay.stream(messages.dropLast(1) + user(TranscriptFixture.id(9, 0), 900_000), TranscriptFixture.streamingStep(turn = 9, deltas = 5))
        assertEquals(12, replay.reused)
    }

    @Test
    fun `undo and redo without idle markers`() {
        val replay = Replay()
        val all = TranscriptFixture.closedTurns(4, idle = false)
        replay.check(all, running = false)
        for (cut in all.indices.reversed()) replay.check(all.subList(0, cut), running = false)
        for (cut in all.indices) replay.check(all.subList(0, cut + 1), running = cut % 3 == 0)
    }

    @Test
    fun `attachments resolving and compactions change only what they touch`() {
        val replay = Replay()
        val turns = TranscriptFixture.closedTurns(3).toMutableList()
        turns[6] = (turns[6] as Message.User).copy(attachments = 1, images = listOf(ImageAttachment("a.png", "image/png", null)))
        replay.check(turns, running = false)

        // The image of the second turn's prompt arrives.
        turns[6] = (turns[6] as Message.User).copy(images = listOf(ImageAttachment("a.png", "image/png", "data:image/png;base64,AAAA")))
        val rows = replay.check(turns, running = false)
        assertEquals(6, replay.reused)
        assertEquals("data:image/png;base64,AAAA", rows.filterIsInstance<ChatItem.User>()[1].images.single().dataUri)

        // A compaction runs, then completes in place.
        val compacting = turns + Message.Notice("msg_0004_0", 400_000, NoticeKind.Compacting, "")
        replay.check(compacting, running = true)
        assertEquals(turns.size, replay.reused)
        val compacted = turns + Message.Notice("msg_0004_0", 400_000, NoticeKind.Compaction, "summary")
        replay.check(compacted, running = false)
        replay.check(compacted + TranscriptFixture.turn(5), running = false)
    }

    @Test
    fun `model names and settings changes build everything again`() {
        val replay = Replay()
        val messages = TranscriptFixture.closedTurns(3)
        replay.check(messages, running = false)
        replay.labels = mapOf("haiku" to ModelLabel("Haiku 4.5", "Anthropic"))
        val renamed = replay.check(messages, running = false)
        assertEquals(0, replay.reused)
        assertTrue(renamed.filterIsInstance<ChatItem.Footer>().all { it.model == "Haiku 4.5" })

        // One memo through every change of the settings, as in the chat.
        val memo = ChatItemsMemo()
        val label: (ModelRef) -> ModelLabel = { ModelLabel(it.id, it.providerId) }
        var previous = -1
        for (step in listOf(0, 1, 3, 7, 6, 4, 4, 0, 5, 2)) {
            val reasoning = step and 1 != 0
            val activity = step and 2 != 0
            val thoughts = step and 4 != 0
            assertEquals(
                ChatItemsBuilder.build(messages, false, reasoning, label, activity, thoughts),
                memo.build(messages.toList(), false, reasoning, label, null, activity, thoughts),
            )
            assertEquals(if (step == previous) messages.size else 0, memo.reusedMessages)
            previous = step
        }
    }

    @Test
    fun `a list that could have changed in place is built entirely`() {
        val memo = ChatItemsMemo()
        val label: (ModelRef) -> ModelLabel = { ModelLabel(it.id, it.providerId) }
        val messages = TranscriptFixture.closedTurns(2).toMutableList()
        memo.build(messages, false, true, label, null)
        messages[1] = (messages[1] as Message.Assistant).copy(parts = listOf(Part.Text(0, "changed in place")))

        assertEquals(ChatItemsBuilder.build(messages, false, true, label), memo.build(messages, false, true, label, null))
        assertEquals(0, memo.reusedMessages)
    }

    @Test
    fun `another transcript in the same memo shares nothing`() {
        val replay = Replay()
        replay.check(TranscriptFixture.closedTurns(3), running = false)
        val other = listOf(user("x1", 1), assistant("x2", 2, listOf(Part.Text(0, "hi"))), idle("x3", 3))
        replay.check(other, running = false)
        assertEquals(0, replay.reused)
        replay.check(emptyList(), running = true)
        replay.check(other, running = false)
    }

    @Test
    fun `pending and queued prompts come and go after the kept turns`() {
        val replay = Replay()
        val closed = TranscriptFixture.closedTurns(2)
        val pending = user("local-0", 300_000, "queued", pending = true)
        replay.check(closed + pending, running = false)
        replay.check(closed, running = false)
        replay.check(closed + pending, running = true)
        replay.check(closed + pending.copy(id = "msg_0003_0", pending = false), running = true)
        assertEquals(closed.size, replay.reused)
        // The working row follows the kept rows when nothing else does.
        val rows = replay.check(closed, running = true)
        assertTrue(rows.last() is ChatItem.Working)
    }

    @Test
    fun `random edits of random transcripts always equal a full build`() {
        var kept = 0
        var rebuilt = 0
        repeat(60) { seed ->
            val random = Random(seed)
            val replay = Replay()
            var messages = randomTranscript(random, idle = seed % 3 != 0)
            replay.check(messages, running = random.nextBoolean())
            repeat(40) {
                messages = mutate(random, messages)
                replay.check(messages, running = random.nextBoolean())
                if (replay.reused > 0) kept++ else rebuilt++
            }
        }
        // Both ways are exercised: rows kept from the build before, and everything built again.
        assertTrue(kept > 300, "kept $kept")
        assertTrue(rebuilt > 300, "rebuilt $rebuilt")
    }

    private var nextId = 0

    private fun randomId() = "r" + (nextId++).toString().padStart(6, '0')

    private fun randomParts(random: Random, streaming: Boolean): List<Part> = buildList {
        var reasoning = 0
        var text = 0
        repeat(random.nextInt(0, 5)) {
            when (random.nextInt(0, 6)) {
                0, 1 -> add(tool("call_${random.nextInt(0, 3)}_$size", if (random.nextInt(0, 6) == 0) ToolStatus.Running else ToolStatus.Completed))
                2 -> add(Part.Text(text++, if (random.nextInt(0, 5) == 0) "" else "text ${random.nextInt()}"))
                // Short thoughts right after another one continue it; some are empty.
                else -> {
                    val start = random.nextLong(0, 10_000)
                    val took = if (random.nextBoolean()) random.nextLong(0, 900) else random.nextLong(1_000, 9_000)
                    val thought = if (random.nextInt(0, 4) == 0) "" else "thought ${random.nextInt(0, 4)}"
                    add(Part.Reasoning(reasoning++, thought, startedAt = start, completedAt = start + took))
                }
            }
        }
        if (streaming) {
            if (random.nextBoolean()) add(Part.Text(text, "str", streaming = true)) else add(Part.Reasoning(reasoning, "thi", streaming = true, startedAt = 5))
        }
    }

    private fun randomMessage(random: Random, idle: Boolean): Message {
        val at = random.nextLong(0, 1_000_000)
        return when (random.nextInt(0, if (idle) 12 else 10)) {
            0, 1 -> user(randomId(), at, pending = random.nextInt(0, 8) == 0)
            2 -> Message.Synthetic(randomId(), at)
            3 -> Message.Notice(randomId(), at, NoticeKind.entries[random.nextInt(NoticeKind.entries.size)], "notice")
            4 -> Message.Shell(randomId(), at, "ls", "exited", "out", "0")
            10, 11 -> idle(randomId(), at, SessionOutcome.entries[random.nextInt(3)], if (random.nextInt(0, 4) == 0) "failed" else null)
            else -> {
                val streaming = random.nextInt(0, 6) == 0
                assistant(
                    randomId(),
                    at,
                    randomParts(random, streaming),
                    completed = if (streaming || random.nextInt(0, 8) == 0) null else at + random.nextLong(0, 5_000),
                    error = if (random.nextInt(0, 10) == 0) "boom" else null,
                )
            }
        }
    }

    private fun randomTranscript(random: Random, idle: Boolean): List<Message> = List(random.nextInt(0, 40)) { randomMessage(random, idle) }

    private fun mutate(random: Random, messages: List<Message>): List<Message> {
        val idle = messages.any { it is Message.Idle } || random.nextInt(0, 10) == 0
        val list = messages.toMutableList()
        when (random.nextInt(0, 12)) {
            // Streaming: the last message grows, or a new one starts.
            0, 1, 2, 3 -> {
                val last = list.lastOrNull() as? Message.Assistant
                if (last != null && last.isStreaming) {
                    list[list.lastIndex] = if (random.nextInt(0, 5) == 0) {
                        last.copy(completedAt = last.createdAt + 100, parts = last.parts.map { if (it is Part.Text) it.copy(streaming = false) else it })
                    } else {
                        last.copy(parts = last.parts.dropLast(1) + Part.Text(9, "streamed ${random.nextInt()}", streaming = true))
                    }
                } else {
                    list += randomMessage(random, idle)
                }
            }
            4 -> list += randomMessage(random, idle)
            5 -> if (list.isNotEmpty()) list.removeAt(random.nextInt(list.size))
            6 -> if (list.isNotEmpty()) list[random.nextInt(list.size)] = randomMessage(random, idle)
            7 -> list.addAll(0, List(random.nextInt(1, 6)) { randomMessage(random, idle) })
            8 -> if (list.isNotEmpty()) return list.subList(0, random.nextInt(list.size + 1)).toList()
            9 -> list.add(random.nextInt(list.size + 1), randomMessage(random, idle))
            // A reload: equal messages in new objects.
            10 -> return list.map { if (it is Message.Assistant) it.copy(parts = it.parts.toList()) else it }
            else -> Unit
        }
        return list
    }
}
