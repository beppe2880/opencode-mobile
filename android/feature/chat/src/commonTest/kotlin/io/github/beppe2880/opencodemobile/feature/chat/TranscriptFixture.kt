package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus

/**
 * The long conversation of issue #382: closed turns of one prompt, four assistant steps and an
 * idle marker. Each step thinks for 300 characters and has two tool results of 1,500; the last
 * one also answers with 1,500 characters.
 */
internal object TranscriptFixture {
    const val SESSION = "ses_1"
    val model = ModelRef("haiku", "anthropic")

    private fun text(seed: Int, length: Int): String = buildString(length) {
        var i = seed
        while (this.length < length) append("word").append(i++ % 97).append(' ')
        setLength(length)
    }

    /** Ids sort by creation, like the server's. */
    fun id(turn: Int, position: Int): String = "msg_${turn.toString().padStart(4, '0')}_$position"

    fun step(turn: Int, position: Int, answer: Boolean, callIds: (Int) -> String = { "call_${turn}_${position}_$it" }): Message.Assistant {
        val at = turn * 100_000L + position * 10_000L
        val parts = buildList {
            add(Part.Reasoning(0, text(turn + position, 300), startedAt = at, completedAt = at + 2_000))
            repeat(2) { i ->
                val input = """{"filePath":"/a/$turn/$position/$i"}"""
                val output = text(turn * 7 + i, 1_500)
                add(Part.Tool(callIds(i), "read", ToolStatus.Completed, input, output = output, startedAt = at + 2_500, completedAt = at + 3_000))
            }
            if (answer) add(Part.Text(0, text(turn * 13, 1_500)))
        }
        return Message.Assistant(
            id = id(turn, position),
            createdAt = at,
            agent = "build",
            model = model,
            parts = parts,
            completedAt = at + 5_000,
            cost = 0.01,
            tokens = TokenUsage(input = 100, output = 200, reasoning = 50, cacheRead = 10_000),
            streamedAt = at + 2_400,
        )
    }

    /** One closed turn; without [idle] it ends like on servers that write no idle marker. */
    fun turn(turn: Int, idle: Boolean = true, callIds: ((Int) -> String)? = null): List<Message> = buildList {
        add(Message.User(id(turn, 0), turn * 100_000L, "prompt $turn"))
        for (position in 1..4) {
            add(if (callIds == null) step(turn, position, answer = position == 4) else step(turn, position, answer = position == 4, callIds))
        }
        if (idle) add(Message.Idle(id(turn, 5), turn * 100_000L + 60_000, SessionOutcome.Succeeded))
    }

    fun closedTurns(count: Int, idle: Boolean = true): List<Message> = (1..count).flatMap { turn(it, idle) }

    /** The events of one more answer after [turns] closed turns: a prompt is already in place. */
    fun streamingStep(turn: Int, deltas: Int, delta: String = "12345678"): List<ServerEvent.SessionScoped> = buildList {
        val message = id(turn, 1)
        val at = turn * 100_000L + 10_000
        add(ServerEvent.StepStarted(SESSION, message, "build", model, at))
        add(ServerEvent.ReasoningStarted(SESSION, message, 0, at))
        repeat(4) { add(ServerEvent.ReasoningDelta(SESSION, message, 0, "thinking ")) }
        add(ServerEvent.ReasoningEnded(SESSION, message, 0, "", at + 1_000))
        add(ServerEvent.ToolInputStarted(SESSION, message, "call_0", "read", at + 1_100))
        add(ServerEvent.ToolInputDelta(SESSION, message, "call_0", """{"filePath":"""))
        add(ServerEvent.ToolCalled(SESSION, message, "call_0", """{"filePath":"/a"}"""))
        add(ServerEvent.ToolSucceeded(SESSION, message, "call_0", "contents", emptyMap(), at + 1_500))
        add(ServerEvent.TextStarted(SESSION, message, 0))
        repeat(deltas) { add(ServerEvent.TextDelta(SESSION, message, 0, delta)) }
        add(ServerEvent.TextEnded(SESSION, message, 0, delta.repeat(deltas)))
        add(ServerEvent.StepStreamed(SESSION, message, at + 4_000))
        add(ServerEvent.StepEnded(SESSION, message, "stop", 0.02, TokenUsage(output = 300), at + 5_000))
    }
}
