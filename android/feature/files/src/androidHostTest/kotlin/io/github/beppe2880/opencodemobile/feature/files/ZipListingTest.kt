package io.github.beppe2880.opencodemobile.feature.files

import io.github.beppe2880.opencodemobile.core.domain.FileReader
import io.github.beppe2880.opencodemobile.feature.files.preview.DamagedZipException
import io.github.beppe2880.opencodemobile.feature.files.preview.ZipEntry
import io.github.beppe2880.opencodemobile.feature.files.preview.readZipListing
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry as JavaZipEntry

class ZipListingTest {

    private class Bytes(val bytes: ByteArray) : FileReader {
        var asked = 0L
        override val size: Long get() = bytes.size.toLong()
        override val mime = "application/zip"
        override suspend fun read(position: Long, maxBytes: Int): ByteArray {
            asked += maxBytes
            return bytes.copyOfRange(position.toInt(), minOf(bytes.size.toLong(), position + maxBytes).toInt())
        }
    }

    private fun zip(comment: String? = null, vararg files: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            comment?.let(zip::setComment)
            for ((name, content) in files) {
                zip.putNextEntry(JavaZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun `files and folders are listed with their sizes`() = runTest {
        val listing = readZipListing(Bytes(zip("a comment", "docs/" to ByteArray(0), "docs/perché.txt" to ByteArray(1234))))
        assertEquals(2, listing.total)
        assertEquals(
            listOf(ZipEntry("docs", 0, isDirectory = true, encrypted = false), ZipEntry("docs/perché.txt", 1234, isDirectory = false, encrypted = false)),
            listing.entries,
        )
    }

    @Test
    fun `only the index of a large archive is read`() = runTest {
        val content = ByteArray(3_000_000).also { java.util.Random(1).nextBytes(it) }
        val reader = Bytes(zip(null, "video.mp4" to content))
        assertEquals(3_000_000L, readZipListing(reader).entries.single().size)
        assertTrue("read ${reader.asked} bytes", reader.asked < 100_000)
    }

    @Test
    fun `an empty archive has no entries`() = runTest {
        assertEquals(0, readZipListing(Bytes(byteArrayOf(0x50, 0x4b, 5, 6) + ByteArray(18))).entries.size)
    }

    @Test
    fun `files that are not archives and damaged ones are refused`() = runTest {
        val whole = zip(null, "a.txt" to ByteArray(500), "b.txt" to ByteArray(500))
        val brokenIndex = whole.copyOf().also { bytes -> for (at in bytes.size - 80 until bytes.size - 22) bytes[at] = 0x7f }
        for (bytes in listOf(ByteArray(0), ByteArray(10), ByteArray(5000) { 7 }, whole.copyOf(whole.size - 30), brokenIndex)) {
            assertTrue(runCatching { readZipListing(Bytes(bytes)) }.exceptionOrNull() is DamagedZipException)
        }
    }
}
