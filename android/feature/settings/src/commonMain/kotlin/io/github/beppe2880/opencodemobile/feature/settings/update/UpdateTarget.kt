package io.github.beppe2880.opencodemobile.feature.settings.update

import io.github.beppe2880.opencodemobile.core.domain.AppRelease

/**
 * Where each app installs its updates from, chosen by the app module through
 * [io.github.beppe2880.opencodemobile.feature.settings.AppInfo].
 */
data class UpdateTarget(
    /** The GitHub release holds the installable build (the Android APK). */
    val releaseHasDownload: Boolean,
    /** Store page of the app; when set, the notice opens it instead of the GitHub release. */
    val storeUrl: String? = null,
    /** The app downloads the release's APK itself and hands it to the system installer. */
    val downloadsInApp: Boolean = false,
    /**
     * The store updates the app on its own (Google Play), and its releases reach it later than
     * GitHub's: the app never announces a GitHub release, so it never offers an update the store
     * does not have yet.
     */
    val updatedByStore: Boolean = false,
) {
    /** What the notice offers for [release]. */
    fun actionFor(release: AppRelease): UpdateAction = when {
        storeUrl != null -> UpdateAction(UpdateActionKind.Store, storeUrl)
        downloadsInApp && release.apk != null -> UpdateAction(UpdateActionKind.DownloadAndInstall, release.url)
        releaseHasDownload -> UpdateAction(UpdateActionKind.Download, release.url)
        else -> UpdateAction(UpdateActionKind.ReleaseNotes, release.url)
    }

    companion object {
        /** The APK is attached to the GitHub release, and the app downloads and installs it. */
        val Android = UpdateTarget(releaseHasDownload = true, downloadsInApp = true)

        /** Built with Xcode: the release only has notes. Set [storeUrl] once it is on the App Store. */
        val Ios = UpdateTarget(releaseHasDownload = false, storeUrl = null)
    }
}

enum class UpdateActionKind {
    /** The GitHub release page, to download the build ("View"). */
    Download,

    /** Download the release's APK inside the app and open the system installer ("Download and install"). */
    DownloadAndInstall,

    /** The GitHub release page, to read what changed ("Release notes"). */
    ReleaseNotes,

    /** The store page that installs the update ("Update"). */
    Store,
}

data class UpdateAction(val kind: UpdateActionKind, val url: String)
