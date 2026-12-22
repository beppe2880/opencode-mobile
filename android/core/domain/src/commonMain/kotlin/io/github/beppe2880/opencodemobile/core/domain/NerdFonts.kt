package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NerdFontsStatus { Missing, Downloading, Failed, Ready }

/**
 * The Nerd Fonts symbols: the icons and powerline glyphs the terminal adds to any font. Not part
 * of the app, they are downloaded once when the user asks for them.
 */
interface NerdFontsRepository {
    val status: StateFlow<NerdFontsStatus>

    /** The terminal still offers the download: it was neither made nor turned down. */
    val offered: StateFlow<Boolean>

    /** Starts the download, which goes on when the screen that asked for it closes. */
    fun download()

    /** Turns the offer down for good; Settings still has the download. */
    fun dismissOffer()
    suspend fun remove()

    /** The font file; null when it is not there. */
    suspend fun read(): ByteArray?

    /** Never offers nor downloads anything: for the offline demo and tests. */
    object None : NerdFontsRepository {
        override val status: StateFlow<NerdFontsStatus> = MutableStateFlow(NerdFontsStatus.Missing).asStateFlow()
        override val offered: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
        override fun download() = Unit
        override fun dismissOffer() = Unit
        override suspend fun remove() = Unit
        override suspend fun read(): ByteArray? = null
    }

    companion object {
        const val DOWNLOAD_BYTES = 2_610_012
    }
}
