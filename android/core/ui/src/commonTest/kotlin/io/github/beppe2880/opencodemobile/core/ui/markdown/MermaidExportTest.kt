package io.github.beppe2880.opencodemobile.core.ui.markdown

import io.github.beppe2880.opencodemobile.core.ui.platform.ExportFile
import io.github.beppe2880.opencodemobile.core.ui.platform.FileExport
import io.github.beppe2880.opencodemobile.core.ui.theme.OcDarkColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcLightColors
import io.github.beppe2880.opencodemobile.core.ui.theme.ocColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration

private class FakeExportPage(val listener: MermaidPageListener) : MermaidPage {
    val scripts = mutableListOf<String>()

    override fun evaluate(script: String) {
        scripts += script
    }

    override fun destroy() = Unit

    val lastId: String get() = Regex("""oc(?:Render|Export)\("(\d+)"""").find(scripts.last())!!.groupValues[1]
}

private class FakeFiles(override val canSave: Boolean = true, private val saves: Boolean = true) : FileExport {
    val calls = mutableListOf<Pair<String, ExportFile>>()

    override suspend fun share(files: List<ExportFile>) {
        calls += "share" to files.single()
    }

    override suspend fun copyImage(file: ExportFile) {
        calls += "copy" to file
    }

    override suspend fun saveToGallery(file: ExportFile): Boolean {
        calls += "gallery" to file
        return saves
    }

