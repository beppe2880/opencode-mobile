package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * A published release of the app: its version (tag), the page to download it from and its
 * release notes as published (Markdown, read with [ReleaseNotes.parse]). [publishedAt] is when
 * it was published, in epoch milliseconds; null when unknown (releases saved by older versions).
 * [apk] is the build the release ships, when it has one and the app can install it itself.
 */
data class AppRelease(
    val version: String,
    val url: String,
    val notes: String = "",
    val publishedAt: Long? = null,
    val apk: ReleaseApk? = null,
)

/**
 * The APK attached to a release: where to download it, its size in bytes and, when the release
 * publishes one, the checksums file to check it against.
 */
data class ReleaseApk(val url: String, val size: Long, val checksumsUrl: String? = null)

/**
 * The APK of a newer release that was downloaded and checked, kept on disk until it is installed
 * or the version is skipped.
 */
data class DownloadedUpdate(val version: String, val size: Long)

/** A newer release of the app than the installed one. */
data class AppUpdate(
    /** The newest release: the one to install and to skip. */
    val latest: AppRelease,
    /** Every known release newer than the installed version, newest first; starts with [latest]. */
    val releases: List<AppRelease> = listOf(latest),
)

/** New releases of the app, published on GitHub. */
interface UpdateRepository {
    /**
     * The releases newer than [installedVersion] when the newest was not dismissed, else null.
     * Asks GitHub at most once a day; in between, and when it cannot be reached, the releases
     * found by the last check are used.
     */
    suspend fun availableUpdate(installedVersion: String): AppUpdate?

    /**
     * Asks GitHub now, for "Check for updates": ignores the once-a-day limit and a dismissed
     * version, and keeps the releases found for the next [availableUpdate]. Null when the
     * installed version is the newest (or is not a release version); a failure when GitHub
     * cannot be reached.
     */
    suspend fun checkNow(installedVersion: String): Result<AppUpdate?>

    /** Hides [release] and older ones; a newer release is shown again. */
    suspend fun dismiss(release: AppRelease)
}

/**
 * GitHub refused the request because this network used up its unauthenticated hourly requests.
 * [retryAtMillis] is when GitHub accepts them again, in epoch milliseconds; null when GitHub did
 * not say.
 */
class GitHubRateLimitException(val retryAtMillis: Long?) : Exception("GitHub rate limit")

/** How the app announces a newer release when it opens. */
enum class UpdateNoticeStyle {
    /** A sheet with what changed, once per app start, then the banner as a reminder. */
    Window,

    /** A notice above the sessions in the list. */
    Banner,

    /** Never looks for new releases on its own; "Check for updates" still does. */
    Off,
}

/** Where an installed build of the app gets its updates from. */
enum class UpdateChannel {
    /** Releases: tagged on GitHub (and published on Google Play). */
    Stable,

    /** The rolling `nightly` pre-release on GitHub, rebuilt from `main` once a day when it changed. */
    Nightly,

    ;

    companion object {
        /** The channel of the build named [installedVersion]: nightly builds say so in their version. */
        fun of(installedVersion: String): UpdateChannel =
            if (AppVersion.parse(installedVersion)?.nightlyBuild != null) Nightly else Stable
    }
}

/**
 * A version such as `0.9.0`, `v1.2`, `0.9.0-kmp` or `1.0.0+build.5`. Only the numeric parts are
 * compared: a suffix marks a pre-release (`-`) or build metadata (`+`), so a local or debug build
 * like `0.9.0-kmp` is not told that `0.9.0` is newer.
 *
 * Nightly builds are named `<last release>-nightly.<build>+<commit>` (`0.26.0-nightly.812+ab12cd3`):
 * [nightlyBuild] is the number of commits on `main`, which only grows, and orders nightlies of the
 * same release.
 */
