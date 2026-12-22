package io.github.beppe2880.opencodemobile.core.ui.diff

import io.github.beppe2880.opencodemobile.core.ui.text.LINE_CUT_MARK
import io.github.beppe2880.opencodemobile.core.ui.text.MAX_UNWRAPPED_LINE_CHARS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A session diff that added an inline SVG icon on one line of 351,000 characters crashed the
 * changes sheet: the diff column measured that line ("Can't represent a width of 728160 and
 * height of 0 in Constraints").
 */
class DiffLongLinesTest {
    @Test
    fun aLineOfAnInlineSvgIsCutBeforeItIsDrawn() {
        val lines = UnifiedDiff.parse(LongLineDiff.PATCH)
        val added = lines.single { it.kind == DiffLineKind.Added }

        assertTrue(added.text.length > 300_000)
        val content = diffLineContent(added)
        assertEquals(MAX_UNWRAPPED_LINE_CHARS + LINE_CUT_MARK.length, content.length)
        assertTrue(content.startsWith("<svg xmlns="))
    }

    @Test
    fun shortLinesAreDrawnWhole() {
        val line = DiffLine(DiffLineKind.Context, 1, 1, "\tval a = 1")
        assertEquals("    val a = 1", diffLineContent(line))
    }

    @Test
    fun theRoomOfALineCountsItsNumbersMarkerAndWideCharacters() {
        // "10 11  + ab"
        assertEquals(11, diffLineColumns(DiffLine(DiffLineKind.Added, 10, 11, "ab"), numberWidth = 2))
        assertEquals(13, diffLineColumns(DiffLine(DiffLineKind.Added, 10, 11, "変更"), numberWidth = 2))
        assertEquals(6, diffLineColumns(DiffLine(DiffLineKind.Hunk, null, null, "@@ -1 "), numberWidth = 2))
    }
}

/** Sanitized shape of the diff that crashed: a new file holding one huge line, without a final newline. */
internal object LongLineDiff {
    const val PATH = "bin/ec/squashfs-root/usr/share/icons/hicolor/scalable/apps/app.svg"

    val PATCH = listOf(
        "diff --git a/$PATH b/$PATH",
        "new file mode 100644",
        "index 0000000..150ac8f",
        "--- /dev/null",
        "+++ b/$PATH",
        "@@ -0,0 +1 @@",
        "+<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 512 512\"><g><path d=\"" +
            "M462 50C462 49 461 48 460 49C460 49 461 51 461 51Z".repeat(7_000) + "\"/></g></svg>",
        "\\ No newline at end of file",
        "",
    ).joinToString("\n")
}
