package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.ViewCarousel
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcSectionHeader
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_answer
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_asks
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_attention
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_done
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_later
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_mark_read
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_permission
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_reply
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_review
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_unread
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_waiting
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val LIST = 0
private const val READ_CARD = 1
private const val PERMISSION_CARD = 2
private const val DONE = 3

/**
 * The list on Needs attention, a permission first and two unread replies; Review opens the cards:
 * the unread reply is swiped away as read, the permission is left for later, the review ends.
 */
@Composable
internal fun ReviewQueueDemo(active: Boolean) {
    val c = OcTheme.colors
    var step by remember { mutableIntStateOf(READ_CARD) }
    val cardX = remember { Animatable(0f) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(
        active,
        finalFrame = {
            step = PERMISSION_CARD
            cardX.snapTo(0f)
            finger.hide()
        },
    ) {
        step = LIST
        cardX.snapTo(0f)
        delay(1200)
        finger.show(targets.center("review") + Offset(0f, 80f))
        finger.moveTo(targets.center("review"))
        finger.tap()
        step = READ_CARD
        finger.hide()
        delay(1600)
        val start = targets.center("card")
        finger.show(start)
        coroutineScope {
            launch { finger.drag(start + Offset(360f, 0f), durationMillis = 500) }
            launch {
                delay(110)
                cardX.animateTo(1_000f, tween(520))
            }
        }
        finger.hide()
        step = PERMISSION_CARD
        cardX.snapTo(0f)
        delay(1800)
        finger.show(targets.center("later") + Offset(0f, 70f))
        finger.moveTo(targets.center("later"))
        finger.tap()
        finger.hide()
        step = DONE
        delay(2000)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgDeep)) {
        AnimatedContent(step == LIST, transitionSpec = { fadeIn() togetherWith fadeOut() }) { list ->
            if (list) DemoAttentionList(targets) else DemoReview(step, cardX.value, targets)
        }
        finger.Draw()
    }
}

@Composable
private fun DemoAttentionList(targets: DemoTargets) {
    Column(Modifier.fillMaxSize().padding(top = OcSpacing.sm)) {
        Row(
            Modifier.padding(horizontal = OcSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            OcSegmentedControl(
                segments = listOf(
                    OcSegment(0, stringResource(Res.string.tips_o_review_queue_attention, 3), "demo_attention"),
                    OcSegment(1, stringResource(Res.string.tips_o_review_queue_all), "demo_all"),
                ),
                selected = 0,
                onSelect = {},
                modifier = Modifier.weight(1f),
            )
            OcButton(
                text = stringResource(Res.string.tips_o_review_queue_review),
                onClick = {},
                compact = true,
                leadingIcon = Icons.Outlined.ViewCarousel,
                modifier = Modifier.then(targets.target("review")),
            )
        }
        OcSectionHeader(stringResource(Res.string.tips_o_review_queue_waiting, 1), Modifier.padding(horizontal = OcSpacing.md))
        DemoSessionRow(
            "Deploy staging",
            "infra",
            "5m",
            trailing = { OcBadge(stringResource(Res.string.tips_o_review_queue_permission), OcTheme.colors.warning) },
        )
        OcSectionHeader("Unread · 2", Modifier.padding(horizontal = OcSpacing.md))
        DemoSessionRow("Fix flaky RSS test", "blog", "2m", trailing = { Dot() })
        DemoSessionRow("Tidy shell aliases", "dotfiles", "1h", trailing = { Dot() })
    }
}

@Composable
private fun DemoReview(step: Int, cardX: Float, targets: DemoTargets) {
    val c = OcTheme.colors
    Column(Modifier.fillMaxSize().padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        if (step == DONE) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.CenterVertically),
            ) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(OcRadius.lg)).background(c.success.bg), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = c.success.fg)
                }
                Text(stringResource(Res.string.tips_o_review_queue_done), style = MaterialTheme.typography.titleSmall, color = c.textBase)
            }
            return@Column
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (step == READ_CARD) {
                DemoCard(
                    permission = true,
                    modifier = Modifier.graphicsLayer {
                        scaleX = 0.94f
                        scaleY = 0.94f
                        translationY = 24f
                        alpha = 0.6f
                    },
                )
            }
            DemoCard(
                permission = step == PERMISSION_CARD,
                modifier = Modifier
                    .then(targets.target("card"))
                    .graphicsLayer {
                        translationX = cardX
                        rotationZ = cardX / 160f
                    },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            OcButton(
                text = stringResource(Res.string.tips_o_review_queue_later),
                onClick = {},
                variant = OcButtonVariant.Secondary,
                compact = true,
                leadingIcon = Icons.Outlined.Schedule,
                modifier = Modifier.weight(1f).then(targets.target("later")),
            )
            OcButton(
                text = stringResource(if (step == PERMISSION_CARD) Res.string.tips_o_review_queue_answer else Res.string.tips_o_review_queue_mark_read),
                onClick = {},
                compact = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DemoCard(permission: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.xl)
    Column(
        modifier
            .fillMaxSize()
            .clip(shape)
            .background(c.layer01)
            .border(1.dp, if (permission) c.warning.border else c.borderBase, shape)
            .padding(OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        OcBadge(
            stringResource(if (permission) Res.string.tips_o_review_queue_permission else Res.string.tips_o_review_queue_unread),
            if (permission) c.warning else c.info,
        )
        Text(
            if (permission) "Deploy staging" else "Fix flaky RSS test",
            style = MaterialTheme.typography.titleSmall,
            color = c.textBase,
        )
        Text(if (permission) "infra" else "blog", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        if (permission) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OcRadius.lg))
                    .background(if (c.isDark) c.layer02 else c.warning.bg)
                    .border(1.dp, c.warning.border, RoundedCornerShape(OcRadius.lg))
                    .padding(OcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = c.warning.fg, modifier = Modifier.size(16.dp))
                    Text(
                        stringResource(Res.string.tips_o_review_queue_asks, "bash"),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textBase,
                    )
                }
                Text("kubectl apply -f staging.yaml", style = OcTheme.mono.codeSmall, color = c.textBase)
            }
        } else {
            Text(stringResource(Res.string.tips_o_review_queue_reply), style = MaterialTheme.typography.bodySmall, color = c.textBase)
        }
    }
}

@Composable
private fun Dot() {
    Box(Modifier.size(8.dp).clip(CircleShape).background(OcTheme.colors.info.fg))
}
