package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.selios.reend.components.field.ReEndEyebrow
import com.selios.reend.components.field.ReEndFieldRow
import com.selios.reend.components.field.ReEndNotice
import com.selios.reend.components.field.ReEndSegmentedProgress
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEditMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcLedgerTag
import io.github.beppe2880.opencodemobile.core.ui.components.editable
import io.github.beppe2880.opencodemobile.core.ui.text.formatCost
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokenTotal
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokens
import io.github.beppe2880.opencodemobile.core.ui.text.runningSummary
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_background_action
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_background_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_context
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_offline
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue_edit
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue_steer
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_restore
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_reverted
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_unauthorized
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_working
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** Everything below the transcript: banners, permission and question cards, completions, composer. */
@Composable
internal fun BottomArea(
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    onAttachPhoto: () -> Unit,
    onAttachFile: () -> Unit,
    voice: VoiceInput? = null,
    onDictate: () -> Unit = {},
    onVoice: (VoiceInputEvent) -> Unit = {},
    onHoldVoice: () -> Unit = {},
) {
    val editMode = LocalEditMode.current
    Column(
        modifier = Modifier
            .widthIn(max = OcSpacing.contentMaxWidth)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = OcSpacing.md, end = OcSpacing.md, bottom = OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        val offline = when (state.connection) {
            ConnectionState.Reconnecting, ConnectionState.Disconnected -> Res.string.chat_offline
            ConnectionState.Unauthorized -> Res.string.chat_unauthorized
            ConnectionState.Connected, ConnectionState.Connecting -> null
        }
        offline?.let { message ->
            // field-bloom: the banner is the yellow-flag notice, in both states; it wipes in from the left.
            WipeIn(Modifier.fillMaxWidth().testTag("chat_offline_banner")) {
                ReEndNotice(text = stringResource(message))
            }
        }
        state.permissions.firstOrNull()?.let { request ->
            PermissionCard(
                request = request,
                pendingCount = state.permissions.size,
                replying = state.replyingPermission == request.id,
                collapsed = state.isPermissionCollapsed(request.id),
                onCollapse = { onEvent(ChatEvent.CollapsePermission(request.id, it)) },
                onReply = { onEvent(ChatEvent.ReplyPermission(request.id, it)) },
                modifier = Modifier.editable(SettingsPart.PendingCards, editMode),
            )
        }
        if (state.permissions.isEmpty()) {
            state.forms.firstOrNull()?.let { form ->
                FormCard(
                    form = form,
                    answers = state.formAnswers,
                    pendingCount = state.forms.size,
                    submitting = state.submittingForm,
                    collapsed = state.isFormCollapsed(form.id),
                    onCollapse = { onEvent(ChatEvent.CollapseForm(form.id, it)) },
                    onAnswer = { key, answer -> onEvent(ChatEvent.FormAnswerChanged(key, answer)) },
                    onSubmit = { onEvent(ChatEvent.SubmitForm) },
                    onDismiss = { onEvent(ChatEvent.DismissForm) },
                    modifier = Modifier.editable(SettingsPart.PendingCards, editMode),
                )
            }
        }
        state.backgroundable?.let { work ->
            WipeIn { BackgroundHint(work, onMove = { onEvent(ChatEvent.MoveToBackground) }) }
        }
        if (state.revertedCount > 0) {
            WipeIn { RevertBanner(state.revertedCount, onRestore = { onEvent(ChatEvent.RestoreRevert) }) }
        }
        if (state.queued.isNotEmpty()) {
            QueuedPrompts(state.queued, onEvent)
        }
        // Part of this column, so the transcript above ends before them and is never covered.
        RunningChipsBar(state, onEvent)
        BtwStatus(state, onEvent)
        // Right above the message box, so the list stays next to the text it completes.
        if (state.suggestions.isNotEmpty()) {
            SuggestionList(state.suggestions, onPick = { onEvent(ChatEvent.PickSuggestion(it)) })
        }
        // Live numbers of the chat, one row of real data above the composer.
        HudStrip(state)
        Composer(
            state,
            onEvent,
            onAttachPhoto,
            onAttachFile,
            modifier = Modifier.editable(SettingsPart.ComposerBox, editMode),
            voice = voice,
            onDictate = onDictate,
            onVoice = onVoice,
            onHoldVoice = onHoldVoice,
        )
    }
}

