package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import io.github.beppe2880.opencodemobile.core.ui.components.OcActionRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcActionSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_aside
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_edit
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_action_steer
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_steered
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_title
import org.jetbrains.compose.resources.stringResource

/**
 * What can still be done with a prompt that waits in the server inbox: deliver it at the next
 * step, ask it aside as a `/btw` side question, take it back into the message box, or remove it.
 * It closes by itself when the session takes the prompt meanwhile.
 */
@Composable
internal fun QueuedActionsSheet(actions: QueuedActions, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    OcActionSheet(
        title = stringResource(Res.string.chat_queued_title),
        onDismiss = { onEvent(ChatEvent.QueuedActionsFor(null)) },
        testTag = "chat_queued_actions",
    ) {
        if (!actions.steerable) {
            Text(
                stringResource(Res.string.chat_queued_steered),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = OcSpacing.gutter).padding(bottom = OcSpacing.xs),
            )
        }
        Text(
            actions.text,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textBase,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = OcSpacing.gutter).padding(bottom = OcSpacing.sm).testTag("chat_queued_actions_text"),
        )
        if (actions.steerable) {
            OcActionRow(
                title = stringResource(Res.string.chat_queued_action_steer),
                onClick = { onEvent(ChatEvent.SteerQueued(actions.id)) },
                icon = Icons.AutoMirrored.Outlined.Send,
                modifier = Modifier.testTag("chat_queued_action_steer"),
            )
        }
        if (actions.aside) {
            OcActionRow(
                title = stringResource(Res.string.chat_queued_action_aside),
                onClick = { onEvent(ChatEvent.AskQueuedAside(actions.id)) },
                icon = Icons.Outlined.QuestionAnswer,
                modifier = Modifier.testTag("chat_queued_action_aside"),
            )
        }
        OcActionRow(
            title = stringResource(Res.string.chat_queued_action_edit),
            onClick = { onEvent(ChatEvent.EditQueued(actions.id)) },
            icon = Icons.Outlined.Edit,
            modifier = Modifier.testTag("chat_queued_action_edit"),
        )
        OcDivider()
        OcActionRow(
            title = stringResource(Res.string.chat_queued_action_remove),
            onClick = { onEvent(ChatEvent.RemoveQueued(actions.id)) },
            icon = Icons.Outlined.DeleteOutline,
            destructive = true,
            modifier = Modifier.testTag("chat_queued_action_remove"),
        )
    }
}
