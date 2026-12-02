package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndSkeletonText
import com.selios.reend.components.field.ReEndFieldRow
import com.selios.reend.components.field.ReEndFilterChip
import com.selios.reend.components.field.ReEndNotice
import com.selios.reend.components.field.ReEndPageHeader
import com.selios.reend.components.field.ReEndSegmentedProgress
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import org.jetbrains.compose.resources.stringResource

/** Local kind filter over the queue; no new server state is needed. */
private enum class ApprovalFilter { All, Permissions, Forms }

/**
 * Approvals — console subpage: page header with the real pending/saved counts, a filter
 * strip with live counts, one board per request (ALLOW primary / ALWAYS / REJECT, kind
 * badge, form open, session shortcut) and the auto-approve rules board with REVOKE.
 */
@Composable
fun ApprovalsScreen(
    state: ApprovalsState,
    onEvent: (ApprovalsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf(ApprovalFilter.All) }
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState()),
        ) {
            ReEndPageHeader(
                eyebrow = stringResource(CommandStrings.approvalsPairEyebrow),
                title = stringResource(CommandStrings.approvalsTitle),
                fields = listOf(
                    stringResource(CommandStrings.approvalsPending, state.items.size),
                    stringResource(CommandStrings.approvalsAutoApprove, state.saved.size),
                ),
                actions = {
                    ReEndButton(
                        onClick = { onEvent(ApprovalsEvent.Refresh) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        loading = state.refreshing,
                        modifier = Modifier.testTag("approvals_refresh"),
                    ) {
                        Text(stringResource(CommandStrings.commandSync))
                    }
                },
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.error?.let { error ->
                    ReEndNotice(text = error.resolve())
                }
                if (state.loading) {
                    ReEndSegmentedProgress(progress = null, label = stringResource(CommandStrings.commandSyncing))
                    ReEndSkeletonText(lines = 4)
                } else {
                    ApprovalsFilterStrip(state, filter) { filter = it }
                    ApprovalsQueue(state, filter, onEvent)
                    SavedRulesBoard(state, onEvent)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Filter strip: All / Permissions / Forms with the real counts derived from the queue. */
@Composable
private fun ApprovalsFilterStrip(
    state: ApprovalsState,
    filter: ApprovalFilter,
    onFilter: (ApprovalFilter) -> Unit,
) {
    val permissions = state.items.count { it.kind == ApprovalKind.Permission }
    val forms = state.items.count { it.kind == ApprovalKind.Form }
    Row(
        modifier = Modifier.fillMaxWidth().testTag("approvals_filters"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReEndFilterChip(
            label = stringResource(CommandStrings.approvalsFilterAll),
            count = state.items.size,
            selected = filter == ApprovalFilter.All,
            onClick = { onFilter(ApprovalFilter.All) },
            modifier = Modifier.testTag("approvals_filter_all"),
        )
        ReEndFilterChip(
            label = ApprovalKind.Permission.name.uppercase() + "S",
            count = permissions,
            selected = filter == ApprovalFilter.Permissions,
            onClick = { onFilter(ApprovalFilter.Permissions) },
            modifier = Modifier.testTag("approvals_filter_permissions"),
        )
        ReEndFilterChip(
            label = ApprovalKind.Form.name.uppercase() + "S",
            count = forms,
            selected = filter == ApprovalFilter.Forms,
            onClick = { onFilter(ApprovalFilter.Forms) },
            modifier = Modifier.testTag("approvals_filter_forms"),
        )
    }
}

@Composable
private fun ApprovalsQueue(
    state: ApprovalsState,
    filter: ApprovalFilter,
    onEvent: (ApprovalsEvent) -> Unit,
) {
    val visible = state.items.filter { item ->
        when (filter) {
            ApprovalFilter.All -> true
            ApprovalFilter.Permissions -> item.kind == ApprovalKind.Permission
            ApprovalFilter.Forms -> item.kind == ApprovalKind.Form
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("approvals_queue"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (visible.isEmpty()) {
            CommandHatchEmpty(stringResource(CommandStrings.approvalsEmpty))
        }
        visible.forEach { item ->
            ApprovalBoard(item, state.busy.contains(item.requestId), onEvent)
        }
    }
}

@Composable
private fun ApprovalBoard(
    item: ApprovalItem,
    busy: Boolean,
    onEvent: (ApprovalsEvent) -> Unit,
) {
    ReEndTacticalPanel(
        modifier = Modifier.testTag("approvals_request_" + item.requestId),
        title = item.title.uppercase(),
        status = ReEndPanelStatus.Warning,
        headerAction = {
            ReEndTacticalBadge(
                variant = if (item.kind == ApprovalKind.Permission) ReEndTacticalBadgeVariant.Warning else ReEndTacticalBadgeVariant.Info,
            ) {
                Text(item.kind.name.uppercase())
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = item.sessionTitle.take(60),
                color = ReEndTheme.colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 13.sp * 1.5f),
            )
            if (item.detail.isNotBlank()) {
                ReEndFieldRow(fields = listOf(item.detail.take(160)))
            }
            ApprovalActions(item, busy, onEvent)
        }
    }
}

@Composable
private fun ApprovalActions(
    item: ApprovalItem,
    busy: Boolean,
    onEvent: (ApprovalsEvent) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.kind == ApprovalKind.Permission) {
            ReEndButton(
                onClick = { onEvent(ApprovalsEvent.Allow(item)) },
                variant = ReEndButtonVariant.Primary,
                size = ReEndButtonSize.Sm,
                enabled = !busy,
                modifier = Modifier.testTag("approvals_allow_" + item.requestId),
            ) { Text(stringResource(CommandStrings.approvalsAllow)) }
            if (item.canSave) {
                ReEndButton(
                    onClick = { onEvent(ApprovalsEvent.Always(item)) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                    enabled = !busy,
                    modifier = Modifier.testTag("approvals_always_" + item.requestId),
                ) { Text(stringResource(CommandStrings.approvalsAlways)) }
            }
            ReEndButton(
                onClick = { onEvent(ApprovalsEvent.Reject(item)) },
                variant = ReEndButtonVariant.Ghost,
                size = ReEndButtonSize.Sm,
                enabled = !busy,
                modifier = Modifier.testTag("approvals_reject_" + item.requestId),
            ) { Text(stringResource(CommandStrings.approvalsReject)) }
        } else {
            ReEndButton(
                onClick = { onEvent(ApprovalsEvent.OpenSession(item.sessionId)) },
                variant = ReEndButtonVariant.Primary,
                size = ReEndButtonSize.Sm,
                modifier = Modifier.testTag("approvals_open_form_" + item.requestId),
            ) { Text(stringResource(CommandStrings.approvalsOpenForm)) }
        }
        ReEndButton(
            onClick = { onEvent(ApprovalsEvent.OpenSession(item.sessionId)) },
            variant = ReEndButtonVariant.Ghost,
            size = ReEndButtonSize.Sm,
            modifier = Modifier.testTag("approvals_session_" + item.requestId),
        ) { Text(stringResource(CommandStrings.approvalsSession)) }
    }
}

@Composable
private fun SavedRulesBoard(
    state: ApprovalsState,
    onEvent: (ApprovalsEvent) -> Unit,
) {
    val colors = ReEndTheme.colors
    ReEndTacticalPanel(
        modifier = Modifier.testTag("approvals_saved"),
        title = stringResource(CommandStrings.approvalsAutoApprove, state.saved.size),
        status = if (state.saved.isEmpty()) ReEndPanelStatus.Online else ReEndPanelStatus.Warning,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.saved.isEmpty()) {
                CommandHatchEmpty(stringResource(CommandStrings.approvalsSavedEmpty))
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
                            color = colors.textPrimary,
                            style = TextStyle(
                                fontFamily = saira(600),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            ),
                        )
                        Text(
                            text = rule.resource.take(120),
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                        )
                    }
                    ReEndButton(
                        onClick = { onEvent(ApprovalsEvent.RevokeSaved(rule.id)) },
                        variant = ReEndButtonVariant.Danger,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("approvals_revoke_" + rule.id),
                    ) { Text(stringResource(CommandStrings.approvalsRevoke)) }
                }
            }
        }
    }
}
