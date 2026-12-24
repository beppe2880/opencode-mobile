package io.github.beppe2880.opencodemobile.runtime

import android.content.res.AssetManager
import java.io.IOException
import java.io.InputStream

/** The Debian root file system this APK carries for the CPU [abi], `assets/debian-rootfs/`. */
class DebianArchive(private val assets: AssetManager, val abi: String?) {

    /** The checksum of the archive, or null when this APK has none for this CPU. */
    fun sha256(): String? = abi?.let { runCatching { open("rootfs-$it.sha256").use(::readSmall) }.getOrNull() }?.let(::parseSha256)

    fun open(): InputStream = open("rootfs-$abi.bin")

    /** The archive's size, or -1 when the asset is compressed and its size unknown. */
    fun length(): Long = runCatching { assets.openFd("$DIRECTORY/rootfs-$abi.bin").use { it.length } }.getOrDefault(-1L)

    private fun open(name: String): InputStream = assets.open("$DIRECTORY/$name")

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

    companion object {
        private const val DIRECTORY = "debian-rootfs"
        private const val MAX_CHECKSUM_FILE = 256
        private val SHA256 = Regex("[0-9a-f]{64}")

        /** A lowercase hex SHA-256, as start.sh accepts it; anything else gives null. */
        fun parseSha256(text: String?): String? = text?.trim()?.takeIf { SHA256.matches(it) }

        /** The payload ABI for `os.arch`, as start.sh maps `uname -m`. */
        fun abiOf(arch: String?): String? = when (arch) {
            "aarch64" -> "arm64-v8a"
            "x86_64" -> "x86_64"
            else -> null
        }
    }
}
