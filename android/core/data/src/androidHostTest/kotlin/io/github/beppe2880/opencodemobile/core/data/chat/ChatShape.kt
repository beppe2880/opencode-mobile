package io.github.beppe2880.opencodemobile.core.data.chat

import io.github.beppe2880.opencodemobile.core.data.cache.CachedEntry

/**
 * Stored transcripts of different sizes, as wire JSON, for the measurements of issue #433: closed
 * turns of one prompt, [steps] assistant steps and an idle marker. Each step thinks for 300
 * characters and has [tools] tool results of [toolChars]; the last step also answers with
 * [answerChars]. Synthetic text only: no real conversation is involved.
 */
internal class ChatShape(
    val name: String,
    val turns: Int,
    val steps: Int,
    val tools: Int,
    val toolChars: Int,
    val answerChars: Int,
) {
    private fun text(seed: Int, length: Int): String = buildString(length + 16) {
        var i = seed
        while (this.length < length) append("word").append(i++ % 97).append(' ')
        setLength(length)
    }

    fun id(session: String, turn: Int, position: Int): String = "msg_${session}_${turn.toString().padStart(4, '0')}_${position.toString().padStart(2, '0')}"

    private fun step(session: String, turn: Int, position: Int): String {
        val at = turn * 100_000L + position * 1_000L
        val calls = (0 until tools).joinToString(",") { i ->
            """{"type":"tool","id":"call_${turn}_${position}_$i","name":"read","executed":false,"state":{"status":"completed",""" +
                """"input":{"path":"/a/$turn/$position/$i"},"content":[{"type":"text","text":"${text(turn * 7 + i, toolChars)}"}],""" +
                """"metadata":{"truncated":false}},"time":{"created":${at + 250},"ran":${at + 260},"completed":${at + 300}}}"""
        }
        val answer = if (position == steps) """{"type":"text","text":"${text(turn * 13, answerChars)}"}""" else ""
        val content = listOf(
            """{"type":"reasoning","text":"${text(turn + position, 300)}","state":{"signature":"omitted"},"time":{"created":$at,"completed":${at + 200}}}""",
            calls,
            answer,
        ).filter { it.isNotEmpty() }.joinToString(",")
        return """{"id":"${id(session, turn, position)}","time":{"created":$at,"streamed":${at + 240},"completed":${at + 500}},"type":"assistant",""" +
            """"agent":"build","model":{"id":"claude-haiku-5-5","providerID":"anthropic","variant":"default"},"finish":"tool-calls",""" +
            """"cost":0.0018,"tokens":{"input":4,"output":202,"reasoning":0,"cache":{"read":0,"write":14233}},"content":[$content]}"""
    }

    /** One closed turn of [session], oldest entry first. */
    fun turn(session: String, turn: Int): List<CachedEntry> = buildList {
        val prompt = id(session, turn, 0)
        val idle = id(session, turn, steps + 1)
        add(CachedEntry(prompt, """{"id":"$prompt","time":{"created":${turn * 100_000L}},"type":"user","text":"prompt $turn"}"""))
        for (position in 1..steps) add(CachedEntry(id(session, turn, position), step(session, turn, position)))
        add(CachedEntry(idle, """{"id":"$idle","time":{"created":${turn * 100_000L + 60_000}},"type":"idle","outcome":"succeeded"}"""))
    }

    fun entries(session: String = name): List<CachedEntry> = (1..turns).flatMap { turn(session, it) }

    val entryCount: Int get() = turns * (steps + 2)

    companion object {
        /** A short exchange: 5 turns, about 10 KiB. */
        val Small = ChatShape("small", turns = 5, steps = 1, tools = 1, toolChars = 600, answerChars = 800)

        /** 40 turns of the conversation of issue #384, about 0.8 MiB. */
        val Medium = ChatShape("medium", turns = 40, steps = 4, tools = 2, toolChars = 1_500, answerChars = 1_500)

        /** The long conversation of issue #384: 996 entries, about 3.3 MiB. */
        val Large = ChatShape("large", turns = 166, steps = 4, tools = 2, toolChars = 1_500, answerChars = 1_500)

        /** As many entries as the store keeps, each step reading three files of 16,000 characters: about 32 MiB. */
        val HugeTools = ChatShape("huge-tools", turns = 166, steps = 4, tools = 3, toolChars = 16_000, answerChars = 2_000)

        val All = listOf(Small, Medium, Large, HugeTools)
    }
}
