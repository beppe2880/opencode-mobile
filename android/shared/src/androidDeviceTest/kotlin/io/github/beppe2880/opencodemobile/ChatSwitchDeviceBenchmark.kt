package io.github.beppe2880.opencodemobile

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.test.platform.app.InstrumentationRegistry
import io.github.beppe2880.opencodemobile.core.data.di.dataModule
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.ChatRoute
import io.github.beppe2880.opencodemobile.feature.chat.ChatViewModel
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.parameter.parametersOf
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * From the tap that opens a chat to its content on screen, on a device, for issue #433: the
 * app's own graph (repositories, Room cache, ViewModel) and its chat screen, against a server
 * started inside the test. The same file runs on the commit before and after a change, so two
 * builds compare on one device. This is a debuggable build: times are relative, counts and
 * allocated bytes are not. Synthetic conversations only.
 *
 * A visit starts when the shown chat is set, as navigation does on a tap, with a new ViewModel
 * in its own store; leaving clears that store. Per visit, read on the main thread at each frame:
 * - `firstContentMs`: the first frame drawn with the newest row of the transcript on it. This
 *   is what the user waits for.
 * - `historyMs`: every row of the stored transcript is there. `syncedMs`: the server agreed.
 *   What happens between `firstContentMs` and these is work behind content already shown;
 *   `slowFrames` and `longestFrameMs` tell whether that work was felt (frames later than two
 *   refresh periods while the visit loaded), `allocKiB` and `gcs` what it cost.
 * - `staleMs`: for how long older content was drawn before the correct one.
 * - `requests`: session/message/other requests the visit made.
 *
 * Results go to Logcat (tag [TAG]) and to the instrumentation results.
 */
class ChatSwitchDeviceBenchmark {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val server = MockWebServer()
    private val remote = FakeServer()
    private val results = Bundle()
    private val copier = HandlerThread("pixels").apply { start() }
    private lateinit var koin: Koin
    private lateinit var activity: ComponentActivity
    private var current by mutableStateOf<String?>(null)
    private var visits by mutableStateOf(0)

    @Volatile private var model: ChatViewModel? = null

    @Volatile private var probe: Probe? = null

    /** Rows of each chat's whole stored transcript, from its first visit. */
    private val fullRows = HashMap<String, Int>()

    /** Counted down at each frame; for waiting a few frames from the test thread. */
    @Volatile private var frameLatch: CountDownLatch? = null

