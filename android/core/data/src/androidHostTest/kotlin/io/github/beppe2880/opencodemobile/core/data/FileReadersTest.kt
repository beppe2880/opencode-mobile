package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.files.BytesFileReader
import io.github.beppe2880.opencodemobile.core.data.files.LocalFileReader
import io.github.beppe2880.opencodemobile.core.data.files.RemoteFileReader
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.network.FileBytes
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileReadersTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val content = ByteArray(100) { it.toByte() }

    private suspend fun FileReader.readsAnyPiece() {
        assertEquals(100L, size)
        assertArrayEquals(content.copyOfRange(0, 10), read(0, 10))
        assertArrayEquals(content.copyOfRange(95, 100), read(95, 10))
        assertEquals(0, read(100, 10).size)
        assertArrayEquals(content.copyOfRange(20, 25), read(20, 5))
    }

    private fun serverPiece(position: Long, maxBytes: Int, etag: String = "v1") =
        FileBytes(content.copyOfRange(position.toInt(), minOf(100, position.toInt() + maxBytes)), "video/mp4", 100, etag)

    @Test
    fun `a file of the server is read in pieces from any position`() = runTest {
        val asked = mutableListOf<Pair<Long, Int>>()
        val reader = RemoteFileReader.open { position, maxBytes ->
            asked += position to maxBytes
            serverPiece(position, maxBytes)
        }
        assertEquals("video/mp4", reader.mime)
        reader.readsAnyPiece()
        // Opening asks for one byte and the end of the file asks for nothing.
        assertEquals(listOf(0L to 1, 0L to 10, 95L to 10, 20L to 5), asked)
    }

    @Test
    fun `a file that changes while it is open fails instead of mixing two versions`() = runTest {
        var etag = "v1"
        val reader = RemoteFileReader.open { position, maxBytes -> serverPiece(position, maxBytes, etag) }
        etag = "v2"
        assertTrue(runCatching { reader.read(10, 10) }.exceptionOrNull() is OpenCodeError.NotFound)
    }

    @Test
    fun `files and content on this device are read in pieces too`() = runTest {
        val file = folder.newFile().apply { writeBytes(content) }
        LocalFileReader(Path(file.path), "audio/mpeg").readsAnyPiece()
        BytesFileReader(content, "audio/mpeg").readsAnyPiece()
    }

    @Test
    fun `a file evicted from this device is reported as gone`() {
        assertTrue(runCatching { LocalFileReader(Path(folder.root.path, "gone"), "") }.exceptionOrNull() is OpenCodeError.NotFound)
    }
}
