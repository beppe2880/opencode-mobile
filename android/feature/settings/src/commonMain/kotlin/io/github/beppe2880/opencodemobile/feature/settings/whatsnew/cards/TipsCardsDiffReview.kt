package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.RateReview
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_diff_review_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_diff_review_button
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_diff_review_comment
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_diff_review_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_diff_review_lines
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_diff_review_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_diff_review_status
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_diff_review_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoComposer
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoUserBubble
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The card of comments on diff lines; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsDiffReview: List<FeatureCard> = listOf(
    FeatureCard(
        id = "diff-review",
        version = "0.27.0",
        icon = Icons.Outlined.RateReview,
        title = Res.string.tips_diff_review_title,
        body = Res.string.tips_diff_review_body,
        demoDescription = Res.string.tips_diff_review_demo,
        author = "beppe2880",
        pullRequest = 451,
        demo = { DiffReviewDemo(it) },
    ),
)

private enum class DemoKind { Context, Removed, Added }

private class DemoDiffLine(val old: Int?, val new: Int?, val kind: DemoKind, val text: String)

private val demoLines = listOf(
    DemoDiffLine(10, 10, DemoKind.Context, "data class Session("),
    DemoDiffLine(11, null, DemoKind.Removed, "    val id: String,"),
    DemoDiffLine(null, 11, DemoKind.Added, "    val id: SessionId,"),
    DemoDiffLine(null, 12, DemoKind.Added, "    val title: String,"),
    DemoDiffLine(12, 13, DemoKind.Context, "    val directory: String,"),
)

/** The commented lines (indices of [demoLines]). */
private val COMMENTED = 2..3

/**
 * Steps: plain diff, one line, a range with its bar, typing, the comment under its lines, the
 * review card in the message box, and the sent message with the same card.
 */
private const val STEP_RANGE = 2
private const val STEP_TYPING = 3
private const val STEP_SAVED = 4
private const val STEP_DRAFT = 5
private const val STEP_SENT = 6

/** Lines 11–12 of the new file are tapped and commented; the comment goes into the message box as a card and is sent. */
@Composable
private fun DiffReviewDemo(active: Boolean) {
    val c = OcTheme.colors
    val comment = stringResource(Res.string.tips_diff_review_comment)
    val message = stringResource(Res.string.tips_diff_review_message)
    var step by remember { mutableIntStateOf(STEP_SAVED) }
    var typed by remember { mutableIntStateOf(comment.length) }
    var typedMessage by remember { mutableIntStateOf(0) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    // The send button sits in the bottom end corner of the message box.
    val sendInset = with(LocalDensity.current) { Offset(28.dp.toPx(), 28.dp.toPx()) }
    DemoLoop(
        active,
        finalFrame = {
            step = STEP_SAVED
            typed = comment.length
            finger.hide()
        },
    ) {
        step = 0
        typed = 0
        typedMessage = 0
        delay(700)
        finger.show(targets.center("line2") + Offset(0f, 160f))
        finger.moveTo(targets.center("line2"))
        finger.tap()
        step = 1
        delay(500)
        finger.moveTo(targets.center("line3"))
        finger.tap()
        step = STEP_RANGE
        delay(700)
        finger.moveTo(targets.center("comment"))
        finger.tap()
        finger.hide()
        step = STEP_TYPING
        while (typed < comment.length) {
            typed++
            delay(40)
        }
        delay(600)
        step = STEP_SAVED
        delay(1400)
        finger.show(targets.center("status") + Offset(0f, 120f))
        finger.moveTo(targets.center("status"))
        finger.tap()
        finger.hide()
        step = STEP_DRAFT
        delay(500)
        while (typedMessage < message.length) {
            typedMessage++
            delay(40)
        }
        delay(900)
        targets.bounds("composer")?.let { box ->
            val send = Offset(box.right - sendInset.x, box.bottom - sendInset.y)
            finger.show(send + Offset(0f, 120f))
            finger.moveTo(send)
            finger.tap()
            finger.hide()
        }
        step = STEP_SENT
        delay(2800)
    }
    Box(Modifier.fillMaxSize().background(c.bgDeep).then(targets.root())) {
        when (step) {
            STEP_DRAFT -> Box(Modifier.fillMaxSize().padding(OcSpacing.sm), contentAlignment = Alignment.BottomCenter) {
                DemoComposer(
                    text = message.take(typedMessage),
                    attachments = { DemoReviewCard(comment, Modifier.padding(bottom = OcSpacing.xs)) },
                    modifier = targets.target("composer"),
                )
            }
            STEP_SENT -> Column(Modifier.fillMaxSize().padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                DemoUserBubble(message)
                DemoReviewCard(comment, Modifier.padding(start = 48.dp))
            }
            else -> DiffScene(step, comment.take(typed), comment, targets)
        }
        finger.Draw()
    }
}

@Composable
private fun DiffScene(step: Int, typed: String, comment: String, targets: DemoTargets) {
    val c = OcTheme.colors
    val selected = when (step) {
        1 -> 2..2
        STEP_RANGE, STEP_TYPING -> COMMENTED
        else -> IntRange.EMPTY
    }
    val commented = if (step >= STEP_SAVED) COMMENTED else IntRange.EMPTY
    Column(Modifier.fillMaxSize().padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OcRadius.md))
                .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.md))
                .background(c.layer01),
        ) {
            Text(
                "app/Session.kt",
                style = OcTheme.mono.codeSmall,
                color = c.textBase,
                modifier = Modifier.padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
            )
            demoLines.forEachIndexed { index, line ->
                DemoDiffRow(line, selected = index in selected, commented = index in commented, modifier = targets.target("line$index"))
                // Like the changes sheet: the comment right under its last line.
                if (step >= STEP_SAVED && index == COMMENTED.last) {
                    Box(
                        Modifier
                            .padding(OcSpacing.xs)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(OcRadius.md))
                            .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.md))
                            .background(c.bgBase)
                            .padding(OcSpacing.sm),
                    ) {
                        DemoComment(comment)
                    }
                }
            }
        }
        when (step) {
            STEP_RANGE -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.tips_diff_review_lines, 11, 12),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textBase,
                    modifier = Modifier.weight(1f),
                )
                OcButton(
                    text = stringResource(Res.string.tips_diff_review_button),
                    onClick = {},
                    leadingIcon = Icons.Outlined.AddComment,
                    compact = true,
                    modifier = targets.target("comment"),
                )
            }
            STEP_TYPING -> Text(
                typed,
                style = MaterialTheme.typography.bodySmall,
                color = c.textBase,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OcRadius.md))
                    .border(1.dp, c.borderFocus, RoundedCornerShape(OcRadius.md))
                    .background(c.bgBase)
                    .padding(OcSpacing.sm),
            )
            STEP_SAVED -> OcChip(
                text = pluralStringResource(Res.plurals.tips_diff_review_status, 1, 1),
                onClick = {},
                leadingIcon = Icons.Outlined.RateReview,
                modifier = targets.target("status"),
            )
        }
    }
}

