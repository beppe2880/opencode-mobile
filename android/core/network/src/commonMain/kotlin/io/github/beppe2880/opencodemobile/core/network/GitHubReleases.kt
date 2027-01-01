package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.AppVersion
import io.github.beppe2880.opencodemobile.core.domain.GitHubRateLimitException
import io.github.beppe2880.opencodemobile.core.domain.ReleaseApk
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Reads the recent releases of the app from the public GitHub API, without authentication. It
 * has its own HTTP client: nothing of the OpenCode connections (Basic auth) reaches GitHub.
 */
class GitHubReleases(
    private val http: HttpClient = defaultClient(),
    private val releasesUrl: String = RELEASES_URL,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {

    /**
     * The [RECENT_COUNT] most recent published releases with their notes, newest version first,
     * in one request; empty when there is none yet. Drafts and pre-releases are left out. Throws
     * [IOException] when GitHub cannot be reached or does not answer, and
     * [GitHubRateLimitException] when this network used up its requests.
     */
    suspend fun recent(): List<AppRelease> = fetchLogged(RECENT_COUNT)

    /**
     * Like [recent] with the [HISTORY_COUNT] most recent releases (GitHub's first page), for the
     * What's New page.
     */
    suspend fun history(): List<AppRelease> = fetchLogged(HISTORY_COUNT)

    /**
     * The current nightly build: the rolling `nightly` pre-release, rebuilt from `main`. Its
     * version is in the name of its APK (`OpenCode-Mobile-0.26.0-nightly.812.apk`); empty when
     * there is no nightly or it ships no APK. Throws like [recent].
     */
    suspend fun nightly(): List<AppRelease> = logged { fetchNightly() }

    /**
     * The companion app of This device, from its own `runtime-beta` pre-release: the build for the
     * first of [abis] (the phone's, best first) that has one. Null when none fits. Throws like [recent].
     */
    suspend fun runtime(abis: List<String>): AppRelease? = logged { fetchRuntime(abis) }

    private suspend fun fetchLogged(count: Int): List<AppRelease> = logged { fetch(count) }

    private suspend fun <T> logged(fetch: suspend () -> T): T = try {
        fetch()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Only the kind of failure: the caller keeps the last known release.
        logWarning(TAG, "Update check failed: ${e::class.simpleName}")
        throw e
    }

    private suspend fun fetchNightly(): List<AppRelease> {
        val release = get("$releasesUrl/tags/$NIGHTLY_TAG", null)?.let { decode(Release.serializer(), it) } ?: return emptyList()
        if (release.draft || !release.htmlUrl.startsWith(RELEASES_PAGE)) return emptyList()
        val apk = apkOf(release.assets) ?: return emptyList()
        val version = nightlyVersionOf(apk.url.substringAfterLast('/')) ?: return emptyList()
        return listOf(AppRelease(version, release.htmlUrl, release.body.orEmpty(), release.publishedAt?.let(::epochMillis), apk))
    }

    private suspend fun fetchRuntime(abis: List<String>): AppRelease? {
        val release = get("$releasesUrl/tags/$RUNTIME_TAG", null)?.let { decode(Release.serializer(), it) } ?: return null
        if (release.draft || !release.htmlUrl.startsWith(RELEASES_PAGE)) return null
        val builds = release.assets.filter { it.downloadUrl.startsWith(DOWNLOAD_BASE) }
            .mapNotNull { asset -> RuntimeApk.matchEntire(asset.name)?.let { it.groupValues[2] to (it.groupValues[1] to asset) } }
            .toMap()
        val (version, apk) = abis.firstNotNullOfOrNull { builds[it] } ?: return null
        val checksums = release.assets.firstOrNull { it.name == RUNTIME_CHECKSUMS_ASSET && it.downloadUrl.startsWith(DOWNLOAD_BASE) }
        return AppRelease(version, release.htmlUrl, apk = ReleaseApk(apk.downloadUrl, apk.size, checksums?.downloadUrl))
    }

    /** The body of [url], or null when GitHub has nothing there (404). */
    private suspend fun get(url: String, count: Int?): String? {
        val response = http.get(url) {
            if (count != null) parameter("per_page", count)
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, USER_AGENT)
        }
        if (response.status == HttpStatusCode.NotFound) return null
        if (!response.status.isSuccess()) {
            val limited = rateLimitOf(response.status, response.headers)
            if (limited != null) throw limited
            throw IOException("GitHub answered ${response.status.value}")
        }
        return response.bodyAsText()
    }

    private fun <T> decode(serializer: KSerializer<T>, json: String): T = try {
        ReleaseJson.decodeFromString(serializer, json)
    } catch (e: SerializationException) {
        throw IOException("Unexpected GitHub releases", e)
    } catch (e: IllegalArgumentException) {
        throw IOException("Unexpected GitHub releases", e)
    }

    private suspend fun fetch(count: Int): List<AppRelease> {
        val releases = get(releasesUrl, count)?.let { decode(ListSerializer(Release.serializer()), it) } ?: return emptyList()
        return releases
            .filterNot { it.draft || it.prerelease }
            // Only GitHub pages are opened from the notice.
            .filter { it.htmlUrl.startsWith(RELEASES_PAGE) }
            .mapNotNull { release ->
                val version = release.tagName.removePrefix("v").removePrefix("V")
                AppVersion.parse(version)?.let {
                    it to AppRelease(
                        version,
                        release.htmlUrl,
                        release.body.orEmpty(),
                        release.publishedAt?.let(::epochMillis),
                        apkOf(release.assets),
                    )
                }
            }
            .sortedByDescending { it.first }
            .map { it.second }
    }

    /** `2026-10-27T09:12:44Z` in epoch milliseconds; null when it is not a timestamp. */
    private fun epochMillis(timestamp: String): Long? = try {
        Instant.parse(timestamp).toEpochMilliseconds()
    } catch (_: IllegalArgumentException) {
        null
    }

    /**
     * The rate limit a 403 or 429 [status] with these [headers] announces; null when it announces
     * none, which makes it an ordinary failure.
     */
    private fun rateLimitOf(status: HttpStatusCode, headers: Headers): GitHubRateLimitException? {
        if (status != HttpStatusCode.Forbidden && status != HttpStatusCode.TooManyRequests) return null
        // The hourly limit says when it is over.
        if (headers[REMAINING_HEADER] == "0") {
            return GitHubRateLimitException(headers[RESET_HEADER]?.toLongOrNull()?.times(1000))
        }
        // A secondary limit asks for a wait.
        headers[RETRY_AFTER_HEADER]?.toLongOrNull()?.let { return GitHubRateLimitException(now() + it * 1000) }
        // Nothing said: only a 429 is a rate limit on its own.
        return if (status == HttpStatusCode.TooManyRequests) GitHubRateLimitException(null) else null
    }

    /**
     * The APK the release ships, from its assets: only one hosted on this repository's releases,
     * with the checksums file beside it when there is one. Null when it ships none.
     */
    private fun apkOf(assets: List<Asset>): ReleaseApk? {
        val apk = assets.firstOrNull { it.name.endsWith(".apk") && it.downloadUrl.startsWith(DOWNLOAD_BASE) } ?: return null
        val checksums = assets.firstOrNull { it.name == CHECKSUMS_ASSET && it.downloadUrl.startsWith(DOWNLOAD_BASE) }
        return ReleaseApk(apk.downloadUrl, apk.size, checksums?.downloadUrl)
    }

    /** `OpenCode-Mobile-0.26.0-nightly.812.apk` -> `0.26.0-nightly.812`; null for any other name. */
    internal fun nightlyVersionOf(assetName: String): String? = NightlyApk.matchEntire(assetName)?.groupValues?.get(1)
        ?.takeIf { AppVersion.parse(it)?.nightlyBuild != null }

    @Serializable
    private class Asset(
        val name: String,
        val size: Long = 0,
        @SerialName("browser_download_url") val downloadUrl: String = "",
    )

    @Serializable
    private class Release(
        @SerialName("tag_name") val tagName: String,
        @SerialName("html_url") val htmlUrl: String,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val body: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
        val assets: List<Asset> = emptyList(),
    )

    companion object {
        /** Releases read by one check: enough for anyone who skipped a few. */
        const val RECENT_COUNT = 10

        /** Releases read for the What's New page: one page of the GitHub API. */
        const val HISTORY_COUNT = 30
        private const val REPOSITORY = "beppe2880/opencode-mobile"
        private const val RELEASES_URL = "https://api.github.com/repos/$REPOSITORY/releases"
        private const val RELEASES_PAGE = "https://github.com/$REPOSITORY/releases/"
        private const val DOWNLOAD_BASE = "https://github.com/$REPOSITORY/releases/download/"
        private const val CHECKSUMS_ASSET = "SHA256SUMS"
        private const val NIGHTLY_TAG = "nightly"
        private const val RUNTIME_TAG = "runtime-beta"
        private const val RUNTIME_CHECKSUMS_ASSET = "SHA256SUMS-runtime"
        private const val USER_AGENT = "opencode-mobile"
        private const val REMAINING_HEADER = "x-ratelimit-remaining"
        private const val RESET_HEADER = "x-ratelimit-reset"
        private const val RETRY_AFTER_HEADER = "retry-after"
        private const val TAG = "GitHubReleases"

        private val ReleaseJson = Json { ignoreUnknownKeys = true }
        private val NightlyApk = Regex("""^OpenCode-Mobile-v?(\d+\.\d+\.\d+-nightly\.\d+)\.apk$""")

        /** `OpenCode-Runtime-v0.27.0-6e6e27c-arm64-v8a.apk`: version with commit, then ABI. */
        private val RuntimeApk = Regex("""^OpenCode-Runtime-v(\d+\.\d+\.\d+-[0-9a-f]{7,40})-(arm64-v8a|x86_64)\.apk$""")

        private fun defaultClient(): HttpClient = HttpClient {
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
                requestTimeoutMillis = 20_000
            }
        }
    }
}