/** Appears once [work] has run for a few seconds, like the TUI's ctrl+b hint. */
@Composable
private fun BackgroundHint(work: BackgroundableWork, onMove: () -> Unit) {
    var visible by remember(work.key) { mutableStateOf(false) }
    LaunchedEffect(work.key) {
        val elapsed = work.startedAt?.let { Clock.System.now().toEpochMilliseconds() - it } ?: 0L
        delay((BackgroundableWork.HINT_DELAY_MS - elapsed).coerceAtLeast(0))
        visible = true
    }
    if (!visible) return
    val c = OcTheme.colors
    val re = ReEndTheme.colors
    // field-bloom: a white island with an ink hairline, not white-on-white on the paper.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(re.surface1, RoundedCornerShape(OcRadius.lg))
            .border(1.dp, re.border, RoundedCornerShape(OcRadius.lg))
            .padding(start = OcSpacing.md, end = OcSpacing.xs)
            .testTag("chat_background_hint"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Terminal, null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
        Text(
            stringResource(Res.string.chat_background_hint),
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
            modifier = Modifier.weight(1f).padding(horizontal = OcSpacing.sm),
        )
        OcButton(
            text = stringResource(Res.string.chat_background_action),
            onClick = onMove,
            variant = OcButtonVariant.Ghost,
            compact = true,
            modifier = Modifier.testTag("chat_background_button"),
        )
    }
}

@Composable
private fun RevertBanner(count: Int, onRestore: () -> Unit) {
    val c = OcTheme.colors
    val re = ReEndTheme.colors
    // field-bloom: a white island with an ink hairline, not white-on-white on the paper.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(re.surface1, RoundedCornerShape(OcRadius.lg))
            .border(1.dp, re.border, RoundedCornerShape(OcRadius.lg))
            .padding(start = OcSpacing.md, end = OcSpacing.xs)
            .testTag("chat_revert_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
        Text(
            pluralStringResource(Res.plurals.chat_reverted, count, count),
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
            modifier = Modifier.weight(1f).padding(horizontal = OcSpacing.sm),
        )
        OcButton(
            text = stringResource(Res.string.chat_restore),
            onClick = onRestore,
            variant = OcButtonVariant.Ghost,
            compact = true,
            modifier = Modifier.testTag("chat_revert_restore_button"),
        )
    }
}

/** Prompts waiting for the agent to finish, each one can be sent now, edited or removed. */
@Composable
private fun QueuedPrompts(queued: List<QueuedPrompt>, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    OcCard(modifier = Modifier.fillMaxWidth().testTag("chat_queue"), shape = RoundedCornerShape(OcRadius.lg)) {
        Row(
            modifier = Modifier.padding(start = OcSpacing.md, end = OcSpacing.md, top = OcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            Icon(Icons.Outlined.Schedule, null, tint = c.iconMuted, modifier = Modifier.size(14.dp))
            Text(
                pluralStringResource(Res.plurals.chat_queue_title, queued.size, queued.size),
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
            )
        }
        LazyColumn(Modifier.heightIn(max = 200.dp)) {
            itemsIndexed(queued, key = { _, it -> it.id }) { index, prompt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = OcSpacing.md, end = OcSpacing.xxs)
                        .testTag("chat_queued_${prompt.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    OcLedgerTag(number = index + 1)
                    Text(
                        prompt.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textBase,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    OcIconButton(
                        icon = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = stringResource(Res.string.chat_queue_steer),
                        onClick = { onEvent(ChatEvent.SteerQueued(prompt.id)) },
                        iconSize = 18.dp,
                        modifier = Modifier.testTag("chat_queued_steer_${prompt.id}"),
                    )
                    OcIconButton(
                        icon = Icons.Outlined.Edit,
                        contentDescription = stringResource(Res.string.chat_queue_edit),
                        onClick = { onEvent(ChatEvent.EditQueued(prompt.id)) },
                        iconSize = 18.dp,
                        modifier = Modifier.testTag("chat_queued_edit_${prompt.id}"),
                    )
                    OcIconButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = stringResource(Res.string.chat_queue_remove),
                        onClick = { onEvent(ChatEvent.RemoveQueued(prompt.id)) },
                        iconSize = 18.dp,
                        modifier = Modifier.testTag("chat_queued_remove_${prompt.id}"),
                    )
                }
            }
        }
    }
}

