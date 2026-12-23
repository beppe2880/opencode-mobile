package io.github.beppe2880.opencodemobile.runtime

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Runs real `sh` scripts standing in for start.sh. */
class RuntimeControllerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val uncaught = CopyOnWriteArrayList<Throwable>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, error -> uncaught += error })

    @After
    fun tearDown() {
        scope.cancel()
        assertEquals(emptyList<Throwable>(), uncaught)
    }

    private fun controller(
        script: String,
        probe: ReadinessProbe = ReadinessProbe { _, _ ->
            Readiness.Ready
        },
        bundled: Boolean = true,
        prepare: ((String) -> LaunchSpec)? = null,
        onWanted: (Boolean) -> Unit = {},
    ): Pair<RuntimeController, File> {
        val workspace = temp.newFolder("workspace")
        val file = temp.newFile("start.sh").apply { writeText(script) }
        val controller = RuntimeController(
            scope = scope,
            isBundled = { bundled },
            prepare = prepare ?: { password -> spec(file, workspace, password) },
            probe = probe,
            newPassword = { "pw" },
            listenTimeout = 5.seconds,
            readyTimeout = 5.seconds,
            stopTimeout = 2.seconds,
            onWanted = onWanted,
        )
        return controller to workspace
    }

    private fun spec(script: File, workspace: File, password: String) =
        LaunchSpec(listOf("/bin/sh", script.path), mapOf("OPENCODE_PASSWORD" to password), workspace)

    private fun awaitFile(file: File) = runBlocking { withTimeout(10.seconds) { while (!file.exists()) delay(20) } }

    private fun RuntimeController.await(expected: (RuntimeStatus) -> Boolean) = runBlocking { withTimeout(10.seconds) { status.first(expected) } }

    @Test
    fun `starts, reports the port and password, and stops when asked`() {
        // Exits when stdin closes, like `serve --stdio`; records its directory and secret.
        val (controller, workspace) = controller(
            """
            pwd > ran-in
            printf '%s' "${'$'}OPENCODE_PASSWORD" > secret
            echo 'booting'
            echo '{"url":"http://127.0.0.1:4321"}'
            cat > /dev/null
            echo done > stopped
            """.trimIndent(),
        )

        assertTrue(controller.start())
        assertEquals(RuntimeStatus.Running(4321, "pw"), controller.await { it is RuntimeStatus.Running })
        assertEquals(workspace.canonicalPath, workspace.resolve("ran-in").readText().trim().let { File(it).canonicalPath })
        assertEquals("pw", workspace.resolve("secret").readText())

        controller.stop()
        controller.await { it == RuntimeStatus.Stopped }
        assertTrue(workspace.resolve("stopped").exists())
    }

    @Test
    fun `restart replaces a running service without passing through stopped`() {
        val workspace = temp.newFolder("restart")
        val launches = AtomicInteger()
        val (controller, _) = controller("unused", prepare = { password ->
            val n = launches.incrementAndGet()
            val script = temp.root.resolve("start-$n.sh").apply {
                writeText(
                    """
                    echo '{"url":"http://127.0.0.1:${4320 + n}"}'
                    cat > /dev/null
                    echo done > stopped-$n
                    """.trimIndent(),
                )
            }
            spec(script, workspace, password)
        })
        val seen = CopyOnWriteArrayList<RuntimeStatus>()
        val watcher = scope.launch { controller.status.collect { seen += it } }

        assertFalse(controller.restart())
        assertTrue(controller.start())
        controller.await { it == RuntimeStatus.Running(4321, "pw") }
        assertTrue(controller.restart())
        controller.await { it == RuntimeStatus.Running(4322, "pw") }

        assertTrue(workspace.resolve("stopped-1").exists())
        watcher.cancel()
        val afterStart = seen.dropWhile { it == RuntimeStatus.Stopped }
        assertTrue(afterStart.none { it == RuntimeStatus.Stopped || it == RuntimeStatus.Stopping || it == RuntimeStatus.Error })
        controller.stop()
        controller.await { it == RuntimeStatus.Stopped }
    }

    @Test
    fun `a launch can extend the listening timeout`() {
        val workspace = temp.newFolder("slow")
        val script = temp.newFile("slow.sh").apply {
            writeText(
                """
                sleep 1
                echo '{"url":"http://127.0.0.1:4321"}'
                cat > /dev/null
                """.trimIndent(),
            )
        }
        val controller = RuntimeController(
            scope = scope,
            isBundled = { true },
            prepare = { password -> LaunchSpec(listOf("/bin/sh", script.path), mapOf("OPENCODE_PASSWORD" to password), workspace, listenTimeout = 10.seconds) },
            probe = { _, _ -> Readiness.Ready },
            newPassword = { "pw" },
            listenTimeout = 200.milliseconds,
        )

        controller.start()

        controller.await { it is RuntimeStatus.Running }
        controller.stop()
        controller.await { it == RuntimeStatus.Stopped }
    }

    @Test
    fun `a service that exits early is an error`() {
        val (controller, _) = controller("echo 'no url'; exit 3")

        controller.start()

        controller.await { it == RuntimeStatus.Error }
    }

    @Test
    fun `an exit after readiness is an error and a new start is allowed`() {
        val (controller, workspace) = controller(
            """
            echo '{"url":"http://127.0.0.1:4321"}'
            while [ ! -f crash ]; do sleep 0.05; done
            """.trimIndent(),
        )

        controller.start()
        controller.await { it is RuntimeStatus.Running }
        workspace.resolve("crash").writeText("")

        controller.await { it == RuntimeStatus.Error }
        assertTrue(controller.start())
    }

    @Test
    fun `a service answering without the password is refused`() {
        val (controller, _) = controller("""echo '{"url":"http://127.0.0.1:4321"}'; cat > /dev/null""", probe = { _, _ -> Readiness.Unprotected })

        controller.start()

        controller.await { it == RuntimeStatus.Error }
    }

    @Test
    fun `stop while starting stops the process`() {
        val (controller, workspace) = controller("touch started; cat > /dev/null; echo done > stopped")

        controller.start()
        awaitFile(workspace.resolve("started"))
        assertEquals(RuntimeStatus.Starting, controller.status.value)
        controller.stop()

        controller.await { it == RuntimeStatus.Stopped }
        awaitFile(workspace.resolve("stopped"))
    }

    @Test
    fun `without a bundled service nothing starts`() {
        val (controller, _) = controller("exit 0", bundled = false)

        assertEquals(RuntimeStatus.Unavailable, controller.status.value)
        assertFalse(controller.start())
        assertEquals(RuntimeStatus.Unavailable, controller.status.value)
    }

    private val firstDone = AtomicBoolean()

    /** The second preparation began after the first had ended, with the new launch still starting. */
    private val nextWaitedForFirst = AtomicBoolean()

    /** A controller whose first preparation blocks until [release], then runs [first]; later ones run [script]. */
    private fun restartable(release: CountDownLatch, calls: AtomicInteger, script: String, first: (String) -> LaunchSpec): RuntimeController {
        val workspace = temp.root.resolve("workspace").apply { mkdirs() }
        val file = temp.newFile("start.sh").apply { writeText(script) }
        lateinit var controller: RuntimeController
        controller = RuntimeController(
            scope = scope,
            isBundled = { true },
            prepare = { password ->
                if (calls.incrementAndGet() == 1) {
                    try {
                        release.await()
                        first(password)
                    } finally {
                        firstDone.set(true)
                    }
                } else {
                    // The first launch has fully ended here: it must not have touched the new one's state.
                    nextWaitedForFirst.set(firstDone.get() && controller.status.value == RuntimeStatus.Starting)
                    spec(file, workspace, password)
                }
            },
            probe = { _, _ -> Readiness.Ready },
            newPassword = { "pw" },
            stopTimeout = 2.seconds,
        )
        return controller
    }

    /** Stops while the first preparation is blocked, starts again, then lets the first one finish. */
    private fun restartDuringPreparation(controller: RuntimeController, release: CountDownLatch, calls: AtomicInteger) {
        assertTrue(controller.start())
        runBlocking { withTimeout(10.seconds) { while (calls.get() == 0) delay(10) } }
        controller.stop()
        controller.await { it == RuntimeStatus.Stopped }
        assertTrue(controller.start())
        release.countDown()
    }

    @Test
    fun `a stopped preparation failing later cannot fail the next launch`() {
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        val controller = restartable(release, calls, """echo '{"url":"http://127.0.0.1:4322"}'; cat > /dev/null""") { throw IOException("extraction failed") }

        restartDuringPreparation(controller, release, calls)

        assertEquals(RuntimeStatus.Running(4322, "pw"), controller.await { it is RuntimeStatus.Running })
        assertTrue(nextWaitedForFirst.get())
        assertEquals(2, calls.get())
    }

    @Test
    fun `a process from a stopped preparation is ended before the next launch`() {
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        val workspace = temp.root.resolve("workspace")
        val old = temp.newFile("old.sh").apply {
            writeText("""touch old-started; echo '{"url":"http://127.0.0.1:4321"}'; cat > /dev/null; touch old-stopped""")
        }
        val controller =
            restartable(release, calls, """echo '{"url":"http://127.0.0.1:4322"}'; cat > /dev/null""") { password -> spec(old, workspace, password) }

        restartDuringPreparation(controller, release, calls)

        assertEquals(RuntimeStatus.Running(4322, "pw"), controller.await { it is RuntimeStatus.Running })
        assertTrue(nextWaitedForFirst.get())
        assertTrue(workspace.resolve("old-started").exists())
        assertTrue(workspace.resolve("old-stopped").exists())
        controller.stop()
        controller.await { it == RuntimeStatus.Stopped }
    }

    @Test
    fun `endless output after readiness is drained without errors`() {
        val (controller, _) = controller("""echo '{"url":"http://127.0.0.1:4321"}'; while :; do echo noise; done""")

        controller.start()
        controller.await { it is RuntimeStatus.Running }
        controller.stop()

        controller.await { it == RuntimeStatus.Stopped }
    }

    @Test
    fun `a service that ends on its own stays wanted, a stopped one does not`() {
        val wanted = CopyOnWriteArrayList<Boolean>()
        val script = """if [ -f again ]; then echo '{"url":"http://127.0.0.1:4322"}'; cat > /dev/null; else touch again; exit 3; fi"""
        val (controller, _) = controller(script, onWanted = { wanted += it })

        controller.start()
        controller.await { it == RuntimeStatus.Error }
        assertEquals(listOf(true), wanted.toList())

        controller.start()
        controller.await { it is RuntimeStatus.Running }
        controller.stop()
        controller.await { it == RuntimeStatus.Stopped }
        assertEquals(listOf(true, true, false), wanted.toList())
    }
}
