package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineKind
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineRow
import io.github.beppe2880.opencodemobile.core.ui.diff.UnifiedDiff
import io.github.beppe2880.opencodemobile.core.ui.diff.numberWidth
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_changed_files_diff
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_changed_files_full
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_file_diffs_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_file_diffs_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_file_diffs_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** The card of the diffs in Browse files; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsFileDiffs: List<FeatureCard> = listOf(
    FeatureCard(
        id = "browse-files-diff",
        version = "0.28.0",
        icon = Icons.Outlined.Difference,
        title = Res.string.tips_file_diffs_title,
        body = Res.string.tips_file_diffs_body,
        demoDescription = Res.string.tips_file_diffs_demo,
        author = "beppe2880",
        pullRequest = 517,
        demo = { FileDiffsDemo(it) },
    ),
)

private const val STEP_FOLDER = 0
private const val STEP_DIFF = 1
private const val STEP_FULL = 2

private val demoDiff = UnifiedDiff.parse(
    """
    @@ -1,5 +1,6 @@
     class Cart {
    -    val total = sum()
    +    val discount = 5
    +    val total = sum() - discount
         val items = list()
     }
    """.trimIndent(),
)

/** Cart.kt is tapped in the folder and opens on its diff; the switch then shows the full file. */
@Composable
private fun FileDiffsDemo(active: Boolean) {
    var step by remember { mutableIntStateOf(STEP_DIFF) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(
        active,
        finalFrame = {
            step = STEP_DIFF
            finger.hide()
        },
    ) {
        step = STEP_FOLDER
        delay(900)
        finger.show(targets.center("file") + Offset(0f, 160f))
        finger.moveTo(targets.center("file"))
        finger.tap()
        finger.hide()
        step = STEP_DIFF
        delay(1800)
        // The switch splits the width in two halves.
        targets.bounds("switch")?.let { switch ->
            val full = Offset(switch.left + switch.width * 0.75f, switch.center.y)
            finger.show(full + Offset(0f, 160f))
            finger.moveTo(full)
            finger.tap()
            finger.hide()
        }
        step = STEP_FULL
        delay(2200)
    }
    Box(Modifier.fillMaxSize().then(targets.root())) {
        if (step == STEP_FOLDER) {
            Column(Modifier.fillMaxWidth()) {
                DemoTopBar(title = stringResource(UiRes.string.oc_browse_files), subtitle = "shop/src")
                Box(targets.target("file")) { DemoGitRow(Icons.Outlined.Code, "Cart.kt", stats = 2 to 1) }
                DemoGitRow(Icons.Outlined.Code, "Checkout.kt")
                DemoGitRow(Icons.AutoMirrored.Outlined.Article, "README.md")
            }
        } else {
            DemoFile(step, targets)
        }
        finger.Draw()
    }
}

@Composable
private fun DemoFile(step: Int, targets: DemoTargets) {
    val c = OcTheme.colors
    Column(Modifier.fillMaxSize().background(c.bgBase)) {
        DemoTopBar(title = "Cart.kt", subtitle = "src/Cart.kt")
        OcSegmentedControl(
            segments = listOf(
                OcSegment(STEP_DIFF, stringResource(Res.string.settings_changed_files_diff), "tips_file_diffs_diff"),
                OcSegment(STEP_FULL, stringResource(Res.string.settings_changed_files_full), "tips_file_diffs_full"),
            ),
            selected = step,
            onSelect = {},
            modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm).then(targets.target("switch")),
        )
        if (step == STEP_DIFF) {
            val numberWidth = demoDiff.numberWidth()
            demoDiff.forEach { DiffLineRow(it, numberWidth, c) }
        } else {
            demoDiff.filter { it.kind != DiffLineKind.Hunk && it.newLine != null }.forEach { line ->
                Text(
                    text = "${line.newLine}  ${line.text}",
                    style = OcTheme.code.codeSmall,
                    color = c.textBase,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = OcSpacing.sm, vertical = 1.dp),
                )
            }
        }
    }
}