    private val frames = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            Choreographer.getInstance().postFrameCallback(this)
            frameLatch?.countDown()
            probe?.frame()
        }
    }

    private val draws = ViewTreeObserver.OnDrawListener { probe?.draw() }

    @Before
    fun setUp() {
        remote.add("ses_a", turns = LONG_TURNS, steps = 4)
        remote.add("ses_b", turns = LONG_TURNS, steps = 4)
        repeat(FILLERS) { remote.add("ses_f${it.toString().padStart(2, '0')}", turns = 6, steps = 1) }
        server.dispatcher = remote
        server.start()
        stopKoin()
        koin = startKoin {
            androidContext(context.applicationContext)
            modules(dataModule, sharedModule(AppInfo("benchmark", "benchmark", UpdateTarget(releaseHasDownload = false))))
        }.koin
        runBlocking {
            val servers = koin.get<ServerRepository>()
            servers.loaded.first { it }
            // What an interrupted run left behind.
            servers.servers.value.forEach { servers.remove(it.id) }
            servers.addWithPassword(server.url("/").toString().trimEnd('/'), "benchmark", "benchmark").getOrThrow()
            // Every chat is stored whole, as after earlier visits: the newest page, then its history.
            val chat = koin.get<ChatRepository>()
            for (id in remote.chats.keys.sorted()) {
                chat.cachedMessages(id)
                chat.messages(id).getOrThrow()
                while (chat.olderMessages(id).getOrThrow() != null) Unit
                assertEquals(remote.chats.getValue(id).entries.size, chat.cachedMessages(id).size)
            }
            // Nothing of the chats stays decoded from storing them.
            chat.cachedMessages("ses_none")
        }
        activity = instrumentation.startActivitySync(
            Intent(context, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        ) as ComponentActivity
        onMain {
            activity.setContent { Host() }
            activity.window.decorView.viewTreeObserver.addOnDrawListener(draws)
            Choreographer.getInstance().postFrameCallback(frames)
        }
        awaitFrames(30)
    }

    @After
    fun tearDown() {
        onMain {
            probe = null
            current = null
        }
        awaitIdle()
        onMain {
            Choreographer.getInstance().removeFrameCallback(frames)
            activity.finish()
        }
        runBlocking {
            val servers = koin.get<ServerRepository>()
            servers.servers.value.forEach { servers.remove(it.id) }
        }
        stopKoin()
        server.shutdown()
        copier.quitSafely()
        instrumentation.sendStatus(0, results)
    }

    @Composable
    private fun Host() {
        OcTheme {
            Box(Modifier.fillMaxSize().background(OcTheme.colors.bgBase)) {
                val id = current
                if (id != null) key(id, visits) { Visit(id) }
            }
        }
    }

    /** One visit of a chat, with the ViewModel store navigation would give it. */
    @Composable
    private fun Visit(id: String) {
        val owner = remember { VisitOwner() }
        DisposableEffect(owner) {
            onDispose {
                model = null
                owner.viewModelStore.clear()
            }
        }
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            // The same request the chat screen makes: it gets this instance.
            val viewModel: ChatViewModel = koinViewModel(key = "chat-$id") { parametersOf(id) }
            model = viewModel
            ChatRoute(sessionId = id, onBack = {})
        }
    }

    private class VisitOwner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    /** What one visit showed and when, read on the main thread. */
    private inner class Probe(val expectedKey: String, val expectedRows: Int?, val pixels: Bitmap?) {
        var start = 0L
        var firstContent = 0L
        var firstStale = 0L
        var firstRows = 0
        var history = 0L
        var synced = 0L
        var frames = 0
        var slow = 0
        var longest = 0L
        private var lastFrame = 0L
        private var settled = 0
        val done = CountDownLatch(1)
        val copied = CountDownLatch(if (pixels == null) 0 else 1)

        fun frame() {
            val now = SystemClock.elapsedRealtimeNanos()
            if (lastFrame != 0L && settled < SETTLE_FRAMES) {
                val gap = now - lastFrame
                frames++
                if (gap > SLOW_FRAME_NANOS) slow++
                longest = maxOf(longest, gap)
            }
            lastFrame = now
            val state = model?.state?.value ?: return
            val correct = state.items.lastOrNull()?.key == expectedKey
            // A disk preview already has the last row, even on the first visit in this process.
            val whole = expectedRows?.let { state.items.size >= it } ?: (state.items.firstOrNull()?.key == remote.firstKey(state.sessionId))
            if (history == 0L && correct && whole) history = now - start
            if (synced == 0L && correct && state.synced) synced = now - start
            if (firstContent != 0L && history != 0L && synced != 0L && ++settled == SETTLE_FRAMES) done.countDown()
        }

        fun draw() {
            if (firstContent != 0L) return
            val items = model?.state?.value?.items ?: return
            if (items.isEmpty()) return
            val now = SystemClock.elapsedRealtimeNanos()
            if (items.last().key != expectedKey) {
                if (firstStale == 0L) firstStale = now - start
                return
            }
            firstContent = now - start
            firstRows = items.size
            // After this frame is drawn: what the user sees first.
            if (pixels != null) {
                activity.window.decorView.post { PixelCopy.request(activity.window, pixels, { copied.countDown() }, Handler(copier.looper)) }
            }
        }
    }

    private class Measured(
        val firstContentMs: Double,
        val staleMs: Double,
        val historyMs: Double,
        val syncedMs: Double,
        val firstRows: Int,
        val rows: Int,
        val frames: Int,
        val slowFrames: Int,
        val longestFrameMs: Double,
        val allocKiB: Long,
        val gcs: Long,
        val requests: String,
        /** Rows of pixels that differ between the first content and the settled screen, of 100, and where (0 top, 100 bottom). */
        val changed: String,
    )

    private fun stat(name: String): Long = Debug.getRuntimeStat(name).toLong()

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun awaitFrames(count: Int) {
        val latch = CountDownLatch(count)
        frameLatch = latch
        assertTrue("No frames", latch.await(20, TimeUnit.SECONDS))
        frameLatch = null
    }

    private fun awaitIdle() {
        awaitFrames(4)
        instrumentation.waitForIdleSync()
    }

    private fun bitmap(): Bitmap {
        val decor = activity.window.decorView
        return Bitmap.createBitmap(decor.width / PIXEL_SCALE, decor.height / PIXEL_SCALE, Bitmap.Config.ARGB_8888)
    }

    /** The window as it is drawn now, scaled down. */
    private fun screen(): Bitmap {
        awaitFrames(3)
        val bitmap = bitmap()
        val latch = CountDownLatch(1)
        PixelCopy.request(activity.window, bitmap, { latch.countDown() }, Handler(copier.looper))
        assertTrue("No screen copy", latch.await(10, TimeUnit.SECONDS))
        return bitmap
    }

    /** Which rows of pixels differ: how many of 100, and from where to where (0 top, 100 bottom). */
    private fun changed(before: Bitmap, after: Bitmap): String {
        val width = before.width
        val height = before.height
        val a = IntArray(width * height).also { before.getPixels(it, 0, width, 0, 0, width, height) }
        val b = IntArray(width * height).also { after.getPixels(it, 0, width, 0, 0, width, height) }
        var count = 0
        var first = -1
        var last = -1
        for (y in 0 until height) {
            var same = true
            for (x in 0 until width) {
                if (a[y * width + x] != b[y * width + x]) {
                    same = false
                    break
                }
            }
            if (!same) {
                count++
                if (first < 0) first = y
                last = y
            }
        }
        return if (count == 0) "0" else "${count * 100 / height}%@${first * 100 / height}-${last * 100 / height}"
    }

    /** Opens [id] and waits until it is whole, synced and still. [expectedKey] is the newest row of its transcript. */
    private fun visit(id: String, expectedKey: String = remote.lastKey(id), pixels: Boolean = false): Measured {
        val bitmap = if (pixels) bitmap() else null
        val before = remote.counts()
        val allocated = stat("art.gc.bytes-allocated")
        val gcs = stat("art.gc.gc-count")
        val probe = Probe(expectedKey, fullRows[id], bitmap)
        onMain {
            probe.start = SystemClock.elapsedRealtimeNanos()
            this.probe = probe
            visits++
            current = id
        }
        assertTrue("$id did not show $expectedKey whole and synced", probe.done.await(90, TimeUnit.SECONDS))
        val allocatedAfter = stat("art.gc.bytes-allocated")
        val gcsAfter = stat("art.gc.gc-count")
        val after = remote.counts()
        var rows = 0
        onMain { rows = model?.state?.value?.items?.size ?: 0 }
        if (id !in fullRows) fullRows[id] = rows
        var changed = "-"
        if (bitmap != null) {
            assertTrue("No copy of the first content", probe.copied.await(10, TimeUnit.SECONDS))
            val settled = screen()
            changed = changed(bitmap, settled)
            bitmap.recycle()
            settled.recycle()
        }
        return Measured(
            firstContentMs = probe.firstContent / 1e6,
            staleMs = if (probe.firstStale == 0L) 0.0 else (probe.firstContent - probe.firstStale) / 1e6,
            historyMs = probe.history / 1e6,
            syncedMs = probe.synced / 1e6,
            firstRows = probe.firstRows,
            rows = rows,
            frames = probe.frames,
            slowFrames = probe.slow,
            longestFrameMs = probe.longest / 1e6,
            allocKiB = (allocatedAfter - allocated) / 1024,
            gcs = gcsAfter - gcs,
            requests = "${after[0] - before[0]}/${after[1] - before[1]}/${after[2] - before[2]}",
            changed = changed,
        )
    }

    /** Back to no chat, as on the session list: the ViewModel of the chat is cleared. */
    private fun leave() {
        onMain {
            probe = null
            current = null
        }
        awaitIdle()
    }

    private fun retainedBytes(): Long {
        repeat(3) {
            Runtime.getRuntime().gc()
            System.runFinalization()
            SystemClock.sleep(200)
        }
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
    }

    private fun line(name: String, text: String) {
        Log.i(TAG, "$name: $text")
        results.putString(name, text)
    }

    private fun one(name: String, m: Measured) = line(
        name,
        "firstContentMs=${"%.1f".format(m.firstContentMs)} staleMs=${"%.1f".format(m.staleMs)} firstRows=${m.firstRows} rows=${m.rows} " +
            "historyMs=${"%.1f".format(m.historyMs)} syncedMs=${"%.1f".format(m.syncedMs)} slowFrames=${m.slowFrames}/${m.frames} " +
            "longestFrameMs=${"%.1f".format(m.longestFrameMs)} allocKiB=${m.allocKiB} gcs=${m.gcs} requests(session/message/other)=${m.requests} changedRows=${m.changed}",
    )

    private fun many(name: String, runs: List<Measured>) {
        fun stats(value: (Measured) -> Double): String {
            val sorted = runs.map(value).sorted()
            return "${"%.1f".format(sorted[sorted.size / 2])} (${"%.1f".format(sorted.first())}-${"%.1f".format(sorted.last())})"
        }
        line(
            name,
            "runs=${runs.size} firstContentMs=${stats { it.firstContentMs }} historyMs=${stats { it.historyMs }} syncedMs=${stats { it.syncedMs }} " +
                "staleMs=${stats {
                    it.staleMs
                }} firstRows=${runs.last().firstRows} rows=${runs.last().rows} slowFrames=${stats { it.slowFrames.toDouble() }} " +
                "longestFrameMs=${stats { it.longestFrameMs }} allocKiB=${stats { it.allocKiB.toDouble() }} gcs=${stats { it.gcs.toDouble() }} " +
                "requests(session/message/other)=${runs.last().requests}",
        )
    }

    /** A finger moving down the transcript: the list scrolls back to older messages. */
    private fun scrollBack() {
        val decor = activity.window.decorView
        val x = decor.width / 2f
        val from = decor.height * 0.35f
        val to = decor.height * 0.75f
        val down = SystemClock.uptimeMillis()
        fun send(action: Int, y: Float, at: Long) {
            val event = MotionEvent.obtain(down, at, action, x, y, 0)
            instrumentation.sendPointerSync(event)
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN, from, down)
        val steps = 20
        for (step in 1..steps) {
            SystemClock.sleep(16)
            send(MotionEvent.ACTION_MOVE, from + (to - from) * step / steps, SystemClock.uptimeMillis())
        }
        // Held before lifting, so the list stops where the finger left it.
        SystemClock.sleep(300)
        send(MotionEvent.ACTION_UP, to, SystemClock.uptimeMillis())
        SystemClock.sleep(600)
        awaitIdle()
    }

    @Test
    fun switchingChats() {
        val idle = retainedBytes()

        // Just the headers are known, as after restoring the session list on process start.
        runBlocking {
            val sessions = koin.get<SessionRepository>()
            sessions.get("ses_a").getOrThrow()
            sessions.get("ses_b").getOrThrow()
        }
        one("firstOpen_a", visit("ses_a"))
        leave()
        one("firstOpen_b", visit("ses_b"))
        leave()

        // A -> B -> A: back and forth between the two long chats.
        repeat(WARM_UPS) {
            visit("ses_a")
            leave()
            visit("ses_b")
            leave()
        }
        val backToA = ArrayList<Measured>()
        val backToB = ArrayList<Measured>()
        repeat(RUNS) {
            backToA += visit("ses_a")
            leave()
            backToB += visit("ses_b")
            leave()
        }
        many("switch_backToA", backToA)
        many("switch_backToB", backToB)

        // The same, comparing the first content drawn with the settled screen: nothing may move.
        one("switch_backToA_pixels", visit("ses_a", pixels = true))
        leave()
        visit("ses_b")
        leave()

        // More chats than are remembered: every short chat once, then the long one again.
        val short = ArrayList<Measured>()
        for (id in remote.chats.keys.filter { it.startsWith("ses_f") }.sorted()) {
            short += visit(id)
            leave()
        }
        many("shortChats_firstOpen", short)
        one("afterManyChats_a", visit("ses_a", pixels = true))
        leave()
        one("afterManyChats_b", visit("ses_b"))
        leave()
        val shortAgain = ArrayList<Measured>()
        for (id in remote.chats.keys.filter { it.startsWith("ses_f") }.sorted().takeLast(6)) {
            shortAgain += visit(id)
            leave()
        }
        many("shortChats_again", shortAgain)

        val cycled = retainedBytes()
        // The repository keeps the chat opened last decoded until another one opens.
        runBlocking { koin.get<ChatRepository>().cachedMessages("ses_none") }
        val released = retainedBytes()
        line(
            "retained",
            "afterCyclingKiB=${(cycled - idle) / 1024} afterOpeningAnotherChatKiB=${(released - idle) / 1024} heapIdleKiB=${idle / 1024}",
        )

        // Read further back in A, leave, come back: the place is kept.
        visit("ses_a")
        scrollBack()
        val reading = screen()
        leave()
        visit("ses_b")
        leave()
        val back = visit("ses_a")
        awaitIdle()
        val restored = screen()
        line(
            "scrollRestore_a",
            "firstContentMs=${"%.1f".format(back.firstContentMs)} historyMs=${"%.1f".format(back.historyMs)} changedRows=${changed(reading, restored)}",
        )
        reading.recycle()
        restored.recycle()
        leave()

        // The server gets a new turn of A while B is open; nothing tells the app.
        visit("ses_b")
        leave()
        remote.append("ses_a")
        one("remoteChange_unknown_a", visit("ses_a"))
        leave()

        // The same, after the session list learned of it (it reads the session again).
        visit("ses_b")
        leave()
        remote.append("ses_a")
        runBlocking { koin.get<SessionRepository>().get("ses_a").getOrThrow() }
        one("remoteChange_known_a", visit("ses_a"))
        leave()
    }

    /** The conversations the test server holds, answering what a chat asks when it opens. */
    private class FakeServer : Dispatcher() {
        class Chat(val id: String, val steps: Int, @Volatile var turns: Int, @Volatile var entries: List<String>, @Volatile var updated: Long)

        val chats = ConcurrentHashMap<String, Chat>()
        private val session = AtomicInteger()
        private val message = AtomicInteger()
        private val other = AtomicInteger()

        fun counts() = intArrayOf(session.get(), message.get(), other.get())

        private fun text(seed: Int, length: Int): String = buildString(length + 16) {
            var i = seed
            while (this.length < length) append("word").append(i++ % 97).append(' ')
            setLength(length)
        }

        private fun id(session: String, turn: Int, position: Int) = "msg_${session}_${turn.toString().padStart(4, '0')}_$position"

        private fun step(session: String, turn: Int, position: Int, last: Boolean): String {
            val at = turn * 100_000L + position * 10_000L
            val tools = (0..1).joinToString(",") { i ->
                """{"type":"tool","id":"call_${turn}_${position}_$i","name":"read","executed":false,"state":{"status":"completed",""" +
                    """"input":{"path":"/a/$turn/$position/$i"},"content":[{"type":"text","text":"${text(turn * 7 + i, 1_500)}"}],""" +
                    """"metadata":{"truncated":false}},"time":{"created":${at + 2_500},"ran":${at + 2_600},"completed":${at + 3_000}}}"""
            }
            val answer = if (last) ",{\"type\":\"text\",\"text\":\"Answer $turn of $session. ${text(turn * 13, 1_500)}\"}" else ""
            return """{"id":"${id(session, turn, position)}","time":{"created":$at,"streamed":${at + 2_400},"completed":${at + 5_000}},"type":"assistant",""" +
                """"agent":"build","model":{"id":"claude-haiku-5-5","providerID":"anthropic","variant":"default"},"finish":"tool-calls",""" +
                """"cost":0.0018,"tokens":{"input":4,"output":202,"reasoning":0,"cache":{"read":0,"write":14233}},"content":[""" +
                """{"type":"reasoning","text":"${text(turn + position, 300)}","state":{"signature":"omitted"},""" +
                """"time":{"created":$at,"completed":${at + 2_000}}},""" +
                """$tools$answer]}"""
        }

        /** One closed turn, oldest first: a prompt, the steps and the idle marker. */
        private fun turn(session: String, turn: Int, steps: Int): List<String> = buildList {
            val at = turn * 100_000L
            add("""{"id":"${id(session, turn, 0)}","time":{"created":$at},"type":"user","text":"prompt $turn"}""")
            for (position in 1..steps) add(step(session, turn, position, last = position == steps))
            add("""{"id":"${id(session, turn, steps + 1)}","time":{"created":${at + 60_000}},"type":"idle","outcome":"succeeded"}""")
        }

        fun add(id: String, turns: Int, steps: Int) {
            chats[id] = Chat(id, steps, turns, (1..turns).flatMap { turn(id, it, steps) }, updated = 1_000)
        }

        /** The session ran one more turn on the server. */
        fun append(id: String) {
            val chat = chats.getValue(id)
            chat.entries = chat.entries + turn(id, chat.turns + 1, chat.steps)
            chat.turns++
            chat.updated += 1_000
        }

        fun firstKey(session: String): String = id(session, 1, 0)

        /** Key of the newest row of the chat: the footer of its last turn. */
        fun lastKey(id: String): String = chats.getValue(id).let { "footer-${id(id, it.turns, it.steps)}" }

        private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

        override fun dispatch(request: RecordedRequest): MockResponse {
            val url = requireNotNull(request.requestUrl)
            val path = url.encodedPath
            if (path == "/api/event") return MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
            if (path == "/api/info") return json("""{"version":"2.1.0","pid":1,"urls":[],"paths":{"tmp":"/tmp"}}""")
            if (path == "/api/session/active") {
                other.incrementAndGet()
                return json("""{"data":{}}""")
            }
            val parts = path.removePrefix("/api/session/").split('/')
            val chat = chats[parts[0]].takeIf { path.startsWith("/api/session/") }
            if (chat == null) {
                other.incrementAndGet()
                return MockResponse().setResponseCode(404).setBody("{}")
            }
            return when (parts.getOrNull(1)) {
                null -> {
                    session.incrementAndGet()
                    json(
                        """{"data":{"id":"${chat.id}","projectID":"p","cost":0,"tokens":{"input":0,"output":0,"reasoning":0,"cache":{"read":0,"write":0}},""" +
                            """"time":{"created":1,"updated":${chat.updated}},"location":{"directory":"/repo"}}}""",
                    )
                }
                "message" -> {
                    message.incrementAndGet()
                    val newestFirst = chat.entries.asReversed()
                    val from = url.queryParameter("cursor")?.toIntOrNull() ?: 0
                    val limit = url.queryParameter("limit")?.toIntOrNull() ?: 50
                    val to = minOf(from + limit, newestFirst.size)
                    val next = if (to < newestFirst.size) """"next":"$to"""" else ""
                    json("""{"data":[${newestFirst.subList(from, to).joinToString(",")}],"cursor":{$next}}""")
                }
                "permission", "form", "inbox" -> {
                    other.incrementAndGet()
                    json("""{"data":[]}""")
                }
                else -> {
                    other.incrementAndGet()
                    MockResponse().setResponseCode(404).setBody("{}")
                }
            }
        }
    }

    private companion object {
        const val TAG = "ChatSwitchBench"
        const val LONG_TURNS = 166
        const val FILLERS = 10
        const val WARM_UPS = 2
        const val RUNS = 7

        /** Frames still watched after a visit is whole and synced. */
        const val SETTLE_FRAMES = 45

        /** Later than two refresh periods at 60 Hz. */
        const val SLOW_FRAME_NANOS = 34_000_000L
        const val PIXEL_SCALE = 4
    }
}
