package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.FormatSize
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
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.TextRole
import io.github.beppe2880.opencodemobile.core.ui.theme.OcChatText
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.ocMonoTypography
import io.github.beppe2880.opencodemobile.feature.settings.customize.textSizeValue
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_chat_text_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_code_text_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_text_sizes_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_text_sizes_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_text_sizes_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_text_sizes_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The card of the separate text sizes and fonts; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsTextSizes: List<FeatureCard> = listOf(
    FeatureCard(
        id = "text-sizes",
        version = "0.27.0",
        icon = Icons.Outlined.FormatSize,
        title = Res.string.tips_text_sizes_title,
        body = Res.string.tips_text_sizes_body,
        demoDescription = Res.string.tips_text_sizes_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { TextSizesDemo(it) },
    ),
)

private const val LARGE_CHAT = 1.4f
private const val SMALL_CODE = 0.8f
private const val DRAG_MS = 900

/** The chat slider grows the message, the code slider shrinks its code, then the code changes font. */
@Composable
private fun TextSizesDemo(active: Boolean) {
    val c = OcTheme.colors
    val chat = remember { Animatable(LARGE_CHAT) }
    val code = remember { Animatable(SMALL_CODE) }
    var font by remember { mutableStateOf(MonoFont.JetBrainsMono) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }

    suspend fun slide(name: String, value: Animatable<Float, *>, to: Float) {
        val track = targets.bounds(name) ?: return
        fun at(scale: Float) = Offset(track.left + track.width * fraction(scale), track.center.y)
        finger.show(at(value.value) + Offset(0f, track.height * 2))
        finger.moveTo(at(value.value))
        coroutineScope {
            launch { finger.drag(at(to), DRAG_MS) }
            launch { value.animateTo(to, tween(DRAG_MS)) }
        }
        finger.hide()
    }
    DemoLoop(
        active,
        finalFrame = {
            chat.snapTo(LARGE_CHAT)
            code.snapTo(SMALL_CODE)
            font = MonoFont.JetBrainsMono
            finger.hide()
        },
    ) {
        chat.snapTo(1f)
        code.snapTo(1f)
        font = MonoFont.PlexMono
        delay(800)
        slide("chat", chat, LARGE_CHAT)
        delay(700)
        slide("code", code, SMALL_CODE)
        delay(900)
        font = MonoFont.JetBrainsMono
        delay(2200)
    }
    Box(Modifier.fillMaxSize().background(c.bgBase).then(targets.root())) {
        Column(Modifier.fillMaxSize().padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            DemoSlider(stringResource(Res.string.settings_chat_text_size), chat.value, targets.target("chat"))
            DemoSlider(stringResource(Res.string.settings_code_text_size), code.value, targets.target("code"))
            OcChatText(chat.value) {
                Text(stringResource(Res.string.tips_text_sizes_message), style = MaterialTheme.typography.bodyMedium, color = c.textBase)
            }
            Text(
                "fun total(items: List<Item>) =\n    items.sumOf { it.price } - discount",
                style = ocMonoTypography(font, code.value).codeSmall,
                color = c.textBase,
                softWrap = false,
                modifier = Modifier.fillMaxWidth().background(c.layer02, RoundedCornerShape(OcRadius.md)).padding(OcSpacing.md),
            )
        }
        finger.Draw()
    }
}

/** Where [scale] sits on a slider of the settings, 0 to 1. */
private fun fraction(scale: Float): Float = TextRole.Chat.range.let { (scale - it.start) / (it.endInclusive - it.start) }

@Composable
private fun DemoSlider(label: String, scale: Float, track: Modifier) {
    val c = OcTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Row {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.textMuted, modifier = Modifier.weight(1f))
            Text(textSizeValue(TextRole.Chat.scale(scale)), style = MaterialTheme.typography.labelMedium, color = c.textBase)
        }
        BoxWithConstraints(track.fillMaxWidth().height(16.dp), contentAlignment = Alignment.CenterStart) {
            val x = maxWidth * fraction(scale)
            Box(Modifier.fillMaxWidth().height(4.dp).background(c.layer03, CircleShape))
            Box(Modifier.width(x).height(4.dp).background(c.bgAccent, CircleShape))
            Box(Modifier.offset(x = x - 8.dp).size(16.dp).background(c.bgAccent, CircleShape))
        }
    }
}
