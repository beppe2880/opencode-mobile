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

/** A long answer is scrolled and the header slides away; scrolling the other way brings it back at once. */
@Composable
internal fun CompactComposerDemo(active: Boolean) {
    val cache = rememberMarkdownCache()
    val prompt = stringResource(Res.string.tips_p_compact_composer_prompt)
    val answer = stringResource(Res.string.tips_p_compact_composer_answer)
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    val scope = rememberCoroutineScope()
    val scroll = remember { Animatable(0f) }
    val headerAway = remember { Animatable(0f) }
    fun header(hidden: Boolean) {
        scope.launch { headerAway.animateTo(if (hidden) 1f else 0f, DEMO_SPRING) }
    }
    DemoLoop(active, finalFrame = {
        finger.hide()
        scroll.snapTo(-120f)
        headerAway.snapTo(1f)
    }) {
        finger.hide()
        scroll.snapTo(0f)
        header(false)
        delay(700)
        val start = targets.center("chat")
        finger.show(start + Offset(0f, -60f))
        // Scrolling up through the answer: the header gives its room to the chat.
        scope.launch { scroll.animateTo(-160f, spring(stiffness = 120f)) }
        delay(120)
        header(true)
        finger.drag(start + Offset(0f, 90f), durationMillis = 650)
        finger.hide()
        delay(700)
        // The other way: the header comes back at once.
        finger.show(start + Offset(0f, 60f))
        scope.launch { scroll.animateTo(-60f, spring(stiffness = 120f)) }
        header(false)
        finger.drag(start + Offset(0f, -40f), durationMillis = 500)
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
            Box(Modifier.padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs)) { FComposer("", targets) }
        }
        finger.Draw()
    }
}
