package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.github.RemoteGitHubRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubClone
import io.github.beppe2880.opencodemobile.core.domain.GitHubProject
import io.github.beppe2880.opencodemobile.core.domain.GitHubSignIn
import io.github.beppe2880.opencodemobile.core.domain.GitHubStatus
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class RemoteGitHubRepositoryTest {
    private class Answer(val output: String, val exit: Int = 0, val runningFor: Int = 0)

    /** Runs commands like the server: what each prints and its exit code come from [answers], by prefix. */
    private class Shells(val answers: Map<String, Answer>) : Dispatcher() {
        val commands = CopyOnWriteArrayList<String>()
        val folders = CopyOnWriteArrayList<String?>()
        val removed = CopyOnWriteArrayList<String>()
        private val polls = mutableMapOf<Int, Int>()

        override fun dispatch(request: RecordedRequest): MockResponse {
            val path = request.requestUrl!!.encodedPath
            if (request.method == "POST") {
                val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
                commands += body.getValue("command").jsonPrimitive.content
                folders += body["cwd"]?.jsonPrimitive?.content
                return shell(commands.lastIndex, running = true)
            }
            val index = path.substringAfter("sh_").substringBefore('/').toInt()
            if (request.method == "DELETE") {
                removed += commands[index]
                return MockResponse().setResponseCode(204)
            }
            val answer = answer(index)
            if (path.endsWith("/output")) {
                val size = answer.output.length
                return json("""{"output":${JsonPrimitive(answer.output)},"cursor":$size,"size":$size,"truncated":false}""")
            }
            val poll = polls.merge(index, 1, Int::plus)!!
            return shell(index, running = poll <= answer.runningFor)
        }

        private fun answer(index: Int) = answers.entries.firstOrNull { commands[index].startsWith(it.key) }?.value ?: Answer("")

        private fun shell(index: Int, running: Boolean) = json(
            """{"id":"sh_$index","status":"${if (running) "running" else "exited"}","command":"c","cwd":"/w","shell":"sh","file":"f",
                "metadata":{},"time":{"started":1}${if (running) "" else ""","exit":${answer(index).exit}"""}}""",
        )

        private fun json(data: String) = MockResponse().setBody("""{"location":{"directory":"/w"},"data":$data}""")
    }

    private val server = MockWebServer()

    @Before fun setUp() = server.start()

    @After fun tearDown() = server.shutdown()

    private fun repository(vararg answers: Pair<String, Answer>): Pair<RemoteGitHubRepository, Shells> {
        val shells = Shells(mapOf(*answers))
        server.dispatcher = shells
        return RemoteGitHubRepository(TestGraph.activeOn(server).clients, pollMillis = 1) to shells
    }

    private val user = "gh api user" to Answer("""{"login":"octocat","id":42,"name":"Mona \"${"$"}(id)\""}""")

    @Test fun `the status tells a missing tool from a missing sign-in`() = runBlocking {
        assertEquals(GitHubStatus.SignedIn("octocat"), repository(user).first.status().getOrThrow())
        assertEquals(GitHubStatus.SignedOut, repository("gh" to Answer("To get started…", exit = 4)).first.status().getOrThrow())
        assertEquals(GitHubStatus.SignedOut, repository("gh" to Answer("gh: Bad credentials (HTTP 401)", exit = 1)).first.status().getOrThrow())
        assertEquals(GitHubStatus.Missing, repository("gh" to Answer("bash: gh: command not found", exit = 127)).first.status().getOrThrow())
        assertTrue(repository("gh" to Answer("error connecting to api.github.com", exit = 1)).first.status().isFailure)
    }

    @Test fun `the sign-in shows its code once, then prepares git`() = runBlocking {
        val login = Answer(
            "\n! First copy your one-time code: AB12-CD34\n" +
                "Open this URL to continue in your web browser: https://github.com/login/device\n",
            runningFor = 3,
        )
        val (repository, shells) = repository("gh auth login" to login, user, "git config --global user.email" to Answer("", exit = 1))
        val steps = repository.signIn().toList()
        assertEquals(listOf(GitHubSignIn.Code("AB12-CD34", "https://github.com/login/device"), GitHubSignIn.Done), steps)
        assertTrue(shells.commands.any { it.startsWith("gh auth setup-git") })
        // A name a shell could read as a command is not used.
        assertTrue("git config --global user.name \"octocat\"" in shells.commands)
        assertTrue("git config --global user.email \"42+octocat@users.noreply.github.com\"" in shells.commands)
        assertEquals(shells.commands.size, shells.removed.size)
    }

    @Test fun `a git identity already set is kept`() = runBlocking {
        val (repository, shells) = repository("git config" to Answer("me@example.com"))
        assertEquals(GitHubClone("/work/Hello-World"), repository.clone("octocat/Hello-World", "/work").getOrThrow())
        assertTrue(shells.commands.none { it.startsWith("git config --global user.name") })
        assertEquals("/work", shells.folders[shells.commands.indexOf("gh repo clone octocat/Hello-World")])
    }

    @Test fun `a folder already there is reported and odd names never run`() = runBlocking {
        val taken = Answer("fatal: destination path 'x' already exists and is not an empty directory.", exit = 128)
        val (repository, shells) = repository("gh repo clone" to taken)
        assertEquals(GitHubClone("/work/x", alreadyThere = true), repository.clone("octocat/x", "/work").getOrThrow())
        val before = shells.commands.size
        assertTrue(repository.clone("octocat/x;id", "/work").isFailure)
        assertEquals(before, shells.commands.size)
    }

    @Test fun `repositories are read line by line`() = runBlocking {
        val (repository) = repository("gh api" to Answer("[\"o/a\",true,\"Notes\"]\n[\"o/b\",false,null]\n"))
        assertEquals(listOf(GitHubProject("o/a", "Notes", true), GitHubProject("o/b", null, false)), repository.projects().getOrThrow())
    }
}
