package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.PhotoCamera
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_attach
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_camera
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_caption
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_compressed
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_file
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_optimized
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_original
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_paste
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_photo
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val MENU = 1
private const val PREVIEW = 2
private const val ORIGINAL = 3
private const val ATTACHED = 4

/** The three qualities of the demo photo, with the sizes each would upload. */
private val QUALITIES = listOf(
    Triple(Res.string.tips_o_original, 4_812_000L, "4032 × 3024"),
    Triple(Res.string.tips_o_optimized, 1_236_000L, "2048 × 1536"),
    Triple(Res.string.tips_o_compressed, 318_000L, "1280 × 960"),
)

/**
 * + opens the attachment menu and Camera opens the photo full screen with the real size of each
 * quality: Original is chosen instead of Optimized, a caption added, and the photo joins the
 * message box with its caption mark.
 */
@Composable
internal fun AttachmentQualityDemo(active: Boolean) {
    val c = OcTheme.colors
    var step by remember { mutableIntStateOf(ORIGINAL) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        step = ORIGINAL
        finger.hide()
    }) {
        step = 0
        finger.hide()
        delay(700)
        finger.show(targets.center("plus") + Offset(60f, 90f))
        finger.moveTo(targets.center("plus"))
        finger.tap()
        step = MENU
        delay(700)
        finger.moveTo(targets.center("camera"))
        finger.tap()
        step = PREVIEW
        delay(1100)
        finger.moveTo(targets.center("original"))
        finger.tap()
        step = ORIGINAL
        delay(1300)
        finger.moveTo(targets.center("attach"))
        finger.tap()
        step = ATTACHED
        finger.hide()
        delay(2200)
    }
    Box(
        Modifier
            .fillMaxSize()
            .then(targets.root())
            .background(c.layer02)
            .padding(OcSpacing.sm),
    ) {
        if (step == PREVIEW || step == ORIGINAL) {
            PhotoPreview(selected = if (step == ORIGINAL) 0 else 1, targets)
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.Bottom)) {
                if (step == MENU) AttachMenu(targets)
                DemoMessageBox(attached = step == ATTACHED, targets)
            }
        }
        finger.Draw()
    }
}

@Composable
private fun AttachMenu(targets: DemoTargets) {
    val c = OcTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OcRadius.lg))
            .background(c.bgBase)
            .padding(OcSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Tile(Icons.Outlined.PhotoCamera, Res.string.tips_o_camera, Modifier.weight(1f).then(targets.target("camera")))
        Tile(Icons.Outlined.Image, Res.string.tips_o_photo, Modifier.weight(1f))
        Tile(Icons.Outlined.AttachFile, Res.string.tips_o_file, Modifier.weight(1f))
        Tile(Icons.Outlined.ContentPaste, Res.string.tips_o_paste, Modifier.weight(1f))
    }
}

@Composable
private fun Tile(icon: ImageVector, label: StringResource, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(OcRadius.md)).background(c.layer02), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
        }
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The photo full screen: its size, the three qualities, the caption and attaching it, on dark. */
@Composable
private fun PhotoPreview(selected: Int, targets: DemoTargets) {
    OcTheme(darkTheme = true) {
        val c = OcTheme.colors
        val (_, size, pixels) = QUALITIES[selected]
        Column(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(OcRadius.lg))
                .background(c.bgDeep),
        ) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Icon(Icons.Outlined.Landscape, contentDescription = null, tint = c.iconMuted, modifier = Modifier.align(Alignment.Center).size(36.dp))
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = null,
                    tint = c.textBase,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(c.scrim)
                        .padding(4.dp)
                        .size(14.dp),
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = OcRadius.lg, topEnd = OcRadius.lg))
                    .background(c.bgBase)
                    .padding(OcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                Text("${formatFileSize(size)} · $pixels px", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    QUALITIES.forEachIndexed { index, (label, bytes, _) ->
                        val chosen = index == selected
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(OcRadius.sm))
                                .background(if (chosen) c.layer02 else c.bgBase)
                                .border(if (chosen) 2.dp else 1.dp, if (chosen) c.borderFocus else c.borderBase, RoundedCornerShape(OcRadius.sm))
                                .then(if (index == 0) targets.target("original") else Modifier)
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val small = MaterialTheme.typography.labelSmall
                            Text(stringResource(label), style = small, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatFileSize(bytes), style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1)
                        }
                    }
                }
                Text(
                    if (selected == 0) stringResource(Res.string.tips_o_caption) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textBase,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.sm))
                        .padding(horizontal = OcSpacing.sm, vertical = 3.dp),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .then(targets.target("attach"))
                        .clip(RoundedCornerShape(OcRadius.sm))
                        .background(c.bgAccent)
                        .padding(vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(Res.string.tips_o_attach), style = MaterialTheme.typography.labelSmall, color = c.onAccent)
                }
            }
        }
    }
}

/** The message box with the + to target and, once attached, the photo with its caption mark. */
@Composable
private fun DemoMessageBox(attached: Boolean, targets: DemoTargets) {
    val c = OcTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OcRadius.xl))
            .background(c.bgBase)
            .border(1.dp, c.agents.build, RoundedCornerShape(OcRadius.xl))
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
    ) {
        if (attached) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(OcRadius.md)).background(c.layer02)) {
                    Icon(Icons.Outlined.Landscape, contentDescription = null, tint = c.iconMuted, modifier = Modifier.align(Alignment.Center).size(20.dp))
                    Icon(
                        Icons.AutoMirrored.Outlined.ShortText,
                        contentDescription = null,
                        tint = c.textInverse,
                        modifier = Modifier.align(Alignment.BottomStart).padding(2.dp).clip(CircleShape).background(c.bgInverse).padding(1.dp).size(10.dp),
                    )
                }
                Text(
                    stringResource(Res.string.tips_o_caption),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(OcSpacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp).then(targets.target("plus")))
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(28.dp).clip(CircleShape).background(c.bgInverse), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = c.textInverse, modifier = Modifier.size(16.dp))
            }
        }
    }
}
