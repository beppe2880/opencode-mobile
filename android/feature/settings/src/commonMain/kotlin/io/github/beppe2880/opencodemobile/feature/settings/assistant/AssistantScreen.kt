package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcSkeleton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreviewContent
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_applied
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_apply
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_card_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_chat_hint
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_discard
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_done
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_example_code
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_example_compact
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_example_live
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_hero_text
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_hero_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_idea_dark
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_idea_keyboard
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_idea_quiet
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_needs_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_retry
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_source_agent_text
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_starting
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_undo
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_undone
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
fun AssistantScreen(
    state: AssistantState,
    onEvent: (AssistantEvent) -> Unit,
    preview: AreaPreviewContent,
    composer: AssistantComposerContent,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    Scaffold(
        modifier = modifier,
        containerColor = c.bgDeep,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            OcTopBar(
                title = stringResource(if (state.fromChat) Res.string.assistant_card_title else Res.string.assistant_title),
                subtitle = state.server.takeUnless { state.fromChat },
                leading = {
                    OcIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(UiRes.string.oc_back),
                        onClick = { onEvent(AssistantEvent.Back) },
                        modifier = Modifier.testTag("assistant_back_button"),
                    )
                },
            )
        },
        bottomBar = { if (state.server != null || state.stage is AssistantStage.Review) AssistantBar(state, onEvent, composer) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val list = rememberLazyListState()
            // A new answer is read from its top.
            LaunchedEffect(state.stage::class, state.asked) { list.scrollToItem(0) }
            LazyColumn(
                state = list,
                modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("assistant_list"),
                contentPadding = PaddingValues(horizontal = OcSpacing.gutter, vertical = OcSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                state.asked?.let { words -> item(key = "asked") { Request(words) } }
                state.agentError?.let { error -> item(key = "agent_error") { AgentErrorCard(error.resolve(), onEvent) } }
                when (val stage = state.stage) {
                    AssistantStage.Idle -> if (!state.fromChat) idle(state, onEvent)
                    AssistantStage.Asking -> item(key = "asking") {
                        Asking(stringResource(Res.string.assistant_starting))
                    }
                    is AssistantStage.Review -> review(stage, state, onEvent, preview)
                    is AssistantStage.Applied -> item(key = "applied") { AppliedCard(stage, state.settings, onEvent) }
                }
            }
        }
    }
    if (state.pickingModel) state.choices?.let { AgentModelSheet(it, onEvent) }
    state.consent?.let { ConsentSheet(it, onEvent) }
}

private fun LazyListScope.idle(state: AssistantState, onEvent: (AssistantEvent) -> Unit) {
    item(key = "hero") {
        val c = OcTheme.colors
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = OcSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Box(Modifier.size(48.dp).background(c.info.bg, RoundedCornerShape(OcRadius.xl)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.info.fg, modifier = Modifier.size(24.dp))
            }
            Text(
                stringResource(Res.string.assistant_hero_title),
                style = MaterialTheme.typography.titleMedium,
                color = c.textBase,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = OcSpacing.xs).semantics { heading() },
            )
            Text(
                stringResource(Res.string.assistant_hero_text),
                style = MaterialTheme.typography.bodyMedium,
                color = c.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp),
            )
        }
    }
    item(key = "server") {
        Text(
            state.server?.let { stringResource(Res.string.assistant_source_agent_text, it) }
                ?: stringResource(Res.string.assistant_needs_server),
            style = MaterialTheme.typography.bodySmall,
            color = OcTheme.colors.textMuted,
            modifier = Modifier.padding(horizontal = OcSpacing.xs),
        )
    }
    if (state.server != null) {
        item(key = "examples") {
            OcCard {
                EXAMPLES.forEachIndexed { i, example ->
                    if (i > 0) OcDivider()
                    val text = stringResource(example)
                    OcListRow(
                        title = text,
                        titleMaxLines = 2,
                        onClick = { onEvent(AssistantEvent.Send(text)) },
                        trailing = {
                            Icon(Icons.Outlined.ArrowUpward, contentDescription = null, tint = OcTheme.colors.iconMuted, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.testTag("assistant_example_$i"),
                    )
                }
            }
        }
    }
}

private val EXAMPLES = listOf(Res.string.assistant_example_compact, Res.string.assistant_example_code, Res.string.assistant_example_live)

/** What the user asked, like a prompt in a chat. */
@Composable
private fun Request(text: String) {
    val c = OcTheme.colors
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = c.userBubbleText,
            modifier = Modifier
                .padding(start = OcSpacing.xxl)
                .background(c.userBubbleBg, RoundedCornerShape(OcRadius.lg))
                .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm)
                .testTag("assistant_request"),
        )
    }
}

