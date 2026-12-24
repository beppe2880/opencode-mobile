package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.ui.components.OcRoundIconButton
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_send
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_stop
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * The message box of the chat for a single request outside one: the same frame, agent selector,
 * model button and send button as [Composer], without attachments, commands or voice. The app
 * hands it to features that cannot depend on the chat.
 */
@Composable
fun AskComposer(
    text: String,
    onTextChange: (String) -> Unit,
    /** Names the field for screen readers. */
    label: String,
    /** Shown one after the other while the box is empty. */
    placeholders: List<String>,
    canSend: Boolean,
    onSend: () -> Unit,
    /** The request is on its way: the send button stops it. */
    busy: Boolean,
    onStop: () -> Unit,
    model: ModelRef?,
    modelLabel: ModelLabel?,
    onPickModel: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    /** No selector without agents. */
    agents: List<Agent> = emptyList(),
    agent: String? = null,
    onSelectAgent: (String) -> Unit = {},
    /** The outline takes the color of the agent, as chosen in Settings. */
    agentOutline: Boolean = true,
) {
    val c = OcTheme.colors
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val outline = animateColorAsState(
        if (agentOutline && agents.isNotEmpty()) c.agents.forAgent(agent ?: agents.first().id) else c.borderStrong,
        label = "composer_outline",
    )
    MorphingComposerFrame(compact = false, reducedMotion = reducedMotion, outline = outline, pill = {}, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = OcSpacing.md, end = OcSpacing.xs, top = OcSpacing.sm, bottom = OcSpacing.xs)) {
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = OcSpacing.sm, top = OcSpacing.xs, bottom = OcSpacing.xs)
                    .heightIn(min = 40.dp)
                    .semantics { contentDescription = label }
                    .testTag("${testTagPrefix}_field"),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textBase),
                cursorBrush = SolidColor(c.bgAccent),
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) ChangingPlaceholder(placeholders, still = reducedMotion)
                        field()
                    }
                },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    if (agents.isNotEmpty()) AgentSelector(agents, agent, onSelectAgent)
                    ModelButton(
                        model = model,
                        label = modelLabel,
                        onClick = onPickModel,
                        modifier = Modifier.weight(1f, fill = false).widthIn(max = 280.dp).testTag("${testTagPrefix}_model_selector"),
                    )
                }
                if (busy) {
                    OcRoundIconButton(
                        icon = Icons.Filled.Stop,
                        contentDescription = stringResource(Res.string.chat_stop),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onStop()
                        },
                        container = c.danger.bg,
                        content = c.danger.fg,
                        modifier = Modifier.testTag("${testTagPrefix}_stop_button"),
                    )
                } else {
                    OcRoundIconButton(
                        icon = Icons.Outlined.ArrowUpward,
                        contentDescription = stringResource(Res.string.chat_send),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSend()
                        },
                        enabled = canSend,
                        modifier = Modifier.testTag("${testTagPrefix}_send_button"),
                    )
                }
            }
        }
    }
}

/** One of [texts] at a time, fading into the next; only the first when [still]. Not read: the field has a label. */
@Composable
private fun ChangingPlaceholder(texts: List<String>, still: Boolean) {
    var index by remember(texts) { mutableIntStateOf(0) }
    LaunchedEffect(texts, still) {
        while (!still && texts.size > 1) {
            delay(PLACEHOLDER_MS)
            index = (index + 1) % texts.size
        }
    }
    AnimatedContent(
        targetState = texts.getOrElse(index) { "" },
        transitionSpec = { fadeIn(tween(PLACEHOLDER_FADE_MS, delayMillis = PLACEHOLDER_FADE_MS / 2)) togetherWith fadeOut(tween(PLACEHOLDER_FADE_MS)) },
        modifier = Modifier.clearAndSetSemantics { },
        label = "placeholder",
    ) {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val PLACEHOLDER_MS = 3_200L
private const val PLACEHOLDER_FADE_MS = 300
