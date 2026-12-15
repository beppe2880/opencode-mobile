package io.github.beppe2880.opencodemobile.core.data.chat

import io.github.beppe2880.opencodemobile.core.data.cache.CachedEntry
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.network.MessageCodec
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The evidence of issue #433 on the desktop JVM: what a decoded transcript holds in memory once
 * the collector ran, what only its newest messages or turns hold, and what decoding either
 * costs. From those measured costs, what each way of keeping recent chats would do over a
 * sequence of chat switches. Allocated and retained bytes compare between machines; times are
 * of this machine. SQLite, the network, the rows and rendering are left out.
 */
class RecentChatEvidenceTest {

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

    /** Bytes still held by what [build] returned once the collector ran. */
    private fun <T> retained(build: () -> T): Pair<T, Long> {
        val before = used()
        val value = build()
        return value to (used() - before)
    }

    private fun decode(entries: List<CachedEntry>): List<TranscriptEntry> = entries.map { entry ->
        val info = requireNotNull(MessageCodec.decode(entry.json))
        TranscriptEntry(entry.id, MessageCodec.isSettled(info), MessageCodec.isIdle(info), info.toDomain(), emptyList(), entry.json.length)
    }

    private fun Message?.shows() = this != null && this !is Message.Idle && this !is Message.Synthetic

    /** Where the newest [count] shown messages start. */
    private fun lastMessages(entries: List<TranscriptEntry>, count: Int): Int {
        var left = count
        for (index in entries.indices.reversed()) {
            if (entries[index].message.shows() && --left == 0) return index
        }
        return 0
    }

    /** Where the newest [count] turns start: a turn opens at the first prompt after an idle marker. */
    private fun lastTurns(entries: List<TranscriptEntry>, count: Int): Int {
        var left = count
        for (index in entries.indices.reversed()) {
            val opens = entries[index].message.let { it is Message.User || it is Message.Synthetic } && (index == 0 || entries[index - 1].idle)
            if (opens && --left == 0) return index
        }
        return 0
    }

    private class Cost(val millis: Double, val bytes: Long)

    private inline fun cost(warmUps: Int, runs: Int, work: () -> Unit): Cost {
        repeat(warmUps) { work() }
        val times = ArrayList<Long>()
        val bytes = ArrayList<Long>()
        repeat(runs) {
            val before = allocated()
            val start = System.nanoTime()
            work()
            times += System.nanoTime() - start
            bytes += allocated() - before
        }
        return Cost(times.sorted()[runs / 2] / 1e6, bytes.sorted()[runs / 2])
    }

    /** What was measured of one chat: all of it, and its tail of [TAIL_TURNS] turns. */
    private class Measured(
        val shape: ChatShape,
        val chars: Long,
        val storedBytes: Long,
        val fullBytes: Long,
        val decode: Cost,
        val tailChars: Long,
        val tailBytes: Long,
        val tailDecode: Cost,
    )

    private fun mib(bytes: Long) = "%.2f".format(bytes / 1024.0 / 1024.0)
    private fun kib(bytes: Long) = "%.1f".format(bytes / 1024.0)

