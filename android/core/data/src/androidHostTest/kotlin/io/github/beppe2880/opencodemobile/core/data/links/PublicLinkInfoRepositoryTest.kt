package io.github.beppe2880.opencodemobile.core.data.links

import io.github.beppe2880.opencodemobile.core.domain.GitHubPage
import io.github.beppe2880.opencodemobile.core.domain.GitHubPageRef
import io.github.beppe2880.opencodemobile.core.network.PublicLinkClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PublicLinkInfoRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val asked = mutableListOf<String>()
    private val answers = HashMap<String, PublicLinkClient.Answer?>()
    private var allowed = true
    private var now = 1_000L

    private fun repository(scope: CoroutineScope) = PublicLinkInfoRepository(
        directory = Path(folder.root.absolutePath, "links"),
        get = { url, _, _ ->
            asked += url
            answers[url]
        },
        allowed = { allowed },
        ownServers = { listOf("https://code.mine.dev") },
        scope = scope,
        clock = { now },
    )

    /** The start of a PNG of [side] pixels: enough to tell its size. */
    private fun png(side: Int) = ByteArray(32).also { bytes ->
        byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte()).copyInto(bytes)
        bytes[19] = side.toByte()
        bytes[23] = side.toByte()
    }

    private fun ok(body: ByteArray) = PublicLinkClient.Answer(200, body)
    private fun ok(body: String) = ok(body.encodeToByteArray())
    private val missing = PublicLinkClient.Answer(404, ByteArray(0))

    @Test
    fun `nothing is asked for private hosts, own servers or with downloads off`() = runTest {
        val links = repository(backgroundScope)
        listOf("http://localhost:3000", "http://192.168.1.2/x", "http://nas.local", "https://me:pw@a.dev", "https://code.mine.dev/x", "https://a.ts.net")
            .forEach { assertNull(links.siteIcon(it)) }
        allowed = false
        assertNull(links.siteIcon("https://a.dev"))
        assertNull(links.gitHubPage(ISSUE))
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun `a sharp icon needs one request and is kept across restarts`() = runTest {
        answers[DUCK] = ok(png(32))
        assertArrayEquals(png(32), repository(backgroundScope).siteIcon("https://docs.a.dev/private?q=1"))
        allowed = false
        assertArrayEquals(png(32), repository(backgroundScope).siteIcon("https://a.dev/other"))
        assertEquals(listOf(DUCK), asked)
    }

    @Test
    fun `Google is asked when the first icon is missing or small, and a small one beats none`() = runTest {
        answers[DUCK] = ok(png(16))
        answers[GOOGLE] = ok(png(64))
        val links = repository(backgroundScope)
        assertArrayEquals(png(64), links.siteIcon("https://a.dev"))
        assertEquals(listOf(DUCK, GOOGLE), asked)

        answers[DUCK.replace("a.dev", "b.dev")] = ok(png(16))
        answers[GOOGLE.replace("a.dev", "b.dev")] = missing
        assertArrayEquals(png(16), links.siteIcon("https://b.dev"))
    }

    @Test
    fun `a site without an icon is asked again only after some days, one that failed at once`() = runTest {
        answers[DUCK] = missing
        answers[GOOGLE] = missing
        val links = repository(backgroundScope)
        repeat(2) { assertNull(links.siteIcon("https://a.dev")) }
        assertEquals(2, asked.size)
        now += 4L * 24 * 60 * 60 * 1000
        links.siteIcon("https://a.dev")
        assertEquals(4, asked.size)

        repeat(2) { assertNull(links.siteIcon("https://offline.dev")) }
        assertEquals(8, asked.size)
    }

    @Test
    fun `GitHub tells titles and states`() = runTest {
        val links = repository(backgroundScope)
        suspend fun page(number: String, body: String): GitHubPage? {
            answers["https://api.github.com/repos/o/r/issues/$number"] = ok(body)
            return links.gitHubPage(ISSUE.copy(ref = number))
        }
        assertEquals(GitHubPage("A", GitHubPage.State.Open), page("1", """{"title":"A","state":"open"}"""))
        assertEquals(GitHubPage("B", GitHubPage.State.Merged), page("2", """{"title":"B","state":"closed","pull_request":{"merged_at":"2026-01-01"}}"""))
        assertEquals(GitHubPage("C", GitHubPage.State.Closed), page("3", """{"title":"C","state":"closed","pull_request":{"merged_at":null}}"""))
        assertEquals(GitHubPage("D", GitHubPage.State.Done), page("4", """{"title":"D","state":"closed","state_reason":"completed"}"""))
        assertEquals(GitHubPage("E", GitHubPage.State.Closed), page("5", """{"title":"E","state":"closed","state_reason":"not_planned"}"""))
        assertEquals(GitHubPage("F", GitHubPage.State.Draft), page("6", """{"title":"F","state":"open","draft":true,"pull_request":{}}"""))
        val sha = "abcdef1"
        answers["https://api.github.com/repos/o/r/commits/$sha"] = ok("""{"commit":{"message":"Fix it\n\nMore"}}""")
        assertEquals(GitHubPage("Fix it"), links.gitHubPage(GitHubPageRef("o", "r", GitHubPageRef.Kind.Commit, sha)))
    }

    @Test
    fun `once rate limited GitHub is left alone for a while`() = runTest {
        answers[API] = PublicLinkClient.Answer(403, ByteArray(0))
        val links = repository(backgroundScope)
        repeat(3) { assertNull(links.gitHubPage(ISSUE)) }
        assertEquals(1, asked.size)
        now += 61L * 60 * 1000
        answers[API] = ok("""{"title":"A","state":"open"}""")
        assertEquals("A", links.gitHubPage(ISSUE)?.title)
    }

    @Test
    fun `a moved repository is followed inside the API only`() = runTest {
        val moved = "https://api.github.com/repositories/5/issues/1"
        answers[API] = PublicLinkClient.Answer(301, ByteArray(0), moved)
        answers[moved] = ok("""{"title":"A","state":"open"}""")
        assertEquals("A", repository(backgroundScope).gitHubPage(ISSUE)?.title)

        answers[API.replace("/1", "/2")] = PublicLinkClient.Answer(301, ByteArray(0), "https://elsewhere.dev/")
        assertNull(repository(backgroundScope).gitHubPage(ISSUE.copy(ref = "2")))
        assertTrue(asked.none { "elsewhere" in it })
    }

    @Test
    fun `names that could leave the API path are refused`() = runTest {
        val links = repository(backgroundScope)
        listOf(ISSUE.copy(owner = ".."), ISSUE.copy(repo = "a/b"), ISSUE.copy(ref = "1/../2")).forEach { assertNull(links.gitHubPage(it)) }
        assertEquals(emptyList<String>(), asked)
    }

    private companion object {
        const val DUCK = "https://icons.duckduckgo.com/ip3/a.dev.ico"
        const val GOOGLE = "https://t3.gstatic.com/faviconV2?client=SOCIAL&type=FAVICON&fallback_opts=TYPE,SIZE,URL&url=https://a.dev&size=64"
        const val API = "https://api.github.com/repos/o/r/issues/1"
        val ISSUE = GitHubPageRef("o", "r", GitHubPageRef.Kind.Issue, "1")
    }
}
