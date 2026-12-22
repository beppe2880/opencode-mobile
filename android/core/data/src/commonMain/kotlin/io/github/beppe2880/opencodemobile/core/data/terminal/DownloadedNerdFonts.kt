package io.github.beppe2880.opencodemobile.core.data.terminal

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsRepository
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/**
 * The symbols font of Nerd Fonts in [directory], as its project publishes it: whatever [fetch]
 * brings is kept only when it has the [checksum] of the pinned release (docs/licenses/NerdFonts.md).
 */
internal class DownloadedNerdFonts(
    private val directory: Path,
    private val prefs: Settings,
    private val scope: CoroutineScope,
    private val checksum: String = CHECKSUM,
    private val fetch: suspend (url: String) -> ByteArray?,
) : NerdFontsRepository {
    private val file = Path(directory, "SymbolsNerdFontMono-$VERSION.ttf")
    private val current = MutableStateFlow(if (SystemFileSystem.exists(file)) NerdFontsStatus.Ready else NerdFontsStatus.Missing)
    override val status: StateFlow<NerdFontsStatus> = current.asStateFlow()
    private val offer = MutableStateFlow(!prefs.getBoolean(KEY_DISMISSED, false))
    override val offered: StateFlow<Boolean> = offer.asStateFlow()

    override fun download() {
        val before = current.getAndUpdate { if (it == NerdFontsStatus.Ready) it else NerdFontsStatus.Downloading }
        if (before == NerdFontsStatus.Ready || before == NerdFontsStatus.Downloading) return
        scope.launch {
            val saved = withContext(Dispatchers.IO) { fetch(URL)?.takeIf { sha256(it) == checksum }?.let(::save) ?: false }
            current.value = if (saved) NerdFontsStatus.Ready else NerdFontsStatus.Failed
        }
    }

    private fun save(bytes: ByteArray): Boolean = try {
        SystemFileSystem.createDirectories(directory)
        val partial = Path(directory, "${file.name}.part")
        SystemFileSystem.sink(partial).buffered().use { it.write(bytes) }
        SystemFileSystem.atomicMove(partial, file)
        true
    } catch (_: IOException) {
        false
    }

    override fun dismissOffer() {
        prefs.putBoolean(KEY_DISMISSED, true)
        offer.value = false
    }

    override suspend fun remove() {
        // Removed on purpose: the terminal does not offer them again.
        dismissOffer()
        delete()
    }

    override suspend fun read(): ByteArray? = withContext(Dispatchers.IO) {
        val bytes = try {
            if (SystemFileSystem.exists(file)) SystemFileSystem.source(file).buffered().use { it.readByteArray() } else null
        } catch (_: IOException) {
            null
        }
        if (bytes != null && sha256(bytes) == checksum) return@withContext bytes
        // Damaged: it can be downloaded again.
        if (current.value == NerdFontsStatus.Ready) delete()
        null
    }

    private suspend fun delete() = withContext(Dispatchers.IO) {
        try {
            SystemFileSystem.delete(file, mustExist = false)
        } catch (_: IOException) {
            // Only its space is lost.
        }
        current.value = NerdFontsStatus.Missing
    }

    companion object {
        const val DIRECTORY = "nerd-fonts"
        private const val VERSION = "3.5.1"

        /** The commit of the release, which unlike its tag cannot move. */
        private const val URL = "https://raw.githubusercontent.com/ryanoasis/nerd-fonts/b894ea7803af6aade63d60a4381e006098ec9c4d/" +
            "patched-fonts/NerdFontsSymbolsOnly/SymbolsNerdFontMono-Regular.ttf"
        private const val CHECKSUM = "fe471e538392f51910faab985fa8e192a39dd3426125edd15b71b3680df0e749"
        private const val KEY_DISMISSED = "nerd_fonts_offer_dismissed"
    }
}
