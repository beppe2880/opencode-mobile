package io.github.beppe2880.opencodemobile.core.data.terminal

import com.russhwolf.settings.MapSettings
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.TerminalFont
import io.github.beppe2880.opencodemobile.core.domain.chosen
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StoredTerminalFontsTest {
    @get:Rule val folder = TemporaryFolder()

    private val prefs = MapSettings()
    private val directory by lazy { File(folder.root, "fonts") }
    private val font = File("../ui/src/commonMain/composeResources/font/jetbrains_mono_regular.ttf").readBytes()

    private fun repository() = StoredTerminalFonts(Path(directory.path), prefs)

    @Test
    fun `an imported font is there after a restart, renamed`() = runTest {
        val imported = repository().import("Mine", font).getOrThrow()
        repository().rename(imported.id, "Work")
        val restarted = repository()
        assertEquals(listOf(imported.copy(name = "Work")), restarted.fonts.value)
        assertArrayEquals(font, restarted.read(imported.id))
        assertEquals(listOf(imported.id), directory.list()!!.toList())
    }

    @Test
    fun `removing a font deletes its file`() = runTest {
        val repository = repository()
        val imported = repository.import("Mine", font).getOrThrow()
        repository.remove(imported.id)
        assertTrue(repository().fonts.value.isEmpty())
        assertTrue(directory.list()!!.isEmpty())
        assertNull(repository.read(imported.id))
    }

    @Test
    fun `a file that is not a font is not kept`() = runTest {
        assertTrue(repository().import("Bad", ByteArray(100)).isFailure)
        assertTrue(repository().fonts.value.isEmpty())
    }

    @Test
    fun `a missing, broken or unknown font gives way to a bundled one`() = runTest {
        val repository = repository()
        val imported = repository.import("Mine", font).getOrThrow()
        val settings = AppSettings(terminalFont = MonoFont.JetBrainsMono, terminalFontFile = imported.id)
        assertTrue(repository.chosen(settings) is TerminalFont.Imported)
        File(directory, imported.id).writeBytes(font.copyOf(5000))
        assertEquals(TerminalFont.Bundled(MonoFont.JetBrainsMono), repository.chosen(settings))
        File(directory, imported.id).delete()
        assertEquals(TerminalFont.Bundled(MonoFont.JetBrainsMono), repository.chosen(settings))
        assertEquals(TerminalFont.Bundled(MonoFont.JetBrainsMono), repository.chosen(settings.copy(terminalFontFile = "../settings")))
    }

    @Test
    fun `a damaged list of fonts starts empty`() {
        prefs.putString("terminal_fonts", "{")
        assertTrue(repository().fonts.value.isEmpty())
    }
}
