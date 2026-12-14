package io.github.beppe2880.opencodemobile.core.data.files

import io.github.beppe2880.opencodemobile.api.models.FileSystemEntry
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.network.FileBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteFileRepositoryTest {

    @Test
    fun `workspace entries sort folders first and compare numeric runs without integer limits`() {
        val files = listOf("file_10.txt", "file_2.txt", "file_999999999999999999999.txt", "file_02.txt", "File_1.txt")
        val folders = listOf("section_10/", "section_2/")
        val entries = files.map { FileSystemEntry(it, FileSystemEntry.Type.FILE) } +
            folders.map { FileSystemEntry(it, FileSystemEntry.Type.DIRECTORY) }

        assertEquals(
            listOf("section_2", "section_10", "File_1.txt", "file_02.txt", "file_2.txt", "file_10.txt", "file_999999999999999999999.txt"),
            workspaceChildren("", entries, windows = false).map { it.name },
        )
    }

    @Test
    fun `paths are read relative to the session folder, or from their own folder outside it`() {
        assertEquals("/home/me/app" to "src/Main.kt", fileLocation("/home/me/app", "/home/me/app/src/Main.kt"))
        assertEquals("/home/me/app" to "src/Main.kt", fileLocation("/home/me/app/", "src/Main.kt"))
        assertEquals("/home/me/app" to "src/Main.kt", fileLocation("/home/me/app", "./src/Main.kt"))
        assertEquals("/tmp/logs" to "out.txt", fileLocation("/home/me/app", "/tmp/logs/out.txt"))
        // A sibling folder that only shares the prefix is outside.
        assertEquals("/home/me/app2" to "x.kt", fileLocation("/home/me/app", "/home/me/app2/x.kt"))
        assertEquals("/" to "etc", fileLocation("/home/me/app", "/etc"))
        assertEquals("/" to "etc", fileLocation("/", "etc"))
    }

    @Test
    fun `workspace folders keep only direct children and use root-relative paths`() {
        val directory = FileSystemEntry.Type.DIRECTORY
        val file = FileSystemEntry.Type.FILE
        assertEquals(
            listOf(WorkspaceEntry("docs", true), WorkspaceEntry("README.md", false)),
            workspaceChildren(
                "",
                listOf(
                    FileSystemEntry("README.md", file),
                    FileSystemEntry("docs/", directory),
                    FileSystemEntry("docs/guide.md", file),
                    FileSystemEntry("../other/", directory),
                    FileSystemEntry("/tmp/", directory),
                    FileSystemEntry(".git/", directory),
                ),
                windows = false,
            ),
        )
        assertEquals(
            listOf(WorkspaceEntry("docs/guide.md", false)),
            workspaceChildren(
                "docs",
                listOf(
                    FileSystemEntry("docs\\guide.md", file),
                    FileSystemEntry("docs\\..\\README.md", file),
                    FileSystemEntry("C:\\docs\\outside.md", file),
                ),
                windows = true,
            ),
        )
    }

    @Test
    fun `text keeps its content and reports a cut read`() {
        val whole = fileContent(FileBytes("fun main() {}\n".encodeToByteArray(), "text/x-kotlin", 14))
        assertEquals(FileContent.Text("fun main() {}\n", 14, truncated = false), whole)

        // "é" is two bytes: the read stops inside it.
        val bytes = "caffè".encodeToByteArray()
        val cut = fileContent(FileBytes(bytes.copyOf(bytes.size - 1), "text/plain", 100)) as FileContent.Text
        assertEquals("caff", cut.text)
        assertTrue(cut.truncated)
    }

    @Test
    fun `images are shown whole and other binaries are not shown`() {
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 0, 0)
        assertTrue(fileContent(FileBytes(png, "image/png", 4)) is FileContent.Image)
        assertEquals(FileContent.Binary("image/png", 400), fileContent(FileBytes(png, "image/png", 400)))
        assertEquals(FileContent.Binary("application/octet-stream", 4), fileContent(FileBytes(png, null, 4)))
        // SVG is markup: shown as text.
        assertTrue(fileContent(FileBytes("<svg/>".encodeToByteArray(), "image/svg+xml", 6)) is FileContent.Text)
    }
}
