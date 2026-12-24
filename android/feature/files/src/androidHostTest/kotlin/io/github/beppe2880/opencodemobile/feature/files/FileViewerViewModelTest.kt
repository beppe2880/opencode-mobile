package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.ui.text.AnnotatedString
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.FilePreview
import io.github.beppe2880.opencodemobile.core.domain.FileProgress
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFile
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFileAction
import io.github.beppe2880.opencodemobile.feature.files.player.PlayerStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FileViewerViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val files = FakeFiles()
    private val text = FileContent.Text("one\ntwo\n", 8, truncated = false)

    private val vcs = FakeVcs()
    private val settings = FakeSettings()
    private val changed = FileDiff("src/Main.kt", "modified", 1, 1, "@@ -1 +1 @@\n-a\n+b")

    private fun vm(target: FileTarget = FileTarget("/home/me/app", "/home/me/app/src/Main.kt")) =
        FileViewerViewModel(target, files, vcs, settings, main.testDispatcher)

    private fun changedVm(change: FileChangeKind = FileChangeKind.Modified) = vm(FileTarget("/home/me/app", "src/Main.kt", change))

    @Test
    fun `opens the file and shows its path inside the session folder`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        val vm = vm()
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(text, state.content)
        assertFalse(state.loading)
        assertEquals("Main.kt", state.name)
        assertEquals("src/Main.kt", state.displayPath)
        assertEquals(listOf("/home/me/app" to "/home/me/app/src/Main.kt"), files.reads)
    }

    @Test
    fun `a failed first read shows an error that retry clears`() = runTest(main.testDispatcher) {
        files.result = Result.failure(OpenCodeError.NotFound("File not found"))
        val vm = vm()
        advanceUntilIdle()
        assertNotNull(vm.state.value.error)

        files.result = Result.success(text)
        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()

        assertNull(vm.state.value.error)
        assertEquals(text, vm.state.value.content)
    }

    @Test
    fun `a failed reload keeps the file and reports it once`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        val vm = vm()
        advanceUntilIdle()

        files.result = Result.failure(OpenCodeError.Unreachable("down"))
        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()

        assertEquals(text, vm.state.value.content)
        assertNull(vm.state.value.error)
        assertEquals(true, vm.effect.first() is FileViewerEffect.ShowMessage)
    }

    @Test
    fun `wrapping is on by default and toggles`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(FileViewerEvent.ToggleWrap)
        assertFalse(vm.state.value.wrap)
    }

    @Test
    fun `an unchanged file has no switch and never asks for a diff`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        val vm = vm()
        advanceUntilIdle()

        assertEquals(listOf(FileView.Full), vm.state.value.views)
        assertEquals(FileView.Full, vm.state.value.view)
        assertEquals(0, vcs.asked.size)
    }

    @Test
    fun `a changed file opens on its diff and reads the file only when it is shown`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        vcs.result = Result.success(changed)
        val vm = changedVm()
        advanceUntilIdle()

        assertEquals(FileView.Diff, vm.state.value.view)
        assertEquals(FileChange("src/Main.kt", FileChangeKind.Modified, 1, 1), vm.state.value.diff?.change)
        assertEquals(3, vm.state.value.diff?.lines?.size)
        assertEquals(listOf("/home/me/app" to "src/Main.kt"), vcs.asked)
        assertTrue(files.reads.isEmpty())

        vm.onEvent(FileViewerEvent.ViewSelected(FileView.Full))
        advanceUntilIdle()
        assertEquals(text, vm.state.value.content)
        vm.onEvent(FileViewerEvent.ViewSelected(FileView.Diff))
        vm.onEvent(FileViewerEvent.ViewSelected(FileView.Full))
        advanceUntilIdle()
        // Both stay loaded.
        assertEquals(1, files.reads.size)
        assertEquals(1, vcs.asked.size)
    }

    @Test
    fun `the setting opens the full file first, with the diff one tap away`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        vcs.result = Result.success(changed)
        settings.settings.value = AppSettings(changedFileView = ChangedFileView.FullFile)
        val vm = changedVm()
        advanceUntilIdle()

        assertEquals(FileView.Full, vm.state.value.view)
        assertEquals(listOf(FileView.Diff, FileView.Full), vm.state.value.views)
        assertTrue(vcs.asked.isEmpty())

        vm.onEvent(FileViewerEvent.ViewSelected(FileView.Diff))
        advanceUntilIdle()
        assertNotNull(vm.state.value.diff)
    }

    @Test
    fun `a deleted file only has its diff, whatever the setting`() = runTest(main.testDispatcher) {
        vcs.result = Result.success(FileDiff("src/Main.kt", "deleted", 0, 1, "@@ -1 +0,0 @@\n-a"))
        settings.settings.value = AppSettings(changedFileView = ChangedFileView.FullFile)
        val vm = changedVm(FileChangeKind.Deleted)
        advanceUntilIdle()

        assertEquals(listOf(FileView.Diff), vm.state.value.views)
        assertEquals(FileChangeKind.Deleted, vm.state.value.diff?.change?.kind)
        assertTrue(files.reads.isEmpty())
    }

    @Test
    fun `without lines to compare the full file shows, with the reason`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        val header = "Index: src/Main.kt\n--- src/Main.kt\n+++ src/Main.kt\n"
        val reasons = listOf(
            FileDiff("src/Main.kt", "modified", 0, 0, header) to DiffProblem.NoLines,
            FileDiff("src/Main.kt", "modified", 900_000, 900_000, header) to DiffProblem.TooLarge,
            null to DiffProblem.NoChange,
        )
        for ((diff, reason) in reasons) {
            vcs.result = Result.success(diff)
            val vm = changedVm()
            advanceUntilIdle()

            assertEquals(reason, vm.state.value.diffProblem)
            assertEquals(listOf(FileView.Full), vm.state.value.views)
            assertEquals(text, vm.state.value.content)
        }
    }

    @Test
    fun `a deleted file without lines says why and reads nothing`() = runTest(main.testDispatcher) {
        vcs.result = Result.success(FileDiff("src/Main.kt", "deleted", 0, 0, ""))
        val vm = changedVm(FileChangeKind.Deleted)
        advanceUntilIdle()

        assertEquals(FileView.Diff, vm.state.value.view)
        assertEquals(DiffProblem.NoLines, vm.state.value.diffProblem)
        assertTrue(files.reads.isEmpty())
    }

    @Test
    fun `a diff that fails to load falls back to the file and comes back with a reload`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        vcs.result = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = changedVm()
        advanceUntilIdle()
        assertTrue(vm.state.value.diffProblem is DiffProblem.Failed)
        assertEquals(text, vm.state.value.content)

        vcs.result = Result.success(changed)
        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()

        assertNull(vm.state.value.diffProblem)
        assertEquals(FileView.Diff, vm.state.value.view)
    }

    @Test
    fun `offline neither the diff nor the file show, and retry reads both`() = runTest(main.testDispatcher) {
        files.result = Result.failure(OpenCodeError.Unreachable("down"))
        vcs.result = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = changedVm()
        advanceUntilIdle()
        assertNotNull(vm.state.value.error)
        assertFalse(vm.state.value.loading)

        files.result = Result.success(text)
        vcs.result = Result.success(changed)
        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()
        assertNotNull(vm.state.value.diff)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `reloading one view reads the other again when it is shown`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        vcs.result = Result.success(changed)
        val vm = changedVm()
        vm.onEvent(FileViewerEvent.ViewSelected(FileView.Full))
        advanceUntilIdle()

        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()
        assertNull(vm.state.value.diff)
        val asked = vcs.asked.size
        vm.onEvent(FileViewerEvent.ViewSelected(FileView.Diff))
        advanceUntilIdle()
        assertEquals(asked + 1, vcs.asked.size)

        // A failed reload keeps the diff.
        vcs.result = Result.failure(OpenCodeError.Unreachable("down"))
        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()
        assertNotNull(vm.state.value.diff)
        assertTrue(vm.effect.first() is FileViewerEffect.ShowMessage)
    }

    @Test
    fun `a PDF is downloaded whole and shared without a second download`() = runTest(main.testDispatcher) {
        files.copy = Result.success("ocmedia:application/pdf,/cache/1-8")
        val vm = vm(FileTarget("/home/me/app", "docs/menu.pdf"))
        advanceUntilIdle()

        assertEquals(LocalFile("menu.pdf", "application/pdf", "ocmedia:application/pdf,/cache/1-8"), vm.state.value.local)
        assertFalse(vm.state.value.loading)
        assertTrue(files.reads.isEmpty())
        vm.onEvent(FileViewerEvent.Export(MediaFileAction.Share))
        assertTrue(vm.effect.first() is FileViewerEffect.HandFile)
        assertEquals(1, files.copies.size)
    }

    @Test
    fun `a changed PDF opens on its pages, without a diff of its bytes`() = runTest(main.testDispatcher) {
        val vm = vm(FileTarget("/home/me/app", "docs/menu.pdf", FileChangeKind.Modified))
        advanceUntilIdle()

        assertEquals(listOf(FileView.Full), vm.state.value.views)
        assertNotNull(vm.state.value.local)
        assertTrue(vcs.asked.isEmpty())
        assertEquals(listOf(FileView.Diff), vm(FileTarget("/home/me/app", "docs/menu.pdf", FileChangeKind.Deleted)).state.value.views)
    }

    @Test
    fun `a file whose name hides that it is a PDF is previewed once the server tells its type`() = runTest(main.testDispatcher) {
        files.result = Result.success(FileContent.Binary("application/pdf", 8))
        files.copy = Result.success("ocmedia:application/pdf,/cache/1-8")
        val vm = vm(FileTarget("/home/me/app", "export"))
        advanceUntilIdle()

        assertEquals(FilePreview.Pdf, vm.state.value.preview)
        assertNotNull(vm.state.value.local)
    }

    @Test
    fun `a file of the chat opens from this device, and reload reads the server`() = runTest(main.testDispatcher) {
        val cached = "ocmedia:application/pdf,/cache/1-8"
        val vm = vm(FileTarget("/home/me/app", "docs/menu.pdf", content = cached, name = "menu.pdf"))
        advanceUntilIdle()
        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()

        assertEquals(listOf(cached, null), files.copies.map { it.second })
    }

    @Test
    fun `a PDF above the limit says its size and can still be shared`() = runTest(main.testDispatcher) {
        files.copy = Result.failure(OpenCodeError.TooLarge(300_000_000))
        val vm = vm(FileTarget("/home/me/app", "docs/menu.pdf"))
        advanceUntilIdle()
        assertEquals(300_000_000L, vm.state.value.tooLarge)
        assertNull(vm.state.value.error)

        files.copy = Result.success("ocmedia:application/pdf,/cache/1-8")
        vm.onEvent(FileViewerEvent.Export(MediaFileAction.Share))
        advanceUntilIdle()
        assertTrue(vm.effect.first() is FileViewerEffect.HandFile)
        assertEquals(FileRepository.MAX_SHARE_BYTES, files.copies.last().third)
    }

    @Test
    fun `sharing downloads the file once and hands it over`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(FileViewerEvent.Export(MediaFileAction.Share))
        assertEquals(MediaFileAction.Share, vm.state.value.export?.action)
        vm.onEvent(FileViewerEvent.Export(MediaFileAction.Save))
        advanceUntilIdle()

        assertNull(vm.state.value.export)
        assertEquals(FileViewerEffect.HandFile(MediaFile("Main.kt", "text/plain", "ocmedia:text/plain,/cache/1-8"), MediaFileAction.Share), vm.effect.first())
        assertEquals(listOf(Triple("/home/me/app/src/Main.kt", null, FileRepository.MAX_SHARE_BYTES)), files.copies)
    }

    @Test
    fun `a file that cannot be downloaded says so and stays on screen`() = runTest(main.testDispatcher) {
        files.result = Result.success(text)
        files.copy = Result.failure(OpenCodeError.TooLarge(900_000_000))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(FileViewerEvent.Export(MediaFileAction.Save))
        advanceUntilIdle()

        assertTrue(vm.effect.first() is FileViewerEffect.ShowMessage)
        assertNull(vm.state.value.export)
        assertEquals(text, vm.state.value.content)
    }

    @Test
    fun `lines are split without their breaks and a final newline adds none`() {
        assertEquals(listOf("a", "b"), splitLines(AnnotatedString("a\r\nb\n")).map { it.text })
        assertEquals(listOf("a", "", "b"), splitLines(AnnotatedString("a\n\nb")).map { it.text })
        assertEquals(listOf("only"), splitLines(AnnotatedString("only")).map { it.text })
    }

    private fun media(path: String, content: String? = null) = vm(FileTarget("/repo", path, content = content))

    @Test
    fun `a video is opened in pieces, without reading or copying it`() = runTest(main.testDispatcher) {
        val vm = media("out/demo.mp4")
        advanceUntilIdle()
        assertEquals(FilePreview.Video, vm.state.value.preview)
        assertEquals(files.reader, vm.state.value.reader)
        assertEquals(listOf<Any>("out/demo.mp4" to null), files.opened)
        assertTrue(files.reads.isEmpty() && files.copies.isEmpty())
    }

    @Test
    fun `audio read earlier by the chat plays from this device until it is reloaded`() = runTest(main.testDispatcher) {
        val vm = media("out/voice.mp3", content = "ocmedia:audio/mpeg,/cache/1-8")
        advanceUntilIdle()
        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()
        assertEquals(FilePreview.Audio, vm.state.value.preview)
        assertEquals(listOf<Any>("out/voice.mp3" to "ocmedia:audio/mpeg,/cache/1-8", "out/voice.mp3" to null), files.opened)
    }

    @Test
    fun `a file only the server knows to be a video is played too`() = runTest(main.testDispatcher) {
        files.result = Result.success(FileContent.Binary("video/x-ms-wmv", 9))
        val vm = media("out/old.wmv")
        advanceUntilIdle()
        assertEquals(FilePreview.Video, vm.state.value.preview)
        assertEquals(files.reader, vm.state.value.reader)
    }

    @Test
    fun `an unplayable file can still be shared`() = runTest(main.testDispatcher) {
        val vm = media("out/demo.mp4")
        advanceUntilIdle()
        vm.onEvent(FileViewerEvent.PlayerChanged(PlayerStatus.Unplayable))
        assertEquals(PlayerStatus.Unplayable, vm.state.value.player)
        vm.onEvent(FileViewerEvent.Export(MediaFileAction.Share))
        advanceUntilIdle()
        assertTrue(vm.effect.first() is FileViewerEffect.HandFile)
    }

    @Test
    fun `a connection lost while playing shows the error and reloading opens the file again`() = runTest(main.testDispatcher) {
        val vm = media("out/demo.mp4")
        advanceUntilIdle()
        vm.onEvent(FileViewerEvent.PlayerChanged(PlayerStatus.ReadFailed))
        assertNull(vm.state.value.reader)
        assertTrue(vm.state.value.error != null)
        vm.onEvent(FileViewerEvent.Reload)
        advanceUntilIdle()
        assertEquals(files.reader, vm.state.value.reader)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `a CSV file shows as a table and as text`() = runTest(main.testDispatcher) {
        files.bytes = "a,b\n1,2".encodeToByteArray()
        val vm = media("out/data.csv")
        advanceUntilIdle()
        assertEquals(listOf(listOf("a", "b"), listOf("1", "2")), vm.state.value.table?.rows)
        assertEquals("a,b\n1,2", (vm.state.value.content as FileContent.Text).text)
        vm.onEvent(FileViewerEvent.ShowTable(false))
        assertFalse(vm.state.value.asTable)
    }

    @Test
    fun `a changed CSV file keeps its diff`() = runTest(main.testDispatcher) {
        vcs.result = Result.success(changed)
        val vm = vm(FileTarget("/repo", "data.csv", FileChangeKind.Modified))
        advanceUntilIdle()
        assertEquals(listOf(FileView.Diff, FileView.Full), vm.state.value.views)
    }

    @Test
    fun `a damaged archive says so and can be opened in another app`() = runTest(main.testDispatcher) {
        files.bytes = ByteArray(500) { 3 }
        val vm = media("out/build.zip")
        advanceUntilIdle()
        assertTrue(vm.state.value.damaged)
        vm.onEvent(FileViewerEvent.Export(MediaFileAction.Open))
        advanceUntilIdle()
        assertEquals(MediaFileAction.Open, (vm.effect.first() as FileViewerEffect.HandFile).action)
    }

    @Test
    fun `without a system viewer a document is not downloaded until it is opened`() = runTest(main.testDispatcher) {
        val vm = media("out/report.docx")
        advanceUntilIdle()
        assertEquals(FilePreview.Document, vm.state.value.preview)
        assertNotNull(vm.state.value.reader)
        assertTrue(files.copies.isEmpty() && files.reads.isEmpty())
    }
}