    private fun measure(shape: ChatShape): Measured {
        val (stored, storedBytes) = retained { shape.entries() }
        val chars = stored.sumOf { it.json.length.toLong() }
        val (full, fullBytes) = retained { decode(stored) }
        assertEquals(shape.entryCount, full.size)
        val runs = if (chars > 8L * 1024 * 1024) 5 else 9
        val fullCost = cost(warmUps = if (chars > 8L * 1024 * 1024) 3 else 20, runs = runs) { decode(stored) }

        println()
        println(
            "${shape.name}: ${full.size} entries, ${mib(chars)} MiB of JSON; stored strings hold ${mib(storedBytes)} MiB, decoded ${mib(fullBytes)} MiB " +
                "(${"%.2f".format(fullBytes.toDouble() / chars)} B per JSON char); decode ${"%.1f".format(fullCost.millis)} ms allocating ${mib(fullCost.bytes)} MiB",
        )
        println("  kept instead of the whole transcript | entries | JSON KiB | held KiB | decode ms | alloc KiB")
        var tailChars = 0L
        var tailBytes = 0L
        var tailCost = Cost(0.0, 0)
        val tails = listOf(
            "newest 3 shown messages" to lastMessages(full, 3),
            "newest 5 shown messages" to lastMessages(full, 5),
            "newest turn" to lastTurns(full, 1),
            "newest 3 turns" to lastTurns(full, 3),
            "newest 5 turns" to lastTurns(full, 5),
        )
        for ((label, from) in tails) {
            // Copied, as a tail kept in memory must not hold the list it was cut from.
            val part = ArrayList(stored.subList(from, stored.size))
            val copies = 40
            val (held, bytes) = retained { List(copies) { decode(part) } }
            assertEquals(copies, held.size)
            val each = bytes / copies
            val decodeCost = cost(warmUps = 30, runs = 15) { decode(part) }
            val json = part.sumOf { it.json.length.toLong() }
            println(
                "  ${label.padEnd(36)} | ${part.size.toString().padStart(7)} | ${kib(json).padStart(8)} | ${kib(each).padStart(8)} | " +
                    "${"%.2f".format(decodeCost.millis).padStart(9)} | ${kib(decodeCost.bytes).padStart(9)}",
            )
            if (label == "newest $TAIL_TURNS turns") {
                tailChars = json
                tailBytes = each
                tailCost = decodeCost
            }
        }
        return Measured(shape, chars, storedBytes, fullBytes, fullCost, tailChars, tailBytes, tailCost)
    }

    /** How recent chats are kept: [hotWeight] of JSON characters of whole transcripts, at most [hotChats] of them, and [tails] newest turns. */
    private class Policy(val name: String, val hotWeight: Long, val hotChats: Int, val perChat: Long, val tails: Int)

    private class Outcome {
        var whole = 0
        var tail = 0
        var nothing = 0
        var decodes = 0
        var decodeMillis = 0.0
        var decodeBytes = 0L
        var heldAtEnd = 0L
        var heldMost = 0L
        var peak = 0L
    }

    /**
     * Opens [sequence] (indexes into [chats]) under [policy]. The chat on screen always holds
     * its whole transcript once loaded, as today; what differs is what stays of the others.
     * The least recently used whole transcripts leave before a new one is decoded.
     */
    private fun simulate(policy: Policy, chats: List<Measured>, sequence: List<Int>): Outcome {
        val out = Outcome()
        val hot = LinkedHashMap<Int, Measured>()
        val tails = LinkedHashMap<Int, Measured>()
        var open: Int? = null
        fun held() = hot.values.sumOf { it.fullBytes } + tails.filterKeys { it !in hot }.values.sumOf { it.tailBytes }
        for (chat in sequence) {
            val measured = chats[chat]
            val seen = open == chat || chat in hot
            when {
                seen -> out.whole++
                chat in tails -> out.tail++
                else -> out.nothing++
            }
            // The chat left is kept whole only when the policy has room for it.
            open?.takeIf { it != chat }?.let { left ->
                val leaving = hot.remove(left)!!
                if (policy.hotChats > 0 && leaving.chars <= policy.perChat && leaving.chars <= policy.hotWeight) hot[left] = leaving
            }
            if (!seen) {
                // Room is made before decoding, so the peak is never the budget plus a transcript.
                val keepable = policy.hotChats > 0 && measured.chars <= policy.perChat && measured.chars <= policy.hotWeight
                val room = if (keepable) policy.hotWeight - measured.chars else policy.hotWeight
                val count = if (keepable) policy.hotChats - 1 else policy.hotChats
                while (hot.isNotEmpty() && (hot.values.sumOf { it.chars } > room || hot.size > count)) hot.remove(hot.keys.first())
                out.decodes++
                out.decodeMillis += measured.decode.millis
                out.decodeBytes += measured.decode.bytes
                out.peak = maxOf(out.peak, held() + measured.storedBytes + measured.fullBytes)
            }
            hot.remove(chat)
            hot[chat] = measured
            if (policy.tails > 0) {
                tails.remove(chat)
                tails[chat] = measured
                if (tails.size > policy.tails) tails.remove(tails.keys.first())
            }
            open = chat
            out.heldMost = maxOf(out.heldMost, held())
        }
        out.heldAtEnd = held()
        out.peak = maxOf(out.peak, out.heldMost)
        return out
    }

