package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.GitHubRateLimitException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GitHubReleasesTest {

    private val server = MockWebServer().apply { start() }
    private val releases = GitHubReleases(releasesUrl = server.url("/repos/beppe2880/opencode-mobile/releases").toString())

    @After
    fun tearDown() = server.shutdown()

    private fun respond(body: String, code: Int = 200) =
        server.enqueue(MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body))

    /** A refusal that announces a rate limit with [headers]. */
    private fun respondLimited(code: Int, vararg headers: Pair<String, String>) {
        val response = MockResponse().setResponseCode(code).setBody("""{"message":"API rate limit exceeded"}""")
        headers.forEach { (name, value) -> response.setHeader(name, value) }
        server.enqueue(response)
    }

    /** What [GitHubReleases.recent] threw, or null when it did not. */
    private suspend fun failureOf(releases: GitHubReleases = this.releases): Exception? = try {
        releases.recent()
        null
    } catch (e: Exception) {
        e
    }

    private fun release(tag: String, prerelease: Boolean = false, draft: Boolean = false, url: String = PAGE + tag, body: String = "notes $tag") =
        """{"tag_name":"$tag","name":"$tag","html_url":"$url","prerelease":$prerelease,"draft":$draft,"assets":[],"body":"$body"}"""

    @Test
    fun `recent releases are read in one request without credentials, newest first`() = runBlocking {
        respond("[${release("v0.8.0")},${release("v0.10.0")},${release("v0.9.0")}]")

        assertEquals(
            listOf(
                AppRelease("0.10.0", PAGE + "v0.10.0", "notes v0.10.0"),
                AppRelease("0.9.0", PAGE + "v0.9.0", "notes v0.9.0"),
                AppRelease("0.8.0", PAGE + "v0.8.0", "notes v0.8.0"),
            ),
            releases.recent(),
        )
        assertEquals(1, server.requestCount)
        val request = server.takeRequest()
        assertEquals("/repos/beppe2880/opencode-mobile/releases?per_page=${GitHubReleases.RECENT_COUNT}", request.path)
        assertNull(request.getHeader("Authorization"))
        assertEquals("application/vnd.github+json", request.getHeader("Accept"))
    }

    @Test
    fun `drafts, pre-releases, foreign pages and other tags are skipped`() = runBlocking {
        respond(
            "[" + listOf(
                release("v1.3.0", prerelease = true),
                release("v1.2.0", draft = true),
                release("v1.1.0", url = "https://example.com/v1.1.0"),
                release("nightly"),
                release("v1.0.0"),
            ).joinToString(",") + "]",
        )

        assertEquals(listOf("1.0.0"), releases.recent().map { it.version })
    }

    @Test
    fun `a release without notes has empty notes`() = runBlocking {
        respond("""[{"tag_name":"v1.0.0","html_url":"${PAGE}v1.0.0","body":null}]""")
        assertEquals(listOf(AppRelease("1.0.0", PAGE + "v1.0.0", "")), releases.recent())
    }

    @Test
    fun `the history is one page of releases with when each was published`() = runBlocking {
        respond(
            """[{"tag_name":"v1.0.0","html_url":"${PAGE}v1.0.0","body":"notes","published_at":"2026-10-27T09:12:44Z"},""" +
                """{"tag_name":"v0.9.0","html_url":"${PAGE}v0.9.0","body":"notes","published_at":"not a date"},""" +
                """{"tag_name":"v0.8.0","html_url":"${PAGE}v0.8.0","body":"notes","published_at":null}]""",
        )

        assertEquals(
            listOf(
                AppRelease("1.0.0", PAGE + "v1.0.0", "notes", publishedAt = 1_793_092_364_000),
                AppRelease("0.9.0", PAGE + "v0.9.0", "notes"),
                AppRelease("0.8.0", PAGE + "v0.8.0", "notes"),
            ),
            releases.history(),
        )
        assertEquals("/repos/beppe2880/opencode-mobile/releases?per_page=${GitHubReleases.HISTORY_COUNT}", server.takeRequest().path)
    }

    @Test
    fun `no release yet is not an error`() = runBlocking {
        respond("[]")
        assertEquals(emptyList<AppRelease>(), releases.recent())
        respond("""{"message":"Not Found"}""", code = 404)
        assertEquals(emptyList<AppRelease>(), releases.recent())
    }

    @Test
    fun `the hourly limit says when it is over`() = runBlocking {
        respondLimited(403, "x-ratelimit-remaining" to "0", "x-ratelimit-reset" to "1700000000")

        val failure = failureOf()
        assertTrue(failure is GitHubRateLimitException)
        assertEquals(1_700_000_000_000, (failure as GitHubRateLimitException).retryAtMillis)
    }

    @Test
    fun `a secondary limit asks for a wait`() = runBlocking {
        respondLimited(429, "retry-after" to "30")

        val failure = failureOf(GitHubReleases(releasesUrl = server.url("/releases").toString(), now = { 1_000_000 }))
        assertTrue(failure is GitHubRateLimitException)
        assertEquals(1_030_000L, (failure as GitHubRateLimitException).retryAtMillis)
    }

    @Test
    fun `a 429 without headers is a rate limit with no time`() = runBlocking {
        respondLimited(429)

        val failure = failureOf()
        assertTrue(failure is GitHubRateLimitException)
        assertNull((failure as GitHubRateLimitException).retryAtMillis)
    }

    @Test
    fun `a plain 403 is not a rate limit`() = runBlocking {
        respondLimited(403)

        val failure = failureOf()
        assertTrue(failure is IOException)
        assertTrue(failure !is GitHubRateLimitException)
    }

    @Test
    fun `a 403 with requests left is not a rate limit`() = runBlocking {
        respondLimited(403, "x-ratelimit-remaining" to "5", "x-ratelimit-reset" to "1700000000")

        val failure = failureOf()
        assertTrue(failure is IOException)
        assertTrue(failure !is GitHubRateLimitException)
    }

    @Test(expected = IOException::class)
    fun `a rate limit is a failure`(): Unit = runBlocking {
        respond("""{"message":"API rate limit exceeded"}""", code = 403)
        releases.recent()
    }

    @Test(expected = IOException::class)
    fun `an unexpected body is a failure`(): Unit = runBlocking {
        respond("""{"unexpected":true}""")
        releases.recent()
    }

    private companion object {
        const val PAGE = "https://github.com/beppe2880/opencode-mobile/releases/tag/"
    }
}