    override suspend fun saveFile(file: ExportFile): Boolean {
        calls += "file" to file
        return saves
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MermaidExportTest {
    @Test
    fun anExportAsksThePageForTheFormatAndTheBackground() = runTest {
        lateinit var page: FakeExportPage
        val session = MermaidPageSession({ FakeExportPage(it).also { created -> page = created } })
        session.onReady()
        val svg = async { session.export(MermaidExportRequest("graph TD", "{}", MermaidExportFormat.Svg, background = null)) }
        runCurrent()
        assertTrue(page.scripts.last().startsWith("window.ocExport(\"1\", \"graph TD\", {}, \"svg\", 4.0, null,"), page.scripts.last())
        session.onDone("1", "<svg/>", "1")
        assertEquals("<svg/>", svg.await()!!.data)

        val png = async { session.export(MermaidExportRequest("graph TD", "{}", MermaidExportFormat.Png, background = "#101010")) }
        runCurrent()
        assertTrue(page.scripts.last().startsWith("window.ocExport(\"2\", \"graph TD\", {}, \"png\", 4.0, \"#101010\","), page.scripts.last())
        session.onFail("2", "Parse error")
        assertNull(png.await())
    }

    @Test
    fun theRendererTurnsTheAnswerIntoFileBytesWithoutCachingIt() = runTest {
        val pages = mutableListOf<FakeExportPage>()
        // The bytes are decoded on a real thread, while virtual time runs on: the page must not close meanwhile.
        val renderer = MermaidRenderer({ FakeExportPage(it).also { page -> pages += page } }, backgroundScope, idleTimeout = Duration.INFINITE)
        val request = MermaidExportRequest("graph TD", "{}", MermaidExportFormat.Png, background = null)
        val first = async { renderer.export(request) }
        runCurrent()
        pages.single().listener.onReady()
        runCurrent()
        pages.single().listener.onDone(pages.single().lastId, Base64.encode(byteArrayOf(1, 2, 3)), "4")
        assertContentEquals(byteArrayOf(1, 2, 3), first.await())

        val second = async { renderer.export(request) }
        runCurrent()
        assertEquals(2, pages.single().scripts.size, "Every export draws the file again on the same page")
        pages.single().listener.onFail(pages.single().lastId, "x")
        assertNull(second.await())
    }

    @Test
    fun exportBytesDecodeThePngAndKeepTheSvgDocument() {
        assertContentEquals(byteArrayOf(9, 8), exportBytes(MermaidExportFormat.Png, Base64.encode(byteArrayOf(9, 8))))
        assertNull(exportBytes(MermaidExportFormat.Png, "not base64!"))
        assertNull(exportBytes(MermaidExportFormat.Png, ""))
        val svg = "<?xml version=\"1.0\"?>\n<svg xmlns=\"http://www.w3.org/2000/svg\"><text>é</text></svg>"
        assertEquals(svg, exportBytes(MermaidExportFormat.Svg, svg)!!.decodeToString())
        assertNull(exportBytes(MermaidExportFormat.Svg, "nothing"))
    }

    @Test
    fun exportNamesUseTheDiagramType() {
        assertEquals("mermaid-flowchart.png", mermaidExportName("flowchart", MermaidExportFormat.Png))
        assertEquals("mermaid-sequenceDiagram.svg", mermaidExportName("sequenceDiagram", MermaidExportFormat.Svg))
        assertEquals("mermaid-etc.png", mermaidExportName("../etc", MermaidExportFormat.Png))
        assertEquals("mermaid.svg", mermaidExportName("", MermaidExportFormat.Svg))
    }

    @Test
    fun exportColorsKeepTheThemeInItsModeAndUseTheAppPaletteOtherwise() {
        val themed = ocColors("catppuccin", dark = true)
        assertSame(themed, mermaidExportColors(themed, dark = themed.isDark))
        assertSame(OcLightColors, mermaidExportColors(OcDarkColors, dark = false))
        assertSame(OcDarkColors, mermaidExportColors(OcLightColors, dark = true))
    }

    @Test
    fun theBackgroundIsTheDiagramsUnlessTransparent() {
        val dark = mermaidExportRequest("graph TD", MermaidExportFormat.Png, OcDarkColors, transparent = false)
        assertEquals(cssColor(mermaidBackground(OcDarkColors)), dark.background)
        assertEquals(mermaidConfig(OcDarkColors), dark.theme)
        assertEquals(EXPORT_SCALE, dark.scale)
        assertNull(mermaidExportRequest("graph TD", MermaidExportFormat.Svg, OcLightColors, transparent = true).background)
        assertEquals("#ff0080", cssColor(androidx.compose.ui.graphics.Color(0xFFFF0080)))
    }

    @Test
    fun actionsHandTheFileToTheirDestination() = runTest {
        val files = FakeFiles()
        val requests = mutableListOf<MermaidExportRequest>()
        val copied = mutableListOf<String>()
        suspend fun run(action: MermaidExportAction) = runMermaidExport(
            action,
            "graph TD",
            "graph",
            OcLightColors,
            transparent = false,
            draw = { requests += it; byteArrayOf(1) },
            files = files,
            copyText = { copied += it },
        )
        assertEquals(MermaidExportOutcome.Shared, run(MermaidExportAction.SharePng))
        assertEquals(MermaidExportOutcome.SavedToGallery, run(MermaidExportAction.SavePng))
        assertEquals(MermaidExportOutcome.ImageCopied, run(MermaidExportAction.CopyPng))
        assertEquals(MermaidExportOutcome.Shared, run(MermaidExportAction.ShareSvg))
        assertEquals(MermaidExportOutcome.Saved, run(MermaidExportAction.SaveSvg))
        assertEquals(MermaidExportOutcome.CodeCopied, run(MermaidExportAction.CopyCode))
        assertEquals(listOf("share", "gallery", "copy", "share", "file"), files.calls.map { it.first })
        assertEquals(
            listOf("mermaid-graph.png", "mermaid-graph.png", "mermaid-graph.png", "mermaid-graph.svg", "mermaid-graph.svg"),
            files.calls.map { it.second.name },
        )
        assertEquals(listOf("image/png", "image/svg+xml"), files.calls.map { it.second.mime }.distinct())
        assertEquals(5, requests.size, "Copying the code draws nothing")
        assertEquals(listOf("graph TD"), copied)
    }

    @Test
    fun aCancelledSaveOrAnUndrawableDiagramSaysSo() = runTest {
        val files = FakeFiles(saves = false)
        val cancelled = runMermaidExport(MermaidExportAction.SaveSvg, "x", "x", OcLightColors, false, { byteArrayOf(1) }, files, {})
        assertEquals(MermaidExportOutcome.Cancelled, cancelled)
        val failed = runMermaidExport(MermaidExportAction.CopyPng, "x", "x", OcLightColors, false, { null }, files, {})
        assertEquals(MermaidExportOutcome.Failed, failed)
        assertEquals(listOf("file"), files.calls.map { it.first })
    }
}
