package io.github.beppe2880.opencodemobile.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest

class DebianFilesTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val archive = ByteArray(300_000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(archive).joinToString("") { "%02x".format(it) }

    private fun files() = DebianFiles(temp.root.resolve("debian"), "x86_64")

    /** What start.sh leaves after extracting. */
    private fun extract(files: DebianFiles, stamp: String = sha) {
        files.dir.resolve("rootfs/bin").mkdirs()
        files.dir.resolve("rootfs/bin/sh").writeText("shell")
        files.dir.resolve("rootfs/.payload-sha256").writeText("$stamp\n")
    }

    @Test
    fun `a verified copy is staged for start_sh with its checksum`() {
        val files = files()
        var copied = 0L

        files.stage(sha, ByteArrayInputStream(archive)) { copied = it }

        assertTrue(files.staged(sha))
        assertEquals(archive.size.toLong(), copied)
        assertEquals(sha, files.dir.resolve("rootfs-x86_64.sha256").readText())
        assertTrue(files.dir.resolve("rootfs-x86_64.bin").readBytes().contentEquals(archive))
    }

    @Test
    fun `a copy with another checksum leaves nothing behind`() {
        val files = files()

        assertThrows(DebianFiles.ChecksumMismatchException::class.java) { files.stage("0".repeat(64), ByteArrayInputStream(archive)) }

        assertFalse(files.staged("0".repeat(64)))
        assertEquals(emptyList<String>(), files.dir.list()!!.toList())
    }

    @Test
    fun `the archive is deleted only once the extracted files match it`() {
        val files = files()
        files.stage(sha, ByteArrayInputStream(archive))

        files.cleanUp()
        assertTrue(files.staged(sha))

        extract(files, stamp = "f".repeat(64))
        files.cleanUp()
        assertTrue(files.staged(sha))

        extract(files)
        files.cleanUp()
        assertFalse(files.dir.resolve("rootfs-x86_64.bin").exists())
        assertTrue(files.extracted(sha))
    }

    @Test
    fun `usage and removal never follow links out of the directory`() {
        val files = files()
        extract(files)
        val outside = temp.newFolder("outside").resolve("keep.txt").apply { writeText("x".repeat(10_000)) }
        Files.createSymbolicLink(files.dir.resolve("rootfs/host").toPath(), outside.parentFile.toPath())

        assertEquals(("shell".length + sha.length + 1).toLong(), files.usage())

        files.remove()
        assertFalse(files.dir.exists())
        assertTrue(outside.exists())
        assertEquals(0L, files.usage())
    }

    @Test
    fun `an extracted root file system is reused without copying`() {
        val files = files()
        extract(files)
        val preparation = preparation(files, open = { throw AssertionError("must not copy") })

        assertFalse(preparation.prepare())

        assertEquals(DebianPhase.Idle, preparation.phase.value)
        assertEquals(sha, files.dir.resolve("rootfs-x86_64.sha256").readText())
    }

    @Test
    fun `a new add-on archive is copied and left to start_sh to extract`() {
        val files = files()
        extract(files, stamp = "f".repeat(64))
        val phases = mutableListOf<DebianPhase>()
        lateinit var preparation: DebianPreparation
        preparation = preparation(files, open = { ByteArrayInputStream(archive).also { phases += preparation.phase.value } })

        assertTrue(preparation.prepare())

        assertEquals(listOf<DebianPhase>(DebianPhase.Copying(0)), phases)
        assertEquals(DebianPhase.Extracting, preparation.phase.value)
        assertTrue(files.staged(sha))
        // A second attempt, after a failed extraction, reuses the verified copy.
        val again = preparation(files, open = { throw AssertionError("must not copy again") })
        assertTrue(again.prepare())

        preparation.finish(cleanUp = true)
        assertEquals(DebianPhase.Idle, preparation.phase.value)
    }

    @Test
    fun `missing add-on, full storage and a damaged archive stop the start`() {
        val missing = DebianPreparation(files(), { DebianAddon.NotInstalled }, { ByteArrayInputStream(archive) }, { -1 }, { Long.MAX_VALUE })
        assertThrows(IOException::class.java) { missing.prepare() }
        assertEquals(DebianPhase.Unavailable, missing.phase.value)

        val full = preparation(files(), free = archive.size.toLong())
        assertThrows(IOException::class.java) { full.prepare() }
        assertEquals(DebianPhase.NoSpace, full.phase.value)

        val damaged = preparation(files(), open = { ByteArrayInputStream(archive.copyOf(10)) })
        assertThrows(IOException::class.java) { damaged.prepare() }
        assertEquals(DebianPhase.Damaged, damaged.phase.value)
        damaged.finish(cleanUp = false)
        assertEquals(DebianPhase.Damaged, damaged.phase.value)
    }

    @Test
    fun `files are kept while debian is in use`() {
        val files = files()
        extract(files)
        val preparation = preparation(files)

        assertFalse(preparation.remove { true })
        assertTrue(files.dir.exists())
        assertTrue(preparation.remove { false })
        assertFalse(files.dir.exists())
    }

    private fun preparation(
        files: DebianFiles,
        open: () -> java.io.InputStream = { ByteArrayInputStream(archive) },
        free: Long = Long.MAX_VALUE,
    ) = DebianPreparation(files, { DebianAddon.Available(sha) }, open, { archive.size.toLong() }, { free })
}
