package io.github.beppe2880.opencodemobile.core.data.chat

import io.github.beppe2880.opencodemobile.core.data.cache.CachedEntry

/**
 * The stored form of the long conversation of issue #384: [turns] closed turns of one prompt,
 * four assistant steps and an idle marker, as wire JSON. Each step thinks for 300 characters
 * and has two tool results of 1,500; the last one also answers with 1,500. 166 turns are 996
 * entries and about 3.3 MiB.
 */
internal object LongStoredTranscript {
    private fun text(seed: Int, length: Int): String = buildString(length + 16) {
        var i = seed
        while (this.length < length) append("word").append(i++ % 97).append(' ')
        setLength(length)
    }

    fun id(turn: Int, position: Int): String = "msg_${turn.toString().padStart(4, '0')}_$position"

    private fun step(turn: Int, position: Int): String {
        val at = turn * 100_000L + position * 10_000L
        val tools = (0..1).joinToString(",") { i ->
            """{"type":"tool","id":"call_${turn}_${position}_$i","name":"read","executed":false,"state":{"status":"completed",""" +
                """"input":{"path":"/a/$turn/$position/$i"},"content":[{"type":"text","text":"${text(turn * 7 + i, 1_500)}"}],""" +
                """"metadata":{"truncated":false}},"time":{"created":${at + 2_500},"ran":${at + 2_600},"completed":${at + 3_000}}}"""
        }
        val answer = if (position == 4) """,{"type":"text","text":"${text(turn * 13, 1_500)}"}""" else ""
        return """{"id":"${id(turn, position)}","time":{"created":$at,"streamed":${at + 2_400},"completed":${at + 5_000}},"type":"assistant",""" +
            """"agent":"build","model":{"id":"claude-haiku-5-5","providerID":"anthropic","variant":"default"},"finish":"tool-calls",""" +
            """"cost":0.0018,"tokens":{"input":4,"output":202,"reasoning":0,"cache":{"read":0,"write":14233}},"content":[""" +
            """{"type":"reasoning","text":"${text(turn + position, 300)}","state":{"signature":"omitted"},""" +
            """"time":{"created":$at,"completed":${at + 2_000}}},""" +
            """$tools$answer]}"""
    }

    /** One closed turn, oldest entry first. */
    fun turn(turn: Int): List<CachedEntry> = buildList {
        add(CachedEntry(id(turn, 0), """{"id":"${id(turn, 0)}","time":{"created":${turn * 100_000L}},"type":"user","text":"prompt $turn"}"""))
        for (position in 1..4) add(CachedEntry(id(turn, position), step(turn, position)))
        add(CachedEntry(id(turn, 5), """{"id":"${id(turn, 5)}","time":{"created":${turn * 100_000L + 60_000}},"type":"idle","outcome":"succeeded"}"""))
    }

    fun entries(turns: Int): List<CachedEntry> = (1..turns).flatMap(::turn)
}
