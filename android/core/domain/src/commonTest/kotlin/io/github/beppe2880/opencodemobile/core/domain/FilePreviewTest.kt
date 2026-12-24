package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class FilePreviewTest {

    @Test
    fun theTypeOrTheExtensionChoosesThePreview() {
        assertEquals(FilePreview.Pdf, FilePreview.of("/srv/docs/Menu.PDF"))
        assertEquals(FilePreview.Pdf, FilePreview.of("C:\\docs\\menu.pdf", "application/octet-stream"))
        assertEquals(FilePreview.Pdf, FilePreview.of("export", "Application/PDF; charset=binary"))
        assertEquals(FilePreview.Content, FilePreview.of("notes.pdf.md"))
        assertEquals(FilePreview.Content, FilePreview.of("photo.png", "image/png"))
        assertEquals(FilePreview.Content, FilePreview.of(""))
    }
}
