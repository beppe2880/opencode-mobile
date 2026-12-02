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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndDescriptionList
import com.selios.reend.components.field.ReEndLedger
import com.selios.reend.components.field.ReEndLedgerEntry
import com.selios.reend.components.field.ReEndPageHeader
import com.selios.reend.components.field.ReEndWorkBoard
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import org.jetbrains.compose.resources.stringResource

/**
 * Diagnostics — console subpage: merged header with the real server fields, the server
 * ledger and heap board in a 3:2 work board, then the loaded locations board.
 */
@Composable
fun DiagnosticsScreen(
    state: DiagnosticsState,
    onEvent: (DiagnosticsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val acted = rememberActedKey()
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()),
        ) {
            ReEndPageHeader(
                eyebrow = stringResource(CommandStrings.diagnosticsEyebrow),
                title = stringResource(CommandStrings.diagnosticsTitle),
                fields = listOf(
                    stringResource(CommandStrings.harnessVersion) + " " + (state.info?.version ?: "—"),
                    stringResource(CommandStrings.harnessHostname) + " " + (state.info?.hostname ?: "—").take(18),
                ),
                back = { onEvent(DiagnosticsEvent.Back) },
                backTestTag = "diagnostics_back",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.error?.let {
                    ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
                }
                PowerIn(0) {
                    ReEndWorkBoard(
                        primary = { HeapBoard(state, onEvent) },
                        secondary = { ServerLedgerBoard(state) },
                    )
                }
                PowerIn(1) {
                    ReEndTacticalPanel(
                        title = "LOADED LOCATIONS / ${state.locations.size}",
                        status = ReEndPanelStatus.Online,
                        modifier = Modifier.testTag("diagnostics_locations_list"),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.locations.isEmpty()) {
                                Text("No locations loaded.", color = colors.mutedForeground)
                            }
                            state.locations.forEach { location ->
                                DoneFlash(
                                    busy = state.busy && acted.value == "evict:${location.directory}",
                                    failed = state.error != null,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = location.directory ?: "—",
                                            color = colors.foreground,
                                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                            modifier = Modifier.weight(1f),
                                        )
                                        ReEndButton(
                                            onClick = {
                                                acted.value = "evict:${location.directory}"
                                                onEvent(DiagnosticsEvent.Evict(location.directory))
                                            },
                                            variant = ReEndButtonVariant.Ghost,
                                            size = ReEndButtonSize.Sm,
                                            enabled = !state.busy,
                                        ) { Text("EVICT", color = colors.red) }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Server ledger: the same real fields as before, set as label/value pairs. */
@Composable
private fun ServerLedgerBoard(state: DiagnosticsState) {
    val info = state.info
    ReEndTacticalPanel(title = "SERVER", status = ReEndPanelStatus.Online) {
        ReEndLedger(
            title = stringResource(CommandStrings.harnessServer),
            entries = buildList {
                add(ReEndLedgerEntry(stringResource(CommandStrings.harnessVersion), info?.version ?: "—"))
                add(ReEndLedgerEntry(stringResource(CommandStrings.harnessHostname), info?.hostname ?: "—"))
                add(ReEndLedgerEntry(stringResource(CommandStrings.harnessPid), info?.pid?.toString() ?: "—"))
                add(ReEndLedgerEntry(stringResource(CommandStrings.harnessPersistentPty), info?.persistentPty?.toString() ?: "—"))
                info?.urls?.forEach { url ->
                    add(ReEndLedgerEntry(stringResource(CommandStrings.harnessUrl), url))
                }
            },
        )
    }
}

@Composable
private fun HeapBoard(state: DiagnosticsState, onEvent: (DiagnosticsEvent) -> Unit) {
    val colors = ReEndTheme.colors
    ReEndTacticalPanel(title = "HEAP DUMP", status = ReEndPanelStatus.Warning) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Writes a full heap snapshot on the server. Can pause every request while it runs.",
                color = colors.mutedForeground,
                style = TextStyle(fontSize = 10.sp, lineHeight = 10.sp * 1.5f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReEndButton(
                    onClick = { onEvent(DiagnosticsEvent.RequestHeapDump) },
                    variant = ReEndButtonVariant.Danger,
                    size = ReEndButtonSize.Sm,
                    enabled = !state.busy,
                    modifier = Modifier.testTag("diagnostics_heap_dump"),
                ) { Text("HEAP DUMP") }
                ReEndButton(
                    onClick = { onEvent(DiagnosticsEvent.Refresh) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                    enabled = !state.busy,
                    modifier = Modifier.testTag("diagnostics_refresh"),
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
                                modifier = Modifier.testTag("diagnostics_confirm_heap_dump"),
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
                ReEndDescriptionList {
                    FieldTerm("PATH", heap.path ?: "—")
                    FieldTerm("USED", "${heap.usedBytes / 1_048_576} MB")
                    FieldTerm("TOTAL", "${heap.totalBytes / 1_048_576} MB")
                }
            }
        }
    }
}
