package io.github.beppe2880.opencodemobile.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest

/**
 * The Debian engine's runtime directory [dir], the `RUNTIME_ASSETS` of its start.sh. The archive
 * copied from the APK, `rootfs-<abi>.bin`, and its `rootfs-<abi>.sha256` are what start.sh
 * verifies and extracts into `rootfs/`, stamped last with that checksum. Once the stamp matches,
 * the archive is deleted; a new checksum after an app update copies and extracts again.
 */
class DebianFiles(val dir: File, private val abi: String) {
    private val archive get() = dir.resolve("rootfs-$abi.bin")
    private val partial get() = dir.resolve("rootfs-$abi.bin.part")
    private val checksum get() = dir.resolve("rootfs-$abi.sha256")
    private val stamp get() = dir.resolve("rootfs/.payload-sha256")

    /** start.sh finished extracting the archive with [sha256]. */
    fun extracted(sha256: String): Boolean = runCatching { stamp.readText().trim() == sha256 }.getOrDefault(false)

    /** A verified copy of the archive with [sha256] waits for start.sh. */
    fun staged(sha256: String): Boolean = archive.isFile && runCatching { checksum.readText().trim() == sha256 }.getOrDefault(false)

    /**
     * Streams the archive from [input] next to start.sh, verifying [sha256] on the way; nothing is
     * kept when it does not match. [progress] receives the bytes copied so far.
     */
    fun stage(sha256: String, input: InputStream, progress: (Long) -> Unit = {}) {
        dir.mkdirs()
        partial.delete()
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            input.use { source ->
                partial.outputStream().use { target ->
                    val buffer = ByteArray(COPY_BUFFER)
                    var copied = 0L
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                        target.write(buffer, 0, read)
                        copied += read
                        progress(copied)
                    }
                }
            }
            if (hex(digest.digest()) != sha256) throw ChecksumMismatchException()
            writeChecksum(sha256)
            if (!partial.renameTo(archive)) throw IOException("Cannot stage the Debian root file system")
        } finally {
            partial.delete()
        }
    }

    /** Records [sha256] for start.sh without copying, when the extracted files already match it. */
    fun writeChecksum(sha256: String) {
        dir.mkdirs()
        val temporary = dir.resolve("rootfs-$abi.sha256.new")
        temporary.writeText(sha256)
        if (!temporary.renameTo(checksum)) throw IOException("Cannot record the Debian checksum")
    }

    /** Deletes the copied archive once start.sh has extracted it. */
    fun cleanUp() {
        partial.delete()
        val wanted = runCatching { checksum.readText().trim() }.getOrNull() ?: return
        if (extracted(wanted)) archive.delete()
    }

    /** Bytes stored under [dir], symbolic links counted as themselves and never followed. */
    fun usage(): Long {
        if (!dir.exists()) return 0
        var total = 0L
        Files.walkFileTree(
            dir.toPath(),
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(file: Path, attributes: BasicFileAttributes): FileVisitResult {
                    if (attributes.isRegularFile) total += attributes.size()
                    return FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult = FileVisitResult.CONTINUE
            },
        )
        return total
    }

    /** Deletes [dir] without following the root file system's symbolic links out of it. */
    fun remove() {
        if (!dir.exists()) return
        Files.walkFileTree(
            dir.toPath(),
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(file: Path, attributes: BasicFileAttributes): FileVisitResult {
                    Files.deleteIfExists(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(directory: Path, exc: IOException?): FileVisitResult {
                    Files.deleteIfExists(directory)
                    return FileVisitResult.CONTINUE
                }
            },
        )
    }

    class ChecksumMismatchException : IOException("Debian root file system checksum mismatch")

    private companion object {
        const val COPY_BUFFER = 1024 * 1024

        fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
    }
}

/** What the screen shows about the Debian engine's first start, or why it could not start. */
sealed interface DebianPhase {
    data object Idle : DebianPhase

    /** Copying the archive out of the APK; [percent] is null while its size is unknown. */
    data class Copying(val percent: Int?) : DebianPhase

    /** start.sh verifies and extracts the archive before the service starts. */
    data object Extracting : DebianPhase

    data object Unavailable : DebianPhase
    data object NoSpace : DebianPhase
    data object Damaged : DebianPhase
}

/**
 * Gets the Debian root file system ready for start.sh: copies its archive out of the APK when
 * the extracted files do not match its checksum, and reports the progress in [phase].
 */
class DebianPreparation(
    private val files: DebianFiles?,
    /** The checksum of the bundled archive, null without one for this CPU. */
    private val checksum: () -> String?,
    private val openArchive: () -> InputStream,
    private val archiveLength: () -> Long,
    private val freeSpace: () -> Long,
) {
    private val _phase = MutableStateFlow<DebianPhase>(DebianPhase.Idle)
    val phase: StateFlow<DebianPhase> = _phase.asStateFlow()

    /** Returns whether start.sh still has to extract; throws, with [phase] set, when Debian cannot start. */
    @Synchronized
    fun prepare(): Boolean {
        val files = files ?: fail(DebianPhase.Unavailable)
        val sha256 = checksum() ?: fail(DebianPhase.Unavailable)
        if (files.extracted(sha256)) {
            files.writeChecksum(sha256)
            files.cleanUp()
            _phase.value = DebianPhase.Idle
            return false
        }
        if (!files.staged(sha256)) {
            val length = archiveLength()
            if (length > 0 && freeSpace() < length * SPACE_FACTOR) fail(DebianPhase.NoSpace)
            _phase.value = DebianPhase.Copying(if (length > 0) 0 else null)
            try {
                files.stage(sha256, openArchive()) { copied ->
                    if (length > 0) {
                        val percent = (copied * 100 / length).toInt().coerceIn(0, 100)
                        if (_phase.value != DebianPhase.Copying(percent)) _phase.value = DebianPhase.Copying(percent)
                    }
                }
            } catch (e: DebianFiles.ChecksumMismatchException) {
                fail(DebianPhase.Damaged, e)
            }
        }
        _phase.value = DebianPhase.Extracting
        return true
    }

    /** The service runs or stopped: the preparation is over, failures stay shown until the next start. */
    fun finish(cleanUp: Boolean) {
        if (cleanUp) runCatching { files?.cleanUp() }
        _phase.value.let { if (it is DebianPhase.Copying || it == DebianPhase.Extracting) _phase.value = DebianPhase.Idle }
    }

    /** Deletes the Debian files unless [inUse]; false when they were kept. */
    @Synchronized
    fun remove(inUse: () -> Boolean): Boolean {
        if (inUse()) return false
        files?.remove()
        return true
    }

    fun clear() {
        _phase.value = DebianPhase.Idle
    }

    private fun fail(phase: DebianPhase, cause: Throwable? = null): Nothing {
        _phase.value = phase
        throw IOException("Debian engine not ready: $phase", cause)
    }

    private companion object {
        /** The archive is copied, then extracted to about 2.5 times its size. */
        const val SPACE_FACTOR = 4
    }
}
