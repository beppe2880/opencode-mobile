package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.window.Dialog
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Rule
import org.junit.Test

/**
 * A diff line of 351,000 characters (an inline SVG) closed the app when the changes sheet
 * measured it: "Can't represent a width of 728160 and height of 0 in Constraints".
 */
class DiffLongLineTest {
    @get:Rule val compose = createComposeRule()

    private val patch = listOf(
        "--- /dev/null",
        "+++ b/app.svg",
        "@@ -0,0 +1 @@",
        "+<svg xmlns=\"http://www.w3.org/2000/svg\"><path d=\"" + "M462 50C462 49 461 48 460 49Z".repeat(12_000) + "\"/></svg>",
        "",
    ).joinToString("\n")

    @Test
    fun aDiffWithAHugeLineShowsInAScrollingDialog() {
        compose.setContent {
            OcTheme {
                Dialog(onDismissRequest = {}) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        FileDiffView(
                            diff = FileDiff(path = "app.svg", status = "added", additions = 1, deletions = 0, patch = patch),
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
}
