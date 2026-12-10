package io.github.beppe2880.opencodemobile

import io.github.beppe2880.opencodemobile.core.domain.NoUpdateInstaller
import io.github.beppe2880.opencodemobile.core.domain.UpdateInstaller
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import org.koin.dsl.module

/**
 * The `play` build, the App Bundle published on Google Play. Play allows an app to update only
 * through Play, so this build has no installer, no install permission and no code that downloads
 * APKs: the update notice opens the Play listing instead.
 */
internal val distributionUpdateTarget: UpdateTarget = UpdateTarget(releaseHasDownload = false, storeUrl = PLAY_LISTING)

internal val distributionModule = module {
    single<UpdateInstaller> { NoUpdateInstaller }
}

/** The app's Google Play listing (the release application id, without the debug suffix). */
private const val PLAY_LISTING = "https://play.google.com/store/apps/details?id=io.github.beppe2880.opencodemobile"
