package io.github.beppe2880.opencodemobile.runtime

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Copies [prefix] (`assets/runtime/`, or `assets/runtime-debian/` for the Debian engine's
 * script) from the APK into [root]`/current` when its content differs from the
 * last copy: the stamp is a digest of the entries' names, sizes and CRCs, so a reinstall with the
 * same version but another payload is extracted again. Entries are validated so none can leave
 * the target directory; the copy is staged and swapped in only when complete.
 */
class PayloadExtractor(private val apk: File, private val root: File, private val prefix: String = PREFIX) {

    fun isBundled(): Boolean = runCatching { ZipFile(apk).use { it.getEntry(prefix + START_SCRIPT) != null } }.getOrDefault(false)

    @Synchronized
    fun extract(): File = ZipFile(apk).use { zip ->
        val current = root.resolve("current")
        val stampFile = root.resolve("stamp")
        val entries = zip.entries().asSequence().filter { it.name.startsWith(prefix) }.sortedBy { it.name }.toList()
        val stamp = fingerprint(entries)
        if (current.resolve(START_SCRIPT).isFile && stampFile.isFile && stampFile.readText() == stamp) return current

        root.mkdirs()
        val staging = root.resolve("staging")
        staging.deleteRecursively()
        staging.mkdirs()
        val base = staging.canonicalPath + File.separator
        for (entry in entries) {
            val relative = entry.name.removePrefix(prefix)
            if (relative.isEmpty()) continue
            val target = staging.resolve(safeRelativePath(relative))
            if (!target.canonicalPath.startsWith(base)) throw SecurityException("Payload entry outside the runtime directory")
            if (entry.isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                zip.getInputStream(entry).use { input -> target.outputStream().use { input.copyTo(it) } }
            }
        }
        if (!staging.resolve(START_SCRIPT).isFile) throw IOException("Payload has no $START_SCRIPT")

        stampFile.delete()
        current.deleteRecursively()
        if (!staging.renameTo(current)) throw IOException("Cannot install the runtime payload")
        stampFile.writeText(stamp)
        return current
    }

    companion object {
        const val PREFIX = "assets/runtime/"
        const val DEBIAN_PREFIX = "assets/runtime-debian/"

        private fun fingerprint(entries: List<ZipEntry>): String {
            val digest = MessageDigest.getInstance("SHA-256")
            entries.forEach { digest.update("${it.name}\u0000${it.size}\u0000${it.crc}\n".toByteArray()) }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        /** Rejects absolute paths, backslashes and `.`/`..` segments. */
        fun safeRelativePath(path: String): String {
            val segments = path.trimEnd('/').split('/')
            if (path.startsWith('/') || '\\' in path || '\u0000' in path || segments.any { it.isEmpty() || it == "." || it == ".." }) {
                throw SecurityException("Unsafe payload entry")
            }
            return segments.joinToString(File.separator)
        }
    }
}
