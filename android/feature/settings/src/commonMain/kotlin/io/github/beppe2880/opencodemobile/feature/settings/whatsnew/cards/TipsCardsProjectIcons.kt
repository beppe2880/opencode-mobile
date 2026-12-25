package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Interests
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.ProjectIcon
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_project_icons_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_project_icons_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_project_icons_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay

/** The card of the project icons; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsProjectIcons: List<FeatureCard> = listOf(
    FeatureCard(
        id = "project-icons",
        version = "0.28.0",
        icon = Icons.Outlined.Interests,
        title = Res.string.tips_project_icons_title,
        body = Res.string.tips_project_icons_body,
        demoDescription = Res.string.tips_project_icons_demo,
        author = "beppe2880",
        pullRequest = 551,
        demo = { ProjectIconsDemo(it) },
    ),
)

/** The letters of the rows become the icons of their projects; the last project has none and keeps its letter. */
@Composable
private fun ProjectIconsDemo(active: Boolean) {
    var icons by remember { mutableStateOf(true) }
    DemoLoop(active, finalFrame = { icons = true }) {
        icons = false
        delay(1400)
        icons = true
        delay(3000)
    }
    val c = OcTheme.colors
    Column(Modifier.fillMaxWidth()) {
        DemoTopBar(title = "Desktop")
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                OcProjectAvatar(row.project, icon = row.icon.takeIf { icons })
                Column(Modifier.weight(1f)) {
                    Text(row.title, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(row.project, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1)
                }
            }
        }
    }
}

private class IconRow(val title: String, val project: String, val icon: ProjectIcon?)

private fun drawn(content: String) = ProjectIcon("data:image/svg+xml,<svg viewBox='0 0 24 24'>$content</svg>")

private val shop =
    drawn("<rect width='24' height='24' fill='#198B43'/><path d='M6 9h12l-1 10H7zM9 9a3 3 0 0 1 6 0' fill='none' stroke='#fff' stroke-width='2'/>")
private val weather = drawn("<rect width='24' height='24' fill='#3250DF'/><circle cx='12' cy='12' r='5' fill='#F2CF76'/>")

private val rows = listOf(
    IconRow("Checkout totals", "shop", shop),
    IconRow("Add the hourly forecast", "weather", weather),
    IconRow("Fix cart badge", "shop", shop),
    IconRow("Draft release post", "blog", null),
)
