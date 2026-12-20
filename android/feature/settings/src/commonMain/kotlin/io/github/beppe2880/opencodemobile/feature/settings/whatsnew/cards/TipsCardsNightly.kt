package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Science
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nightly_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nightly_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nightly_open
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nightly_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download_install
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureLink
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Nightly builds of `main`, installed beside the stable app; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsNightly: List<FeatureCard> = listOf(
    FeatureCard(
        id = "nightly-builds",
        version = "0.27.0",
        icon = Icons.Outlined.Science,
        title = Res.string.tips_nightly_title,
        body = Res.string.tips_nightly_body,
        demoDescription = Res.string.tips_nightly_demo,
        author = "beppe2880",
        pullRequest = 479,
        demo = { NightlyBuildsDemo(it) },
        needsApkUpdates = true,
        link = FeatureLink(Res.string.tips_nightly_open, "https://github.com/beppe2880/opencode-mobile/releases/tag/nightly"),
    ),
)

/** The launcher color of the nightly app (android/app/src/nightly/res/values/colors.xml). */
private val NightlyIcon = Color(0xFF5B3FD1)

/** The launcher color of the stable app. */
private val StableIcon = Color(0xFF161616)

/**
 * Both apps on the home screen, the nightly one with its violet icon; opened, it offers the next
 * nightly build in the usual update sheet.
 */
@Composable
private fun NightlyBuildsDemo(active: Boolean) {
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var sheet by remember { mutableStateOf(true) }
    DemoLoop(active, finalFrame = {
        finger.hide()
        sheet = true
    }) {
        sheet = false
        delay(1200)
        finger.show(targets.center("nightly") + Offset(70f, 140f))
        finger.moveTo(targets.center("nightly"))
        finger.tap()
        finger.hide()
        sheet = true
        delay(2600)
    }
    val c = OcTheme.colors
    Box(Modifier.fillMaxSize().background(c.bgDeep).then(targets.root())) {
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = OcSpacing.xl),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xl),
        ) {
            LauncherIcon("OpenCode Mobile", StableIcon)
            LauncherIcon("OpenCode Mobile Nightly", NightlyIcon, Modifier.then(targets.target("nightly")))
        }
        Box(Modifier.fillMaxSize().background(c.scrim.copy(alpha = if (sheet) 0.4f else 0f)))
        AnimatedVisibility(
            sheet,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            val shape = RoundedCornerShape(topStart = OcRadius.sheet, topEnd = OcRadius.sheet)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(c.bgBase)
                    .border(1.dp, c.borderBase, shape)
                    .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                    Icon(Icons.Outlined.NewReleases, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(20.dp))
                    Text(stringResource(Res.string.update_sheet_title), style = MaterialTheme.typography.titleSmall, color = c.textBase)
                }
                Text(
                    "0.26.0-nightly.912 → 0.26.0-nightly.918",
                    style = OcTheme.mono.codeSmall.copy(textDirection = TextDirection.Ltr),
                    color = c.textMuted,
                    modifier = Modifier.padding(top = OcSpacing.xxs),
                )
                OcButton(
                    stringResource(Res.string.update_download_install),
                    onClick = {},
                    leadingIcon = Icons.Outlined.Download,
                    compact = true,
                    modifier = Modifier.padding(top = OcSpacing.md).fillMaxWidth(),
                )
            }
        }
        finger.Draw()
    }
}

/** An app on the home screen: the OpenCode mark on [color], with its name below. */
@Composable
private fun LauncherIcon(name: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(color), contentAlignment = Alignment.Center) {
            Text(
                "oc",
                style = OcTheme.mono.codeSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            color = OcTheme.colors.textBase,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = OcSpacing.xs),
        )
    }
}
