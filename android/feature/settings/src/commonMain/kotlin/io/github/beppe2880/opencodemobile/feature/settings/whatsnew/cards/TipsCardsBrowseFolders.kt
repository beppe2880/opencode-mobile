package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_hidden_files
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_hidden_files_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_hidden_files_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_hidden_files_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_joined_folders_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_joined_folders_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_joined_folders_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** The cards of what Browse files lists and how; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsBrowseFolders: List<FeatureCard> = listOf(
    FeatureCard(
        id = "browse-files-hidden",
        version = "0.28.0",
        icon = Icons.Outlined.VisibilityOff,
        title = Res.string.tips_hidden_files_title,
        body = Res.string.tips_hidden_files_body,
        demoDescription = Res.string.tips_hidden_files_demo,
        author = "beppe2880",
        pullRequest = 547,
        demo = { HiddenFilesDemo(it) },
    ),
    FeatureCard(
        id = "browse-files-joined",
        version = "0.28.0",
        icon = Icons.Outlined.FolderOpen,
        title = Res.string.tips_joined_folders_title,
        body = Res.string.tips_joined_folders_body,
        demoDescription = Res.string.tips_joined_folders_demo,
        author = "beppe2880",
        pullRequest = 547,
        demo = { JoinedFoldersDemo(it) },
    ),
)

/** The toggle above the list is tapped: hidden and ignored entries join it, dimmed. */
@Composable
private fun HiddenFilesDemo(active: Boolean) {
    var shown by remember { mutableStateOf(true) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(
        active,
        finalFrame = {
            shown = true
            finger.hide()
        },
    ) {
        shown = false
        delay(1400)
        finger.show(targets.center("toggle") + Offset(0f, 160f))
        finger.moveTo(targets.center("toggle"))
        finger.tap()
        shown = true
        finger.hide()
        delay(2400)
    }
    Box(Modifier.fillMaxSize().then(targets.root())) {
        Column(Modifier.fillMaxWidth()) {
            DemoTopBar(title = stringResource(UiRes.string.oc_browse_files), subtitle = "shop")
            Text(
                stringResource(Res.string.settings_show_hidden_files),
                Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm).then(targets.target("toggle")),
                style = MaterialTheme.typography.labelMedium,
                color = OcTheme.colors.textAccent,
            )
            if (shown) Box(Modifier.alpha(DIMMED)) { DemoGitRow(Icons.Outlined.Folder, "node_modules") }
            DemoGitRow(Icons.Outlined.Folder, "src")
            if (shown) Box(Modifier.alpha(DIMMED)) { DemoGitRow(Icons.Outlined.Description, ".env") }
            DemoGitRow(Icons.AutoMirrored.Outlined.Article, "README.md")
        }
        finger.Draw()
    }
}

/** The joined row is tapped and opens its last folder, with the whole path above the list. */
@Composable
private fun JoinedFoldersDemo(active: Boolean) {
    var opened by remember { mutableStateOf(false) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(
        active,
        finalFrame = {
            opened = false
            finger.hide()
        },
    ) {
        opened = false
        delay(1200)
        finger.show(targets.center("folder") + Offset(0f, 160f))
        finger.moveTo(targets.center("folder"))
        finger.tap()
        finger.hide()
        opened = true
        delay(2400)
    }
    Box(Modifier.fillMaxSize().then(targets.root())) {
        Column(Modifier.fillMaxWidth()) {
            DemoTopBar(title = stringResource(UiRes.string.oc_browse_files), subtitle = "shop")
            if (opened) {
                Text(
                    "shop › src › main › kotlin",
                    Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
                    style = MaterialTheme.typography.labelLarge,
                    color = OcTheme.colors.textAccent,
                )
                DemoGitRow(Icons.Outlined.Code, "Cart.kt")
                DemoGitRow(Icons.Outlined.Code, "Checkout.kt")
            } else {
                Box(targets.target("folder")) { DemoGitRow(Icons.Outlined.Folder, "src/main/kotlin") }
                DemoGitRow(Icons.Outlined.Folder, "docs")
                DemoGitRow(Icons.AutoMirrored.Outlined.Article, "README.md")
            }
        }
        finger.Draw()
    }
}

private const val DIMMED = 0.55f
