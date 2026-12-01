package com.selios.reend.components.content

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndCodeBlockTest {

    private fun roundTrip(code: String, language: String): String =
        tokenizeReEndCode(code, language).joinToString(separator = "") { it.text }

    private fun kindOf(code: String, language: String, text: String): ReEndCodeTokenKind =
        tokenizeReEndCode(code, language)
            .first { it.text == text }
            .kind

    @Test
    fun `language keys are normalized`() {
        assertEquals("tsx", reEndCodeLanguageKey(" TSX "))
        assertEquals("plaintext", reEndCodeLanguageKey(""))
        assertEquals("kotlin", reEndCodeLanguageKey("Kotlin"))
    }

    @Test
    fun `language labels match the web header`() {
        assertEquals("TSX", reEndCodeLanguageLabel("tsx"))
        assertEquals("TS", reEndCodeLanguageLabel("typescript"))
        assertEquals("JS", reEndCodeLanguageLabel("js"))
        assertEquals("KOTLIN", reEndCodeLanguageLabel("kt"))
        assertEquals("BASH", reEndCodeLanguageLabel("sh"))
        assertEquals("HTML", reEndCodeLanguageLabel("html"))
        assertEquals("XML", reEndCodeLanguageLabel("xml"))
        assertEquals("JSON", reEndCodeLanguageLabel("json"))
        assertEquals("TEXT", reEndCodeLanguageLabel(""))
        assertEquals("RUST", reEndCodeLanguageLabel("rust"))
    }

    @Test
    fun `tokenizer preserves every character for every language`() {
        val samples = listOf(
            "tsx" to "import { Button } from 'endfield-ui';\n\nconst App = () => (\n  <Button variant=\"primary\">DEPLOY</Button>\n)",
            "kotlin" to "fun main() {\n    val x = \"hello\" // greeting\n}",
            "css" to ":root {\n  --brand: #FFD429;\n  color: var(--brand);\n}",
            "xml" to "<!-- header -->\n<item id=\"1\">value</item>",
            "bash" to "$ npm install endfield-ui\n✓ Project created\n# done\n",
            "json" to "{\"name\": \"reend\", \"ok\": true, \"n\": 3}",
            "plaintext" to "just some text\nwith lines",
        )

        samples.forEach { (language, code) ->
            assertEquals(code, roundTrip(code, language))
        }
    }

    @Test
    fun `tsx keywords strings types and props are classified`() {
        val code = """
            import { Button } from 'endfield-ui';
            // deploy
            const App = () => <Button variant="primary">DEPLOY</Button>
        """.trimIndent()

        assertEquals(ReEndCodeTokenKind.Keyword, kindOf(code, "tsx", "import"))
        assertEquals(ReEndCodeTokenKind.Keyword, kindOf(code, "tsx", "from"))
        assertEquals(ReEndCodeTokenKind.Keyword, kindOf(code, "tsx", "const"))
        assertEquals(ReEndCodeTokenKind.String, kindOf(code, "tsx", "'endfield-ui'"))
        assertEquals(ReEndCodeTokenKind.Comment, kindOf(code, "tsx", "// deploy"))
        assertEquals(ReEndCodeTokenKind.Function, kindOf(code, "tsx", "App"))
        assertEquals(ReEndCodeTokenKind.Type, kindOf(code, "tsx", "Button"))
        assertEquals(ReEndCodeTokenKind.Function, kindOf(code, "tsx", "variant"))
        assertEquals(ReEndCodeTokenKind.String, kindOf(code, "tsx", "\"primary\""))
    }

    @Test
    fun `kotlin and css tokens are classified`() {
        val kotlin = "fun main() { val x = 1 }"
        assertEquals(ReEndCodeTokenKind.Keyword, kindOf(kotlin, "kotlin", "fun"))
        assertEquals(ReEndCodeTokenKind.Function, kindOf(kotlin, "kotlin", "main"))

        val css = ":root { --brand: #FFD429; color: var(--brand); }"
        assertEquals(ReEndCodeTokenKind.Function, kindOf(css, "css", "--brand"))
        assertEquals(ReEndCodeTokenKind.String, kindOf(css, "css", "#FFD429"))
        assertEquals(ReEndCodeTokenKind.Function, kindOf(css, "css", "color"))
    }

    @Test
    fun `bash prompt output and comments are classified`() {
        val code = "$ npm install endfield-ui\n✓ Project created\n# done"
        assertEquals(ReEndCodeTokenKind.Function, kindOf(code, "bash", "npm"))
        assertEquals(ReEndCodeTokenKind.Comment, kindOf(code, "bash", "# done"))
        assertTrue(
            tokenizeReEndCode(code, "bash")
                .any { it.text.contains("$") && it.kind == ReEndCodeTokenKind.Default },
        )
    }

    @Test
    fun `xml tags are types and comments are comments`() {
        val code = "<!-- head -->\n<item id=\"1\">value</item>"
        assertEquals(ReEndCodeTokenKind.Comment, kindOf(code, "xml", "<!-- head -->"))
        assertEquals(ReEndCodeTokenKind.Type, kindOf(code, "xml", "item"))
        assertEquals(ReEndCodeTokenKind.String, kindOf(code, "xml", "\"1\""))
    }

    @Test
    fun `json keywords and strings are classified`() {
        val code = "{\"name\": \"reend\", \"ok\": true}"
        assertEquals(ReEndCodeTokenKind.String, kindOf(code, "json", "\"name\""))
        assertEquals(ReEndCodeTokenKind.Keyword, kindOf(code, "json", "true"))
    }

    @Test
    fun `line count and gutter include a trailing empty line`() {
        assertEquals(1, reEndCodeLineCount(""))
        assertEquals(1, reEndCodeLineCount("one"))
        assertEquals(3, reEndCodeLineCount("one\ntwo\nthree"))
        assertEquals(3, reEndCodeLineCount("one\ntwo\n"))
        assertEquals("1\n2\n3", reEndCodeLineNumbers("a\nb\nc"))
        assertEquals("1", reEndCodeLineNumbers(""))
    }

    @Test
    fun `annotated string preserves the original code`() {
        val code = "const x = 'y';\n// z"
        val colors = ReEndCodeBlockColors(
            keyword = Color.Blue,
            string = Color.Green,
            function = Color.Yellow,
            operator = Color.Red,
            type = Color.Cyan,
            comment = Color.Gray,
            default = Color.White,
            warning = Color.Magenta,
        )
        val annotated = reEndCodeAnnotatedString(tokenizeReEndCode(code, "tsx"), colors)
        assertEquals(code, annotated.text)
        assertTrue(annotated.spanStyles.isNotEmpty())
    }

    @Test
    fun `terminal line tones follow the console semantics`() {
        assertEquals(ReEndTerminalLineTone.Prompt, reEndTerminalLineTone("\$ npm install"))
        assertEquals(ReEndTerminalLineTone.Success, reEndTerminalLineTone("✓ Project created"))
        assertEquals(ReEndTerminalLineTone.Success, reEndTerminalLineTone("success: done"))
        assertEquals(ReEndTerminalLineTone.Error, reEndTerminalLineTone("✗ Deploy failed"))
        assertEquals(ReEndTerminalLineTone.Error, reEndTerminalLineTone("error: timeout"))
        assertEquals(ReEndTerminalLineTone.Warning, reEndTerminalLineTone("⚠ Disk almost full"))
        assertEquals(ReEndTerminalLineTone.Info, reEndTerminalLineTone("info: 3 tasks queued"))
        assertEquals(ReEndTerminalLineTone.Default, reEndTerminalLineTone("Creating project..."))
        assertEquals(ReEndTerminalLineTone.Default, reEndTerminalLineTone(""))
    }

    @Test
    fun `terminal tokenizer preserves every character`() {
        val code = "\$ npm install endfield-ui\nCreating project...\n✓ Project created\n⚠ Review config\n✗ Build failed\ninfo: done\n"
        assertEquals(code, tokenizeReEndTerminal(code).joinToString("") { it.text })
    }

    @Test
    fun `terminal prompt colors the command green and the rest muted`() {
        val tokens = tokenizeReEndTerminal("\$ endfield init my-project")
        assertEquals(ReEndCodeTokenKind.Comment, tokens.first { it.text.startsWith("\$") }.kind)
        assertEquals(ReEndCodeTokenKind.String, tokens.first { it.text == "endfield" }.kind)
        assertEquals(
            ReEndCodeTokenKind.Comment,
            tokens.first { it.text.contains("init my-project") }.kind,
        )
    }

    @Test
    fun `terminal output lines use their semantic token kind`() {
        val tokens = tokenizeReEndTerminal(
            "✓ Project created\n✗ Build failed\n⚠ Review config\ninfo: done\nplain output",
        )
        assertEquals(ReEndCodeTokenKind.String, tokens.first { it.text.startsWith("✓") }.kind)
        assertEquals(ReEndCodeTokenKind.Operator, tokens.first { it.text.startsWith("✗") }.kind)
        assertEquals(ReEndCodeTokenKind.Warning, tokens.first { it.text.startsWith("⚠") }.kind)
        assertEquals(ReEndCodeTokenKind.Keyword, tokens.first { it.text.startsWith("info:") }.kind)
        assertEquals(ReEndCodeTokenKind.Comment, tokens.first { it.text == "plain output" }.kind)
    }
}