    @Test
    fun `what keeping recent chats costs and saves`() {
        println("recent chats, desktop JVM: retained bytes after the collector ran, medians of repeated decodes")
        val measured = ChatShape.All.associate { it.name to measure(it) }
        val small = measured.getValue("small")
        val medium = measured.getValue("medium")
        val large = measured.getValue("large")
        val huge = measured.getValue("huge-tools")

        val mib = 1024L * 1024
        val policies = listOf(
            Policy("today: only the chat on screen", hotWeight = 0, hotChats = 0, perChat = 0, tails = 0),
            Policy("5 whole chats, 16 MiB each", hotWeight = 80 * mib, hotChats = 4, perChat = 16 * mib, tails = 0),
            Policy("whole chats within 8 MiB", hotWeight = 8 * mib, hotChats = 64, perChat = 8 * mib, tails = 0),
            Policy("whole chats within 16 MiB", hotWeight = 16 * mib, hotChats = 64, perChat = 16 * mib, tails = 0),
            Policy("whole chats within 32 MiB", hotWeight = 32 * mib, hotChats = 64, perChat = 32 * mib, tails = 0),
            Policy("tails of $TAIL_TURNS turns only", hotWeight = 0, hotChats = 0, perChat = 0, tails = 32),
            Policy("whole within 8 MiB + tails", hotWeight = 8 * mib, hotChats = 64, perChat = 8 * mib, tails = 32),
            Policy("whole within 16 MiB + tails", hotWeight = 16 * mib, hotChats = 64, perChat = 16 * mib, tails = 32),
        )

        fun alternate(count: Int) = List(count + 1) { it % 2 }

        // A fixed, skewed order: recent chats come back more often than old ones.
        fun skewed(chats: Int, opens: Int): List<Int> {
            var seed = 433L
            val order = ArrayList<Int>()
            repeat(opens) {
                seed = (seed * 6_364_136_223_846_793_005L + 1_442_695_040_888_963_407L)
                val unit = ((seed ushr 33) % 10_000).toDouble() / 10_000.0
                order += ((unit * unit * unit) * chats).toInt().coerceIn(0, chats - 1)
            }
            return order
        }

        val scenarios = listOf(
            Triple("A-B-A between two large chats, 2 switches", listOf(large, large), alternate(2)),
            Triple("two large chats, 5 switches", listOf(large, large), alternate(5)),
            Triple("two large chats, 10 switches", listOf(large, large), alternate(10)),
            Triple("two large chats, 20 switches", listOf(large, large), alternate(20)),
            Triple("huge tool-heavy and a small chat, 10 switches", listOf(huge, small), alternate(10)),
            Triple("6 chats in turn (3 small, 2 medium, 1 large), 24 switches", listOf(small, small, small, medium, medium, large), List(25) { it % 6 }),
            Triple("10 chats in turn (8 small, 2 medium), 30 switches", List(8) { small } + listOf(medium, medium), List(31) { it % 10 }),
            Triple("4 large chats in turn, 20 switches", List(4) { large }, List(21) { it % 4 }),
            Triple(
                "24 chats, recent ones more often (16 small, 5 medium, 2 large, 1 huge), 60 opens",
                listOf(large, small, medium, small, huge, small, medium, large) + List(13) { small } + List(3) { medium },
                skewed(24, 60),
            ),
        )

        for ((name, chats, sequence) in scenarios) {
            println()
            println("$name (${sequence.size} opens)")
            println(
                "  kept between visits             | opens showing whole/tail/nothing at once | decodes | decode ms | alloc MiB | " +
                    "held at end MiB | held most MiB | peak with decode MiB",
            )
            for (policy in policies) {
                val out = simulate(policy, chats, sequence)
                println(
                    "  ${policy.name.padEnd(31)} | ${"${out.whole}/${out.tail}/${out.nothing}".padStart(40)} | ${out.decodes.toString().padStart(7)} | " +
                        "${"%.0f".format(out.decodeMillis).padStart(9)} | ${mib(out.decodeBytes).padStart(9)} | ${mib(out.heldAtEnd).padStart(15)} | " +
                        "${mib(out.heldMost).padStart(13)} | ${mib(out.peak).padStart(20)}",
                )
            }
        }
    }

    private companion object {
        const val TAIL_TURNS = 3
    }
}
