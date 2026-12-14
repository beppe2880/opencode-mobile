package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_project_list_footer
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_project_list_most_used
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_project_list_temporary
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_project_list_worktrees
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private data class ListedProject(val name: String, val path: String)

/** By latest change: a scratch folder and a worktree push the usual projects down. */
private val byRecent = listOf(
    ListedProject("scratch", "/tmp/opencode/scratch"),
    ListedProject("blog", "~/sites/blog"),
    ListedProject("fix-login", "~/.local/share/opencode/worktree/3f9a1c/fix-login"),
    ListedProject("dotfiles", "~/dotfiles"),
    ListedProject("shop", "~/work/shop"),
)

/** Most used this week, without the temporary folder and the worktree. */
private val byUse = listOf(
    ListedProject("shop", "~/work/shop"),
    ListedProject("blog", "~/sites/blog"),
    ListedProject("dotfiles", "~/dotfiles"),
)

/** The New session sheet lists projects by recent change; the options switch it to most used this week, which folds away temp folders and worktrees. */
@Composable
internal fun ProjectListDemo(active: Boolean) {
    val c = OcTheme.colors
    var tidy by remember { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        tidy = true
        menu = false
        finger.hide()
    }) {
        tidy = false
        menu = false
        delay(1400)
        finger.show(targets.center("options") + Offset(-40f, 140f))
        finger.moveTo(targets.center("options"))
        finger.tap()
        menu = true
        delay(700)
        finger.moveTo(targets.center("most_used"))
        finger.tap()
        tidy = true
        delay(500)
        menu = false
        finger.hide()
        delay(2800)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.scrim.copy(alpha = 0.4f))) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(topStart = OcRadius.sheet, topEnd = OcRadius.sheet))
                .background(c.bgBase)
                .padding(vertical = OcSpacing.md),
        ) {
            Text("New session", style = MaterialTheme.typography.titleSmall, color = c.textBase, modifier = Modifier.padding(horizontal = OcSpacing.lg))
            Row(
                Modifier.padding(start = OcSpacing.lg, end = OcSpacing.sm, top = OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                OcSearchField("", {}, "Search projects", Modifier.weight(1f))
                Box(Modifier.size(40.dp).then(targets.target("options")), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f).clipToBounds()) {
                (if (tidy) byUse else byRecent).forEach { project -> key(project.name) { ProjectRow(project) } }
                AnimatedVisibility(tidy, enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    ) {
                        Text(stringResource(Res.string.tips_n_project_list_footer, 2), style = MaterialTheme.typography.labelLarge, color = c.textAccent)
                        Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        if (menu) {
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 96.dp, end = OcSpacing.md)
                    .width(220.dp)
                    .shadow(8.dp, RoundedCornerShape(OcRadius.md))
                    .clip(RoundedCornerShape(OcRadius.md))
                    .background(c.bgBase)
                    .padding(vertical = OcSpacing.xs),
            ) {
                MenuItem(stringResource(Res.string.tips_n_project_list_most_used), checked = tidy, modifier = targets.target("most_used"))
                MenuItem(stringResource(Res.string.tips_n_project_list_temporary), checked = false, box = true)
                MenuItem(stringResource(Res.string.tips_n_project_list_worktrees), checked = false, box = true)
            }
        }
        finger.Draw()
    }
}

@Composable
private fun ProjectRow(project: ListedProject) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        OcProjectAvatar(project.name)
        Column(Modifier.weight(1f)) {
            Text(project.name, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1)
            Text(project.path, style = OcTheme.mono.codeSmall, color = c.textFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MenuItem(text: String, checked: Boolean, modifier: Modifier = Modifier, box: Boolean = false) {
    val c = OcTheme.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = OcSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        val icon = if (box && !checked) Icons.Outlined.CheckBoxOutlineBlank else Icons.Outlined.Check
        Icon(
            icon,
            contentDescription = null,
            tint = if (box) c.iconMuted else c.textAccent,
            modifier = Modifier.size(18.dp).alpha(if (checked || box) 1f else 0f),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
