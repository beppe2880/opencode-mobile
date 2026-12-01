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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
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
import org.jetbrains.compose.resources.stringResource

@Composable
fun ApprovalsScreen(
    state: ApprovalsState,
    onEvent: (ApprovalsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(CommandStrings.approvalsOverline),
                        color = colors.primary,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.18.sp,
                        ),
                    )
                    Text(
                        text = stringResource(CommandStrings.approvalsTitle),
                        color = colors.foreground,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = Orbitron,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                        ),
                    )
                }
                ReEndButton(
                    onClick = { onEvent(ApprovalsEvent.Refresh) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                    loading = state.refreshing,
                ) {
                    Text(stringResource(CommandStrings.commandSync))
                }
            }
            ReEndScanDivider(label = stringResource(CommandStrings.approvalsQueue))
            state.error?.let {
                ReEndWarningBanner(level = ReEndWarningLevel.Alert) {
                    Text(it.resolve())
                }
            }
            ReEndTacticalPanel(
                title = stringResource(CommandStrings.approvalsPending, state.items.size),
                status = if (state.items.isEmpty()) ReEndPanelStatus.Online else ReEndPanelStatus.Scanning,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.items.isEmpty() && !state.loading) {
                        Text(
                            text = stringResource(CommandStrings.approvalsEmpty),
                            color = colors.mutedForeground,
                            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                        )
                    }
                    state.items.forEach { item ->
                        ApprovalRow(item, state.busy.contains(item.requestId), onEvent)
                    }
                }
            }
            ReEndScanDivider(label = "SAVED RULES")
            ReEndTacticalPanel(
                title = "AUTO-APPROVE (${state.saved.size})",
                status = if (state.saved.isEmpty()) ReEndPanelStatus.Online else ReEndPanelStatus.Warning,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.saved.isEmpty()) {
                        Text(
                            text = "No saved rules. Use ALWAYS on a request to create one.",
                            color = colors.mutedForeground,
                            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                        )
                    }
                    state.saved.forEach { rule ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = rule.action.uppercase(),
                                    color = colors.foreground,
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontFamily = Orbitron,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                    ),
                                )
                                Text(
                                    text = rule.resource.take(120),
                                    color = colors.mutedForeground,
                                    style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                )
                            }
                            ReEndButton(
                                onClick = { onEvent(ApprovalsEvent.RevokeSaved(rule.id)) },
                                variant = ReEndButtonVariant.Danger,
                                size = ReEndButtonSize.Sm,
                            ) { Text("REVOKE") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ApprovalRow(
    item: ApprovalItem,
    busy: Boolean,
    onEvent: (ApprovalsEvent) -> Unit,
) {
    val colors = ReEndTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface1)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title.uppercase(),
                    color = colors.foreground,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = Orbitron,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    ),
                )
                Text(
                    text = item.sessionTitle.take(60),
                    color = colors.mutedForeground,
                    style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                )
            }
            ReEndTacticalBadge(
                variant = if (item.kind == ApprovalKind.Permission) ReEndTacticalBadgeVariant.Warning else ReEndTacticalBadgeVariant.Info,
            ) {
                Text(item.kind.name.uppercase())
            }
        }
        if (item.detail.isNotBlank()) {
            Text(
                text = item.detail.take(160),
                color = colors.textMuted,
                style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (item.kind == ApprovalKind.Permission) {
                ReEndButton(
                    onClick = { onEvent(ApprovalsEvent.Allow(item)) },
                    variant = ReEndButtonVariant.Primary,
                    size = ReEndButtonSize.Sm,
                    enabled = !busy,
                ) { Text(stringResource(CommandStrings.approvalsAllow)) }
                if (item.canSave) {
                    ReEndButton(
                        onClick = { onEvent(ApprovalsEvent.Always(item)) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        enabled = !busy,
                    ) { Text(stringResource(CommandStrings.approvalsAlways)) }
                }
                ReEndButton(
                    onClick = { onEvent(ApprovalsEvent.Reject(item)) },
                    variant = ReEndButtonVariant.Ghost,
                    size = ReEndButtonSize.Sm,
                    enabled = !busy,
                ) { Text(stringResource(CommandStrings.approvalsReject)) }
            } else {
                ReEndButton(
                    onClick = { onEvent(ApprovalsEvent.OpenSession(item.sessionId)) },
                    variant = ReEndButtonVariant.Primary,
                    size = ReEndButtonSize.Sm,
                ) { Text(stringResource(CommandStrings.approvalsOpenForm)) }
            }
            ReEndButton(
                onClick = { onEvent(ApprovalsEvent.OpenSession(item.sessionId)) },
                variant = ReEndButtonVariant.Ghost,
                size = ReEndButtonSize.Sm,
            ) { Text(stringResource(CommandStrings.approvalsSession)) }
        }
    }
}
