package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.Square
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_image_editor_edit
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_image_editor_marker_1
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_image_editor_marker_2
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_image_editor_save
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** The annotation red of the editor. */
private val MarkRed = Color(0xFFE5484D)

/**
 * A screenshot just picked opens full screen; Edit opens the editor, where an arrow and two
 * numbered markers with what to change are added. Saved, the edited image is back full screen
 * with the numbered list in its caption.
 */
@Composable
internal fun ImageEditorDemo(active: Boolean) {
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var step by remember { mutableIntStateOf(SAVED) }
    var drawing by remember { mutableStateOf(false) }
    DemoLoop(active, finalFrame = { step = SAVED; drawing = false; finger.hide() }) {
        step = PREVIEW
        finger.hide()
        delay(700)
        finger.show(targets.center("edit") + Offset(50f, -60f))
        finger.moveTo(targets.center("edit"))
        finger.tap()
        step = EDITOR
        delay(600)
        val start = targets.bounds("shot")?.let { Offset(it.left + it.width * 0.2f, it.top + it.height * 0.85f) } ?: Offset.Zero
        val end = targets.bounds("shot")?.let { Offset(it.left + it.width * 0.5f, it.top + it.height * 0.62f) } ?: Offset.Zero
        finger.moveTo(start)
        drawing = true
        finger.drag(end, 700)
        drawing = false
        step = ARROW
        delay(400)
        finger.moveTo(targets.center("button"))
        finger.tap()
        step = ONE_MARKER
        delay(600)
        finger.moveTo(targets.center("title"))
        finger.tap()
        step = TWO_MARKERS
        delay(700)
        finger.moveTo(targets.center("save"))
        finger.tap()
        step = SAVED
        finger.hide()
        delay(2600)
    }
    val c = OcTheme.colors
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgDeep)) {
        if (step == PREVIEW || step == SAVED) {
            DemoPreview(edited = step == SAVED, targets)
        } else {
            Column(Modifier.fillMaxSize().padding(OcSpacing.sm), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
                    Text(
                        stringResource(Res.string.tips_o_image_editor_edit),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textBase,
                        modifier = Modifier.weight(1f).padding(start = OcSpacing.sm),
                    )
                    Text(
                        stringResource(Res.string.tips_o_image_editor_save),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.onAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(OcRadius.md))
                            .background(c.bgAccent)
                            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs)
                            .then(targets.target("save")),
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    DemoScreenshot(
                        Modifier.fillMaxSize().then(targets.target("shot")),
                        markers = (step - ARROW).coerceIn(0, 2),
                        targets = targets,
                    ) {
                        val start = Offset(size.width * 0.2f, size.height * 0.85f)
                        val end = when {
                            drawing -> targets.bounds("shot")?.let { finger.position - it.topLeft }
                            step >= ARROW -> Offset(size.width * 0.5f, size.height * 0.62f)
                            else -> null
                        }
                        if (end != null) drawDemoArrow(start, end)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    DemoTools.forEachIndexed { index, icon ->
                        val selected = if (step >= ARROW) index == 4 else index == 1
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (selected) c.textBase else c.iconMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(OcRadius.sm))
                                .background(if (selected) c.layer03 else Color.Transparent)
                                .padding(OcSpacing.xs)
                                .size(18.dp),
                        )
                    }
                }
            }
        }
        finger.Draw()
    }
}

