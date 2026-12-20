package io.github.beppe2880.opencodemobile.core.data.update

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.AppUpdate
import io.github.beppe2880.opencodemobile.core.domain.AppVersion
import io.github.beppe2880.opencodemobile.core.domain.GitHubRateLimitException
import io.github.beppe2880.opencodemobile.core.domain.ReleaseApk
import io.github.beppe2880.opencodemobile.core.domain.UpdateChannel
import io.github.beppe2880.opencodemobile.core.domain.UpdateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/**
 * Checks [fetchReleases] (the GitHub API, one request for the recent releases) at most once
 * every [CHECK_INTERVAL_MS] and keeps the releases found in [prefs], with the version dismissed
 * by the user. A check that fails is not counted, so an offline launch is retried at the next one.
 * [checkNow] asks at once and counts as the day's check when it succeeds. While GitHub's rate
 * limit lasts, neither asks it again. Releases saved by an older version of the app lack what
 * this one needs (the APK of each release), so they are asked again without waiting for the day.
 *
 * [fetchReleases] gets the channel of the installed build: nightly builds look only at the
 * nightly pre-release, stable builds only at releases. The two are separate apps with separate
 * [prefs], so what one keeps never reaches the other.
 */
internal class GitHubUpdateRepository(
    private val fetchReleases: suspend (UpdateChannel) -> List<AppRelease>,
    private val prefs: Settings,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : UpdateRepository {

    private val mutex = Mutex()

    override suspend fun availableUpdate(installedVersion: String): AppUpdate? = mutex.withLock {
        // Builds without a release version (local or CI builds) never look for updates.
        if (AppVersion.parse(installedVersion) == null) return null
        val channel = UpdateChannel.of(installedVersion)
        val known = if (checkDue(channel) && !rateLimited()) check(channel) else stored()
        val newer = newer(known, installedVersion)
        val latest = newer.firstOrNull()?.takeUnless(::isDismissed) ?: return null
        AppUpdate(latest, newer)
    }

    override suspend fun checkNow(installedVersion: String): Result<AppUpdate?> = mutex.withLock {
        if (AppVersion.parse(installedVersion) == null) return Result.success(null)
        // Asked again before GitHub accepts requests: its rate limit still stands.
        if (rateLimited()) return Result.failure(GitHubRateLimitException(prefs.getLongOrNull(KEY_RETRY_AT)))
        val releases = try {
            fetchReleases(UpdateChannel.of(installedVersion))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            rememberRateLimit(e)
            return Result.failure(e)
        }
        save(releases)
        // A skipped version is offered again: the user asked.
        val newer = newer(releases, installedVersion)
        Result.success(newer.firstOrNull()?.let { AppUpdate(it, newer) })
    }

    override suspend fun dismiss(release: AppRelease) = mutex.withLock {
        prefs.putString(KEY_DISMISSED, release.version)
    }

    private fun newer(releases: List<AppRelease>, installedVersion: String): List<AppRelease> = releases
        .filter { AppVersion.isUpdate(it.version, installedVersion) }
        .sortedByDescending { AppVersion.parse(it.version) }

    private fun checkDue(channel: UpdateChannel): Boolean {
        val last = prefs.getLongOrNull(KEY_CHECKED_AT) ?: return true
        // Saved by an older version of the app: without the APKs, the notice would only offer the page.
        if (prefs.getInt(KEY_FORMAT, 0) < FORMAT) return true
        val elapsed = now() - last
        // A clock moved back counts as due rather than postponing checks indefinitely.
        return elapsed !in 0 until intervalOf(channel)
    }

    /**
     * A new nightly is published every night: checked every [NIGHTLY_CHECK_INTERVAL_MS] so it is
     * offered the morning after, whenever the app was opened the day before.
     */
    private fun intervalOf(channel: UpdateChannel): Long = when (channel) {
        UpdateChannel.Stable -> CHECK_INTERVAL_MS
        UpdateChannel.Nightly -> NIGHTLY_CHECK_INTERVAL_MS
    }

    /** GitHub refused the last request and asked not to be asked again before [KEY_RETRY_AT]. */
    private fun rateLimited(): Boolean = now() < retryAt()

    /** When GitHub accepts requests again, in epoch milliseconds; 0 when it did not say. */
    private fun retryAt(): Long = prefs.getLongOrNull(KEY_RETRY_AT) ?: 0

    /**
     * Keeps when GitHub accepts requests again after a rate limit. A time further than
     * [RATE_LIMIT_CAP_MS] ahead (a bad header or a clock moved back) is cut to
     * [RATE_LIMIT_FALLBACK_MS] from now.
     */
    private fun rememberRateLimit(e: Exception) {
        if (e !is GitHubRateLimitException) return
        val asked = e.retryAtMillis
        val retryAt = if (asked == null || asked - now() > RATE_LIMIT_CAP_MS) now() + RATE_LIMIT_FALLBACK_MS else asked
        prefs.putLong(KEY_RETRY_AT, retryAt)
    }

    private suspend fun check(channel: UpdateChannel): List<AppRelease> {
        val releases = try {
            fetchReleases(channel)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            rememberRateLimit(e)
            return stored()
        }
        save(releases)
        return releases
    }

    /** Keeps [releases] as found now by a check. */
    private fun save(releases: List<AppRelease>) {
        prefs.putLong(KEY_CHECKED_AT, now())
        prefs.putInt(KEY_FORMAT, FORMAT)
        prefs.remove(KEY_RETRY_AT)
        prefs.remove(KEY_VERSION)
        prefs.remove(KEY_URL)
        if (releases.isEmpty()) {
            prefs.remove(KEY_RELEASES)
        } else {
            val stored = releases.map {
                StoredRelease(it.version, it.url, it.notes, it.publishedAt, it.apk?.let { apk -> StoredApk(apk.url, apk.size, apk.checksumsUrl) })
            }
            prefs.putString(KEY_RELEASES, StoreJson.encodeToString(StoredReleases, stored))
        }
    }

    private fun stored(): List<AppRelease> {
        val json = prefs.getStringOrNull(KEY_RELEASES)
        if (json == null) {
            // Saved by versions that only kept the latest release, without its notes.
            val version = prefs.getStringOrNull(KEY_VERSION) ?: return emptyList()
            val url = prefs.getStringOrNull(KEY_URL) ?: return emptyList()
            return listOf(AppRelease(version, url))
        }
        return try {
            StoreJson.decodeFromString(StoredReleases, json).map { stored ->
                AppRelease(
                    stored.version,
                    stored.url,
                    stored.notes,
                    stored.publishedAt,
                    stored.apk?.let { ReleaseApk(it.url, it.size, it.checksumsUrl) },
                )
            }
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    private fun isDismissed(release: AppRelease): Boolean {
        val dismissed = prefs.getStringOrNull(KEY_DISMISSED) ?: return false
        val dismissedVersion = AppVersion.parse(dismissed) ?: return false
        return AppVersion.parse(release.version)?.let { it <= dismissedVersion } ?: false
    }

    @Serializable
    private class StoredRelease(
        val version: String,
        val url: String,
        val notes: String = "",
        val publishedAt: Long? = null,
        val apk: StoredApk? = null,
    )

    /** The release's APK; absent from what older versions saved, which read as no APK. */
    @Serializable
    private class StoredApk(val url: String, val size: Long, val checksumsUrl: String? = null)

    internal companion object {
        const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
        const val NIGHTLY_CHECK_INTERVAL_MS = 3L * 60 * 60 * 1000
        const val KEY_CHECKED_AT = "update_checked_at"
        const val KEY_RELEASES = "update_releases"
        const val KEY_VERSION = "update_latest_version"
        const val KEY_URL = "update_latest_url"
        const val KEY_DISMISSED = "update_dismissed_version"
        const val KEY_RETRY_AT = "update_retry_at"
        const val KEY_FORMAT = "update_releases_format"

        /** What [save] keeps of each release: 1 added the APK. Older saves have no [KEY_FORMAT]. */
        const val FORMAT = 1

        /** How long a rate limit blocks checks when GitHub does not say when it is over. */
        const val RATE_LIMIT_FALLBACK_MS = 60L * 60 * 1000

        /** A rate limit further ahead than this is not believed. */
        const val RATE_LIMIT_CAP_MS = 2L * 60 * 60 * 1000
        private val StoreJson = Json { ignoreUnknownKeys = true }
        private val StoredReleases = ListSerializer(StoredRelease.serializer())
    }
}
