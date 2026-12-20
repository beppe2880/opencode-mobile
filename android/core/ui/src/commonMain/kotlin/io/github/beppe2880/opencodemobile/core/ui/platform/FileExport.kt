package io.github.beppe2880.opencodemobile.core.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/** A file to hand to other apps: its [name], MIME type, Apple uniform type and content. */
class ExportFile(val name: String, val mime: String, val uniformType: String, val bytes: ByteArray)

/** Hands files to the system: the share sheet, the clipboard, the gallery or a place the user picks. */
@Stable
interface FileExport {
    /** Whether [saveToGallery] and [saveFile] exist; where they do not, the share sheet saves. */
    val canSave: Boolean

    /** Opens the share sheet with [files]. */
    suspend fun share(files: List<ExportFile>)

    /** Puts the image [file] on the clipboard. */
    suspend fun copyImage(file: ExportFile)

    /** Saves the image [file] to the photo gallery; false when the user cancelled. */
    suspend fun saveToGallery(file: ExportFile): Boolean

    /** Saves [file] where the user picks; false when the user cancelled. */
    suspend fun saveFile(file: ExportFile): Boolean
}

@Composable
expect fun rememberFileExport(): FileExport
