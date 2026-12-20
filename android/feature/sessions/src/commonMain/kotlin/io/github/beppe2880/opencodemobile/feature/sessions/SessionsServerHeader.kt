package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.ServerRoute
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBarTitle
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_area_servers
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_access_blocked
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_connected
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_connecting
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_disconnected
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_reconnecting
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_unauthorized
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_demo_server
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_demo_status
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_next_server
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_other_servers_busy
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_previous_server
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_route_local
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_route_remote
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_server_position
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_status_with_route
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_title_fallback
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

private data class ServerHeaderTitle(
    val name: String,
    val connection: ConnectionState? = null,
    val route: ServerRoute? = null,
)

private data class ServerHeaderDrag(
    val id: String,
    val title: ServerHeaderTitle,
    val previous: SavedServer?,
    val next: SavedServer?,
) {
    fun preview(direction: ServerSwitchDirection): SavedServer? =
        if (direction == ServerSwitchDirection.Next) next else previous
}

private fun SessionsState.serverHeaderDrag(): ServerHeaderDrag? = serverId?.let { id ->
    ServerHeaderDrag(
        id,
        ServerHeaderTitle(serverName, connection, serverRoute),
        adjacentServer(ServerSwitchDirection.Previous),
        adjacentServer(ServerSwitchDirection.Next),
    )
}

private fun swipeDirection(distance: Float): ServerSwitchDirection =
    if (distance < 0f) ServerSwitchDirection.Next else ServerSwitchDirection.Previous

