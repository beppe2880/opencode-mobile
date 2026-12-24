package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.beppe2880.opencodemobile.core.domain.FilePreview
import io.github.beppe2880.opencodemobile.feature.files.preview.DocumentPreview

/** Shows the whole [file] on this device as its [preview] does; [bottomPadding] is the height of the navigation bar. */
@Composable
internal fun LocalFilePreview(preview: FilePreview, file: LocalFile, bottomPadding: Dp, onFailed: () -> Unit) {
    when (preview) {
        FilePreview.Pdf -> PdfPreview(file, bottomPadding)
        FilePreview.Document -> DocumentPreview(file, onFailed, Modifier.fillMaxSize().padding(bottom = bottomPadding).testTag("file_document"))
        // Shown without the whole file.
        FilePreview.Content, FilePreview.Video, FilePreview.Audio, FilePreview.Table, FilePreview.Archive -> Unit
    }
}
