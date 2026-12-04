package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.markdown.rememberMarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_j_hide_keyboard_answer
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_j_hide_keyboard_prompt
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_j_undo_keyboard_undo
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoAssistantText
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoUserBubble
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * A prompt is long-pressed and undone: its text goes back into the message box while the
 * keyboard stays closed, so the chat keeps the whole height.
 */
@Composable
internal fun UndoKeyboardDemo(active: Boolean) {
    val c = OcTheme.colors
    val cache = rememberMarkdownCache()
    val prompt = stringResource(Res.string.tips_j_hide_keyboard_prompt)
    val answer = stringResource(Res.string.tips_j_hide_keyboard_answer)
    var menu by remember { mutableStateOf(false) }
    var undone by remember { mutableStateOf(true) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        menu = false
        undone = true
        finger.hide()
    }) {
        menu = false
        undone = false
        finger.hide()
        delay(800)
        // The bubble sits at the end of its full-width row.
        val bubble = targets.bounds("prompt")?.let { Offset(it.right - 120f, it.center.y) } ?: Offset.Zero
        finger.show(bubble + Offset(0f, 150f))
        finger.moveTo(bubble)
        finger.longPress(650)
        menu = true
        delay(900)
        finger.moveTo(targets.center("undo"))
        finger.tap()
        menu = false
        undone = true
        finger.hide()
        delay(3000)
    }
    Box(Modifier.fillMaxSize().then(targets.root())) {
        Column(Modifier.fillMaxSize().padding(OcSpacing.sm), verticalArrangement = Arrangement.Bottom) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = OcSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.Bottom),
            ) {
                FVisible(!undone) {
                    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                        DemoUserBubble(prompt, Modifier.then(targets.target("prompt")))
                        DemoAssistantText("undo-keyboard-demo", answer, cache)
                    }
                }
            }
            FComposer(if (undone) prompt else "", targets)
        }
        if (menu) {
            val bottom = targets.bounds("prompt")?.bottom ?: 0f
            OcCard(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(-12.dp.roundToPx(), bottom.roundToInt() + 4.dp.roundToPx()) }
                    .width(190.dp),
                shape = RoundedCornerShape(OcRadius.md),
            ) {
                Row(
                    Modifier
                        .then(targets.target("undo"))
                        .fillMaxWidth()
                        .background(c.layer02)
                        .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = c.iconBase, modifier = Modifier.size(16.dp))
                    Text(stringResource(Res.string.tips_j_undo_keyboard_undo), style = MaterialTheme.typography.bodySmall, color = c.textBase)
                }
            }
        }
        finger.Draw()
    }
}
