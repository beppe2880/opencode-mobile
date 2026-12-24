package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.Dialog
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.TextRole
import io.github.beppe2880.opencodemobile.core.ui.platform.TextClipboard
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTextSettings
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * A diff line of 351,000 characters (an inline SVG) closed the app when the changes sheet
 * measured it: "Can't represent a width of 728160 and height of 0 in Constraints".
 */
class DiffLongLineTest {
    @get:Rule val compose = createComposeRule()

    private val patch = patchOf("<svg xmlns=\"http://www.w3.org/2000/svg\"><path d=\"" + "M462 50C462 49 461 48 460 49Z".repeat(12_000) + "\"/></svg>")

    private fun patchOf(line: String) = listOf("--- /dev/null", "+++ b/app.svg", "@@ -0,0 +1 @@", "+$line", "").joinToString("\n")

    private fun diffOf(patch: String) = FileDiff(path = "app.svg", status = "added", additions = 1, deletions = 0, patch = patch)

    @Test
    fun aDiffWithAHugeLineShowsInAScrollingDialog() {
        compose.setContent {
            OcTheme {
                Dialog(onDismissRequest = {}) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        FileDiffView(
                            diff = diffOf(patch),
                            directory = "",
                            full = true,
                            onToggleFull = {},
                            marks = DiffLineMarks(selected = null, commented = emptySet(), onLine = {}),
                        )
                    }
                }
            }
        }

        compose.onNodeWithTag("chat_diff_line_app.svg_1").assertIsDisplayed()
        compose.onNodeWithText("app.svg").assertIsDisplayed()
    }

    /** Ideographs are two cells wide: the largest text and display size on a dense screen passed the limit again. */
    @Test
    fun aHugeLineOfWideCharactersShowsAtTheLargestText() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(5f, 2f)) {
                OcTheme(text = OcTextSettings(codeScale = TextRole.Code.range.endInclusive)) {
                    FileDiffView(diffOf(patchOf("漢".repeat(35_000))), directory = "", full = true, onToggleFull = {})
                }
            }
        }

        compose.onNodeWithText("app.svg").assertIsDisplayed()
    }

    @Test
    fun theFullTextOfAShortenedLineCanBeCopied() {
        var copied: String? = null
        val clipboard = object : TextClipboard {
            override suspend fun getText() = copied
            override suspend fun setText(text: String) {
                copied = text
            }
        }
        compose.setContent {
            OcTheme {
                FileDiffView(diffOf(patch), directory = "", full = true, onToggleFull = {}, clipboard = clipboard)
            }
        }

        compose.onNodeWithTag("chat_diff_copy_app.svg").performClick()
        compose.waitForIdle()
        assertEquals(patch, copied)
    }

    @Test
    fun aDiffWithoutShortenedLinesOffersNoCopy() {
        compose.setContent {
            OcTheme {
                FileDiffView(diffOf(patchOf("<svg/>")), directory = "", full = true, onToggleFull = {})
            }
        }

        compose.onNodeWithTag("chat_diff_copy_app.svg").assertDoesNotExist()
    }
}
