package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Image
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
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_paste_clipboard
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * A copied screenshot is pasted into the message box and becomes an attachment: the clipboard
 * chip turns into the thumbnail the composer shows for an attached image.
 */
@Composable
internal fun PasteImageDemo(active: Boolean) {
    val c = OcTheme.colors
    var pasted by remember { mutableStateOf(false) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        pasted = true
        finger.hide()
    }) {
        pasted = false
        finger.hide()
        delay(900)
        finger.show(targets.center("paste") + Offset(0f, 150f))
        finger.moveTo(targets.center("paste"))
        finger.tap()
        pasted = true
        finger.hide()
        delay(2000)
    }
    Box(
        Modifier
            .fillMaxSize()
            .then(targets.root())
            .background(c.layer02)
            .padding(OcSpacing.sm),
        contentAlignment = Alignment.BottomCenter,
    ) {
        FComposer("", targets, above = {
            if (pasted) {
                PastedChip()
            } else {
                ClipboardChip(Modifier.then(targets.target("paste")))
            }
        })
        finger.Draw()
    }
}

/** The offer of the image just copied, as the composer shows it before the user taps it. */
@Composable
private fun ClipboardChip(modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(OcRadius.md))
            .background(c.bgBase)
            .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Icon(Icons.Outlined.ContentPaste, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(16.dp))
        Text(
            stringResource(Res.string.tips_k_paste_clipboard),
            style = MaterialTheme.typography.labelSmall,
            color = c.textBase,
        )
        Icon(Icons.Outlined.Close, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(14.dp))
    }
}

/** The pasted image as a removable attachment chip. */
@Composable
private fun PastedChip() {
    val c = OcTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(OcRadius.md))
            .background(c.bgBase)
            .padding(horizontal = OcSpacing.xs, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(OcRadius.sm)).background(c.layer02),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Image, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp))
        }
        Icon(Icons.Outlined.Close, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(14.dp))
    }
}