private class FakeVcs : VcsRepository {
    var result: Result<FileDiff?> = Result.success(null)
    val asked = mutableListOf<Pair<String, String>>()
    override suspend fun branch(directory: String): Result<VcsBranch?> = Result.success(null)
    override suspend fun changedFiles(directory: String): Result<List<String>> = Result.success(emptyList())
    override suspend fun workingChanges(directory: String): Result<List<FileDiff>> = Result.success(emptyList())
    override suspend fun fileChanges(directory: String): Result<List<FileChange>> = Result.success(emptyList())
    override suspend fun fileDiff(directory: String, path: String): Result<FileDiff?> {
        asked += directory to path
        return result
    }
}

private class FakeSettings : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings())
    override suspend fun update(transform: (AppSettings) -> AppSettings) = settings.update(transform)
}

private class FakeFiles : FileRepository {
    override suspend fun list(directory: String, folder: String): Result<List<Nothing>> = error("Listing isn't used by the viewer")

    var result: Result<FileContent> = Result.success(FileContent.Text("", 0, truncated = false))
    val reads = mutableListOf<Pair<String, String>>()

    override suspend fun read(directory: String, path: String): Result<FileContent> {
        reads += directory to path
        return result
    }

    var copy: Result<String> = Result.success("ocmedia:text/plain,/cache/1-8")
    val copies = mutableListOf<Triple<String, String?, Long>>()

    override suspend fun localCopy(
        directory: String,
        path: String,
        content: String?,
        maxBytes: Long,
        onProgress: (FileProgress) -> Unit,
    ): Result<String> {
        copies += Triple(path, content, maxBytes)
        return copy
    }

    var bytes = ByteArray(9)
    val reader = object : FileReader {
        override val size get() = bytes.size.toLong()
        override val mime = ""
        override suspend fun read(position: Long, maxBytes: Int) =
            bytes.copyOfRange(position.toInt(), minOf(bytes.size.toLong(), position + maxBytes).toInt())
    }
    val opened = mutableListOf<Pair<String, String?>>()

    override suspend fun open(directory: String, path: String, content: String?): Result<FileReader> {
        opened += path to content
        return Result.success(reader)
    }
}
