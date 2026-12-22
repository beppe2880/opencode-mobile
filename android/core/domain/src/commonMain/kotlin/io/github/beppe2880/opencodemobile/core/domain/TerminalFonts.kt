package io.github.beppe2880.opencodemobile.core.domain

import io.github.beppe2880.opencodemobile.core.domain.fonts.FontFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A font file the user added for the terminal, kept in the app's private storage. */
data class ImportedFont(
    val id: String,
    val name: String,
    /** Its characters are all as wide; otherwise columns may look uneven. */
    val monospaced: Boolean = true,
)

/** The fonts imported for the terminal; [AppSettings.terminalFontFile] is the id of the one in use. */
interface TerminalFontRepository {
    val fonts: StateFlow<List<ImportedFont>>

    /** Keeps a copy of [bytes]; fails with a [io.github.beppe2880.opencodemobile.core.domain.fonts.FontException] when they are not a usable font. */
    suspend fun import(name: String, bytes: ByteArray): Result<ImportedFont>
    suspend fun rename(id: String, name: String)
    suspend fun remove(id: String)

    /** The file of a font; null when it is missing or no longer a valid font. */
    suspend fun read(id: String): ByteArray?

    /** Fonts that last as long as this object, for the demo and tests. */
    class InMemory : TerminalFontRepository {
        private val current = MutableStateFlow(emptyList<ImportedFont>())
        private val files = mutableMapOf<String, ByteArray>()
        private var next = 0
        override val fonts: StateFlow<List<ImportedFont>> = current.asStateFlow()

        override suspend fun import(name: String, bytes: ByteArray): Result<ImportedFont> = FontFile.inspect(bytes).map { info ->
            ImportedFont("font-${next++}", name, info.monospaced).also { font ->
                files[font.id] = bytes
                current.update { it + font }
            }
        }

        override suspend fun rename(id: String, name: String) = current.update { list -> list.map { if (it.id == id) it.copy(name = name) else it } }

        override suspend fun remove(id: String) {
            files -= id
            current.update { list -> list.filter { it.id != id } }
        }

        override suspend fun read(id: String): ByteArray? = files[id]
    }
}

/** The font the terminal draws with. */
sealed interface TerminalFont {
    data class Bundled(val font: MonoFont) : TerminalFont

    class Imported(val id: String, val bytes: ByteArray) : TerminalFont
}

/** The font chosen in [settings]; a missing or broken imported file gives way to the app's own font. */
suspend fun TerminalFontRepository.chosen(settings: AppSettings): TerminalFont =
    settings.terminalFontFile?.let { id -> read(id)?.let { TerminalFont.Imported(id, it) } } ?: TerminalFont.Bundled(settings.terminalFont)
