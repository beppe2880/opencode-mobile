package io.github.beppe2880.opencodemobile.core.ui.markdown

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MermaidFenceTest {
    @Test
    fun aClosedMermaidFenceIsADiagram() {
        val fence = mermaidFenceOf("```mermaid\nflowchart LR\n  A --> B\n```")
        assertEquals(MermaidFence("flowchart LR\n  A --> B", closed = true), fence)
        assertEquals("flowchart", fence?.type)
    }

    @Test
    fun mmdTildesAndUpperCaseAreMermaidToo() {
        assertEquals(MermaidFence("graph TD", closed = true), mermaidFenceOf("~~~mmd\ngraph TD\n~~~\n"))
        assertEquals(MermaidFence("graph TD", closed = true), mermaidFenceOf("```Mermaid {.diagram}\ngraph TD\n```"))
    }

    @Test
    fun otherLanguagesAndPlainFencesAreLeftAlone() {
        assertNull(mermaidFenceOf("```kotlin\nval a = 1\n```"))
        assertNull(mermaidFenceOf("```\nflowchart LR\n```"))
        assertNull(mermaidFenceOf("```mermaidx\nflowchart LR\n```"))
        assertNull(mermaidFenceOf("    ```mermaid\nflowchart LR\n```"))
    }

    @Test
    fun aStreamingFenceIsNotClosedYet() {
        assertEquals(MermaidFence("sequenceDiagram\n  A->>B: hi", closed = false), mermaidFenceOf("```mermaid\nsequenceDiagram\n  A->>B: hi\n"))
        assertFalse(mermaidFenceOf("```mermaid")!!.closed)
        // A closing fence still arriving, or shorter than the opening one, does not close it.
        assertFalse(mermaidFenceOf("```mermaid\ngraph TD\n``")!!.closed)
        assertFalse(mermaidFenceOf("````mermaid\ngraph TD\n```")!!.closed)
        assertFalse(mermaidFenceOf("~~~mermaid\ngraph TD\n```")!!.closed)
    }

    @Test
    fun anIndentedFenceLosesItsIndentation() {
        val fence = mermaidFenceOf("  ```mermaid\n  graph TD\n    A --> B\n  ```")
        assertEquals(MermaidFence("graph TD\n  A --> B", closed = true), fence)
    }

    @Test
    fun theTypeSkipsCommentsAndFrontMatter() {
        val source = "---\ntitle: Flow\n---\n%% a comment\n\nsequenceDiagram\n  A->>B: hi"
        assertEquals("sequenceDiagram", MermaidFence(source, closed = true).type)
        assertEquals("pie", MermaidFence("pie title Pets", closed = true).type)
        assertEquals("", MermaidFence("", closed = true).type)
    }

    @Test
    fun theBlockShowsCodeUntilTheDiagramIsReady() {
        assertEquals(MermaidView.Streaming, mermaidView(closed = false, showCode = false, rendered = true))
        assertEquals(MermaidView.Rendering, mermaidView(closed = true, showCode = false, rendered = null))
        assertEquals(MermaidView.Rendering, mermaidView(closed = true, showCode = true, rendered = null))
        assertEquals(MermaidView.Failed, mermaidView(closed = true, showCode = false, rendered = false))
        assertEquals(MermaidView.Diagram, mermaidView(closed = true, showCode = false, rendered = true))
        assertEquals(MermaidView.Code, mermaidView(closed = true, showCode = true, rendered = true))
    }

    @Test
    fun jsonStringsEscapeWhatWouldBreakTheScript() {
        assertEquals("\"a\\\"b\\\\c\\nd\\u0001\\u2028\"", jsonString("a\"b\\c\nd\u0001\u2028"))
        assertTrue(jsonString("</script>").contains("</script>"))
    }

    @Test
    fun fencesOfOtherLanguagesKeepTheirSource() {
        assertEquals(FencedBlock("opencode-mobile-settings", "{\"a\": 1}", closed = true), fencedBlockOf("```opencode-mobile-settings\n{\"a\": 1}\n```"))
        assertEquals(FencedBlock("opencode-mobile-settings", "{", closed = false), fencedBlockOf("```opencode-mobile-settings\n{"))
        assertNull(mermaidFenceOf("```opencode-mobile-settings\n{}\n```"))
    }
}
