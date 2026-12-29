package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.GitHubRateLimitException
import io.github.beppe2880.opencodemobile.core.domain.ReleaseApk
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
    fun `a release ships its APK with the checksums file beside it`() = runBlocking {
        // The assets of v0.23.0, as GitHub lists them.
        respond(
            """[{"tag_name":"v0.23.0","html_url":"${PAGE}v0.23.0","body":"notes","assets":[""" +
                """{"name":"OpenCode-Mobile-v0.23.0.apk","size":8544396,"browser_download_url":"${DOWNLOAD}v0.23.0/OpenCode-Mobile-v0.23.0.apk"},""" +
                """{"name":"SHA256SUMS","size":120,"browser_download_url":"${DOWNLOAD}v0.23.0/SHA256SUMS"},""" +
                """{"name":"mapping-v0.23.0.txt","size":42,"browser_download_url":"${DOWNLOAD}v0.23.0/mapping-v0.23.0.txt"}]}]""",
        )

        assertEquals(
            listOf(
                AppRelease(
                    "0.23.0",
                    PAGE + "v0.23.0",
                    "notes",
                    apk = ReleaseApk("${DOWNLOAD}v0.23.0/OpenCode-Mobile-v0.23.0.apk", 8_544_396, "${DOWNLOAD}v0.23.0/SHA256SUMS"),
                ),
            ),
            releases.recent(),
        )
    }

    @Test
    fun `an APK hosted elsewhere, and a checksums file too, are not used`() = runBlocking {
        respond(
            """[{"tag_name":"v1.0.0","html_url":"${PAGE}v1.0.0","assets":[""" +
                """{"name":"app.apk","size":10,"browser_download_url":"https://example.com/app.apk"},""" +
                """{"name":"SHA256SUMS","size":10,"browser_download_url":"https://example.com/SHA256SUMS"}]}]""",
        )
        assertNull(releases.recent().single().apk)

        respond(
            """[{"tag_name":"v1.0.0","html_url":"${PAGE}v1.0.0","assets":[""" +
                """{"name":"app.apk","size":10,"browser_download_url":"${DOWNLOAD}v1.0.0/app.apk"},""" +
                """{"name":"SHA256SUMS","size":10,"browser_download_url":"https://example.com/SHA256SUMS"}]}]""",
        )
        // A checksums file hosted elsewhere is left out: the download refuses without one.
        assertEquals(ReleaseApk("${DOWNLOAD}v1.0.0/app.apk", 10), releases.recent().single().apk)
    }

    @Test
    fun `a release without an APK has none`() = runBlocking {
        respond("[${release("v1.0.0")}]")
        assertNull(releases.recent().single().apk)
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

    private fun nightlyRelease(apk: String = "OpenCode-Mobile-0.26.0-nightly.812.apk", url: String = PAGE + "nightly", draft: Boolean = false) =
        """{"tag_name":"nightly","html_url":"$url","prerelease":true,"draft":$draft,"body":"### Features\n\n* **chat:** Something",""" +
            """"published_at":"2026-12-20T03:12:44Z","assets":[""" +
            """{"name":"$apk","size":9000000,"browser_download_url":"${DOWNLOAD}nightly/$apk"},""" +
            """{"name":"SHA256SUMS","size":120,"browser_download_url":"${DOWNLOAD}nightly/SHA256SUMS"}]}"""

    @Test
    fun `the nightly is the rolling pre-release, versioned by its APK`() = runBlocking {
        respond(nightlyRelease())

        assertEquals(
            listOf(
                AppRelease(
                    "0.26.0-nightly.812",
                    PAGE + "nightly",
                    "### Features\n\n* **chat:** Something",
                    1_797_736_364_000,
                    ReleaseApk("${DOWNLOAD}nightly/OpenCode-Mobile-0.26.0-nightly.812.apk", 9_000_000, "${DOWNLOAD}nightly/SHA256SUMS"),
                ),
            ),
            releases.nightly(),
        )
        val request = server.takeRequest()
        assertEquals("/repos/beppe2880/opencode-mobile/releases/tags/nightly", request.path)
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun `a nightly without a versioned APK, a draft or a foreign page is no nightly`() = runBlocking {
        respond(nightlyRelease(apk = "OpenCode-Mobile-nightly.apk"))
        assertEquals(emptyList<AppRelease>(), releases.nightly())
        respond(nightlyRelease(apk = "OpenCode-Mobile-v0.26.0.apk"))
        assertEquals(emptyList<AppRelease>(), releases.nightly())
        respond(nightlyRelease(draft = true))
        assertEquals(emptyList<AppRelease>(), releases.nightly())
        respond(nightlyRelease(url = "https://example.com/nightly"))
        assertEquals(emptyList<AppRelease>(), releases.nightly())
    }

    @Test
    fun `the companion is the build for the phone's first processor type`() = runBlocking {
        fun asset(name: String) = """{"name":"$name","size":250,"browser_download_url":"${DOWNLOAD}runtime-beta/$name"}"""
        val names = listOf(
            "OpenCode-Runtime-Debian-v0.27.0-59f1f0e-arm64-v8a.apk",
            "OpenCode-Runtime-sources.tar",
            "OpenCode-Runtime-v0.27.0-6e6e27c-arm64-v8a.apk",
            "OpenCode-Runtime-v0.27.0-6e6e27c-x86_64.apk",
            "SHA256SUMS-runtime",
        )
        val body = """{"tag_name":"runtime-beta","html_url":"${PAGE}runtime-beta","prerelease":true,""" +
            """"assets":[${names.joinToString(",", transform = ::asset)}]}"""

        respond(body)
        val phone = releases.runtime(listOf("arm64-v8a", "armeabi-v7a"))
        assertEquals("0.27.0-6e6e27c", phone?.version)
        assertEquals(
            ReleaseApk("${DOWNLOAD}runtime-beta/OpenCode-Runtime-v0.27.0-6e6e27c-arm64-v8a.apk", 250, "${DOWNLOAD}runtime-beta/SHA256SUMS-runtime"),
            phone?.apk,
        )
        respond(body)
        assertEquals("${DOWNLOAD}runtime-beta/OpenCode-Runtime-v0.27.0-6e6e27c-x86_64.apk", releases.runtime(listOf("x86_64", "arm64-v8a"))?.apk?.url)
        respond(body)
        assertNull(releases.runtime(listOf("armeabi-v7a")))
    }

    @Test
    fun `no nightly yet is not an error`() = runBlocking {
        respond("""{"message":"Not Found"}""", code = 404)
        assertEquals(emptyList<AppRelease>(), releases.nightly())
    }

    @Test
    fun `a rate limited nightly check is a failure`(): Unit = runBlocking {
        respondLimited(403, "x-ratelimit-remaining" to "0", "x-ratelimit-reset" to "1800000000")
        val failure = try {
            releases.nightly()
            null
        } catch (e: GitHubRateLimitException) {
            e
        }
        assertEquals(1_800_000_000_000, failure?.retryAtMillis)
    }

    private companion object {
        const val PAGE = "https://github.com/beppe2880/opencode-mobile/releases/tag/"
        const val DOWNLOAD = "https://github.com/beppe2880/opencode-mobile/releases/download/"
    }
}
