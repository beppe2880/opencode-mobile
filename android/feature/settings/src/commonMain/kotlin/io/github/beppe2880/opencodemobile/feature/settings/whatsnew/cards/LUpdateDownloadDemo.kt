package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download_cancel
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download_install
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_downloading_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_ready_install
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_ready_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_ready_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_later
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_title
import io.github.beppe2880.opencodemobile.feature.settings.update.DownloadCircle
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private enum class DownloadPhase { Offer, Running, Ready }

private const val DEMO_APK_SIZE = 8_544_396L

/**
 * The update sheet downloads the new version in place: "Download and install" fills the circle,
 * then Install hands the checked APK to Android's installer. Same strings and circle as the sheet.
 */
@Composable
internal fun UpdateDownloadDemo(active: Boolean) {
    val c = OcTheme.colors
    var sheet by remember { mutableStateOf(true) }
    var phase by remember { mutableStateOf(DownloadPhase.Running) }
    var progress by remember { mutableFloatStateOf(0.64f) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        sheet = true
        phase = DownloadPhase.Running
        progress = 0.64f
        finger.hide()
    }) {
        sheet = true
        phase = DownloadPhase.Offer
        progress = 0f
        finger.hide()
        delay(1100)
        finger.show(targets.center("action") + Offset(60f, 160f))
        finger.moveTo(targets.center("action"))
        finger.tap()
        phase = DownloadPhase.Running
        finger.hide()
        repeat(32) {
            delay(90)
            progress = (it + 1) / 32f
        }
        delay(500)
        phase = DownloadPhase.Ready
        delay(1200)
        finger.show(targets.center("action") + Offset(60f, 160f))
        finger.moveTo(targets.center("action"))
        finger.tap()
        sheet = false
        finger.hide()
        delay(1800)
    }
    Box(Modifier.fillMaxSize().then(targets.root())) {
        Column(Modifier.fillMaxSize().alpha(0.5f)) {
            Text("Sessions", style = MaterialTheme.typography.titleSmall, color = c.textBase, modifier = Modifier.padding(OcSpacing.lg))
            DemoSessionRow("Explain this repository", "dotfiles", "2h")
            DemoSessionRow("Add a dark mode toggle", "web-app", "5h")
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
                    .animateContentSize()
                    .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
            ) {
                DownloadSheet(phase, progress, Modifier.then(targets.target("action")))
            }
        }
        finger.Draw()
    }
}

@Composable
private fun DownloadSheet(phase: DownloadPhase, progress: Float, actionModifier: Modifier) {
    val c = OcTheme.colors
    val (icon, tint, title) = when (phase) {
        DownloadPhase.Offer -> Triple(Icons.Outlined.NewReleases, c.textAccent, Res.string.update_sheet_title)
        DownloadPhase.Running -> Triple(Icons.Outlined.Download, c.textAccent, Res.string.update_downloading_title)
        DownloadPhase.Ready -> Triple(Icons.Outlined.CheckCircle, c.success.fg, Res.string.update_ready_title)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = c.textBase)
    }
    val size = formatFileSize(DEMO_APK_SIZE)
    if (phase == DownloadPhase.Offer) {
        // Only before the download: the stage is too short for it above the circle.
        Text(
            "0.23.0 → 0.24.0",
            style = OcTheme.mono.codeSmall.copy(textDirection = TextDirection.Ltr),
            color = c.textMuted,
            modifier = Modifier.padding(top = OcSpacing.xxs),
        )
        Text(
            stringResource(Res.string.update_download_size, size),
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
            modifier = Modifier.padding(top = OcSpacing.sm),
        )
        OcButton(
            stringResource(Res.string.update_download_install),
            onClick = {},
            leadingIcon = Icons.Outlined.Download,
            compact = true,
            modifier = Modifier.padding(top = OcSpacing.md).fillMaxWidth().then(actionModifier),
        )
        OcButton(
            stringResource(Res.string.update_sheet_later),
            onClick = {},
            variant = OcButtonVariant.Secondary,
            compact = true,
            modifier = Modifier.padding(top = OcSpacing.xs).fillMaxWidth(),
        )
        return
    }
    Column(Modifier.fillMaxWidth().padding(top = OcSpacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        val ready = phase == DownloadPhase.Ready
        DownloadCircle(
            fraction = if (ready) 1f else progress,
            fillColor = c.bgAccent,
            contentColor = c.onAccent,
            percent = !ready,
            icon = if (ready) Icons.Outlined.Check else null,
            // Smaller than in the sheet, to fit the stage.
            modifier = Modifier.size(84.dp),
        )
        Text(
            if (ready) {
                stringResource(Res.string.update_ready_size, size)
            } else {
                "${formatFileSize((DEMO_APK_SIZE * progress).toLong())} / $size"
            },
            style = OcTheme.mono.codeSmall.copy(textDirection = TextDirection.Ltr),
            color = c.textMuted,
            modifier = Modifier.padding(top = OcSpacing.xs),
        )
        OcButton(
            stringResource(if (ready) Res.string.update_ready_install else Res.string.update_download_cancel),
            onClick = {},
            variant = if (ready) OcButtonVariant.Primary else OcButtonVariant.Secondary,
            compact = true,
            modifier = Modifier.padding(top = OcSpacing.sm).fillMaxWidth().then(actionModifier),
        )
    }
}
