package io.github.beppe2880.opencodemobile

import android.content.Context
import io.github.beppe2880.opencodemobile.core.domain.NoUpdateInstaller
import io.github.beppe2880.opencodemobile.core.domain.UpdateInstaller
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.dsl.module
import java.io.File

/**
 * The `play` build, the App Bundle published on Google Play. Play allows an app to update only
 * through Play, so this build has no installer, no install permission and no code that downloads
 * APKs. Play updates it on its own, and gets a release later than GitHub (after review or a staged
 * rollout), so the app announces no release: Settings → Updates says Play takes care of it.
 */
internal val distributionUpdateTarget: UpdateTarget =
    UpdateTarget(releaseHasDownload = false, storeUrl = PLAY_LISTING, updatedByStore = true)

/** This device needs OpenCode Runtime, published only with the GitHub releases. */
internal const val DISTRIBUTION_HAS_THIS_DEVICE = false

internal val distributionModule = module {
    single<UpdateInstaller> { NoUpdateInstaller }
}

/**
 * Deletes the APKs a `github` build downloaded before this one replaced it (same application id,
 * same signing key), which nothing else here would ever remove.
 */
@Suppress("UNUSED_PARAMETER")
internal fun Context.startDistribution(koin: Koin, scope: CoroutineScope) {
    scope.launch(Dispatchers.IO) { File(cacheDir, UPDATES_DIRECTORY).deleteRecursively() }
}

/** The app's Google Play listing (the release application id, without the debug suffix). */
private const val PLAY_LISTING = "https://play.google.com/store/apps/details?id=io.github.beppe2880.opencodemobile"

/** Where the `github` build's `AndroidUpdateInstaller` keeps downloaded APKs, under the cache. */
private const val UPDATES_DIRECTORY = "updates"
