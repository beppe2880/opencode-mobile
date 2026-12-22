package io.github.beppe2880.opencodemobile.core.data.terminal

import com.russhwolf.settings.MapSettings
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsRepository
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class DownloadedNerdFontsTest {
    @get:Rule val folder = TemporaryFolder()

    private val prefs = MapSettings()
    private val font = File("../ui/src/androidHostTest/resources/SymbolsNerdFontMono-Regular.ttf").readBytes()
    private var fetches = 0

    private fun CoroutineScope.repository(answer: ByteArray? = font) =
        DownloadedNerdFonts(Path(folder.root.path, "nerd"), prefs, this) { url ->
            assertTrue(url.startsWith("https://"))
            fetches++
            answer
        }

    private suspend fun NerdFontsRepository.downloaded(): NerdFontsStatus {
        download()
        return status.first { it != NerdFontsStatus.Downloading }
    }

    @Test
    fun `the pinned font is downloaded once and is there after a restart`() = runBlocking {
        val repository = repository()
        assertEquals(NerdFontsStatus.Missing, repository.status.value)
        assertTrue(repository.offered.value)
        repository.download()
        assertEquals(NerdFontsStatus.Ready, repository.downloaded())
        assertEquals(NerdFontsStatus.Ready, repository.downloaded())
        assertEquals(1, fetches)
        assertEquals(NerdFontsRepository.DOWNLOAD_BYTES, font.size)
        assertArrayEquals(font, repository().read())
    }

    @Test
    fun `another file is refused and the download can be tried again`() = runBlocking {
        val altered = font.copyOf().also { it[1000] = (it[1000] + 1).toByte() }
        assertEquals(NerdFontsStatus.Failed, repository(altered).downloaded())
        assertEquals(NerdFontsStatus.Failed, repository(null).downloaded())
        assertNull(repository().read())
        assertEquals(NerdFontsStatus.Ready, repository().downloaded())
    }

    @Test
    fun `a damaged file is dropped`() = runBlocking {
        repository().downloaded()
        File(folder.root, "nerd").listFiles()!!.single().writeBytes(ByteArray(100))
        val repository = repository()
        assertNull(repository.read())
        assertEquals(NerdFontsStatus.Missing, repository.status.value)
    }

    @Test
    fun `an offer turned down does not come back`() = runBlocking {
        repository().dismissOffer()
        assertFalse(repository().offered.value)
    }

    @Test
    fun `removing deletes the file and does not offer it again`() = runBlocking {
        val repository = repository()
        repository.downloaded()
        repository.remove()
        assertEquals(NerdFontsStatus.Missing, repository.status.value)
        assertFalse(repository.offered.value)
        assertTrue(File(folder.root, "nerd").list()!!.isEmpty())
    }

    @Test
    fun `the checksum matches the one of the JVM`() {
        listOf(0, 1, 55, 56, 63, 64, 65, 119, 120, 1000).forEach { size ->
            val bytes = ByteArray(size) { (it * 7).toByte() }
            assertEquals(MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }, sha256(bytes))
        }
    }
}
