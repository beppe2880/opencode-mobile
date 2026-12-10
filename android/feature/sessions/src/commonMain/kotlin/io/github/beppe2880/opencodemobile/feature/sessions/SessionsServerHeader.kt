package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.ServerRoute
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBarTitle
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_area_servers
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_connected
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_connecting
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_disconnected
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_reconnecting
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_connection_unauthorized
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_demo_server
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_demo_status
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_next_server
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_previous_server
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_route_local
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_route_remote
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
    fun preview(offset: Float): SavedServer? = when {
        offset < 0f -> next
        offset > 0f -> previous
        else -> null
    }
}

@Composable
internal fun SessionsServerHeader(
    state: SessionsState,
    demo: Boolean,
    onOpenServers: (() -> Unit)?,
    onSwitch: (SessionsEvent.SwitchServer) -> Unit,
) {
    val title = ServerHeaderTitle(state.serverName, state.connection, state.serverRoute)
    if (onOpenServers == null) {
        ServerTitle(title, demo, pickerAvailable = false)
        return
    }

    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val current by rememberUpdatedState(state)
    val switch by rememberUpdatedState(onSwitch)
    var drag by remember { mutableStateOf<ServerHeaderDrag?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var reelWidth by remember { mutableIntStateOf(0) }
    var settling by remember { mutableStateOf(false) }

    fun settle(commit: Boolean) {
        val started = drag ?: return
        if (settling) return
        val target = started.preview(offset)?.takeIf { commit && current.serverId == started.id }
        settling = true
        scope.launch {
            try {
                if (target != null) {
                    if (!reducedMotion) {
                        val end = if (offset < 0f) -reelWidth.toFloat() else reelWidth.toFloat()
                        if (offset != end) animate(offset, end, animationSpec = tween(150)) { value, _ -> offset = value }
                    }
                    // Keep the new title in place until the repository publishes the switch.
                    val failures = current.failedServerSwitches
                    if (current.serverId == started.id) {
                        switch(SessionsEvent.SwitchServer(started.id, target.id))
                        snapshotFlow { current.serverId != started.id || current.failedServerSwitches != failures }.first { it }
                    }
                }
                if (!reducedMotion && offset != 0f && current.serverId == started.id) {
                    animate(offset, 0f, animationSpec = tween(160)) { value, _ -> offset = value }
                }
            } finally {
                offset = 0f
                drag = null
                settling = false
            }
        }
    }

    fun switchAdjacent(direction: ServerSwitchDirection): Boolean {
        if (settling || drag != null) return false
        val origin = current.serverId ?: return false
        val target = current.adjacentServer(direction) ?: return false
        switch(SessionsEvent.SwitchServer(origin, target.id))
        return true
    }

    val finish by rememberUpdatedState(::settle)
    val pickerLabel = stringResource(UiRes.string.oc_area_servers)
    val prevLabel = stringResource(Res.string.sessions_previous_server)
    val nextLabel = stringResource(Res.string.sessions_next_server)
    val canSwipe = state.canSwitchServers && !demo
    val swipe = if (!canSwipe) Modifier else Modifier
        .pointerInput(Unit) {
            val maxThreshold = 44.dp.toPx()
            detectHorizontalDragGestures(
                onDragStart = {
                    val active = current
                    val id = active.serverId
                    if (!settling && size.width > 0 && id != null) {
                        drag = ServerHeaderDrag(
                            id,
                            ServerHeaderTitle(active.serverName, active.connection, active.serverRoute),
                            active.adjacentServer(ServerSwitchDirection.Previous),
                            active.adjacentServer(ServerSwitchDirection.Next),
                        )
                    }
                },
                onHorizontalDrag = { _, amount ->
                    if (!settling && drag != null) {
                        offset = (offset + amount).coerceIn(-reelWidth.toFloat(), reelWidth.toFloat())
                    }
                },
                onDragEnd = { finish(abs(offset) >= minOf(reelWidth * 0.35f, maxThreshold)) },
                onDragCancel = { finish(false) },
            )
        }
        .semantics {
            customActions = listOf(
                CustomAccessibilityAction(prevLabel) { switchAdjacent(ServerSwitchDirection.Previous) },
                CustomAccessibilityAction(nextLabel) { switchAdjacent(ServerSwitchDirection.Next) },
            )
        }

    val rolling = drag?.takeUnless { reducedMotion }
    val adjacent = rolling?.preview(offset)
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
                onClick = onOpenServers,
                onLongClickLabel = pickerLabel,
                onLongClick = onOpenServers,
            )
            .testTag("sessions_servers_button"),
        contentAlignment = Alignment.CenterStart,
    ) {
        Layout(
            modifier = Modifier.onSizeChanged { reelWidth = it.width }.clipToBounds(),
            content = {
                val hide = Modifier.clearAndSetSemantics { hideFromAccessibility() }
                Box(if (spoken) Modifier else hide) {
                    ServerTitle(rolling?.title ?: title, demo, pickerAvailable = true)
                }
                if (adjacent != null) {
                    Box(if (spoken) hide else Modifier) {
                        ServerTitle(ServerHeaderTitle(adjacent.name), demo = false, pickerAvailable = false)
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
private fun ServerTitle(title: ServerHeaderTitle, demo: Boolean, pickerAvailable: Boolean) {
    val c = OcTheme.colors
    val (label, color) = when (title.connection) {
        ConnectionState.Connected -> Res.string.sessions_connection_connected to c.success.fg
        ConnectionState.Connecting -> Res.string.sessions_connection_connecting to c.warning.fg
        ConnectionState.Reconnecting -> Res.string.sessions_connection_reconnecting to c.warning.fg
        ConnectionState.Disconnected -> Res.string.sessions_connection_disconnected to c.danger.fg
        ConnectionState.Unauthorized -> Res.string.sessions_connection_unauthorized to c.danger.fg
        null -> null to c.iconMuted
    }
    OcTopBarTitle(
        title = when {
            demo -> stringResource(Res.string.sessions_demo_server)
            title.name.isEmpty() -> stringResource(Res.string.sessions_title_fallback)
            else -> title.name
        },
        subtitle = when {
            demo -> stringResource(Res.string.sessions_demo_status)
            label == null -> null
            title.route == null -> stringResource(label)
            else -> stringResource(
                Res.string.sessions_status_with_route,
                stringResource(label),
                stringResource(if (title.route == ServerRoute.Remote) Res.string.sessions_route_remote else Res.string.sessions_route_local),
            )
        },
        titleAccessory = {
            if (!demo && label != null) OcStatusDot(color, Modifier.testTag("sessions_connection_indicator"))
            if (pickerAvailable) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(16.dp), tint = c.iconMuted)
            }
        },
    )
}
