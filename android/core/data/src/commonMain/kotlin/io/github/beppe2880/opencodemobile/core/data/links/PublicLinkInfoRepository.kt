package io.github.beppe2880.opencodemobile.core.data.links

import io.github.beppe2880.opencodemobile.core.data.nowMillis
import io.github.beppe2880.opencodemobile.core.data.state.SingleFlight
import io.github.beppe2880.opencodemobile.core.domain.GitHubPage
import io.github.beppe2880.opencodemobile.core.domain.GitHubPageRef
import io.github.beppe2880.opencodemobile.core.domain.LinkInfoRepository
import io.github.beppe2880.opencodemobile.core.domain.PublicSites
import io.github.beppe2880.opencodemobile.core.network.PublicLinkClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.io.files.Path
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Icons from DuckDuckGo's icon service, then Google's when it has none or a small one, and titles
 * from GitHub's public API. The cited sites are never contacted. [allowed] is asked right before
 * each request; what is on the device already shows without it.
 */
internal class PublicLinkInfoRepository(
    directory: Path,
    private val get: suspend (url: String, accept: String, maxBytes: Long) -> PublicLinkClient.Answer?,
    private val allowed: suspend () -> Boolean,
    private val ownServers: () -> List<String>,
    scope: CoroutineScope,
    private val clock: () -> Long = ::nowMillis,
) : LinkInfoRepository {
    private val files = ExpiringFiles(directory, clock)
    private val flights = SingleFlight(scope)

    /** Until when GitHub answers no more questions from this network. */
    private var gitHubPausedUntil = 0L

    override suspend fun siteIcon(url: String): ByteArray? {
        val domain = PublicSites.domainToSend(url, ownServers()) ?: return null
        return flights.run("icon/$domain", 0) { icon(domain) }
    }

    private suspend fun icon(domain: String): ByteArray? {
        val name = "$domain.icon"
        val kept = files.read(name)
        val known = kept?.bytes?.takeIf { it.isNotEmpty() }
        if (kept?.fresh == true || !allowed()) return known
        val first = get("https://icons.duckduckgo.com/ip3/$domain.ico", "image/*", MAX_ICON_BYTES)
        val sharp = first?.icon()?.takeIf { iconSide(it) >= SHARP_SIDE }
        val second = if (sharp == null) get(googleIcon(domain), "image/*", MAX_ICON_BYTES) else null
        val best = sharp ?: listOfNotNull(second?.icon(), first?.icon()).maxByOrNull(::iconSide)
        // Without an answer from both nothing is known: asked again the next time it is shown.
        if (best == null && (first?.settled != true || second?.settled != true)) return known
        files.write(name, best ?: ByteArray(0), if (best == null) MISSING_MS else ICON_MS)
        return best
    }

    private fun PublicLinkClient.Answer.icon(): ByteArray? = body.takeIf { status == 200 && iconSide(it) > 0 }

    private val PublicLinkClient.Answer.settled: Boolean get() = status == 200 || status == 404 || status == 410

    override suspend fun gitHubPage(page: GitHubPageRef): GitHubPage? {
        if (!NAME.matches(page.owner) || !NAME.matches(page.repo) || !REF.matches(page.ref)) return null
        val name = "${page.owner}+${page.repo}+${page.kind}+${page.ref}.github".lowercase()
        return flights.run(name, 0) { gitHubPage(page, name) }
    }

    private suspend fun gitHubPage(page: GitHubPageRef, name: String): GitHubPage? {
        val kept = files.read(name)
        val known = kept?.bytes?.takeIf { it.isNotEmpty() }?.let { decode(Kept.serializer(), it) }?.let { GitHubPage(it.title, it.state) }
        if (kept?.fresh == true || clock() < gitHubPausedUntil || !allowed()) return known
        val path = if (page.kind == GitHubPageRef.Kind.Commit) "commits" else "issues"
        var answer = get("$GITHUB/repos/${page.owner}/${page.repo}/$path/${page.ref}", GITHUB_JSON, MAX_PAGE_BYTES) ?: return known
        // A repository that was renamed or moved: followed only to another address of the same API.
        answer.location?.takeIf { answer.status == 301 && it.startsWith("$GITHUB/repositories/") }?.let {
            answer = get(it, GITHUB_JSON, MAX_PAGE_BYTES) ?: return known
        }
        if (answer.status == 403 || answer.status == 429) {
            gitHubPausedUntil = clock() + PAUSE_MS
            return known
        }
        // Private or gone: only GitHub can tell, and it says "not found" for both.
        if (answer.status == 404 || answer.status == 410) {
            files.write(name, ByteArray(0), MISSING_MS)
            return null
        }
        if (answer.status != 200) return known
        val found = when (page.kind) {
            GitHubPageRef.Kind.Commit -> decode(CommitAnswer.serializer(), answer.body)?.commit?.message?.lineSequence()?.first()?.let { GitHubPage(it) }
            GitHubPageRef.Kind.Issue -> decode(IssueAnswer.serializer(), answer.body)?.let { GitHubPage(it.title, it.shown) }
        } ?: return known
        val moving = found.state == GitHubPage.State.Open || found.state == GitHubPage.State.Draft
        files.write(name, json.encodeToString(Kept.serializer(), Kept(found.title, found.state)).encodeToByteArray(), if (moving) OPEN_MS else SETTLED_MS)
        return found
    }

    private fun <T> decode(serializer: KSerializer<T>, bytes: ByteArray): T? =
        runCatching { json.decodeFromString(serializer, bytes.decodeToString()) }.getOrNull()

    @Serializable
    private class Kept(val title: String, val state: GitHubPage.State? = null)

    @Serializable
    private class IssueAnswer(
        val title: String,
        val state: String,
        val draft: Boolean? = null,
        @SerialName("state_reason") val reason: String? = null,
        @SerialName("pull_request") val pull: Pull? = null,
    ) {
        val shown: GitHubPage.State
            get() = when {
                pull?.mergedAt != null -> GitHubPage.State.Merged
                state == "open" -> if (draft == true) GitHubPage.State.Draft else GitHubPage.State.Open
                pull == null && reason != "not_planned" && reason != "duplicate" -> GitHubPage.State.Done
                else -> GitHubPage.State.Closed
            }
    }

    @Serializable
    private class Pull(@SerialName("merged_at") val mergedAt: String? = null)

    @Serializable
    private class CommitAnswer(val commit: Commit)

    @Serializable
    private class Commit(val message: String)

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val NAME = Regex("""(?!\.{1,2}$)[A-Za-z0-9_.-]{1,100}""")
        val REF = Regex("""[0-9a-fA-F]{1,40}""")
        const val GITHUB = "https://api.github.com"
        const val GITHUB_JSON = "application/vnd.github+json"
        const val SHARP_SIDE = 32
        const val MAX_ICON_BYTES = 512L * 1024
        const val MAX_PAGE_BYTES = 2L * 1024 * 1024
        const val HOUR_MS = 60L * 60 * 1000
        const val ICON_MS = 30 * 24 * HOUR_MS
        const val MISSING_MS = 3 * 24 * HOUR_MS
        const val OPEN_MS = HOUR_MS
        const val SETTLED_MS = 7 * 24 * HOUR_MS
        const val PAUSE_MS = HOUR_MS

        fun googleIcon(domain: String) =
            "https://t3.gstatic.com/faviconV2?client=SOCIAL&type=FAVICON&fallback_opts=TYPE,SIZE,URL&url=https://$domain&size=64"
    }
}
