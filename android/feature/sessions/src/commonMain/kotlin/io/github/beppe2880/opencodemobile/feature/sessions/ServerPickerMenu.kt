package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_manage_servers
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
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
        containerColor = c.bgBase,
        border = BorderStroke(1.dp, c.borderMuted),
        modifier = Modifier.widthIn(min = 240.dp, max = 320.dp).exposeTestTags().testTag("sessions_server_picker"),
    ) {
        val serverScroll = rememberScrollState()
        LaunchedEffect(expanded) {
            if (expanded) serverScroll.scrollTo(0)
        }
        Column(
            Modifier
                .heightIn(max = 224.dp)
                .serverListScrollbar(serverScroll, track = c.borderBase, thumb = c.iconMuted)
                .verticalScroll(serverScroll)
                .selectableGroup(),
        ) {
            // Keep the active server and its status in view when the list opens.
            state.savedServers.sortedBy { it.id != state.serverId }.forEach { server ->
                key(server.id) {
                    val active = server.id == state.serverId
                    val connection = state.connection.takeIf { active }
                    OcListRow(
                        title = server.name,
                        subtitle = connection?.let { stringResource(it.label) },
                        subtitleMaxLines = 2,
                        modifier = Modifier
                            .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(server.id) })
                            .testTag("sessions_server_${server.id}"),
                        titleColor = if (active) c.textAccent else c.textBase,
                        trailing = if (connection != null) {
                            {
                                OcStatusDot(connection.indicatorColor())
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = c.textAccent)
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
        OcDivider(Modifier.padding(vertical = OcSpacing.xs))
        OcListRow(
            title = stringResource(UiRes.string.oc_manage_servers),
            onClick = onManage,
            leading = { Icon(Icons.Outlined.Settings, contentDescription = null, tint = c.iconMuted) },
            trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted) },
            modifier = Modifier.testTag("sessions_manage_servers"),
        )
    }
}

/** Leave the scrollbar visible while the menu is idle so a full last row doesn't hide the overflow. */
private fun Modifier.serverListScrollbar(scroll: ScrollState, track: Color, thumb: Color): Modifier = drawWithContent {
    drawContent()
    val range = scroll.maxValue
    if (range == 0 || range == Int.MAX_VALUE) return@drawWithContent

    val inset = OcSpacing.sm.toPx()
    val trackHeight = size.height - 2 * inset
    if (trackHeight <= 0f) return@drawWithContent

    val thumbHeight = (trackHeight * size.height / (size.height + range)).coerceIn(minOf(16.dp.toPx(), trackHeight), trackHeight)
    val thumbTop = inset + (trackHeight - thumbHeight) * (scroll.value.toFloat() / range)
    val x = if (layoutDirection == LayoutDirection.Ltr) size.width - inset else inset
    val thickness = 3.dp.toPx()
    drawLine(track, Offset(x, inset), Offset(x, inset + trackHeight), thickness, cap = StrokeCap.Round)
    drawLine(thumb, Offset(x, thumbTop), Offset(x, thumbTop + thumbHeight), thickness, cap = StrokeCap.Round)
}