class AppVersion private constructor(
    private val numbers: List<Int>,
    /** The version has a `-` suffix (`1.0.0-beta`): never offered as an update to stable builds. */
    val isPreRelease: Boolean,
    /** The build number of a nightly build (`-nightly.<build>`); null for every other version. */
    val nightlyBuild: Int?,
) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        for (i in 0 until maxOf(numbers.size, other.numbers.size)) {
            val diff = numbers.getOrElse(i) { 0 }.compareTo(other.numbers.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        // Two nightlies of the same release: the later build is newer.
        if (nightlyBuild != null && other.nightlyBuild != null) return nightlyBuild.compareTo(other.nightlyBuild)
        return 0
    }

    override fun equals(other: Any?): Boolean = other is AppVersion && compareTo(other) == 0
    override fun hashCode(): Int = numbers.dropLastWhile { it == 0 }.hashCode()

    companion object {
        private val Pattern = Regex("""^[vV]?(\d{1,9}(?:\.\d{1,9}){0,3})(-[0-9A-Za-z.-]+)?(\+[0-9A-Za-z.-]+)?$""")
        private val Nightly = Regex("""^-nightly\.(\d{1,9})$""")

        /** Null when [text] is not a version. */
        fun parse(text: String): AppVersion? {
            val match = Pattern.matchEntire(text.trim()) ?: return null
            val numbers = match.groupValues[1].split('.').map { it.toInt() }
            val suffix = match.groupValues[2]
            val nightly = Nightly.matchEntire(suffix)?.groupValues?.get(1)?.toInt()
            return AppVersion(numbers, isPreRelease = suffix.isNotEmpty(), nightlyBuild = nightly)
        }

        /**
         * [release] is an update for the build named [installed]: a stable version newer than a
         * stable (or local) build, or a later nightly build than a nightly one. Nightly and stable
         * builds are separate apps, so neither is offered the other. False when either is not a
         * version: unknown builds are not asked to update.
         */
        fun isUpdate(release: String, installed: String): Boolean {
            val candidate = parse(release) ?: return false
            val current = parse(installed) ?: return false
            if (current.nightlyBuild != null) return candidate.nightlyBuild != null && candidate > current
            return !candidate.isPreRelease && candidate > current
        }
    }
}

/** How the download of a release's APK inside the app is going. */
sealed interface UpdateDownloadProgress {
    /** [downloaded] of [total] bytes so far. */
    data class Progress(val downloaded: Long, val total: Long) : UpdateDownloadProgress

    /** The APK is complete and checked against the release's checksums. */
    data object Done : UpdateDownloadProgress
}

/**
 * Downloads an update's APK inside the app and hands it to the system installer (Android).
 * On iOS the update is installed from the store, so [NoUpdateInstaller] answers instead.
 */
interface UpdateInstaller {
    /** This platform downloads and installs updates inside the app. */
    val supported: Boolean

    /** The system lets this app install apps; false until the user allows it in the settings. */
    fun canInstall(): Boolean

    /** Opens the system setting where the user allows this app to install apps. */
    fun openInstallSettings()

    /**
     * Downloads [release]'s APK: [UpdateDownloadProgress.Progress] as the bytes arrive, at most
     * about every 100 ms, then [UpdateDownloadProgress.Done]. Throws IOException
     * when the download or its checks fail. A cancelled collector deletes the partial file.
     */
    fun download(release: AppRelease): Flow<UpdateDownloadProgress>

    /** Opens the system installer for the APK of [version] that [download] kept. */
    fun install(version: String)

    /** The APK [download] kept and checked, or null when there is none (or its name is not a version). */
    fun downloaded(): DownloadedUpdate?

    /** Deletes every APK [download] kept. */
    fun deleteDownloaded()
}

/** [UpdateInstaller] of the platforms that install updates from their store (iOS) and of tests. */
object NoUpdateInstaller : UpdateInstaller {
    override val supported: Boolean = false

    override fun canInstall(): Boolean = false

    override fun openInstallSettings() = Unit

    override fun download(release: AppRelease): Flow<UpdateDownloadProgress> = emptyFlow()

    override fun install(version: String) = Unit

    override fun downloaded(): DownloadedUpdate? = null

    override fun deleteDownloaded() = Unit
}
