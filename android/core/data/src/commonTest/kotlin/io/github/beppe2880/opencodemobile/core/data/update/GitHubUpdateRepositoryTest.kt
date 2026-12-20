package io.github.beppe2880.opencodemobile.core.data.update

import com.russhwolf.settings.MapSettings
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository.Companion.CHECK_INTERVAL_MS
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository.Companion.KEY_RELEASES
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository.Companion.KEY_RETRY_AT
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository.Companion.KEY_URL
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository.Companion.KEY_VERSION
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository.Companion.NIGHTLY_CHECK_INTERVAL_MS
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository.Companion.RATE_LIMIT_FALLBACK_MS
import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.AppUpdate
import io.github.beppe2880.opencodemobile.core.domain.GitHubRateLimitException
import io.github.beppe2880.opencodemobile.core.domain.ReleaseApk
import io.github.beppe2880.opencodemobile.core.domain.UpdateChannel
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GitHubUpdateRepositoryTest {

    private val prefs = MapSettings()
    private var now = 1_000_000L
    private var published: List<AppRelease> = listOf(release("1.0.0"))
    private var failing = false
    private var fetches = 0
    private val channels = mutableListOf<UpdateChannel>()

    /** What the nightly pre-release holds, asked only by nightly builds. */
    private var nightly: List<AppRelease> = emptyList()

    /** When set, the check is refused by a rate limit that asks to be asked again then. */
    private var limitedFrom: Long? = null
    private var limited = false

    private fun repository() = GitHubUpdateRepository(
        fetchReleases = { channel ->
            fetches++
            channels += channel
            if (limited) throw GitHubRateLimitException(limitedFrom)
            if (failing) throw IOException("offline")
            if (channel == UpdateChannel.Nightly) nightly else published
        },
        prefs = prefs,
        now = { now },
    )

    private fun release(version: String) =
        AppRelease(version, PAGE + "v$version", "### Features\n\n* Version $version")

    private fun update(vararg versions: String) = AppUpdate(release(versions.first()), versions.map(::release))

    @Test
    fun githubIsAskedAtMostOnceADayAlsoAcrossRestarts() = runTest {
        assertEquals(update("1.0.0"), repository().availableUpdate("0.9.0"))
        assertEquals(1, fetches)

        published = listOf(release("1.1.0"), release("1.0.0"))
        now += CHECK_INTERVAL_MS - 1
        // A new process within the day reuses the releases found by the last check, with their notes.
        assertEquals(update("1.0.0"), repository().availableUpdate("0.9.0"))
        assertEquals(1, fetches)

        now += 1
        assertEquals(update("1.1.0", "1.0.0"), repository().availableUpdate("0.9.0"))
        assertEquals(2, fetches)
    }

    @Test
    fun everyReleaseSinceTheInstalledOneComesFromOneRequestNewestFirst() = runTest {
        published = listOf(release("0.8.0"), release("1.0.0"), release("0.9.0"), release("0.7.0"))

        assertEquals(update("1.0.0", "0.9.0", "0.8.0"), repository().availableUpdate("0.7.0"))
        assertEquals(1, fetches)
        assertEquals(update("1.0.0", "0.9.0"), repository().availableUpdate("0.8.0"))
        assertEquals(1, fetches)
    }

    @Test
    fun aClockMovedBackChecksAgain() = runTest {
        val repository = repository()
        repository.availableUpdate("0.9.0")
        now -= 1
        repository.availableUpdate("0.9.0")
        assertEquals(2, fetches)
    }

    @Test
    fun aFailedCheckIsRetriedAtTheNextLaunchAndKeepsTheLastReleases() = runTest {
        val repository = repository()
        repository.availableUpdate("0.9.0")
        now += CHECK_INTERVAL_MS
        failing = true

        assertEquals(update("1.0.0"), repository.availableUpdate("0.9.0"))
        assertEquals(update("1.0.0"), repository.availableUpdate("0.9.0"))
        assertEquals(3, fetches)

        failing = false
        published = listOf(release("1.1.0"))
        assertEquals(update("1.1.0"), repository.availableUpdate("0.9.0"))
        assertEquals(4, fetches)
        assertEquals(update("1.1.0"), repository.availableUpdate("0.9.0"))
        assertEquals(4, fetches)
    }

    @Test
    fun offlineWithoutAnyCheckYetHasNoUpdate() = runTest {
        failing = true
        assertNull(repository().availableUpdate("0.9.0"))
    }

    @Test
    fun onlyReleasesNewerThanTheInstalledVersionAreOffered() = runTest {
        val repository = repository()
        assertNull(repository.availableUpdate("1.0.0"))
        assertNull(repository.availableUpdate("1.0.0-kmp"))
        assertNull(repository.availableUpdate("1.2.0"))
        assertEquals(update("1.0.0"), repository.availableUpdate("0.9.0-kmp"))
    }

    @Test
    fun stableBuildsAskForReleasesAndNightlyBuildsForTheNightly() = runTest {
        published = listOf(release("1.0.0"))
        nightly = listOf(release("0.9.0-nightly.120"))
        assertEquals(update("1.0.0"), repository().availableUpdate("0.9.0"))
        assertEquals(listOf(UpdateChannel.Stable), channels)

        // A nightly build has its own app and preferences.
        prefs.clear()
        assertEquals(update("0.9.0-nightly.120"), repository().availableUpdate("0.9.0-nightly.110+abc1234"))
        assertEquals(UpdateChannel.Nightly, channels.last())
    }

    @Test
    fun aNightlyBuildIsOfferedOnlyALaterNightly() = runTest {
        nightly = listOf(release("0.9.0-nightly.120"))
        assertNull(repository().checkNow("0.9.0-nightly.120+abc1234").getOrThrow())
        assertNull(repository().checkNow("0.9.0-nightly.121+def5678").getOrThrow())
        assertEquals(update("0.9.0-nightly.120"), repository().checkNow("0.9.0-nightly.119+0123456").getOrThrow())
    }

    @Test
    fun nightlyBuildsLookForTheNextNightlyEveryFewHours() = runTest {
        val repository = repository()
        nightly = listOf(release("0.9.0-nightly.120"))
        assertNull(repository.availableUpdate("0.9.0-nightly.120+abc1234"))
        nightly = listOf(release("0.9.0-nightly.121"))
        now += NIGHTLY_CHECK_INTERVAL_MS - 1
        assertNull(repository.availableUpdate("0.9.0-nightly.120+abc1234"))
        assertEquals(1, fetches)
        now += 1
        assertEquals(update("0.9.0-nightly.121"), repository.availableUpdate("0.9.0-nightly.120+abc1234"))
        assertEquals(2, fetches)
    }

    @Test
    fun aSkippedNightlyHidesItUntilTheNextBuild() = runTest {
        val repository = repository()
        nightly = listOf(release("0.9.0-nightly.120"))
        val update = repository.availableUpdate("0.9.0-nightly.110+abc1234")!!
        repository.dismiss(update.latest)
        assertNull(repository.availableUpdate("0.9.0-nightly.110+abc1234"))

        nightly = listOf(release("0.9.0-nightly.121"))
        assertEquals(update("0.9.0-nightly.121"), repository.checkNow("0.9.0-nightly.110+abc1234").getOrThrow())
        now += CHECK_INTERVAL_MS
        assertEquals(update("0.9.0-nightly.121"), repository.availableUpdate("0.9.0-nightly.110+abc1234"))
    }

    @Test
    fun buildsWithoutAVersionNeverAskGithub() = runTest {
        assertNull(repository().availableUpdate("dev"))
        assertEquals(0, fetches)
    }

    @Test
    fun noPublishedReleaseClearsTheStoredOnes() = runTest {
        val repository = repository()
        repository.availableUpdate("0.9.0")
        published = emptyList()
        now += CHECK_INTERVAL_MS
        assertNull(repository.availableUpdate("0.9.0"))
        assertNull(prefs.getStringOrNull(KEY_RELEASES))
    }

    @Test
    fun aDismissedReleaseStaysHiddenUntilANewerOne() = runTest {
        val repository = repository()
        repository.dismiss(repository.availableUpdate("0.9.0")!!.latest)
        assertNull(repository.availableUpdate("0.9.0"))
        assertNull(repository().availableUpdate("0.9.0"))

        published = listOf(release("1.0.1"), release("1.0.0"))
        now += CHECK_INTERVAL_MS
        // The skipped version is still listed: it was never installed.
        assertEquals(update("1.0.1", "1.0.0"), repository.availableUpdate("0.9.0"))
    }

    @Test
    fun theReleaseSavedByTheOlderAppIsUsedOfflineAndReplacedByTheNextCheck() = runTest {
        prefs.putLong(GitHubUpdateRepository.KEY_CHECKED_AT, now)
        prefs.putString(KEY_VERSION, "1.0.0")
        prefs.putString(KEY_URL, "https://github.com/beppe2880/opencode-mobile/releases/tag/v1.0.0")
        failing = true

        val update = repository().availableUpdate("0.9.0")
        assertEquals(AppRelease("1.0.0", "https://github.com/beppe2880/opencode-mobile/releases/tag/v1.0.0"), update?.latest)

        failing = false
        repository().availableUpdate("0.9.0")
        assertNull(prefs.getStringOrNull(KEY_VERSION))
        assertNull(prefs.getStringOrNull(KEY_URL))
    }

    @Test
    fun checkNowAsksGithubWithinTheDayAndKeepsWhatItFound() = runTest {
        val repository = repository()
        repository.availableUpdate("0.9.0")
        published = listOf(release("1.1.0"), release("1.0.0"))
        now += 1

        assertEquals(Result.success(update("1.1.0", "1.0.0")), repository.checkNow("0.9.0"))
        assertEquals(2, fetches)
        // The automatic check now uses the releases found, and waits another day from now.
        assertEquals(update("1.1.0", "1.0.0"), repository().availableUpdate("0.9.0"))
        now += CHECK_INTERVAL_MS - 1
        repository.availableUpdate("0.9.0")
        assertEquals(2, fetches)
    }

    @Test
    fun checkNowOffersADismissedReleaseWithoutForgettingTheDismissal() = runTest {
        val repository = repository()
        repository.dismiss(release("1.0.0"))
        assertNull(repository.availableUpdate("0.9.0"))

        assertEquals(Result.success(update("1.0.0")), repository.checkNow("0.9.0"))
        assertNull(repository.availableUpdate("0.9.0"))
    }

    @Test
    fun checkNowOnTheNewestVersionFindsNothing() = runTest {
        assertEquals(Result.success(null), repository().checkNow("1.0.0"))
        assertEquals(Result.success(null), repository().checkNow("dev"))
        assertEquals(1, fetches)
    }

    @Test
    fun checkNowReportsAFailureAndKeepsTheLastReleases() = runTest {
        val repository = repository()
        repository.availableUpdate("0.9.0")
        failing = true

        val result = repository.checkNow("0.9.0")
        assertTrue(result.isFailure)
        assertEquals(update("1.0.0"), repository.availableUpdate("0.9.0"))
    }

    @Test
    fun theApkOfEachReleaseIsKeptWithIt() = runTest {
        val apk = ReleaseApk("${DOWNLOAD}v1.0.0/OpenCode-Mobile-v1.0.0.apk", 8_544_396, "${DOWNLOAD}v1.0.0/SHA256SUMS")
        published = listOf(release("1.0.0").copy(apk = apk))
        repository().availableUpdate("0.9.0")

        // A new process within the day reads it back with the releases.
        assertEquals(apk, repository().availableUpdate("0.9.0")?.latest?.apk)
        assertEquals(1, fetches)
    }

    @Test
    fun releasesSavedByTheOlderAppAreAskedAgainWithinTheDayForTheirApk() = runTest {
        saveAsTheOlderApp()
        val apk = ReleaseApk("${DOWNLOAD}v1.0.0/OpenCode-Mobile-v1.0.0.apk", 8_544_396, "${DOWNLOAD}v1.0.0/SHA256SUMS")
        published = listOf(release("1.0.0").copy(apk = apk))

        // Checked an hour ago by the older app: asked again at once, so the notice can install.
        assertEquals(apk, repository().availableUpdate("0.9.0")?.latest?.apk)
        assertEquals(1, fetches)
        // Then once a day again.
        assertEquals(apk, repository().availableUpdate("0.9.0")?.latest?.apk)
        assertEquals(1, fetches)
    }

    @Test
    fun releasesSavedByTheOlderAppReadAsWithoutAnApkWhileOffline() = runTest {
        saveAsTheOlderApp()
        failing = true

        val update = repository().availableUpdate("0.9.0")
        assertEquals(AppRelease("1.0.0", PAGE + "v1.0.0", "notes"), update?.latest)
        assertNull(update?.latest?.apk)
        assertEquals(1, fetches)
    }

    @Test
    fun aReleaseWithoutAnApkIsNotAskedAgainWithinTheDay() = runTest {
        repository().availableUpdate("0.9.0")
        assertNull(repository().availableUpdate("0.9.0")?.latest?.apk)
        assertEquals(1, fetches)
    }

    /** What the app saved before it kept each release's APK: checked an hour ago, no format. */
    private fun saveAsTheOlderApp() {
        prefs.putLong(GitHubUpdateRepository.KEY_CHECKED_AT, now - 60L * 60 * 1000)
        prefs.putString(
            KEY_RELEASES,
            """[{"version":"1.0.0","url":"${PAGE}v1.0.0","notes":"notes","publishedAt":null}]""",
        )
    }

    @Test
    fun corruptStoredReleasesCountAsNone() = runTest {
        prefs.putLong(GitHubUpdateRepository.KEY_CHECKED_AT, now)
        prefs.putInt(GitHubUpdateRepository.KEY_FORMAT, GitHubUpdateRepository.FORMAT)
        prefs.putString(KEY_RELEASES, "{not json")
        assertNull(repository().availableUpdate("0.9.0"))
    }

    @Test
    fun aRateLimitedCheckRemembersWhenToAskAgain() = runTest {
        limited = true
        limitedFrom = now + 30L * 60 * 1000
        val repository = repository()

        assertNull(repository.availableUpdate("0.9.0"))
        assertEquals(1, fetches)
        assertEquals(limitedFrom, prefs.getLongOrNull(KEY_RETRY_AT))

        // Before that time it asks nothing, and shows what it knows.
        now += 29L * 60 * 1000
        assertNull(repository.availableUpdate("0.9.0"))
        assertEquals(1, fetches)
    }

    @Test
    fun checkNowBeforeTheTimeGitHubAsksIsAFailureWithoutARequest() = runTest {
        limited = true
        limitedFrom = now + 60_000
        repository().availableUpdate("0.9.0")

        val result = repository().checkNow("0.9.0")
        assertTrue(result.isFailure)
        assertEquals(limitedFrom, (result.exceptionOrNull() as GitHubRateLimitException).retryAtMillis)
        assertEquals(1, fetches)
    }

    @Test
    fun afterTheTimeItAsksAgainAndASuccessForgetsTheLimit() = runTest {
        limited = true
        limitedFrom = now + 60_000
        repository().availableUpdate("0.9.0")

        now += 60_001
        limited = false
        published = listOf(release("1.0.0"))
        assertEquals(update("1.0.0"), repository().availableUpdate("0.9.0"))
        assertEquals(2, fetches)
        assertNull(prefs.getLongOrNull(KEY_RETRY_AT))
    }

    @Test
    fun aLimitWithNoTimeBlocksForAnHour() = runTest {
        limited = true
        repository().availableUpdate("0.9.0")
        assertEquals(now + RATE_LIMIT_FALLBACK_MS, prefs.getLongOrNull(KEY_RETRY_AT))
    }

    @Test
    fun aLimitFurtherThanTwoHoursIsCutToOne() = runTest {
        limited = true
        limitedFrom = now + 5L * 60 * 60 * 1000
        repository().availableUpdate("0.9.0")
        assertEquals(now + RATE_LIMIT_FALLBACK_MS, prefs.getLongOrNull(KEY_RETRY_AT))
    }

    private companion object {
        const val PAGE = "https://github.com/beppe2880/opencode-mobile/releases/tag/"
        const val DOWNLOAD = "https://github.com/beppe2880/opencode-mobile/releases/download/"
    }
}