@Composable
internal fun SessionsServerHeader(
    state: SessionsState,
    demo: Boolean,
    pickerOpen: Boolean,
    onOpenPicker: (() -> Unit)?,
    onSwitch: (SessionsEvent.SwitchServer) -> Unit,
) {
    val title = ServerHeaderTitle(state.serverName, state.connection, state.serverRoute)
    if (onOpenPicker == null) {
        ServerTitle(title, demo, pickerAvailable = false)
        return
    }

    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val current by rememberUpdatedState(state)
    val switch by rememberUpdatedState(onSwitch)
    val queuedSwipes = remember { ArrayDeque<ServerSwitchDirection>() }
    var drag by remember { mutableStateOf<ServerHeaderDrag?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var reelWidth by remember { mutableIntStateOf(0) }
    var settling by remember { mutableStateOf(false) }

    suspend fun settleSwipe(direction: ServerSwitchDirection?) {
        val started = drag ?: current.serverHeaderDrag() ?: return
        val target = direction?.let(started::preview)
        if (target != null && current.serverId == started.id) {
            if (!reducedMotion) {
                drag = started
                val progress = (offset / reelWidth.coerceAtLeast(1)).coerceIn(-1f, 1f)
                val end = if (direction == ServerSwitchDirection.Next) -1f else 1f
                if (progress != end) {
                    val duration = if (queuedSwipes.isEmpty()) 150 else 90
                    animate(progress, end, animationSpec = tween(duration)) { value, _ -> offset = value * reelWidth }
                }
            }
            // Resolve the next queued direction only after the current switch is published.
            val failures = current.failedServerSwitches
            if (current.serverId == started.id) {
                switch(SessionsEvent.SwitchServer(started.id, target.id))
                snapshotFlow { current.serverId != started.id || current.failedServerSwitches != failures }.first { it }
            }
        }
        if (!reducedMotion && offset != 0f && current.serverId == started.id) {
            animate(offset, 0f, animationSpec = tween(160)) { value, _ -> offset = value }
        }
        offset = 0f
        drag = null
    }

    fun finishGesture(direction: ServerSwitchDirection?) {
        if (settling) {
            if (direction != null) queuedSwipes.addLast(direction)
            return
        }
        if (drag == null && direction == null) return
        settling = true
        scope.launch {
            try {
                settleSwipe(direction)
                while (queuedSwipes.isNotEmpty()) settleSwipe(queuedSwipes.removeFirst())
            } finally {
                offset = 0f
                drag = null
                queuedSwipes.clear()
                settling = false
            }
        }
    }

    fun switchAdjacent(direction: ServerSwitchDirection): Boolean {
        if ((!settling && drag != null) || current.adjacentServer(direction) == null) return false
        finishGesture(direction)
        return true
    }

    val finish by rememberUpdatedState(::finishGesture)
    val pickerLabel = stringResource(UiRes.string.oc_area_servers)
    val prevLabel = stringResource(Res.string.sessions_previous_server)
    val nextLabel = stringResource(Res.string.sessions_next_server)
    val canSwipe = state.canSwitchServers && !demo
    fun serverPosition(id: String?): String? {
        if (!canSwipe) return null
        val index = state.savedServers.indexOfFirst { it.id == id }
        return if (index >= 0) formatInteger(index + 1L) else null
    }

    val position = serverPosition(state.serverId)
    val total = formatInteger(state.savedServers.size.toLong())
    val busyLabel = state.busyServers.takeIf { it.isNotEmpty() && !demo }
        ?.let { busy -> stringResource(Res.string.sessions_other_servers_busy, busy.joinToString(", ") { it.name }) }
    val positionLabel = listOfNotNull(position?.let { stringResource(Res.string.sessions_server_position, it, total) }, busyLabel)
        .takeIf { it.isNotEmpty() }?.joinToString(". ")
    val swipe = if (!canSwipe) Modifier else Modifier
        .pointerInput(Unit) {
            val threshold = 64.dp.toPx()
            var distance = 0f
            var followFinger = false
            detectHorizontalDragGestures(
                onDragStart = {
                    distance = 0f
                    followFinger = !settling
                    if (followFinger) drag = current.serverHeaderDrag()
                },
                onHorizontalDrag = { _, amount ->
                    distance += amount
                    if (followFinger && drag != null) {
                        offset = distance.coerceIn(-reelWidth.toFloat(), reelWidth.toFloat())
                    }
                },
                onDragEnd = { finish(swipeDirection(distance).takeIf { abs(distance) >= threshold }) },
                onDragCancel = { finish(null) },
            )
        }
        .semantics {
            if (positionLabel != null) stateDescription = positionLabel
            customActions = listOf(
                CustomAccessibilityAction(prevLabel) { switchAdjacent(ServerSwitchDirection.Previous) },
                CustomAccessibilityAction(nextLabel) { switchAdjacent(ServerSwitchDirection.Next) },
            )
        }

    val rolling = drag?.takeUnless { reducedMotion }
    val adjacent = if (offset != 0f) rolling?.preview(swipeDirection(offset)) else null
    val spoken = rolling == null || rolling.id == state.serverId
    Box(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(swipe)
            .combinedClickable(
                interactionSource = null,
                indication = null,
                enabled = !settling,
                role = Role.Button,
                onClickLabel = pickerLabel,
                onClick = onOpenPicker,
                onLongClickLabel = pickerLabel,
                onLongClick = onOpenPicker,
            )
            .testTag("sessions_servers_button"),
        contentAlignment = Alignment.CenterStart,
    ) {
        Layout(
            modifier = Modifier.onSizeChanged { reelWidth = it.width }.clipToBounds(),
            content = {
                val hide = Modifier.clearAndSetSemantics { hideFromAccessibility() }
                Box(if (spoken) Modifier else hide) {
                    ServerTitle(
                        rolling?.title ?: title,
                        demo,
                        pickerAvailable = true,
                        pickerOpen = pickerOpen,
                        counter = serverPosition(rolling?.id ?: state.serverId)?.let { "$it/$total" },
                        othersBusy = when {
                            demo || state.busyServers.isEmpty() -> null
                            state.otherServerWaiting -> OcTheme.colors.warning.fg
                            else -> OcTheme.colors.success.fg
                        },
                    )
                }
                if (adjacent != null) {
                    Box(if (spoken) hide else Modifier) {
                        ServerTitle(
                            ServerHeaderTitle(adjacent.name),
                            demo = false,
                            pickerAvailable = false,
                            counter = serverPosition(adjacent.id)?.let { "$it/$total" },
                        )
                    }
                }
            },
        ) { measurables, constraints ->
            val selected = measurables.first().measure(constraints)
            val incoming = measurables.getOrNull(1)?.measure(constraints)
            val gap = OcSpacing.sm.roundToPx()
            val width = minOf(constraints.maxWidth, maxOf(selected.width, incoming?.width ?: 0) + gap)
            val height = constraints.constrainHeight(selected.height)
            layout(width, height) {
                val distance = if (rolling != null) offset.roundToInt().coerceIn(-width, width) else 0
                val rtl = layoutDirection == LayoutDirection.Rtl
                val start = if (rtl) width - selected.width else 0
                selected.place(start + distance, 0)
                if (incoming != null && width > 0) {
                    val fromRight = offset < 0f
                    val progress = abs(distance).toFloat() / width
                    val inset = width - incoming.width
                    val restingStart = if (rtl) inset else 0
                    // Reveal letters at the edge right away, even if the incoming name is
                    // shorter than the title being pushed away.
                    val edgeStart = if (fromRight) 0 else inset
                    val startDuringDrag = edgeStart + ((restingStart - edgeStart) * progress).roundToInt()
                    incoming.place(startDuringDrag + distance + if (fromRight) width else -width, 0)
                }
            }
        }
    }
}

@Composable
private fun ServerTitle(
    title: ServerHeaderTitle,
    demo: Boolean,
    pickerAvailable: Boolean,
    pickerOpen: Boolean = false,
    counter: String? = null,
    /** Color of the mark beside the counter when another connected server works or waits; null for none. */
    othersBusy: Color? = null,
) {
    val c = OcTheme.colors
    val label = title.connection?.label
    OcTopBarTitle(
        title = when {
            demo -> stringResource(Res.string.sessions_demo_server)
            title.name.isEmpty() -> stringResource(Res.string.sessions_title_fallback)
            else -> title.name
        },
        subtitleContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                if (!demo && title.connection != null) {
                    OcStatusDot(title.connection.indicatorColor(), Modifier.testTag("sessions_connection_indicator"))
                }
                val status = when {
                    demo -> stringResource(Res.string.sessions_demo_status)
                    label == null -> null
                    title.route == null -> stringResource(label)
                    else -> stringResource(
                        Res.string.sessions_status_with_route,
                        stringResource(label),
                        stringResource(if (title.route == ServerRoute.Remote) Res.string.sessions_route_remote else Res.string.sessions_route_local),
                    )
                }
                if (status != null) {
                    Text(
                        text = status,
                        modifier = Modifier.weight(1f, fill = false),
                        color = c.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (counter != null) {
                    Text(
                        text = counter,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        maxLines = 1,
                        modifier = Modifier.testTag("sessions_server_position").clearAndSetSemantics {},
                    )
                }
                if (othersBusy != null) {
                    // Spoken with the position by the header itself.
                    OcStatusDot(othersBusy, Modifier.testTag("sessions_other_servers_busy").clearAndSetSemantics {})
                }
            }
        },
        titleAccessory = {
            if (pickerAvailable) {
                Icon(
                    if (pickerOpen) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    null,
                    Modifier.size(18.dp),
                    tint = if (pickerOpen) c.textAccent else c.iconBase,
                )
            }
        },
    )
}

internal val ConnectionState.label
    get() = when (this) {
        ConnectionState.Connected -> Res.string.sessions_connection_connected
        ConnectionState.Connecting -> Res.string.sessions_connection_connecting
        ConnectionState.Reconnecting -> Res.string.sessions_connection_reconnecting
        ConnectionState.Disconnected -> Res.string.sessions_connection_disconnected
        ConnectionState.Unauthorized -> Res.string.sessions_connection_unauthorized
        ConnectionState.AccessBlocked -> Res.string.sessions_connection_access_blocked
    }

@Composable
internal fun ConnectionState.indicatorColor() = when (this) {
    ConnectionState.Connected -> OcTheme.colors.success.fg
    ConnectionState.Connecting, ConnectionState.Reconnecting -> OcTheme.colors.warning.fg
    ConnectionState.Disconnected, ConnectionState.Unauthorized, ConnectionState.AccessBlocked -> OcTheme.colors.danger.fg
}
