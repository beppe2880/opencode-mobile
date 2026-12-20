package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.markdown.rememberMarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_copy_image
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_dark
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_light
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_png
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_save_file
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_save_gallery
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_saved_gallery
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_share
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_svg
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoAssistantText
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

private const val EXPORT_REPLY = "```mermaid\n" +
    "flowchart LR\n" +
    "    A[Diagram] --> B[PNG]\n" +
    "    A --> C[SVG]\n" +
    "```"

/** A diagram's export sheet: dark colors are picked, then the PNG is saved to the gallery. */
@Composable
internal fun MermaidExportDemo(active: Boolean) {
    val c = OcTheme.colors
    val cache = rememberMarkdownCache()
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var sheet by remember { mutableStateOf(true) }
    var dark by remember { mutableStateOf(true) }
    var saved by remember { mutableStateOf(true) }
    DemoLoop(
        active,
        finalFrame = {
            sheet = true
            dark = true
            saved = true
            finger.hide()
        },
    ) {
        sheet = false
        dark = false
        saved = false
        finger.hide()
        delay(900)
        sheet = true
        delay(700)
        val chip = targets.center("dark")
        finger.show(chip + Offset(0f, 80f))
        finger.moveTo(chip)
        finger.tap()
        dark = true
        delay(500)
        finger.moveTo(targets.center("save"))
        finger.tap()
        saved = true
        delay(400)
        finger.hide()
        delay(2200)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgDeep)) {
        Column(Modifier.fillMaxSize().padding(OcSpacing.md)) {
            DemoAssistantText("demo-mermaid-export", EXPORT_REPLY, cache)
        }
        AnimatedVisibility(
            visible = sheet,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(c.bgBase, RoundedCornerShape(topStart = OcRadius.sheet, topEnd = OcRadius.sheet))
                    .padding(OcSpacing.md),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                Text(stringResource(UiRes.string.oc_mermaid_export), style = MaterialTheme.typography.titleSmall, color = c.textBase)
                Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    DemoPill(UiRes.string.oc_mermaid_export_light, Icons.Outlined.LightMode, selected = !dark)
                    DemoPill(UiRes.string.oc_mermaid_export_dark, Icons.Outlined.DarkMode, selected = dark, Modifier.then(targets.target("dark")))
                }
                DemoSection(UiRes.string.oc_mermaid_export_png)
                Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    DemoPill(UiRes.string.oc_mermaid_export_share, Icons.Outlined.Share)
                    DemoPill(UiRes.string.oc_mermaid_export_save_gallery, Icons.Outlined.SaveAlt, modifier = Modifier.then(targets.target("save")))
                    DemoPill(UiRes.string.oc_mermaid_export_copy_image, Icons.Outlined.ContentCopy)
                }
                DemoSection(UiRes.string.oc_mermaid_export_svg)
                Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    DemoPill(UiRes.string.oc_mermaid_export_share, Icons.Outlined.Share)
                    DemoPill(UiRes.string.oc_mermaid_export_save_file, Icons.Outlined.SaveAlt)
                }
                Text(
                    if (saved) stringResource(UiRes.string.oc_mermaid_export_saved_gallery) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                )
            }
        }
        finger.Draw()
    }
}

@Composable
private fun DemoSection(title: StringResource) {
    Text(stringResource(title), style = MaterialTheme.typography.labelSmall, color = OcTheme.colors.textMuted, modifier = Modifier.padding(top = OcSpacing.xxs))
}

@Composable
private fun DemoPill(label: StringResource, icon: ImageVector, selected: Boolean = false, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    Row(
        modifier
            .background(if (selected) c.layer03 else c.bgBase, shape)
            .border(1.dp, if (selected) c.textAccent else c.borderStrong, shape)
            .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Icon(icon, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(14.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = c.textBase, maxLines = 1)
    }
}
