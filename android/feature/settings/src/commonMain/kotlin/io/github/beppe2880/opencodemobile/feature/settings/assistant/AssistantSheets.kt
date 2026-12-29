package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AssistantError
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcModelPicker
import io.github.beppe2880.opencodemobile.core.ui.components.OcPasswordField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.components.OcSkeleton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.SettingTitle
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_cancel
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_agent_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_agree
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_hide
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_never
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_sent
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_show
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_dictation_key
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_dictation_key_text
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_dictation_key_use
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_done
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_busy
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_credit
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_forbidden
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_model
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_network
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_no_key
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_no_model
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_provider
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_rate
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_rate_wait
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_refused
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_timeout
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_unauthorized
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_error_unusable
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_key
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_key_remove
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_key_save
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_key_saved
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_key_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_model
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_model_empty
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_model_needs_key
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_model_none
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_model_search
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_setup
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_setup_text
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
private fun SheetTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = OcTheme.colors.textBase,
        modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm).semantics { heading() },
    )
}

@Composable
internal fun SetupSheet(state: AssistantState, onEvent: (AssistantEvent) -> Unit) {
    OcBottomSheet(onDismiss = { onEvent(AssistantEvent.Configure(false)) }, testTag = "assistant_setup_sheet") {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()) {
            SetupForm(state, onEvent)
            OcButton(
                text = stringResource(Res.string.assistant_done),
                onClick = { onEvent(AssistantEvent.Configure(false)) },
                modifier = Modifier.fillMaxWidth().padding(OcSpacing.lg).testTag("assistant_setup_done"),
            )
        }
    }
}

