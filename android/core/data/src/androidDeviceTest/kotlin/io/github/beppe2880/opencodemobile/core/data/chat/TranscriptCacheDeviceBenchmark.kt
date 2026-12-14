package io.github.beppe2880.opencodemobile.core.data.chat

import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.cache.CacheDatabase
import io.github.beppe2880.opencodemobile.core.data.cache.CachedEntry
import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomMediaIndex
import io.github.beppe2880.opencodemobile.core.data.cache.RoomMessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.deleteDatabaseFiles
import io.github.beppe2880.opencodemobile.core.data.server.ServerStore
import io.github.beppe2880.opencodemobile.core.data.server.StoredServerRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClientFactory
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * What the stored transcript of a long chat costs on a device: the real Room store with the
 * framework SQLite, the generated decoders and the mapping, through the repository. Nothing is
 * asserted beyond the transcript itself; the numbers go to Logcat (tag [TAG]) and to the
 * instrumentation results, to compare two builds on the same device. This is a debuggable
 * test build: the times are relative, the allocated bytes are not.
 *
 * Only operations that need no server are measured: opening a chat from its stored
 * transcript, the sync of an unchanged idle session (issue #343's skip), reopening it, and
 * switching between two long chats. A sync that fetches adds the request and the decoding of
 * what it fetched to the unchanged sync, the same in every build.
 */
class TranscriptCacheDeviceBenchmark {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val path = context.getDatabasePath("transcript-benchmark.db").absolutePath
    private val mediaDirectory = File(context.cacheDir, "transcript-benchmark-media")
    private lateinit var database: CacheDatabase
    private lateinit var cache: RoomMessageCache
    private lateinit var clients: OpenCodeClients
    private val results = Bundle()

    @Before
    fun setUp() {
        deleteDatabaseFiles(path)
        database = CacheDatabase.build(Room.databaseBuilder<CacheDatabase>(context, path))
        cache = RoomMessageCache({ database.messages() })
        val store = object : ServerStore {
            // Never contacted: every measured operation is answered from the device.
            private var stored = StoredServers(
                listOf(ServerProfile("s1", "bench", "http://127.0.0.1:9", secret = "x", credential = CredentialKind.Password, addedAt = 1)),
                activeId = "s1",
            )
            override fun load() = stored
            override fun save(servers: StoredServers) {
                stored = servers
            }
        }
        val factory = OpenCodeClientFactory()
        clients = OpenCodeClients(factory, StoredServerRepository(store, factory))
        runBlocking {
            cache.write("s1", "ses_a", null, entries(TURNS, "a"), null, MAX, updatedAt = 1.0)
            cache.write("s1", "ses_b", null, entries(TURNS, "b"), null, MAX, updatedAt = 1.0)
        }
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabaseFiles(path)
        mediaDirectory.deleteRecursively()
        InstrumentationRegistry.getInstrumentation().sendStatus(0, results)
    }

    private fun repository() = RemoteChatRepository(clients, cache, FileMediaCache(Path(mediaDirectory.path), RoomMediaIndex { database.media() }))

    @Test
    fun openingAndSyncingALongChatFromItsStoredTranscript() = runBlocking {
        // Each run is a chat opened in a new process as far as memory goes: a new repository.
        report("coldOpen", warmUps = 3, runs = 9) {
            val chat = repository()
            assertEquals(ENTRIES, chat.cachedMessages("ses_a").size)
            assertEquals(ENTRIES, chat.messages("ses_a", updatedAt = 1, running = false).getOrThrow().size)
        }

        val chat = repository()
        chat.cachedMessages("ses_a")
        report("unchangedSync", warmUps = 5, runs = 15) {
            assertEquals(ENTRIES, chat.messages("ses_a", updatedAt = 1, running = false).getOrThrow().size)
        }
        report("warmReopen", warmUps = 5, runs = 15) {
            assertEquals(ENTRIES, chat.cachedMessages("ses_a").size)
            assertEquals(ENTRIES, chat.messages("ses_a", updatedAt = 1, running = false).getOrThrow().size)
        }
        report("switchChats", warmUps = 3, runs = 9) {
            for (session in listOf("ses_b", "ses_a")) {
                assertEquals(ENTRIES, chat.cachedMessages(session).size)
                assertEquals(ENTRIES, chat.messages(session, updatedAt = 1, running = false).getOrThrow().size)
            }
        }

        // What stays in memory: with a long chat open, after switching long chats many times,
        // and once another (empty) chat is opened. Nothing but the repository holds a transcript here.
        chat.cachedMessages("ses_none")
        val idle = retainedBytes()
        chat.cachedMessages("ses_a")
        val open = retainedBytes()
        repeat(20) { i -> chat.cachedMessages(if (i % 2 == 0) "ses_b" else "ses_a") }
        val switched = retainedBytes()
        chat.cachedMessages("ses_none")
        val released = retainedBytes()
        line(
            "retained",
            "keptByOpenChatKiB=${(open - idle) / 1024} growthAfter20SwitchesKiB=${(switched - open) / 1024} " +
                "leftAfterOpeningAnotherChatKiB=${(released - idle) / 1024} heapIdleKiB=${idle / 1024}",
        )
        results.putLong("retained_keptByOpenChatBytes", open - idle)
        results.putLong("retained_growthAfterSwitchingBytes", switched - open)
        results.putLong("retained_leftAfterOpeningAnotherChatBytes", released - idle)
    }

    private fun retainedBytes(): Long {
        repeat(3) {
            Runtime.getRuntime().gc()
            System.runFinalization()
            SystemClock.sleep(200)
        }
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
    }

    /** Median wall time and allocated bytes (all threads) of [work]. */
    private suspend fun report(name: String, warmUps: Int, runs: Int, work: suspend () -> Unit) {
        repeat(warmUps) { work() }
        val times = ArrayList<Long>()
        val bytes = ArrayList<Long>()
        repeat(runs) {
            val allocated = Debug.getRuntimeStat("art.gc.bytes-allocated").toLong()
            val start = SystemClock.elapsedRealtimeNanos()
            work()
            times += SystemClock.elapsedRealtimeNanos() - start
            bytes += Debug.getRuntimeStat("art.gc.bytes-allocated").toLong() - allocated
        }
        times.sort()
        bytes.sort()
        val millis = times[runs / 2] / 1e6
        line(
            name,
            "medianMs=${"%.2f".format(millis)} minMs=${"%.2f".format(times.first() / 1e6)} maxMs=${"%.2f".format(times.last() / 1e6)} " +
                "medianAllocKiB=${bytes[runs / 2] / 1024} runs=$runs",
        )
        results.putString("${name}_medianMs", "%.2f".format(millis))
        results.putLong("${name}_medianAllocBytes", bytes[runs / 2])
    }

    private fun line(name: String, text: String) {
        Log.i(TAG, "$name: $text")
    }

    private companion object {
        const val TAG = "TranscriptCacheBench"
        const val TURNS = 166
        const val ENTRIES = TURNS * 6
        const val MAX = 1_000

        private fun text(seed: Int, length: Int): String = buildString(length + 16) {
            var i = seed
            while (this.length < length) append("word").append(i++ % 97).append(' ')
            setLength(length)
        }

        private fun id(session: String, turn: Int, position: Int) = "msg_${session}_${turn.toString().padStart(4, '0')}_$position"

        private fun step(session: String, turn: Int, position: Int): String {
            val at = turn * 100_000L + position * 10_000L
            val tools = (0..1).joinToString(",") { i ->
                """{"type":"tool","id":"call_${turn}_${position}_$i","name":"read","executed":false,"state":{"status":"completed",""" +
                    """"input":{"path":"/a/$turn/$position/$i"},"content":[{"type":"text","text":"${text(turn * 7 + i, 1_500)}"}],""" +
                    """"metadata":{"truncated":false}},"time":{"created":${at + 2_500},"ran":${at + 2_600},"completed":${at + 3_000}}}"""
            }
            val answer = if (position == 4) """,{"type":"text","text":"${text(turn * 13, 1_500)}"}""" else ""
            return """{"id":"${id(session, turn, position)}","time":{"created":$at,"streamed":${at + 2_400},"completed":${at + 5_000}},"type":"assistant",""" +
                """"agent":"build","model":{"id":"claude-haiku-5-5","providerID":"anthropic","variant":"default"},"finish":"tool-calls",""" +
                """"cost":0.0018,"tokens":{"input":4,"output":202,"reasoning":0,"cache":{"read":0,"write":14233}},"content":[""" +
                """{"type":"reasoning","text":"${text(turn + position, 300)}","state":{"signature":"omitted"},""" +
                """"time":{"created":$at,"completed":${at + 2_000}}},""" +
                """$tools$answer]}"""
        }

        /** The long conversation of issue #384, stored: a prompt, four steps and an idle marker per turn. */
        fun entries(turns: Int, session: String): List<CachedEntry> = (1..turns).flatMap { turn ->
            buildList {
                val at = turn * 100_000L
                val prompt = id(session, turn, 0)
                val idle = id(session, turn, 5)
                add(CachedEntry(prompt, """{"id":"$prompt","time":{"created":$at},"type":"user","text":"prompt $turn"}"""))
                for (position in 1..4) add(CachedEntry(id(session, turn, position), step(session, turn, position)))
                add(CachedEntry(idle, """{"id":"$idle","time":{"created":${at + 60_000}},"type":"idle","outcome":"succeeded"}"""))
            }
        }
    }
}