@Composable
private fun Asking(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        Row(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("assistant_asking"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            OcSpinner()
            Text(text, style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textMuted)
        }
        repeat(3) { OcSkeleton(Modifier.fillMaxWidth().height(56.dp), RoundedCornerShape(OcRadius.lg)) }
    }
}

@Composable
private fun AgentErrorCard(message: String, onEvent: (AssistantEvent) -> Unit) {
    val c = OcTheme.colors
    OcCard(
        color = c.danger.bg, borderColor = c.danger.border,
        modifier = Modifier.semantics {
            liveRegion = LiveRegionMode.Polite
        }.testTag("assistant_agent_error"),
    ) {
        Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = c.textBase)
            OcButton(
                text = stringResource(Res.string.assistant_retry),
                onClick = { onEvent(AssistantEvent.Retry) },
                variant = OcButtonVariant.Secondary,
                compact = true,
                modifier = Modifier.testTag("assistant_agent_retry_button"),
            )
        }
    }
}

@Composable
private fun AppliedCard(stage: AssistantStage.Applied, settings: AppSettings, onEvent: (AssistantEvent) -> Unit) {
    val c = OcTheme.colors
    val options = stage.changes.options
    OcCard(modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("assistant_applied")) {
        Column(Modifier.padding(OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                val tint = if (stage.undone) c.iconMuted else c.success.fg
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                Text(
                    if (stage.undone) {
                        stringResource(Res.string.assistant_undone)
                    } else {
                        pluralStringResource(Res.plurals.assistant_applied, options.size, options.size)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                )
            }
            if (!stage.undone) {
                Column {
                    options.forEachIndexed { i, option ->
                        if (i > 0) OcDivider()
                        val value = option.editable?.read?.invoke(settings) ?: return@forEachIndexed
                        ChangeLine(ProposedChange(option, value, reason = null), stage.changes.before)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                if (!stage.undone) {
                    OcButton(
                        text = stringResource(Res.string.assistant_undo),
                        onClick = { onEvent(AssistantEvent.Undo) },
                        variant = OcButtonVariant.Secondary,
                        modifier = Modifier.weight(1f).testTag("assistant_undo_button"),
                    )
                }
                OcButton(
                    text = stringResource(Res.string.assistant_done),
                    onClick = { onEvent(AssistantEvent.Back) },
                    modifier = Modifier.weight(1f).testTag("assistant_done_button"),
                )
            }
        }
    }
}

/** The message field and, with a proposal, the buttons that decide on it. */
@Composable
private fun AssistantBar(state: AssistantState, onEvent: (AssistantEvent) -> Unit, composer: AssistantComposerContent) {
    val c = OcTheme.colors
    val focus = LocalFocusManager.current
    val review = state.stage as? AssistantStage.Review
    if (!state.fromChat) {
        composer(
            AssistantComposerState(
                text = state.input,
                label = stringResource(Res.string.assistant_hero_title),
                placeholders = IDEAS.map { stringResource(it) },
                onSend = { request ->
                    focus.clearFocus()
                    onEvent(AssistantEvent.Send(request.words, request.attachments, request.references))
                },
                busy = state.stage == AssistantStage.Asking,
                onStop = { onEvent(AssistantEvent.Stop) },
                choices = state.choices,
                onPickModel = { onEvent(AssistantEvent.PickModel(true)) },
                onSelectAgent = { onEvent(AssistantEvent.AgentSelected(it)) },
            ),
        )
        return
    }
    Column(
        Modifier.fillMaxWidth().imePadding().windowInsetsPadding(WindowInsets.navigationBars),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            if (review != null && review.proposal.changes.isNotEmpty()) {
                val count = review.proposal.accepted.size
                Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                    OcButton(
                        text = stringResource(Res.string.assistant_discard),
                        onClick = { onEvent(AssistantEvent.Discard) },
                        variant = OcButtonVariant.Secondary,
                        modifier = Modifier.testTag("assistant_discard_button"),
                    )
                    OcButton(
                        text = pluralStringResource(Res.plurals.assistant_apply, count, count),
                        onClick = { onEvent(AssistantEvent.Apply) },
                        enabled = count > 0,
                        modifier = Modifier.weight(1f).testTag("assistant_apply_button"),
                    )
                }
            }
            if (review != null) {
                Text(stringResource(Res.string.assistant_chat_hint), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            }
        }
    }
}

/** Requests to take after, in the empty message box; other ones than the examples above it. */
private val IDEAS = listOf(Res.string.assistant_idea_dark, Res.string.assistant_idea_quiet, Res.string.assistant_idea_keyboard)
