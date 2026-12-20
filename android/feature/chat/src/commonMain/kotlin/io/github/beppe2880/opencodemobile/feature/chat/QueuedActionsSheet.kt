package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_aside
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_aside_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_edit
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_edit_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_remove_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_steer
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_steer_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_steered
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_waiting
import org.jetbrains.compose.resources.stringResource

/**
 * What can still be done with a prompt that waits in the server inbox: deliver it at the next
 * step, ask it aside as a `/btw` side question, take it back into the message box, or remove it.
 * It closes by itself when the session takes the prompt meanwhile.
 */
@Composable
internal fun QueuedActionsSheet(actions: QueuedActions, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val iconTint = c.iconBase
    OcBottomSheet(onDismiss = { onEvent(ChatEvent.QueuedActionsFor(null)) }, testTag = "chat_queued_actions") {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = OcSpacing.md)) {
            Text(
                stringResource(Res.string.chat_queued_title),
                style = MaterialTheme.typography.titleSmall,
                color = c.textBase,
                modifier = Modifier.padding(horizontal = OcSpacing.lg).padding(top = OcSpacing.sm).semantics { heading() },
            )
            Text(
                stringResource(if (actions.steerable) Res.string.chat_queued_waiting else Res.string.chat_queued_steered),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = OcSpacing.lg),
            )
            Text(
                actions.text,
                style = MaterialTheme.typography.bodyMedium,
                color = c.textBase,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm).testTag("chat_queued_actions_text"),
            )
            if (actions.steerable) {
                OcListRow(
                    title = stringResource(Res.string.chat_queued_action_steer),
                    subtitle = stringResource(Res.string.chat_queued_action_steer_hint),
                    subtitleMaxLines = 2,
                    onClick = { onEvent(ChatEvent.SteerQueued(actions.id)) },
                    leading = { Icon(Icons.AutoMirrored.Outlined.Send, null, tint = iconTint) },
                    modifier = Modifier.testTag("chat_queued_action_steer"),
                )
            }
            if (actions.aside) {
                OcListRow(
                    title = stringResource(Res.string.chat_queued_action_aside),
                    subtitle = stringResource(Res.string.chat_queued_action_aside_hint),
                    subtitleMaxLines = 2,
                    onClick = { onEvent(ChatEvent.AskQueuedAside(actions.id)) },
                    leading = { Icon(Icons.Outlined.QuestionAnswer, null, tint = iconTint) },
                    modifier = Modifier.testTag("chat_queued_action_aside"),
                )
            }
            OcListRow(
                title = stringResource(Res.string.chat_queued_action_edit),
                subtitle = stringResource(Res.string.chat_queued_action_edit_hint),
                subtitleMaxLines = 2,
                onClick = { onEvent(ChatEvent.EditQueued(actions.id)) },
                leading = { Icon(Icons.Outlined.Edit, null, tint = iconTint) },
                modifier = Modifier.testTag("chat_queued_action_edit"),
            )
            OcListRow(
                title = stringResource(Res.string.chat_queued_action_remove),
                subtitle = stringResource(Res.string.chat_queued_action_remove_hint),
                subtitleMaxLines = 2,
                onClick = { onEvent(ChatEvent.RemoveQueued(actions.id)) },
                leading = { Icon(Icons.Outlined.DeleteOutline, null, tint = c.danger.fg) },
                titleColor = c.danger.fg,
                modifier = Modifier.testTag("chat_queued_action_remove"),
            )
        }
    }
}
