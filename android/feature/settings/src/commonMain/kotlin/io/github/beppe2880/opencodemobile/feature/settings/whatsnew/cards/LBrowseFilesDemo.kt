package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
internal fun BrowseFilesDemo(active: Boolean) {
    var step by remember { mutableIntStateOf(0) }
    DemoLoop(active, finalFrame = { step = 2 }) {
        step = 0
        delay(1400)
        step = 1
        delay(1400)
        step = 2
        delay(2200)
    }

    val title = stringResource(UiRes.string.oc_browse_files)
    Column(Modifier.fillMaxWidth()) {
        DemoTopBar(
            title = if (step == 2) "Trail.md" else title,
            subtitle = if (step == 0) "field-notes" else "field-notes/docs",
        )
        when (step) {
            0 -> {
                DemoFileRow("docs", folder = true)
                DemoFileRow("README.md", folder = false)
            }
            1 -> DemoFileRow("Trail.md", folder = false)
            else -> Text(
                text = "1  # Atlas\n2\n3  docs/Trail.md",
                modifier = Modifier.padding(OcSpacing.lg),
                style = MaterialTheme.typography.bodyMedium,
                color = OcTheme.colors.textBase,
            )
        }
    }
}

@Composable
private fun DemoFileRow(name: String, folder: Boolean) {
    Row(Modifier.fillMaxWidth().padding(OcSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (folder) Icons.Outlined.Folder else Icons.Outlined.Description, contentDescription = null, tint = OcTheme.colors.iconBase)
        Text(name, Modifier.padding(start = OcSpacing.md), color = OcTheme.colors.textBase)
    }
    OcDivider()
}
