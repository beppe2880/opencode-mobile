package io.github.beppe2880.opencodemobile.runtime

import android.content.Context
import android.os.Build
import io.github.beppe2880.opencodemobile.core.domain.RuntimeInstaller
import io.github.beppe2880.opencodemobile.core.domain.UpdateDownloadProgress
import io.github.beppe2880.opencodemobile.core.network.GitHubReleases
import io.github.beppe2880.opencodemobile.update.AndroidUpdateInstaller
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.io.IOException

/** Downloads and installs the companion app of This device the way the app updates itself. */
class AndroidRuntimeInstaller(context: Context, private val releases: GitHubReleases) : RuntimeInstaller {

    private val installer = AndroidUpdateInstaller(context, directoryName = "runtime")

    override fun canInstall(): Boolean = installer.canInstall()

    override fun openInstallSettings() = installer.openInstallSettings()

    override fun download(): Flow<UpdateDownloadProgress> = flow {
        val release = releases.runtime(Build.SUPPORTED_ABIS.toList()) ?: throw IOException("No companion for this phone")
        emitAll(installer.download(release))
    }

    override fun install() {
        installer.downloaded()?.let { installer.install(it.version) }
    }

    override fun deleteDownloaded() = installer.deleteDownloaded()
}
