package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcModelPicker
import io.github.beppe2880.opencodemobile.core.ui.components.OcSheetHeader
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_cancel
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_agent_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_agree
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_hide
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_never
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_sent
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_consent_show
import org.jetbrains.compose.resources.stringResource

@Composable
private fun SheetTitle(text: String) {
    OcSheetHeader(text, Modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm))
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

/** Show the exact [text] before sending it to the agent. */
@Composable
internal fun ConsentSheet(text: String, onEvent: (AssistantEvent) -> Unit) {
    val c = OcTheme.colors
    var exact by remember { mutableStateOf(false) }
    OcBottomSheet(onDismiss = { onEvent(AssistantEvent.DismissConsent) }, testTag = "assistant_consent_sheet") {
        Column(Modifier.navigationBarsPadding()) {
            SheetTitle(stringResource(Res.string.assistant_consent_agent_title))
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
