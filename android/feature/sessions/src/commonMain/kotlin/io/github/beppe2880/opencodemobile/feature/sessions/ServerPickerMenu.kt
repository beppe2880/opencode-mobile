package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_manage_servers
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_server_running
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_server_version
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_server_waiting
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_status_with_route
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
internal fun ServerPickerMenu(
    state: SessionsState,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
) {
    val c = OcTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = DpOffset(0.dp, OcSpacing.sm),
        shape = RoundedCornerShape(OcRadius.xl),
        containerColor = c.bgBase,
        border = BorderStroke(1.dp, c.borderBase),
        modifier = Modifier.width(304.dp).exposeTestTags().testTag("sessions_server_picker"),
    ) {
        val serverScroll = rememberScrollState()
        val activeRow = remember { BringIntoViewRequester() }
        Column(
            Modifier
                .heightIn(max = 224.dp)
                .serverListScrollbar(serverScroll, c.iconMuted)
                .verticalScroll(serverScroll)
                .padding(horizontal = OcSpacing.sm)
                .selectableGroup(),
        ) {
            // Match the header counter and swipe order, even when the active row is off screen.
            state.savedServers.forEach { server ->
                key(server.id) {
                    val active = server.id == state.serverId
                    if (active && expanded) {
                        LaunchedEffect(Unit) { activeRow.bringIntoView() }
                    }
                    val status = serverStatus(state, server.id, active)
                    val activity = state.serverActivity[server.id]
                    OcListRow(
                        title = server.name,
                        subtitle = when {
                            status == null -> server.host
                            server.host == null -> status
                            else -> stringResource(Res.string.sessions_status_with_route, status, server.host)
                        },
                        subtitleMaxLines = 2,
                        modifier = Modifier
                            .clip(RoundedCornerShape(OcRadius.md))
                            .then(if (active) Modifier.bringIntoViewRequester(activeRow) else Modifier)
                            .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(server.id) })
                            .testTag("sessions_server_${server.id}"),
                        leading = { OcProjectAvatar(server.name, size = 28.dp) },
                        trailing = when {
                            active -> {
                                { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(20.dp), tint = c.textAccent) }
                            }
                            activity?.busy == true -> {
                                {
                                    OcStatusDot(
                                        if (activity.waiting > 0) c.warning.fg else c.success.fg,
                                        Modifier.testTag("sessions_server_busy_${server.id}"),
                                    )
                                }
                            }
                            else -> null
                        },
                    )
                }
            }
        }
        OcDivider(Modifier.padding(top = OcSpacing.sm))
        OcListRow(
            title = stringResource(UiRes.string.oc_manage_servers),
            titleMaxLines = 2,
            onClick = onManage,
            leading = {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Settings, null, Modifier.size(20.dp), tint = c.iconBase)
                }
            },
            trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = c.iconMuted) },
            modifier = Modifier.padding(horizontal = OcSpacing.sm).testTag("sessions_manage_servers"),
        )
    }
}

/**
 * The status line of a server in the picker: its connection when it has one, the version it
 * reported (servers may run different ones) and, for the others, what runs and waits there.
 */
@Composable
private fun serverStatus(state: SessionsState, serverId: String, active: Boolean): String? {
    val activity = state.serverActivity[serverId]
    val connection = if (active) state.connection else activity?.connection ?: return null
    val parts = listOfNotNull(
        stringResource(connection.label),
        activity?.version?.let { stringResource(Res.string.sessions_server_version, it) },
        activity?.running?.takeIf { !active && it > 0 }?.let { pluralStringResource(Res.plurals.sessions_server_running, it, it) },
        activity?.waiting?.takeIf { !active && it > 0 }?.let { pluralStringResource(Res.plurals.sessions_server_waiting, it, it) },
    )
    return parts.reduce { line, part -> stringResource(Res.string.sessions_status_with_route, line, part) }
}

/** Leave the scrollbar visible while the menu is idle so a full last row doesn't hide the overflow. */
private fun Modifier.serverListScrollbar(scroll: ScrollState, thumb: Color): Modifier = drawWithContent {
    drawContent()
    val range = scroll.maxValue
    if (range == 0 || range == Int.MAX_VALUE) return@drawWithContent

    val inset = OcSpacing.xs.toPx()
    val trackHeight = size.height - 2 * inset
    if (trackHeight <= 0f) return@drawWithContent

    val thumbHeight = (trackHeight * size.height / (size.height + range)).coerceIn(minOf(16.dp.toPx(), trackHeight), trackHeight)
    val thumbTop = inset + (trackHeight - thumbHeight) * (scroll.value.toFloat() / range)
    val x = if (layoutDirection == LayoutDirection.Ltr) size.width - inset else inset
    drawLine(thumb, Offset(x, thumbTop), Offset(x, thumbTop + thumbHeight), 2.dp.toPx(), cap = StrokeCap.Round)
}
