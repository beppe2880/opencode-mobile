package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The evidence of issue #433 on the desktop JVM, for the rows: what the messages, the rows and
 * a preview of the newest rows hold in memory once the collector ran, what building the rows
 * costs, and how much of a screen a preview of 3, 5 or more messages fills. Retained and
 * allocated bytes compare between machines; times are of this machine. Synthetic text only.
 */
class RecentChatEvidenceTest {
    private val label: (ModelRef) -> ModelLabel = { ModelLabel("Claude Haiku", "Anthropic") }

    /** Closed turns of a prompt, [steps] assistant steps with [tools] tool results each, and an idle marker. */
    private class Shape(val name: String, val turns: Int, val steps: Int, val tools: Int, val toolChars: Int, val answerChars: Int, val promptChars: Int = 40) {
        private fun text(seed: Int, length: Int): String = buildString(length + 16) {
            var i = seed
            while (this.length < length) append("word").append(i++ % 97).append(' ')
            setLength(length)
        }

        private fun id(turn: Int, position: Int) = "msg_${turn.toString().padStart(4, '0')}_${position.toString().padStart(2, '0')}"

        fun messages(): List<Message> = (1..turns).flatMap { turn ->
            buildList {
                add(Message.User(id(turn, 0), turn * 100_000L, text(turn, promptChars)))
                for (position in 1..steps) {
                    val at = turn * 100_000L + position * 1_000L
                    val parts = buildList {
                        if (tools > 0) add(Part.Reasoning(0, text(turn + position, 300), startedAt = at, completedAt = at + 200))
                        repeat(tools) { i ->
                            val input = """{"filePath":"/a/$turn/$position/$i"}"""
                            val output = text(turn * 7 + i, toolChars)
                            val call = "call_${turn}_${position}_$i"
                            add(Part.Tool(call, "read", ToolStatus.Completed, input, output = output, startedAt = at + 250, completedAt = at + 300))
                        }
                        if (position == steps) add(Part.Text(0, text(turn * 13, answerChars)))
                    }
                    add(
                        Message.Assistant(
                            id(turn, position), at, "build", ModelRef("haiku", "anthropic"), parts,
                            completedAt = at + 500, cost = 0.01, tokens = TokenUsage(input = 100, output = 200), streamedAt = at + 240,
                        ),
                    )
                }
                add(Message.Idle(id(turn, steps + 1), turn * 100_000L + 60_000, SessionOutcome.Succeeded))
            }
        }
    }

    private val shapes = listOf(
        Shape("short answers", turns = 40, steps = 1, tools = 0, toolChars = 0, answerChars = 160),
        Shape("long answers", turns = 20, steps = 1, tools = 0, toolChars = 0, answerChars = 6_000, promptChars = 200),
        Shape("large (issue #384)", turns = 166, steps = 4, tools = 2, toolChars = 1_500, answerChars = 1_500),
        Shape("huge tool-heavy", turns = 166, steps = 4, tools = 3, toolChars = 16_000, answerChars = 2_000),
        Shape("many short steps", turns = 30, steps = 12, tools = 1, toolChars = 400, answerChars = 300),
    )

    private val allocated: () -> Long = run {
        val bean = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
        val method = Class.forName("com.sun.management.ThreadMXBean").getMethod("getThreadAllocatedBytes", Long::class.javaPrimitiveType)
        val thread = Thread.currentThread().id
        return@run { method.invoke(bean, thread) as Long }
    }

    private fun used(): Long {
        repeat(5) {
            System.gc()
            Thread.sleep(30)
        }
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
    }

    private fun <T> retained(build: () -> T): Pair<T, Long> {
        val before = used()
        val value = build()
        return value to (used() - before)
    }

    private fun rows(messages: List<Message>, grouped: Boolean) =
        ChatItemsBuilder.build(messages, running = false, showReasoning = true, modelLabel = label, groupActivity = grouped, groupThoughts = grouped)

    private fun kib(bytes: Long) = "%.1f".format(bytes / 1024.0)
    private fun mib(bytes: Long) = "%.2f".format(bytes / 1024.0 / 1024.0)

    /**
     * Lines of a phone screen the rows fill, roughly: 45 characters a line, a folded tool group
     * or thought one line, a bubble or footer one more. A phone shows about 35 lines.
     */
    private fun lines(rows: List<ChatItem>): Int = rows.sumOf { row ->
        when (row) {
            is ChatItem.Text -> row.text.length / 45 + 1
            is ChatItem.User -> row.text.length / 40 + 2
            is ChatItem.Shell -> 4
            else -> 1
        }.toInt()
    }

    @Test
    fun `what the rows and a preview of the newest messages hold`() {
        println("rows and previews, desktop JVM: bytes still held once the collector ran")
        for (shape in shapes) {
            for (grouped in listOf(false, true)) {
                val (messages, content) = retained { shape.messages() }
                val (items, own) = retained { rows(messages, grouped) }
                val warmUps = if (shape.toolChars > 8_000) 10 else 40
                repeat(warmUps) { rows(messages, grouped) }
                val times = ArrayList<Long>()
                val bytes = ArrayList<Long>()
                repeat(15) {
                    val before = allocated()
                    val start = System.nanoTime()
                    rows(messages, grouped)
                    times += System.nanoTime() - start
                    bytes += allocated() - before
                }
                println()
                println(
                    "${shape.name}, grouping ${if (grouped) "on" else "off"}: ${messages.size} messages hold ${mib(content)} MiB; " +
                        "their ${items.size} rows add ${kib(own)} KiB (the rest is shared with the messages); " +
                        "building them takes ${"%.2f".format(times.sorted()[7] / 1e6)} ms and allocates ${kib(bytes.sorted()[7])} KiB",
                )
                println("  preview of the newest | rows | messages | weight KiB | held alone KiB | about lines of a phone screen")
                for (limit in listOf(3, 5, 8, 12, 20)) {
                    val copies = 24
                    // Each from its own transcript, which is then dropped: what a preview holds on its own.
                    val (previews, held) = retained {
                        List(copies) {
                            val rows = rows(shape.messages(), grouped)
                            RecentChat.of(rows, true, grouped, grouped, maxMessages = limit, maxWeight = Long.MAX_VALUE, maxRowWeight = Long.MAX_VALUE)
                        }
                    }
                    val preview = requireNotNull(previews.first())
                    assertEquals(preview.rows, items.takeLast(preview.rows.size))
                    assertTrue(preview.messages <= limit)
                    println(
                        "  ${"$limit messages".padEnd(21)} | ${preview.rows.size.toString().padStart(4)} | ${preview.messages.toString().padStart(8)} | " +
                            "${kib(preview.weight).padStart(10)} | ${kib(held / copies).padStart(14)} | ${lines(preview.rows).toString().padStart(6)}",
                    )
                }
            }
        }
    }
}
