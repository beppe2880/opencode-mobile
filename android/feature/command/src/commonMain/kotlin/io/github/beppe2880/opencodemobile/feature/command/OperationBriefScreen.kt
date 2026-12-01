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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.content.ReEndCodeBlock
import com.selios.reend.components.content.ReEndCodeBlockVariant
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.signature.ReEndCoordinateTag
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndScanDivider
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import io.github.beppe2880.opencodemobile.core.ui.text.formatCost
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokens
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import kotlin.time.Clock

@Composable
fun OperationBriefScreen(
    state: OperationBriefState,
    onEvent: (OperationBriefEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val now = Clock.System.now().toEpochMilliseconds()
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "OPENCODE // OPERATION BRIEF",
                        color = colors.primary,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.18.sp,
                        ),
                    )
                    Text(
                        text = state.session?.title?.ifBlank { "Untitled operation" } ?: "Loading operation…",
                        color = colors.foreground,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = Orbitron,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                        ),
                    )
                    Text(
                        text = state.sessionId,
                        color = colors.mutedForeground,
                        style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                    )
                }
                ReEndButton(onClick = { onEvent(OperationBriefEvent.Back) }, variant = ReEndButtonVariant.Secondary, size = ReEndButtonSize.Sm) {
                    Text("BACK")
                }
            }
            ReEndScanDivider(label = "SESSION CONTROL")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OperationBriefTab.entries.forEach { tab ->
                    ReEndButton(
                        onClick = { onEvent(OperationBriefEvent.SelectTab(tab)) },
                        variant = if (state.tab == tab) ReEndButtonVariant.Primary else ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = tab.name.uppercase(),
                            color = if (state.tab == tab) ReEndTheme.colors.background else ReEndTheme.colors.foreground,
                            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                        )
                    }
                }
            }
            state.error?.let {
                ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
            }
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
                OperationBriefTab.Instructions -> Instructions(state, onEvent)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Overview(state: OperationBriefState, now: Long, onEvent: (OperationBriefEvent) -> Unit) {
    val session = state.session
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReEndTacticalPanel(title = "TELEMETRY", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BriefLine("AGENT", session?.agent ?: "—")
                BriefLine("MODEL", session?.model?.key ?: "—")
                BriefLine("DIRECTORY", session?.directory ?: "—")
                BriefLine("COST", session?.cost?.let(::formatCost) ?: "—")
                BriefLine("TOKENS", session?.tokens?.total?.let(::formatTokens) ?: "—")
                BriefLine("UPDATED", session?.updatedAt?.let { relativeTime(it, now) } ?: "—")
                BriefLine("INBOX", state.inbox.size.toString())
                BriefLine("INSTRUCTIONS", state.instructions.size.toString())
            }
        }
        ReEndTacticalPanel(title = "ACTIONS", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReEndButton(onClick = { onEvent(OperationBriefEvent.OpenChat) }, size = ReEndButtonSize.Sm) { Text("OPEN CHAT") }
                    ReEndButton(onClick = {
                        onEvent(OperationBriefEvent.Refresh)
                    }, variant = ReEndButtonVariant.Secondary, size = ReEndButtonSize.Sm) { Text("REFRESH") }
                    ReEndButton(onClick = {
                        onEvent(OperationBriefEvent.Fork)
                    }, variant = ReEndButtonVariant.Secondary, size = ReEndButtonSize.Sm) { Text("FORK") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReEndButton(onClick = {
                        onEvent(OperationBriefEvent.Compact)
                    }, variant = ReEndButtonVariant.Ghost, size = ReEndButtonSize.Sm) { Text("COMPACT") }
                    ReEndButton(onClick = {
                        onEvent(OperationBriefEvent.Background)
                    }, variant = ReEndButtonVariant.Ghost, size = ReEndButtonSize.Sm) { Text("BACKGROUND") }
                    ReEndButton(onClick = {
                        onEvent(OperationBriefEvent.Interrupt)
                    }, variant = ReEndButtonVariant.Danger, size = ReEndButtonSize.Sm) { Text("INTERRUPT") }
                }
            }
        }
        if (state.inbox.isNotEmpty()) {
            ReEndTacticalPanel(title = "QUEUED PROMPTS", status = ReEndPanelStatus.Warning) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.inbox.forEach { prompt ->
                        BriefLine(prompt.delivery.name.uppercase(), prompt.text.take(120))
                    }
                }
            }
        }
    }
}

@Composable
private fun Instructions(state: OperationBriefState, onEvent: (OperationBriefEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndTacticalPanel(title = "INSTRUCTIONS", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.instructions.isEmpty()) {
                    Text("No session instructions.", color = ReEndTheme.colors.mutedForeground)
                }
                state.instructions.forEach { instruction ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                instruction.key,
                                color = ReEndTheme.colors.primary,
                                style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                            )
                            Text(
                                instruction.value.take(120),
                                color = ReEndTheme.colors.mutedForeground,
                                style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                            )
                        }
                        ReEndButton(
                            onClick = { onEvent(OperationBriefEvent.RemoveInstruction(instruction.key)) },
                            variant = ReEndButtonVariant.Ghost,
                            size = ReEndButtonSize.Sm,
                        ) { Text("REMOVE") }
                    }
                }
            }
        }
        ReEndTacticalPanel(title = "ADD INSTRUCTION", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReEndInput(value = state.newKey, onValueChange = { onEvent(OperationBriefEvent.NewKeyChanged(it)) }, placeholder = "key")
                ReEndInput(value = state.newValue, onValueChange = {
                    onEvent(OperationBriefEvent.NewValueChanged(it))
                }, placeholder = "JSON value, e.g. \"high\"")
                ReEndButton(onClick = { onEvent(OperationBriefEvent.AddInstruction) }, size = ReEndButtonSize.Sm) { Text("PUT INSTRUCTION") }
            }
        }
    }
}

@Composable
private fun BriefLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = label,
            color = ReEndTheme.colors.mutedForeground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
            modifier = Modifier.width(120.dp),
        )
        Text(
            text = value,
            color = ReEndTheme.colors.foreground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
        )
    }
}
