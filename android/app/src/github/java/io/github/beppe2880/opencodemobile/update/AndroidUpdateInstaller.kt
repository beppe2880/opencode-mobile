package io.github.beppe2880.opencodemobile.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.DownloadedUpdate
import io.github.beppe2880.opencodemobile.core.domain.UpdateDownloadProgress
import io.github.beppe2880.opencodemobile.core.domain.UpdateInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads a release's APK into the app's cache and hands it to the system installer. Only the
 * assets of this repository's GitHub releases are used, over HTTPS, and the APK is kept only when
 * it matches the release's SHA256SUMS. Each [directoryName] of the cache keeps one APK: the update
 * of this app, or the companion app ([AndroidRuntimeInstaller]).
 */
class AndroidUpdateInstaller(
    private val context: Context,
    private val directoryName: String = UPDATES_DIRECTORY,
) : UpdateInstaller {

    override val supported: Boolean = true

    override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    override fun openInstallSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun download(release: AppRelease): Flow<UpdateDownloadProgress> = flow {
        val apk = release.apk ?: throw IOException("The release has no APK")
        val checksumsUrl = apk.checksumsUrl ?: throw IOException("The release has no checksums")
        if (!apk.url.startsWith(DOWNLOAD_BASE) || !checksumsUrl.startsWith(DOWNLOAD_BASE)) {
            throw IOException("Not an asset of this repository's releases")
        }
        val name = apk.url.substringAfterLast('/')
        val expected = checksumOf(checksums(checksumsUrl), name) ?: throw IOException("No checksum for $name")
        val directory = File(context.cacheDir, directoryName).apply { mkdirs() }
        val part = File(directory, "$name.part")
        val kept = File(directory, updateApkName(release.version))
        // Downloaded before and not installed yet.
        if (kept.exists() && sha256(kept).equals(expected, ignoreCase = true)) {
            emit(UpdateDownloadProgress.Done)
            return@flow
        }
        try {
            val connection = open(apk.url)
            val total = apk.size.takeIf { it > 0 } ?: connection.contentLengthLong.coerceAtLeast(0)
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var reported = 0L
            var lastEmit = 0L
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        // At most one report every EMIT_INTERVAL_MS: the UI needs no more.
                        val time = System.nanoTime() / 1_000_000
                        if (time - lastEmit >= EMIT_INTERVAL_MS) {
                            lastEmit = time
                            reported = downloaded
                            emit(UpdateDownloadProgress.Progress(downloaded, total))
                        }
                    }
                }
            }
            connection.disconnect()
            if (reported != downloaded) emit(UpdateDownloadProgress.Progress(downloaded, total))
            if (!digest.digest().toHex().equals(expected, ignoreCase = true)) {
                throw IOException("The APK does not match its checksum")
            }
            if (!part.renameTo(kept)) throw IOException("Could not keep the downloaded APK")
            // Only the APK of this release is kept: the one before is not installed any more.
            directory.listFiles()?.forEach { if (it.name != kept.name) it.delete() }
            emit(UpdateDownloadProgress.Done)
        } catch (e: Throwable) {
            // A failed or cancelled download leaves nothing behind.
            part.delete()
            throw e
        }
    }.flowOn(Dispatchers.IO)

    override fun install(version: String) {
        val file = File(File(context.cacheDir, directoryName), updateApkName(version))
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    override fun downloaded(): DownloadedUpdate? {
        val directory = File(context.cacheDir, directoryName)
        val file = directory.listFiles()
            ?.firstOrNull { versionOfUpdateApk(it.name) != null }
            ?: return null
        val version = versionOfUpdateApk(file.name) ?: return null
        return DownloadedUpdate(version, file.length())
    }

    override fun deleteDownloaded() {
        File(context.cacheDir, directoryName).listFiles()?.forEach { it.delete() }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex()
    }

    private fun checksums(url: String): String {
        val connection = open(url)
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /** The connection of [url], following GitHub's redirect to its download host; HTTPS only. */
    private fun open(url: String): HttpURLConnection {
        var current = url
        repeat(MAX_REDIRECTS + 1) {
            if (!current.startsWith("https://")) throw IOException("Only HTTPS downloads")
            val connection = URL(current).openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                current = location ?: throw IOException("A redirect without a target")
                return@repeat
            }
            if (code !in 200..299) {
                connection.disconnect()
                throw IOException("The server answered $code")
            }
            return connection
        }
        throw IOException("Too many redirects")
    }
}

/** The provider of the downloaded APK for the system installer (authority `...updates`). */
class UpdateFileProvider : FileProvider()

/** The SHA-256 listed for [name] in a SHA256SUMS file: `<hex>  <name>` or `<hex> *<name>`. */
internal fun checksumOf(sums: String, name: String): String? = sums.lineSequence()
    .mapNotNull { SumLine.matchEntire(it.trim()) }
    .firstOrNull { it.groupValues[2] == name }
    ?.groupValues
    ?.get(1)

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/** The name the APK of [version] is kept as, inside the update directory. */
internal fun updateApkName(version: String): String = "$UPDATE_PREFIX$version.apk"

/** The version of the kept APK named [name], or null when [name] is not one of them. */
internal fun versionOfUpdateApk(name: String): String? = name
    .takeIf { it.startsWith(UPDATE_PREFIX) && it.endsWith(".apk") }
    ?.removePrefix(UPDATE_PREFIX)
    ?.removeSuffix(".apk")
    ?.takeIf { it.isNotEmpty() }

/** Where the APK of the release being downloaded is kept, inside the app's cache. */
private const val UPDATES_DIRECTORY = "updates"
private const val UPDATE_PREFIX = "update-"
private const val DOWNLOAD_BASE = "https://github.com/beppe2880/opencode-mobile/releases/download/"
private const val APK_MIME = "application/vnd.android.package-archive"
private const val USER_AGENT = "opencode-mobile"
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 30_000
private const val MAX_REDIRECTS = 5
private const val EMIT_INTERVAL_MS = 100L
private const val BUFFER_SIZE = 64 * 1024
private val SumLine = Regex("""^([0-9a-fA-F]{64})\s+\*?(.+)$""")
