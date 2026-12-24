package io.github.beppe2880.opencodemobile.core.data.files

import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.cache.testMediaCache
import io.github.beppe2880.opencodemobile.core.domain.IgnoredPaths
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class IgnoredPathsTest {
    private val server = MockWebServer()

    @Before fun setUp() = server.start()

    @After fun tearDown() = server.shutdown()

    private fun answer(output: String, exit: Int) {
        fun shell(status: String) = """{"id":"sh_1","status":"$status","exit":$exit,"command":"c","cwd":"/w","shell":"sh","file":"f",
            "metadata":{},"time":{"started":1}}"""
        val size = output.length
        for (data in listOf(shell("running"), shell("exited"), """{"output":${JsonPrimitive(output)},"cursor":$size,"size":$size,"truncated":false}""")) {
            server.enqueue(MockResponse().setBody("""{"location":{"directory":"/w"},"data":$data}"""))
        }
        server.enqueue(MockResponse().setResponseCode(204))
    }

    @Test
    fun `Git's answer is relative to the workspace and covers what is inside ignored folders`() {
        val ignored = ignoredPaths("app", "motd\nbuild/\u0000caché.log\u0000")
        assertEquals(setOf("app/build", "app/caché.log"), ignored.paths)
        assertTrue("app/build/classes/A.class" in ignored)
        assertFalse("app/builds" in ignored)
        assertFalse("app" in ignored)
        // Asked inside an ignored folder, Git names the folder itself.
        assertEquals(setOf("build"), ignoredPaths("build", "./\u0000").paths)
    }

    @Test
    fun `a failure keeps what was known from the folder above, and nothing outside a repository`() = runBlocking {
        val files = RemoteFileRepository(TestGraph.activeOn(server).clients, testMediaCache(), pollMillis = 1)
        answer("node_modules/\u0000", exit = 0)
        assertEquals(setOf("node_modules"), files.ignored("/w", "").getOrThrow().paths)
        assertTrue("node_modules/react" in files.knownIgnored("/w", "node_modules"))

        answer("fatal: internal error", exit = 128)
        assertTrue("node_modules/react/index.js" in files.ignored("/w", "node_modules/react").getOrThrow())

        answer("fatal: not a git repository", exit = 128)
        assertEquals(IgnoredPaths(), files.ignored("/other", "").getOrThrow())
    }
}
