package io.github.beppe2880.opencodemobile.runtime

import android.content.Context
import android.content.pm.PackageManager
import java.io.IOException
import java.io.InputStream

/** Whether the Debian add-on can supply this device's root file system. */
sealed interface DebianAddon {
    data object NotInstalled : DebianAddon

    /** Installed, but signed with another key: its files are never read. */
    data object Untrusted : DebianAddon

    /** Installed without a root file system for this device's CPU. */
    data object OtherAbi : DebianAddon

    /** [sha256] is the checksum the add-on declares for its archive. */
    data class Available(val sha256: String) : DebianAddon

    companion object {
        /** [checksum] is the add-on's `rootfs-<abi>.sha256`, or null when it has none for [abi]. */
        fun decide(installed: Boolean, sameKey: Boolean, abi: String?, checksum: String?): DebianAddon = when {
            !installed -> NotInstalled
            !sameKey -> Untrusted
            abi == null -> OtherAbi
            else -> parseSha256(checksum)?.let(::Available) ?: OtherAbi
        }

        /** A lowercase hex SHA-256, as start.sh accepts it; anything else gives null. */
        fun parseSha256(text: String?): String? = text?.trim()?.takeIf { SHA256.matches(it) }

        /** The payload ABI for `os.arch`, as start.sh maps `uname -m`. */
        fun abiOf(arch: String?): String? = when (arch) {
            "aarch64" -> "arm64-v8a"
            "x86_64" -> "x86_64"
            else -> null
        }

        private val SHA256 = Regex("[0-9a-f]{64}")
    }
}

/**
 * Reads the add-on [addonPackage] from its `assets/runtime/`, only once it is signed with this app's
 * key: the companion then trusts its root file system as its own.
 */
class InstalledDebianAddon(private val context: Context, private val addonPackage: String, val abi: String?) {

    // The flag-object overloads need API 33; plain flags work on every supported version.
    @Suppress("DEPRECATION")
    fun check(): DebianAddon {
        val packages = context.packageManager
        val installed = try {
            packages.getApplicationInfo(addonPackage, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
        val sameKey = installed && packages.checkSignatures(context.packageName, addonPackage) == PackageManager.SIGNATURE_MATCH
        val checksum = if (sameKey && abi != null) runCatching { open("rootfs-$abi.sha256").use { readSmall(it) } }.getOrNull() else null
        return DebianAddon.decide(installed, sameKey, abi, checksum)
    }

    fun openArchive(): InputStream = open("rootfs-$abi.bin")

    /** The archive's size, or -1 when the asset is compressed and its size unknown. */
    fun archiveLength(): Long = runCatching { assets().openFd("$DIRECTORY/rootfs-$abi.bin").use { it.length } }.getOrDefault(-1L)

    private fun open(name: String): InputStream = assets().open("$DIRECTORY/$name")

    private fun assets() = context.createPackageContext(addonPackage, 0).assets

    private fun readSmall(input: InputStream): String {
        val buffer = ByteArray(MAX_CHECKSUM_FILE)
        var size = 0
        while (size < buffer.size) {
            val read = input.read(buffer, size, buffer.size - size)
            if (read < 0) return String(buffer, 0, size, Charsets.US_ASCII)
            size += read
        }
        throw IOException("Checksum file too large")
    }

    private companion object {
        const val DIRECTORY = "runtime"
        const val MAX_CHECKSUM_FILE = 256
    }
}
