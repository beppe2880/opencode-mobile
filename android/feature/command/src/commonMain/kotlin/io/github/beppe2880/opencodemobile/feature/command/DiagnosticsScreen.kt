package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop

@Composable
fun DiagnosticsScreen(
    state: DiagnosticsState,
    onEvent: (DiagnosticsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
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
                        text = "OPENCODE // DIAGNOSTICS",
                        color = colors.primary,
                        style = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.18.sp,
                        ),
                    )
                    Text(
                        text = "SERVER HEALTH",
                        color = colors.foreground,
                        style = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 24.sp),
                    )
                }
                ReEndButton(
                    onClick = { onEvent(DiagnosticsEvent.Back) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                ) { Text("BACK") }
            }
            state.error?.let {
                ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
            }
            ReEndTacticalPanel(title = "SERVER", status = ReEndPanelStatus.Online) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DiagnosticLine("VERSION", state.info?.version ?: "—")
                    DiagnosticLine("HOSTNAME", state.info?.hostname ?: "—")
                    DiagnosticLine("PID", state.info?.pid?.toString() ?: "—")
                    DiagnosticLine("PERSISTENT PTY", state.info?.persistentPty?.toString() ?: "—")
                    state.info?.urls?.forEach { DiagnosticLine("URL", it) }
                }
            }
            ReEndTacticalPanel(
                title = "LOADED LOCATIONS / ${state.locations.size}",
                status = ReEndPanelStatus.Online,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.locations.isEmpty()) {
                        Text("No locations loaded.", color = colors.mutedForeground)
                    }
                    state.locations.forEach { location ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            Text(
                                text = location.directory ?: "—",
                                color = colors.foreground,
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                modifier = Modifier.weight(1f),
                            )
                            ReEndButton(
                                onClick = { onEvent(DiagnosticsEvent.Evict(location.directory)) },
                                variant = ReEndButtonVariant.Ghost,
                                size = ReEndButtonSize.Sm,
                                enabled = !state.busy,
                            ) { Text("EVICT", color = colors.red) }
                        }
                    }
                }
            }
            ReEndTacticalPanel(title = "HEAP DUMP", status = ReEndPanelStatus.Warning) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Writes a full heap snapshot on the server. Can pause every request while it runs.",
                        color = colors.mutedForeground,
                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReEndButton(
                            onClick = { onEvent(DiagnosticsEvent.RequestHeapDump) },
                            variant = ReEndButtonVariant.Danger,
                            size = ReEndButtonSize.Sm,
                            enabled = !state.busy,
                        ) { Text("HEAP DUMP") }
                        ReEndButton(
                            onClick = { onEvent(DiagnosticsEvent.Refresh) },
                            variant = ReEndButtonVariant.Secondary,
                            size = ReEndButtonSize.Sm,
                            enabled = !state.busy,
                        ) { Text("REFRESH") }
                    }
                    if (state.confirmHeapDump) {
                        ReEndWarningBanner(level = ReEndWarningLevel.Alert) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Take a heap dump of the server process now?")
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ReEndButton(
                                        onClick = { onEvent(DiagnosticsEvent.ConfirmHeapDump) },
                                        variant = ReEndButtonVariant.Danger,
                                        size = ReEndButtonSize.Sm,
                                    ) { Text("CONFIRM") }
                                    ReEndButton(
                                        onClick = { onEvent(DiagnosticsEvent.DismissHeapDump) },
                                        variant = ReEndButtonVariant.Ghost,
                                        size = ReEndButtonSize.Sm,
                                    ) { Text("CANCEL") }
                                }
                            }
                        }
                    }
                    state.heap?.let { heap ->
                        DiagnosticLine("PATH", heap.path ?: "—")
                        DiagnosticLine("USED", "${heap.usedBytes / 1_048_576} MB")
                        DiagnosticLine("TOTAL", "${heap.totalBytes / 1_048_576} MB")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            color = ReEndTheme.colors.mutedForeground,
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            color = ReEndTheme.colors.foreground,
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
            modifier = Modifier.weight(2f),
        )
    }
}