/** `@` file and `/` command completions; tapping one completes the draft. */
@Composable
private fun SuggestionList(suggestions: List<Suggestion>, onPick: (Suggestion) -> Unit) {
    val c = OcTheme.colors
    OcCard(modifier = Modifier.fillMaxWidth().testTag("chat_suggestions"), shape = RoundedCornerShape(OcRadius.lg)) {
        LazyColumn(Modifier.heightIn(max = 220.dp)) {
            itemsIndexed(suggestions, key = { _, it -> it.key }) { index, suggestion ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(suggestion) }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs)
                        .testTag("chat_suggestion_${suggestion.key}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    OcLedgerTag(number = index + 1)
                    when (suggestion) {
                        is Suggestion.File -> {
                            Icon(Icons.Outlined.Description, null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
                            Text(
                                suggestion.path,
                                style = OcTheme.mono.codeSmall,
                                color = c.textBase,
                                maxLines = 1,
                                overflow = TextOverflow.StartEllipsis,
                            )
                        }
                        is Suggestion.Slash -> {
                            Text("/${suggestion.name}", style = OcTheme.mono.code, color = c.textBase)
                            suggestion.description?.let {
                                Text(
                                    it.resolve(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * field-bloom HUD: a 字段 row of real numbers above the composer — the context the next step
 * uses, what runs right now, and the cost and tokens of the last finished turn. Hidden
 * entirely when there is nothing to show; while a message streams a segmented band runs
 * (progress is never invented, so no percentage is claimed).
 */
@Composable
private fun HudStrip(state: ChatState) {
    val re = ReEndTheme.colors
    val context = state.context
    val work = state.work
    val footer = state.items.lastOrNull { it is ChatItem.Footer } as? ChatItem.Footer
    val streaming = state.running && state.items.any {
        (it is ChatItem.Text && it.streaming) ||
            (it is ChatItem.Reasoning && it.streaming) ||
            (it is ChatItem.Thoughts && it.streaming)
    }
    // Every entry reads straight out of the state; nothing is filled in.
    val fields = buildList {
        if (context != null) {
            val label = context.percent?.let { "$it%" } ?: formatTokens(context.tokens)
            add("chat_hud_context" to "${stringResource(Res.string.chat_context)} $label")
        }
        if (!work.isEmpty) add("chat_hud_running" to runningSummary(work))
        if (footer != null) {
            val parts = listOfNotNull(
                formatCost(footer.cost).takeIf { it.isNotEmpty() },
                formatTokenTotal(footer.totalTokens).takeIf { footer.totalTokens > 0 },
            )
            if (parts.isNotEmpty()) add("chat_hud_cost" to parts.joinToString(" · "))
        }
    }
    if (fields.isEmpty() && !streaming) return
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            fields.forEachIndexed { index, (tag, text) ->
                if (index > 0) Text("│", style = MaterialTheme.typography.labelSmall, color = re.borderStrong)
                Box(Modifier.testTag(tag)) {
                    ReEndFieldRow(listOf(text))
                }
            }
            Spacer(Modifier.weight(1f))
        }
        if (streaming) {
            ReEndEyebrow(stringResource(Res.string.chat_working), slash = true, modifier = Modifier.padding(top = 4.dp))
            ReEndSegmentedProgress(
                progress = null,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("chat_hud_stream"),
            )
        }
    }
}

/**
 * Notices and banners wipe in from the left once (280ms mech); under reduced motion they are
 * there at once. The reveal clips the drawn content, so nothing shifts.
 */
@Composable
private fun WipeIn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val reduceMotion = ReEndTheme.reduceMotion
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(WIPE_MS, easing = ReEndEasing.mech))
            progress.snapTo(1f)
        }
    }
    Box(
        modifier.drawWithContent {
            if (progress.value >= 1f) {
                drawContent()
            } else {
                clipRect(0f, 0f, size.width * progress.value, size.height) { this@drawWithContent.drawContent() }
            }
        },
    ) {
        content()
    }
}

private const val WIPE_MS = 280
