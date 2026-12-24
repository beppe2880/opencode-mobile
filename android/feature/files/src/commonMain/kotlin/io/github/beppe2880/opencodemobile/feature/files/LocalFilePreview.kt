package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import io.github.beppe2880.opencodemobile.core.domain.FilePreview

/** Shows the whole [file] on this device as its [preview] does; [bottomPadding] is the height of the navigation bar. */
@Composable
internal fun LocalFilePreview(preview: FilePreview, file: LocalFile, bottomPadding: Dp) {
    when (preview) {
        FilePreview.Pdf -> PdfPreview(file, bottomPadding)
        // Shown without the whole file.
        FilePreview.Content, FilePreview.Video, FilePreview.Audio -> Unit
    }
}
