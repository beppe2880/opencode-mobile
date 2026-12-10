package io.github.beppe2880.opencodemobile

import io.github.beppe2880.opencodemobile.core.domain.UpdateInstaller
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import io.github.beppe2880.opencodemobile.update.AndroidUpdateInstaller
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * The `github` build, the APK attached to GitHub releases: the update notice downloads the
 * release's APK and hands it to the system installer.
 */
internal val distributionUpdateTarget: UpdateTarget = UpdateTarget.Android

internal val distributionModule = module {
    single<UpdateInstaller> { AndroidUpdateInstaller(androidContext()) }
}
