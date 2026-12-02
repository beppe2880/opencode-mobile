package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.content.ReEndCodeBlock
import com.selios.reend.components.content.ReEndCodeBlockVariant
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndDescriptionList
import com.selios.reend.components.data.ReEndList
import com.selios.reend.components.data.ReEndListItem
import com.selios.reend.components.field.ReEndPairTitle
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndScanDivider
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import io.github.beppe2880.opencodemobile.core.ui.text.formatCost
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokens
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Composable
fun OperationBriefScreen(
    state: OperationBriefState,
    onEvent: (OperationBriefEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val now = Clock.System.now().toEpochMilliseconds()
    val acted = rememberActedKey()
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PowerIn(0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        ReEndPairTitle(
                            eyebrow = stringResource(CommandStrings.briefEyebrow),
                            title = state.session?.title?.ifBlank {
                                stringResource(CommandStrings.commandUntitled)
                            } ?: stringResource(CommandStrings.briefLoading),
                        )
                        Text(
                            text = state.sessionId,
                            color = colors.mutedForeground,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                        )
                    }
                    ReEndButton(
                        onClick = { onEvent(OperationBriefEvent.Back) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("brief_back"),
                    ) { Text(stringResource(CommandStrings.commandBack)) }
                }
            }
            ReEndScanDivider(label = "SESSION CONTROL")
            PowerIn(1) {
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("brief_tabs"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OperationBriefTab.entries.forEach { tab ->
                        ReEndButton(
                            onClick = { onEvent(OperationBriefEvent.SelectTab(tab)) },
                            variant = if (state.tab == tab) ReEndButtonVariant.Primary else ReEndButtonVariant.Secondary,
                            size = ReEndButtonSize.Sm,
                            modifier = Modifier.weight(1f).testTag("brief_tab_" + tab.name.lowercase()),
                        ) {
                            Text(
                                text = tab.name.uppercase(),
                                color = if (state.tab == tab) ReEndTheme.colors.background else ReEndTheme.colors.foreground,
                                style = sairaTabStyle(),
                            )
                        }
                    }
                }
            }
            state.error?.let {
                ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
            }
            PowerIn(2) {
                when (state.tab) {
                    OperationBriefTab.Overview -> Overview(state, now, onEvent)
                    OperationBriefTab.Context -> ReEndTacticalPanel(title = "CONTEXT", status = ReEndPanelStatus.Online) {
                        ReEndCodeBlock(
                            code = state.context,
                            language = "json",
                            title = "context.json",
                            showLineNumbers = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OperationBriefTab.Log -> ReEndTacticalPanel(title = "SESSION LOG", status = ReEndPanelStatus.Online) {
                        ReEndCodeBlock(
                            code = state.log,
                            language = "bash",
                            title = "session.log",
                            variant = ReEndCodeBlockVariant.Terminal,
                            showLineNumbers = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OperationBriefTab.Instructions -> Instructions(state, acted, onEvent)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Overview(state: OperationBriefState, now: Long, onEvent: (OperationBriefEvent) -> Unit) {
    val session = state.session
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReEndTacticalPanel(title = "TELEMETRY", status = ReEndPanelStatus.Online, modifier = Modifier.testTag("brief_telemetry")) {
            ReEndDescriptionList {
                FieldTerm("AGENT", session?.agent ?: "—")
                FieldTerm("MODEL", session?.model?.key ?: "—")
                FieldTerm("DIRECTORY", session?.directory ?: "—")
                FieldTerm("COST", session?.cost?.let(::formatCost) ?: "—")
                FieldTerm("TOKENS", session?.tokens?.total?.let(::formatTokens) ?: "—")
                FieldTerm("UPDATED", session?.updatedAt?.let { relativeTime(it, now) } ?: "—")
                FieldTerm("INBOX", state.inbox.size.toString())
                FieldTerm("INSTRUCTIONS", state.instructions.size.toString())
            }
        }
        ReEndTacticalPanel(title = "ACTIONS", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReEndButton(
                        onClick = { onEvent(OperationBriefEvent.OpenChat) },
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("brief_open_chat"),
                    ) { Text("OPEN CHAT") }
                    ReEndButton(
                        onClick = { onEvent(OperationBriefEvent.Refresh) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("brief_refresh"),
                    ) { Text("REFRESH") }
                    ReEndButton(
                        onClick = { onEvent(OperationBriefEvent.Fork) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("brief_fork"),
                    ) { Text("FORK") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReEndButton(
                        onClick = { onEvent(OperationBriefEvent.Compact) },
                        variant = ReEndButtonVariant.Ghost,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("brief_compact"),
                    ) { Text("COMPACT") }
                    ReEndButton(
                        onClick = { onEvent(OperationBriefEvent.Background) },
                        variant = ReEndButtonVariant.Ghost,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("brief_background"),
                    ) { Text("BACKGROUND") }
                    ReEndButton(
                        onClick = { onEvent(OperationBriefEvent.Interrupt) },
                        variant = ReEndButtonVariant.Danger,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("brief_interrupt"),
                    ) { Text("INTERRUPT") }
                }
            }
        }
        if (state.inbox.isNotEmpty()) {
            ReEndTacticalPanel(title = "QUEUED PROMPTS", status = ReEndPanelStatus.Warning, modifier = Modifier.testTag("brief_inbox_list")) {
                ReEndDescriptionList {
                    state.inbox.forEach { prompt ->
                        FieldTerm(prompt.delivery.name.uppercase(), prompt.text.take(120))
                    }
                }
            }
        }
    }
}

@Composable
private fun Instructions(state: OperationBriefState, acted: ActedKey, onEvent: (OperationBriefEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndTacticalPanel(title = "INSTRUCTIONS", status = ReEndPanelStatus.Online, modifier = Modifier.testTag("brief_instructions_list")) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.instructions.isEmpty()) {
                    Text("No session instructions.", color = ReEndTheme.colors.mutedForeground)
                }
                state.instructions.forEach { instruction ->
                    DoneFlash(
                        busy = state.busy && acted.value == "instr:${instruction.key}",
                        failed = state.error != null,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    instruction.key,
                                    color = ReEndTheme.colors.primary,
                                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                                )
                                Text(
                                    instruction.value.take(120),
                                    color = ReEndTheme.colors.mutedForeground,
                                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                )
                            }
                            ReEndButton(
                                onClick = {
                                    acted.value = "instr:${instruction.key}"
                                    onEvent(OperationBriefEvent.RemoveInstruction(instruction.key))
                                },
                                variant = ReEndButtonVariant.Ghost,
                                size = ReEndButtonSize.Sm,
                                modifier = Modifier.testTag("brief_remove_instruction"),
                            ) { Text("REMOVE") }
                        }
                    }
                }
            }
        }
        ReEndTacticalPanel(title = "ADD INSTRUCTION", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReEndInput(
                    value = state.newKey,
                    onValueChange = { onEvent(OperationBriefEvent.NewKeyChanged(it)) },
                    placeholder = "key",
                )
                ReEndInput(
                    value = state.newValue,
                    onValueChange = { onEvent(OperationBriefEvent.NewValueChanged(it)) },
                    placeholder = "JSON value, e.g. \"high\"",
                )
                ReEndButton(
                    onClick = { onEvent(OperationBriefEvent.AddInstruction) },
                    size = ReEndButtonSize.Sm,
                    modifier = Modifier.testTag("brief_add_instruction"),
                ) { Text("PUT INSTRUCTION") }
            }
        }
    }
}