/** A comment as the chat shows it: a speech-bubble icon and the text. */
@Composable
private fun DemoComment(comment: String) {
    val c = OcTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = c.textAccent, modifier = Modifier.padding(top = 2.dp).size(16.dp))
        Text(comment, style = MaterialTheme.typography.bodySmall, color = c.textBase, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** The review card of the message box and of the sent message: the file, the commented lines and the comment. */
@Composable
private fun DemoReviewCard(comment: String, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, c.borderBase, shape)
            .background(c.layer01)
            .padding(OcSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            Icon(Icons.Outlined.RateReview, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(16.dp))
            Text(pluralStringResource(Res.plurals.tips_diff_review_status, 1, 1), style = MaterialTheme.typography.labelMedium, color = c.textBase)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            Text("app/Session.kt", style = OcTheme.mono.codeSmall, color = c.textBase)
            Text(stringResource(Res.string.tips_diff_review_lines, 11, 12), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(OcRadius.sm)).border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.sm))) {
            COMMENTED.forEach { DemoDiffRow(demoLines[it], selected = false, commented = false) }
        }
        DemoComment(comment)
    }
}

/** A diff line as the changes show it: numbers, marker, tint (blue while selected) and a bar on its start edge when commented. */
@Composable
private fun DemoDiffRow(line: DemoDiffLine, selected: Boolean, commented: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val background = when {
        selected -> c.info.bg
        line.kind == DemoKind.Added -> c.diff.addedBackground
        line.kind == DemoKind.Removed -> c.diff.removedBackground
        else -> c.diff.contextBackground
    }
    val bar = c.bgAccent.takeIf { commented }
    val marker = when (line.kind) {
        DemoKind.Added -> "+ "
        DemoKind.Removed -> "- "
        DemoKind.Context -> "  "
    }
    Text(
        text = "${(line.old?.toString() ?: "").padStart(2)} ${(line.new?.toString() ?: "").padStart(2)}  $marker${line.text}",
        style = OcTheme.mono.codeSmall,
        color = c.diff.text,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .then(if (bar != null) Modifier.drawBehind { drawRect(bar, size = Size(3.dp.toPx(), size.height)) } else Modifier)
            .padding(horizontal = OcSpacing.sm, vertical = 3.dp),
    )
}
