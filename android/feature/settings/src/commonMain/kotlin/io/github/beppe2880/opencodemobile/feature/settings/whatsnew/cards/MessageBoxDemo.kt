package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A box on one line is tapped, widens with the keyboard and goes back to one line when it closes. */
@Composable
internal fun MessageBoxDemo(active: Boolean) {
    val c = OcTheme.colors
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    val scope = rememberCoroutineScope()
    // 1 on one line, 0 while writing.
    val line = remember { Animatable(1f) }
    var keyboard by remember { mutableStateOf(false) }
    fun write(on: Boolean) {
        keyboard = on
        scope.launch { line.animateTo(if (on) 0f else 1f, spring(dampingRatio = 0.9f, stiffness = 400f)) }
    }
    DemoLoop(active, finalFrame = {
        finger.hide()
        keyboard = false
        line.snapTo(1f)
    }) {
        finger.hide()
        write(false)
        delay(1300)
        finger.show(targets.center("box"))
        finger.tap()
        write(true)
        finger.hide()
        delay(2300)
        write(false)
        delay(1600)
    }
    Box(targets.root().fillMaxSize().background(c.bgBase).clipToBounds()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().padding(OcSpacing.md),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.Bottom),
            ) {
                repeat(9) { row ->
                    Box(Modifier.fillMaxWidth(if (row % 4 == 3) 0.55f else 1f).height(6.dp).background(c.layer02, RoundedCornerShape(3.dp)))
                }
            }
            DemoMessageBox(line.value, Modifier.then(targets.target("box")))
            AnimatedVisibility(keyboard, enter = slideInVertically { it }, exit = slideOutVertically { it }) { DemoKeyboard() }
        }
        finger.Draw()
    }
}

/** The message box of the chat, drawn small: at [line] 1 its text stands between the two icons. */
@Composable
private fun DemoMessageBox(line: Float, modifier: Modifier) {
    val c = OcTheme.colors
    val writing = (1f - line).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(lerp(20.dp, 14.dp, writing))
    val placeholder: @Composable () -> Unit = {
        Text("Ask Opus 5.5…", style = MaterialTheme.typography.bodySmall, color = c.textFaint, maxLines = 1)
    }
    Column(
        Modifier
            .padding(horizontal = lerp(20.dp, OcSpacing.xs, writing), vertical = OcSpacing.xs)
            .then(modifier)
            .fillMaxWidth()
            .clip(shape)
            .background(if (c.isDark) c.layer01 else c.bgBase)
            .border(1.5.dp, c.agents.build, shape)
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
    ) {
        Box(Modifier.height(22.dp * writing).alpha(writing)) { placeholder() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f).height(24.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.alpha((line * 2f - 1f).coerceIn(0f, 1f))) { placeholder() }
                Row(
                    Modifier.fillMaxWidth().padding(start = OcSpacing.sm).alpha((writing * 2f - 1f).coerceIn(0f, 1f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    Box(Modifier.size(6.dp).background(c.agents.build, CircleShape))
                    Text("Build", style = MaterialTheme.typography.bodySmall, color = c.textBase, maxLines = 1)
                    Text("Opus 5.5", style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1)
                }
            }
            Icon(Icons.Outlined.Mic, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
            Box(
                Modifier
                    .padding(start = OcSpacing.sm * writing)
                    .size(24.dp * writing, 24.dp)
                    .alpha(writing)
                    .background(c.layer02, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.ArrowUpward, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(14.dp))
            }
        }
    }
}
