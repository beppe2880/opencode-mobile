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

    @Test
    fun videosAndAudioArePlayed() {
        assertEquals(FilePreview.Video, FilePreview.of("out/demo.MP4"))
        assertEquals(FilePreview.Video, FilePreview.of("old.wmv", "video/x-ms-wmv"))
        assertEquals(FilePreview.Audio, FilePreview.of("voice.m4a"))
        // Servers take a TypeScript file for a video stream.
        assertEquals(FilePreview.Content, FilePreview.of("index.ts", "video/mp2t"))
    }

    @Test
    fun documentsTablesAndArchivesHaveTheirOwnPreview() {
        for (name in listOf("a.docx", "a.XLSX", "a.pptx", "a.odt", "a.epub", "a.rtf", "a.pages", "a.doc")) {
            assertEquals(FilePreview.Document, FilePreview.of(name), name)
        }
        assertEquals(FilePreview.Table, FilePreview.of("data.csv"))
        assertEquals(FilePreview.Table, FilePreview.of("data.tsv", "text/tab-separated-values; charset=utf-8"))
        assertEquals(FilePreview.Archive, FilePreview.of("build.zip"))
        assertEquals(FilePreview.Content, FilePreview.of("app.wasm", "application/wasm"))
    }
}
