package io.github.beppe2880.opencodemobile.core.data.terminal

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.ImportedFont
import io.github.beppe2880.opencodemobile.core.domain.TerminalFontRepository
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontException
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontFile
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

/**
 * Font files in [directory], named by id, and their names in [prefs]. Only ids are stored: the
 * path of the app's folder changes on iOS with every update.
 */
internal class StoredTerminalFonts(private val directory: Path, private val prefs: Settings) : TerminalFontRepository {
    @Serializable
    private data class Entry(val id: String, val name: String, val monospaced: Boolean = true)

    private val mutex = Mutex()
    private val current = MutableStateFlow(stored())
    override val fonts: StateFlow<List<ImportedFont>> = current.asStateFlow()

    override suspend fun import(name: String, bytes: ByteArray): Result<ImportedFont> = withContext(Dispatchers.IO) {
        val info = FontFile.inspect(bytes).getOrElse { return@withContext Result.failure(it) }
        val font = ImportedFont(Uuid.random().toHexString(), name, info.monospaced)
        // Moved into place once complete: an interrupted copy never looks like a font.
        val partial = Path(directory, "${font.id}.part")
        try {
            SystemFileSystem.createDirectories(directory)
            SystemFileSystem.sink(partial).buffered().use { it.write(bytes) }
            SystemFileSystem.atomicMove(partial, file(font.id))
        } catch (_: IOException) {
            delete(partial)
            return@withContext Result.failure(FontException(FontProblem.Unreadable))
        }
        mutex.withLock { store(current.value + font) }
        Result.success(font)
    }

    override suspend fun rename(id: String, name: String) = mutex.withLock {
        store(current.value.map { if (it.id == id) it.copy(name = name) else it })
    }

    override suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            store(current.value.filter { it.id != id })
            delete(file(id))
        }
    }

    override suspend fun read(id: String): ByteArray? = withContext(Dispatchers.IO) {
        if (current.value.none { it.id == id }) return@withContext null
        try {
            val size = SystemFileSystem.metadataOrNull(file(id))?.size ?: return@withContext null
            if (size > FontFile.MAX_BYTES) return@withContext null
            SystemFileSystem.source(file(id)).buffered().use { it.readByteArray() }.takeIf { FontFile.inspect(it).isSuccess }
        } catch (_: IOException) {
            null
        }
    }

    private fun delete(path: Path) = try {
        SystemFileSystem.delete(path, mustExist = false)
    } catch (_: IOException) {
        // Not listed: only its space is lost.
    }

    private fun file(id: String) = Path(directory, id)

    private fun store(fonts: List<ImportedFont>) {
        prefs.putString(KEY, Json.encodeToString(ListSerializer(Entry.serializer()), fonts.map { Entry(it.id, it.name, it.monospaced) }))
        current.value = fonts
    }

    private fun stored(): List<ImportedFont> = try {
        prefs.getStringOrNull(KEY)?.let { Json.decodeFromString(ListSerializer(Entry.serializer()), it) }.orEmpty()
            .map { ImportedFont(it.id, it.name, it.monospaced) }
    } catch (_: IllegalArgumentException) {
        emptyList()
    }

    companion object {
        const val DIRECTORY = "terminal-fonts"
        private const val KEY = "terminal_fonts"
    }
}