/** The full-screen image with its caption and actions; once [edited], with the arrow, the markers and their list. */
@Composable
private fun DemoPreview(edited: Boolean, targets: DemoTargets) {
    val c = OcTheme.colors
    Column(Modifier.fillMaxSize().padding(OcSpacing.sm), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Icon(Icons.Outlined.Close, contentDescription = null, tint = c.iconBase, modifier = Modifier.align(Alignment.End).size(18.dp))
        DemoScreenshot(Modifier.weight(1f).fillMaxWidth(), markers = if (edited) 2 else 0, targets = null) {
            if (edited) drawDemoArrow(Offset(size.width * 0.2f, size.height * 0.85f), Offset(size.width * 0.5f, size.height * 0.62f))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OcRadius.md))
                .background(c.bgBase)
                .padding(OcSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            val notes = if (edited) {
                "1. " + stringResource(Res.string.tips_o_image_editor_marker_1) + "\n2. " + stringResource(Res.string.tips_o_image_editor_marker_2)
            } else {
                ""
            }
            Text(
                notes,
                style = MaterialTheme.typography.labelSmall,
                color = c.textBase,
                minLines = 2,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.sm))
                    .padding(horizontal = OcSpacing.sm, vertical = 3.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(Modifier.then(targets.target("edit")), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, tint = c.textBase, modifier = Modifier.size(18.dp))
                    Text(stringResource(Res.string.tips_o_image_editor_edit), style = MaterialTheme.typography.labelSmall, color = c.textBase)
                }
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = c.textBase, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** A made-up app screen: a title, two lines of text and a button, with [markers] numbered dots on the button and the title. */
@Composable
private fun DemoScreenshot(
    modifier: Modifier,
    markers: Int,
    targets: DemoTargets?,
    overlay: DrawScope.() -> Unit,
) {
    val c = OcTheme.colors
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(OcRadius.md))
            .background(c.layer02)
            .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.md)),
    ) {
        val unit = maxWidth / 12
        val titleModifier = Modifier.offset(unit, unit).width(unit * 5).height(unit * 0.9f)
        Box(titleModifier.clip(RoundedCornerShape(50)).background(c.textMuted).then(targets?.target("title") ?: Modifier))
        Box(Modifier.offset(unit, unit * 2.6f).width(unit * 9).height(unit * 0.5f).clip(RoundedCornerShape(50)).background(c.borderStrong))
        Box(Modifier.offset(unit, unit * 3.5f).width(unit * 7).height(unit * 0.5f).clip(RoundedCornerShape(50)).background(c.borderStrong))
        val buttonModifier = Modifier.offset(unit * 6.5f, maxHeight * 0.55f).width(unit * 4).height(unit * 1.4f)
        Box(buttonModifier.clip(RoundedCornerShape(unit / 2)).background(c.bgAccent).then(targets?.target("button") ?: Modifier))
        Canvas(Modifier.fillMaxSize()) { overlay() }
        val dot = 22.dp
        if (markers >= 1) DemoMarker(1, dot, Modifier.offset(unit * 10.5f - dot / 2, maxHeight * 0.55f - dot / 3))
        if (markers >= 2) DemoMarker(2, dot, Modifier.offset(unit * 6f - dot / 2, unit - dot / 3))
    }
}

@Composable
private fun DemoMarker(number: Int, size: Dp, modifier: Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(Color.White).padding(size / 14).clip(CircleShape).background(MarkRed),
        contentAlignment = Alignment.Center,
    ) {
        if (size > 12.dp) Text(number.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

private fun DrawScope.drawDemoArrow(start: Offset, end: Offset, thin: Boolean = false) {
    val width = (if (thin) 1.5f else 3f).dp.toPx()
    drawLine(MarkRed, start, end, width, StrokeCap.Round)
    val angle = atan2(end.y - start.y, end.x - start.x)
    val head = width * 4f
    for (side in listOf(-1, 1)) {
        val a = angle + side * 0.5f
        drawLine(MarkRed, end, Offset(end.x - head * cos(a), end.y - head * sin(a)), width, StrokeCap.Round)
    }
}

private const val PREVIEW = 0
private const val EDITOR = 1
private const val ARROW = 2
private const val ONE_MARKER = 3
private const val TWO_MARKERS = 4
private const val SAVED = 5

private val DemoTools = listOf(
    Icons.Outlined.Draw,
    Icons.Outlined.NorthEast,
    Icons.Outlined.TextFields,
    Icons.Outlined.Square,
    Icons.Outlined.PinDrop,
    Icons.Outlined.Crop,
)
