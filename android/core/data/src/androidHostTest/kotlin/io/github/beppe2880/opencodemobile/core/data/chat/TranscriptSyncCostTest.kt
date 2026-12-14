package io.github.beppe2880.opencodemobile.core.data.chat

import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.cache.CachedTranscript
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryMessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.testMediaCache
import io.github.beppe2880.opencodemobile.core.network.MessageCodec
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The experiment of issue #384 on the desktop JVM: what decoding and mapping the stored
 * transcript of a long chat costs, and what a sync of the open chat costs once that transcript
 * is kept decoded. Times are of this machine; the allocated bytes compare anywhere. SQLite,
 * the network and rendering are left out (see the device benchmark for the store).
 */
class TranscriptSyncCostTest {
    private val server = MockWebServer()
    private lateinit var graph: TestGraph
    private val entries = LongStoredTranscript.entries(166)

    @Before
    fun setUp() {
        server.start()
        graph = TestGraph.activeOn(server)
    }

    @After
    fun tearDown() = server.shutdown()

    /**
     * Bytes all threads allocated so far (a sync runs on the default dispatcher); read by
     * reflection, as Android's class path has no `java.lang.management`.
     */
    private val allocated: () -> Long = run {
        val bean = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
        val type = Class.forName("com.sun.management.ThreadMXBean")
        val ids = type.getMethod("getAllThreadIds")
        val bytes = type.getMethod("getThreadAllocatedBytes", LongArray::class.java)
        return@run { (bytes.invoke(bean, ids.invoke(bean)) as LongArray).sumOf { it.coerceAtLeast(0) } }
    }

    private class Cost(val millis: Double, val bytes: Long)

    /** Median time and allocation of [work] over [runs], after [warmUps]. */
    private inline fun measure(warmUps: Int, runs: Int, work: () -> Unit): Cost {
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

    private fun Cost.show() = "${"%.2f".format(millis)} ms, ${"%.2f".format(bytes / 1024.0 / 1024.0)} MiB"

    @Test
    fun `decoding the stored transcript of a long chat is the cost a kept transcript saves`() = runBlocking {
        assertEquals(996, entries.size)
        val infos = entries.map { requireNotNull(MessageCodec.decode(it.json)) }
        assertEquals(996, infos.mapNotNull { it.toDomain() }.size)
        val json = entries.sumOf { it.json.length }

        val decode = measure(warmUps = 40, runs = 9) { entries.forEach { MessageCodec.decode(it.json) } }
        val map = measure(warmUps = 40, runs = 9) { infos.forEach { it.toDomain() } }

        // The same unchanged idle sync, with and without the open chat's transcript kept.
        suspend fun sync(maxWeight: Long): Cost {
            val cache = InMemoryMessageCache()
            cache.sessions["s1" to "ses_1"] = CachedTranscript(entries, updatedAt = 1.0)
            val chat = RemoteChatRepository(graph.clients, cache, testMediaCache(), open = OpenTranscript(maxWeight))
            assertEquals(996, chat.cachedMessages("ses_1").size)
            return measure(warmUps = 40, runs = 9) { runBlocking { chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow() } }
        }
        val decodedEveryTime = sync(maxWeight = 0)
        val kept = sync(maxWeight = OpenTranscript.DEFAULT_MAX_WEIGHT)

        println("transcript cost, 996 entries, ${"%.2f".format(json / 1024.0 / 1024.0)} MiB of JSON (desktop JVM, median of 9 after 40 warm-ups)")
        println("  decode all entries:               ${decode.show()}")
        println("  map all entries to messages:      ${map.show()}")
        println("  unchanged sync, nothing kept:     ${decodedEveryTime.show()}")
        println("  unchanged sync, transcript kept:  ${kept.show()}")
        assertEquals(0, server.requestCount)
        // Allocation is what compares between machines: the kept transcript costs a list, not a decode.
        assertTrue("kept ${kept.bytes} B, decoded ${decodedEveryTime.bytes} B", kept.bytes * 100 < decodedEveryTime.bytes)
    }
}
