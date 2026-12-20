package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.markdown.rememberMarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_p_compact_composer_answer
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_p_compact_composer_prompt
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoAssistantText
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoUserBubble
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val DEMO_SPRING = spring<Float>(dampingRatio = 0.9f, stiffness = 500f)

/**
 * A long answer is scrolled: the header slides away and the message box shrinks into a pill.
 * Scrolling the other way brings the header back while the pill stays; a tap brings the full box back.
 */
@Composable
internal fun CompactComposerDemo(active: Boolean) {
    val cache = rememberMarkdownCache()
    val prompt = stringResource(Res.string.tips_p_compact_composer_prompt)
    val answer = stringResource(Res.string.tips_p_compact_composer_answer)
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    val scope = rememberCoroutineScope()
    val scroll = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val headerAway = remember { Animatable(0f) }
    var compact by remember { mutableStateOf(false) }
    fun header(hidden: Boolean) {
        scope.launch { headerAway.animateTo(if (hidden) 1f else 0f, DEMO_SPRING) }
    }
    fun shrink(to: Boolean) {
        compact = to
        scope.launch { progress.animateTo(if (to) 1f else 0f, DEMO_SPRING) }
    }
    DemoLoop(active, finalFrame = {
        finger.hide()
        scroll.snapTo(-120f)
        compact = true
        progress.snapTo(1f)
        headerAway.snapTo(1f)
    }) {
        finger.hide()
        scroll.snapTo(0f)
        shrink(false)
        header(false)
        delay(700)
        val start = targets.center("chat")
        finger.show(start + Offset(0f, -60f))
        // Scrolling up through the answer: the box gives its room to the chat.
        scope.launch { scroll.animateTo(-160f, spring(stiffness = 120f)) }
        delay(120)
        shrink(true)
        header(true)
        finger.drag(start + Offset(0f, 90f), durationMillis = 650)
        finger.hide()
        delay(700)
        // The other way: the header comes back at once, the box stays a pill.
        finger.show(start + Offset(0f, 60f))
        scope.launch { scroll.animateTo(-60f, spring(stiffness = 120f)) }
        header(false)
        finger.drag(start + Offset(0f, -40f), durationMillis = 500)
        finger.hide()
        delay(1100)
        finger.show(targets.center("pill"))
        delay(250)
        finger.tap()
        shrink(false)
        finger.hide()
        delay(2200)
    }
    val c = OcTheme.colors
    Box(targets.root().fillMaxSize().background(c.bgBase)) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.clipToBounds().layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val height = (placeable.height * (1f - headerAway.value)).roundToInt()
                    layout(placeable.width, height) { placeable.placeRelative(0, height - placeable.height) }
                },
            ) { DemoTopBar(prompt) }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().then(targets.target("chat"))) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(0, (-scroll.value).roundToInt()) }
                        .padding(OcSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    DemoUserBubble(prompt)
                    DemoAssistantText("compact-composer-demo", answer, cache)
                    repeat(4) { line ->
                        Box(Modifier.fillMaxWidth(if (line == 3) 0.55f else 1f).height(6.dp).background(c.layer02, RoundedCornerShape(3.dp)))
                    }
                }
            }
            DemoMorph(
                progress = { progress.value },
                modifier = Modifier.padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
                full = { FComposer("", targets) },
                pill = { DemoPill(Modifier.then(if (compact) targets.target("pill") else Modifier)) },
            )
        }
        finger.Draw()
    }
}

/** The chat's morph, drawn small: size and corners follow [progress], the full box fades as the pill grows. */
@Composable
private fun DemoMorph(progress: () -> Float, modifier: Modifier, full: @Composable () -> Unit, pill: @Composable () -> Unit) {
    Layout(
        contents = listOf(
            { Box(Modifier.graphicsLayer { alpha = 1f - (progress() / 0.55f).coerceIn(0f, 1f) }) { full() } },
            {
                Box(
                    Modifier.graphicsLayer {
                        val p = progress().coerceIn(0f, 1f)
                        alpha = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        scaleX = 0.9f + 0.1f * p
                        scaleY = 0.9f + 0.1f * p
                    },
                ) { pill() }
            },
        ),
        modifier = modifier.clipToBounds(),
    ) { (fullMeasurables, pillMeasurables), constraints ->
        val f = fullMeasurables.first().measure(constraints.copy(minWidth = constraints.maxWidth, minHeight = 0))
        val pillWidth = (f.width * 0.72f).roundToInt()
        val p = pillMeasurables.first().measure(Constraints.fixedWidth(pillWidth))
        val h = (f.height + (p.height - f.height) * progress()).roundToInt().coerceAtLeast(0)
        layout(f.width, h) {
            f.place(0, (h - f.height) / 2)
            p.place((f.width - p.width) / 2, (h - p.height) / 2)
        }
    }
}

@Composable
private fun DemoPill(modifier: Modifier) {
    val c = OcTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(c.bgBase)
            .border(1.dp, c.agents.build, CircleShape)
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(c.agents.build))
        Text(
            "Ask anything…",
            style = MaterialTheme.typography.bodyMedium,
            color = c.textFaint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Outlined.Mic, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
    }
}
