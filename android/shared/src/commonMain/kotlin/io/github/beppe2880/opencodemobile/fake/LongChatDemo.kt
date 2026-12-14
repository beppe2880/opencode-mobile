package io.github.beppe2880.opencodemobile.fake

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData

/**
 * A long conversation with a long streamed answer, in the demo: the scenario the streaming
 * benchmark of `:benchmark` measures, also usable by hand. Sending `demo:long <turns> <pieces>`
 * in a demo chat replaces its transcript with that many closed turns and, [START_DELAY_MS]
 * later, streams an answer in that many pieces, one every [PIECE_MS].
 *
 * A closed turn is a prompt, four assistant steps and an idle marker. Each step thinks for 300
 * characters and has two tool results of 1,500; the last one also answers with 1,500.
 */
internal object LongChatDemo {
    /** Time for the history to load and settle before the answer starts. */
    const val START_DELAY_MS = 8_000L
    const val PIECE_MS = 16L
    private const val PREFIX = "demo:long"
    private const val MAX_TURNS = 400
    private const val MAX_PIECES = 5_000
    private const val TURN_MS = 120_000L

    class Script(val turns: Int, val pieces: Int)

    fun parse(prompt: String): Script? {
        val words = prompt.trim().split(' ').filter { it.isNotEmpty() }
        if (words.size != 3 || words[0] != PREFIX) return null
        val turns = words[1].toIntOrNull()?.takeIf { it in 0..MAX_TURNS } ?: return null
        val pieces = words[2].toIntOrNull()?.takeIf { it in 1..MAX_PIECES } ?: return null
        return Script(turns, pieces)
    }

    /** [turns] closed turns ending before [now], oldest first. */
    fun history(turns: Int, now: Long): List<Message> = buildList {
        val start = now - (turns + 1) * TURN_MS
        for (turn in 1..turns) {
            val at = start + turn * TURN_MS
            add(Message.User(id(turn, 0), at, "Prompt $turn: check the next module and report what you find."))
            for (step in 1..4) add(step(turn, step, at + step * 10_000L))
            add(Message.Idle(id(turn, 5), at + 60_000, SessionOutcome.Succeeded))
        }
    }

    /** The streamed answer's piece at [index]: eight characters of prose. */
    fun piece(index: Int): String = PIECES[index % PIECES.size]

    private fun id(turn: Int, position: Int) = "msg_long_${turn.toString().padStart(4, '0')}_$position"

    private fun step(turn: Int, step: Int, at: Long): Message.Assistant {
        val parts = buildList {
            add(Part.Reasoning(0, text(turn + step, 300), startedAt = at, completedAt = at + 2_000))
            repeat(2) { i ->
                add(
                    Part.Tool(
                        callId = "call_${turn}_${step}_$i",
                        name = "read",
                        status = ToolStatus.Completed,
                        input = """{"filePath":"/home/user/code/shop/module$turn/File$step$i.kt"}""",
                        output = text(turn * 7 + i, 1_500),
                        startedAt = at + 2_500,
                        completedAt = at + 3_000,
                    ),
                )
            }
            if (step == 4) add(Part.Text(0, text(turn * 13, 1_500)))
        }
        return Message.Assistant(
            id = id(turn, step),
            createdAt = at,
            agent = "build",
            model = SampleData.haiku,
            parts = parts,
            completedAt = at + 5_000,
            cost = 0.004,
            tokens = TokenUsage(input = 1_200, output = 400, reasoning = 80, cacheRead = 20_000),
            streamedAt = at + 2_400,
        )
    }

    private fun text(seed: Int, length: Int): String = buildString(length + 16) {
        var i = seed
        while (this.length < length) append(WORDS[i++ % WORDS.size]).append(' ')
        setLength(length)
    }

    private val WORDS = listOf(
        "the", "module", "reads", "its", "settings", "from", "a", "file", "and", "keeps", "them", "in", "memory",
        "until", "the", "next", "change", "is", "written", "back", "to", "disk", "by", "the", "store",
    )

    private val PIECES = listOf("The next", " step is", " to look", " at how ", "the data", " is kept", " on disk", ". Then: ")
}