/** The provider, its key and its model. */
@Composable
internal fun SetupForm(state: AssistantState, onEvent: (AssistantEvent) -> Unit) {
    val c = OcTheme.colors
    val setup = state.setup
    val provider = setup.provider
    Column(Modifier.fillMaxWidth().padding(vertical = OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        Column(Modifier.padding(horizontal = OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Column {
                Text(
                    stringResource(Res.string.assistant_setup),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(Res.string.assistant_setup_text), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            }
            OcSegmentedControl(
                segments = AiProvider.entries.map { OcSegment(it, it.label, "assistant_provider_${it.name.lowercase()}") },
                selected = provider,
                onSelect = { onEvent(AssistantEvent.ProviderSelected(it)) },
            )
        }
        OcDivider()
        KeyForm(state, onEvent)
        OcDivider()
        val listable = setup.hasKey || provider == AiProvider.OpenRouter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = listable, role = Role.DropdownList) { onEvent(AssistantEvent.PickModel(true)) }
                .heightIn(min = 48.dp)
                .padding(horizontal = OcSpacing.lg)
                .testTag("assistant_model_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.assistant_model), style = MaterialTheme.typography.bodyMedium, color = c.textBase)
                Text(
                    setup.model?.name ?: stringResource(if (listable) Res.string.assistant_model_none else Res.string.assistant_model_needs_key),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (listable) c.textAccent else c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(18.dp))
        }
    }
}

/** The key is typed and saved, then only "saved" is shown, never the key. */
@Composable
private fun KeyForm(state: AssistantState, onEvent: (AssistantEvent) -> Unit) {
    val c = OcTheme.colors
    val setup = state.setup
    val provider = setup.provider
    Column(Modifier.padding(horizontal = OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Column(Modifier.weight(1f)) {
                SettingTitle(stringResource(Res.string.assistant_key), stringResource(Res.string.assistant_key_sub, provider.label), "assistant_key")
                if (setup.hasKey) Text(
                    stringResource(Res.string.assistant_key_saved, provider.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.testTag("assistant_key_status"),
                )
            }
            if (setup.hasKey) {
                OcButton(
                    text = stringResource(Res.string.assistant_key_remove),
                    onClick = { onEvent(AssistantEvent.RemoveKey) },
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                    modifier = Modifier.testTag("assistant_key_remove"),
                )
            }
        }
        if (!setup.hasKey) {
            // Only in memory while typed: never in saved instance state.
            var key by remember(provider) { mutableStateOf("") }
            val save = {
                if (key.isNotBlank()) onEvent(AssistantEvent.SaveKey(key))
                key = ""
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                OcPasswordField(
                    value = key,
                    onValueChange = { key = it },
                    label = stringResource(Res.string.assistant_key),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.weight(1f).testTag("assistant_key_field"),
                )
                OcButton(
                    text = stringResource(Res.string.assistant_key_save),
                    onClick = save,
                    enabled = key.isNotBlank(),
                    compact = true,
                    modifier = Modifier.testTag("assistant_key_save"),
                )
            }
            if (provider in setup.dictationKeys) DictationKeyOffer(provider, onEvent)
        }
    }
}

@Composable
private fun DictationKeyOffer(provider: AiProvider, onEvent: (AssistantEvent) -> Unit) {
    val c = OcTheme.colors
    Column(
        Modifier.fillMaxWidth().background(c.layer01, RoundedCornerShape(OcRadius.md)).padding(OcSpacing.md).testTag("assistant_dictation_key"),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Column {
            Text(stringResource(Res.string.assistant_dictation_key), style = MaterialTheme.typography.bodyMedium, color = c.textBase)
            Text(stringResource(Res.string.assistant_dictation_key_text, provider.label), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        OcButton(
            text = stringResource(Res.string.assistant_dictation_key_use),
            onClick = { onEvent(AssistantEvent.UseDictationKey) },
            variant = OcButtonVariant.Secondary,
            compact = true,
            modifier = Modifier.testTag("assistant_dictation_key_use"),
        )
    }
}

@Composable
internal fun ModelSheet(state: AssistantState, onEvent: (AssistantEvent) -> Unit) {
    val c = OcTheme.colors
    val provider = state.setup.provider
    val list = state.models[provider] ?: ModelList(loading = true)
    var query by remember { mutableStateOf("") }
    val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    val shown = list.models.filter { model -> words.all { it in model.name.lowercase() || it in model.id.lowercase() } }
    OcBottomSheet(onDismiss = { onEvent(AssistantEvent.PickModel(false)) }, testTag = "assistant_model_sheet") {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f).imePadding()) {
            SheetTitle(provider.label)
            OcSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(Res.string.assistant_model_search),
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs).testTag("assistant_model_search"),
            )
            val error = list.error
            when {
                error != null -> OcErrorState(
                    title = error.message(provider),
                    message = null,
                    onRetry = { onEvent(AssistantEvent.ReloadModels) },
                    retryTestTag = "assistant_model_retry",
                )
                list.loading && list.models.isEmpty() -> Column(Modifier.padding(OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
                    repeat(6) { OcSkeleton(Modifier.fillMaxWidth().heightIn(min = 40.dp)) }
                }
                shown.isEmpty() -> Text(
                    stringResource(Res.string.assistant_model_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                    modifier = Modifier.padding(OcSpacing.lg),
                )
                else -> LazyColumn(Modifier.fillMaxWidth().weight(1f).selectableGroup(), contentPadding = PaddingValues(bottom = OcSpacing.xxxl)) {
                    items(shown, key = { it.id }) { model ->
                        val selected = model.id == state.setup.model?.id
                        OcListRow(
                            title = model.name,
                            subtitle = model.id.takeIf { it != model.name },
                            monoSubtitle = true,
                            trailing = if (selected) {
                                { Icon(Icons.Outlined.Check, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(20.dp)) }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .selectable(selected, role = Role.RadioButton) { onEvent(AssistantEvent.ModelSelected(model)) }
                                .testTag("assistant_model_${model.id}"),
                        )
                    }
                }
            }
        }
    }
}

/** The picker of the chat, for the agent and the model of the chat about to start. */
@Composable
internal fun AgentModelSheet(choices: AgentChoices, onEvent: (AssistantEvent) -> Unit) {
    OcBottomSheet(onDismiss = { onEvent(AssistantEvent.PickModel(false)) }, testTag = "assistant_agent_model_sheet") {
        OcModelPicker(
            models = choices.models,
            selected = choices.model,
            recent = choices.recent,
            onSelect = { onEvent(AssistantEvent.AgentModelSelected(it)) },
            onSelectVariant = { variant -> choices.model?.let { onEvent(AssistantEvent.AgentModelSelected(it.copy(variant = variant))) } },
            onDone = { onEvent(AssistantEvent.PickModel(false)) },
            favorites = choices.favorites,
            agents = choices.agents,
            selectedAgent = choices.agent,
            onSelectAgent = { onEvent(AssistantEvent.AgentSelected(it)) },
            modifier = Modifier.navigationBarsPadding(),
        )
    }
}

/** Before the first request to a provider: what it gets, up to the exact [text]. */
@Composable
internal fun ConsentSheet(text: String, provider: AiProvider?, onEvent: (AssistantEvent) -> Unit) {
    val c = OcTheme.colors
    var exact by remember { mutableStateOf(false) }
    OcBottomSheet(onDismiss = { onEvent(AssistantEvent.DismissConsent) }, testTag = "assistant_consent_sheet") {
        Column(Modifier.navigationBarsPadding()) {
            SheetTitle(
                provider?.let { stringResource(Res.string.assistant_consent_title, it.label) } ?: stringResource(Res.string.assistant_consent_agent_title),
            )
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = OcSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                ConsentLine(Icons.Outlined.Upload, stringResource(Res.string.assistant_consent_sent))
                ConsentLine(Icons.Outlined.Block, stringResource(Res.string.assistant_consent_never))
                OcButton(
                    text = stringResource(if (exact) Res.string.assistant_consent_hide else Res.string.assistant_consent_show),
                    onClick = { exact = !exact },
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                    modifier = Modifier.testTag("assistant_consent_exact_button"),
                )
                if (exact) {
                    Text(
                        text,
                        style = OcTheme.mono.codeSmall,
                        color = c.textMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.layer01, RoundedCornerShape(OcRadius.md))
                            .padding(OcSpacing.md)
                            .testTag("assistant_consent_exact"),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(OcSpacing.lg), horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                OcButton(
                    text = stringResource(Res.string.assistant_cancel),
                    onClick = { onEvent(AssistantEvent.DismissConsent) },
                    variant = OcButtonVariant.Secondary,
                    modifier = Modifier.testTag("assistant_consent_cancel"),
                )
                OcButton(
                    text = stringResource(Res.string.assistant_consent_agree),
                    onClick = { onEvent(AssistantEvent.Agree) },
                    modifier = Modifier.weight(1f).testTag("assistant_consent_agree"),
                )
            }
        }
    }
}

@Composable
private fun ConsentLine(icon: ImageVector, text: String) {
    val c = OcTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        Icon(icon, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.textBase)
    }
}

/** Fixed in the provider's setup rather than by asking again. */
internal val AssistantError.aboutSetup: Boolean
    get() = this is AssistantError.NoKey || this is AssistantError.NoModel || this is AssistantError.Unauthorized || this is AssistantError.Forbidden ||
        this is AssistantError.NoCredit || this is AssistantError.ModelUnavailable || this is AssistantError.Unusable || this is AssistantError.Provider

@Composable
internal fun AssistantError.message(provider: AiProvider): String {
    val name = provider.label
    return when (this) {
        is AssistantError.NoKey -> stringResource(Res.string.assistant_error_no_key)
        is AssistantError.NoModel -> stringResource(Res.string.assistant_error_no_model)
        is AssistantError.Unauthorized -> stringResource(Res.string.assistant_error_unauthorized, name)
        is AssistantError.Forbidden -> listOfNotNull(stringResource(Res.string.assistant_error_forbidden, name), detail).joinToString(" ")
        is AssistantError.NoCredit -> stringResource(Res.string.assistant_error_credit, name)
        is AssistantError.RateLimited -> retryAfterSeconds?.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.assistant_error_rate_wait, it, it, name) }
            ?: stringResource(Res.string.assistant_error_rate, name)
        is AssistantError.Busy -> stringResource(Res.string.assistant_error_busy, name)
        is AssistantError.ModelUnavailable -> stringResource(Res.string.assistant_error_model)
        is AssistantError.Network -> stringResource(Res.string.assistant_error_network, name)
        is AssistantError.Timeout -> stringResource(Res.string.assistant_error_timeout, name)
        is AssistantError.Refused -> stringResource(Res.string.assistant_error_refused)
        is AssistantError.Unusable -> stringResource(Res.string.assistant_error_unusable)
        is AssistantError.Provider -> stringResource(Res.string.assistant_error_provider, name, detail ?: "HTTP $status")
    }
}
