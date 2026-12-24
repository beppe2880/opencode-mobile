package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Source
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
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_github_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_github_cloning
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_github_code
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_github_connected
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_github_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_github_open
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_github_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Connecting GitHub and cloning a repository from New session; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsGitHub: List<FeatureCard> = listOf(
    FeatureCard(
        id = "github-clone",
        version = "0.28.0",
        icon = Icons.Outlined.CloudDownload,
        title = Res.string.tips_github_title,
        body = Res.string.tips_github_body,
        demoDescription = Res.string.tips_github_demo,
        author = "beppe2880",
        pullRequest = 536,
        demo = { GitHubDemo(it) },
        needsThisDevice = true,
    ),
)

private enum class GitHubStep { Code, Projects, Cloning, Session }

private const val DEMO_PROJECT = "octocat/notes-app"

@Composable
private fun GitHubDemo(active: Boolean) {
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var step by remember { mutableStateOf(GitHubStep.Projects) }
    DemoLoop(active, finalFrame = {
        finger.hide()
        step = GitHubStep.Projects
    }) {
        step = GitHubStep.Code
        delay(1000)
        finger.show(targets.center("action") + Offset(80f, 120f))
        finger.moveTo(targets.center("action"))
        finger.tap()
        finger.hide()
        delay(900)
        step = GitHubStep.Projects
        delay(1100)
        finger.show(targets.center("action") + Offset(80f, 120f))
        finger.moveTo(targets.center("action"))
        finger.tap()
        step = GitHubStep.Cloning
        finger.hide()
        delay(1500)
        step = GitHubStep.Session
        delay(2000)
    }
    val c = OcTheme.colors
    Box(Modifier.fillMaxSize().background(c.bgDeep).then(targets.root())) {
        if (step == GitHubStep.Session) {
            Column {
                DemoTopBar("notes-app", subtitle = DEMO_PROJECT)
                DemoSessionRow("Add a dark theme", "notes-app", "now")
            }
        } else {
            OcCard(Modifier.padding(OcSpacing.lg).fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
                    when (step) {
                        GitHubStep.Code -> {
                            Text(stringResource(Res.string.tips_github_code), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
                            Text("WDJB-MJHT", style = OcTheme.mono.code, color = c.textBase)
                            OcButton(stringResource(Res.string.tips_github_open), onClick = {}, compact = true, modifier = targets.target("action"))
                        }
                        GitHubStep.Cloning -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                        ) {
                            OcSpinner()
                            Text(
                                stringResource(Res.string.tips_github_cloning, DEMO_PROJECT),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textBase,
                            )
                        }
                        else -> {
                            DemoProject(stringResource(Res.string.tips_github_connected, "octocat"), Icons.Outlined.CheckCircle)
                            DemoProject(DEMO_PROJECT, Icons.Outlined.Lock, targets.target("action"))
                            DemoProject("octocat/website", Icons.Outlined.Source)
                        }
                    }
                }
            }
        }
        finger.Draw()
    }
}

@Composable
private fun DemoProject(text: String, icon: ImageVector, modifier: Modifier = Modifier) = Row(
    modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
) {
    Icon(icon, contentDescription = null, tint = OcTheme.colors.iconMuted, modifier = Modifier.size(18.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textBase)
}
