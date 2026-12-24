package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.ocMonoTypography
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_apply
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_example_code
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_code_text_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality_compressed
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality_optimized
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality_original
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_send_queue
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_send_steer
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_send_while_busy
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_cost
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_on
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_assistant_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_assistant_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_assistant_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_more_settings_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_more_settings_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_more_settings_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The cards of "Ask AI" and of the settings it brought; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsAssistant: List<FeatureCard> = listOf(
    FeatureCard(
        id = "ask-ai-settings",
        version = "0.28.0",
        icon = Icons.Outlined.AutoAwesome,
        title = Res.string.tips_assistant_title,
        body = Res.string.tips_assistant_body,
        demoDescription = Res.string.tips_assistant_demo,
        author = "beppe2880",
        pullRequest = 532,
        demo = { AssistantDemo(it) },
    ),
    FeatureCard(
        id = "more-settings",
        version = "0.28.0",
        icon = Icons.Outlined.Tune,
        title = Res.string.tips_more_settings_title,
        body = Res.string.tips_more_settings_body,
        demoDescription = Res.string.tips_more_settings_demo,
        author = "beppe2880",
        pullRequest = 535,
        demo = { MoreSettingsDemo(it) },
    ),
)

private const val ASKED = 1
private const val PROPOSED = 2
private const val APPLIED = 3

/** The request, the two changes it becomes, and the answer above changing once they are applied. */
@Composable
private fun AssistantDemo(active: Boolean) {
    val c = OcTheme.colors
    var step by remember { mutableIntStateOf(APPLIED) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = { step = APPLIED; finger.hide() }) {
        step = 0
        delay(900)
        step = ASKED
        delay(1100)
        step = PROPOSED
        delay(1500)
        val apply = targets.center("apply")
        finger.show(apply + Offset(0f, 140f))
        finger.moveTo(apply)
        finger.tap()
        step = APPLIED
        finger.hide()
        delay(3000)
    }
    val applied = step == APPLIED
    val code by animateFloatAsState(if (applied) 1.3f else 1f)
    Box(targets.root().fillMaxSize().background(c.bgDeep)) {
        Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Column(
                Modifier.fillMaxWidth().background(c.layer02, RoundedCornerShape(OcRadius.md)).padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
            ) {
                Text("return price * 0.9", style = ocMonoTypography(MonoFont.PlexMono, code).code, color = c.textBase, softWrap = false)
                Row {
                    Text("Build · 3s", style = MaterialTheme.typography.labelSmall, color = c.textFaint)
                    AnimatedVisibility(!applied) { Text(" · $0.002", style = MaterialTheme.typography.labelSmall, color = c.textFaint) }
                }
            }
            AnimatedVisibility(step >= ASKED, Modifier.align(Alignment.End)) {
                Text(
                    stringResource(Res.string.assistant_example_code),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.userBubbleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .background(c.userBubbleBg, RoundedCornerShape(OcRadius.lg))
                        .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                )
            }
            AnimatedVisibility(step == PROPOSED || applied) {
                Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                    OcCard {
                        Change(stringResource(Res.string.settings_code_text_size), "100%", "130%")
                        OcDivider()
                        Change(
                            stringResource(Res.string.settings_show_cost),
                            stringResource(Res.string.settings_summary_on),
                            stringResource(Res.string.settings_summary_off),
                        )
                    }
                    OcButton(
                        text = pluralStringResource(Res.plurals.assistant_apply, 2, 2),
                        onClick = {},
                        enabled = !applied,
                        compact = true,
                        modifier = targets.target("apply").fillMaxWidth(),
                    )
                }
            }
        }
        finger.Draw()
    }
}

/** Two of the new settings, each picked with a tap. */
@Composable
private fun MoreSettingsDemo(active: Boolean) {
    val c = OcTheme.colors
    var delivery by remember { mutableStateOf(PromptDelivery.Queue) }
    var quality by remember { mutableStateOf(ImageQuality.Original) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    val finish = { delivery = PromptDelivery.Queue; quality = ImageQuality.Original }
    DemoLoop(active, finalFrame = { finish(); finger.hide() }) {
        delivery = PromptDelivery.Steer
        quality = ImageQuality.Optimized
        delay(1000)
        // Queue is the second half of its row, Original the first third.
        val send = targets.center("send")
        finger.show(send + Offset(0f, 160f))
        finger.moveTo(send + Offset(120f, 0f))
        finger.tap()
        delivery = PromptDelivery.Queue
        delay(700)
        finger.moveTo(targets.center("quality") - Offset(240f, 0f))
        finger.tap()
        quality = ImageQuality.Original
        finger.hide()
        delay(3000)
    }
    Box(targets.root().fillMaxSize().background(c.bgDeep)) {
        Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            Picked(stringResource(Res.string.settings_send_while_busy)) {
                OcSegmentedControl(
                    segments = listOf(
                        OcSegment(PromptDelivery.Steer, stringResource(Res.string.settings_send_steer), "demo_steer"),
                        OcSegment(PromptDelivery.Queue, stringResource(Res.string.settings_send_queue), "demo_queue"),
                    ),
                    selected = delivery,
                    onSelect = {},
                    modifier = targets.target("send"),
                )
            }
            Picked(stringResource(Res.string.settings_image_quality)) {
                OcSegmentedControl(
                    segments = listOf(
                        OcSegment(ImageQuality.Original, stringResource(Res.string.settings_image_quality_original), "demo_original"),
                        OcSegment(ImageQuality.Optimized, stringResource(Res.string.settings_image_quality_optimized), "demo_optimized"),
                        OcSegment(ImageQuality.Compressed, stringResource(Res.string.settings_image_quality_compressed), "demo_compressed"),
                    ),
                    selected = quality,
                    onSelect = {},
                    modifier = targets.target("quality"),
                )
            }
        }
        finger.Draw()
    }
}

@Composable
private fun Picked(title: String, choice: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
        choice()
    }
}

@Composable
private fun Change(title: String, from: String, to: String) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        val style = MaterialTheme.typography.bodySmall
        Text(title, style = style, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(from, style = style, color = c.textMuted)
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(12.dp))
        Text(to, style = style, fontWeight = FontWeight.Medium, color = c.textAccent)
    }
}
