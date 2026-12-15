package io.github.beppe2880.opencodemobile.widget

import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/**
 * When the home screen widget should redraw: sessions start, end, are created, renamed, archived
 * or deleted, the active server changes, or the app leaves the screen. [visible] starts with the current state.
 * Events only arrive while the app is open or the session notifications keep the stream alive.
 */
@OptIn(FlowPreview::class)
fun widgetRefreshes(events: EventRepository, servers: ServerRepository, visible: Flow<Boolean>, muted: Flow<Set<String>> = emptyFlow()): Flow<Unit> = merge(
    events.events.filter { it.changesSessionList() }.map { },
    servers.activeServer.map { it?.id }.distinctUntilChanged().drop(1).map { },
    visible.drop(1).filter { !it }.map { },
    muted.drop(1).map { },
).debounce(UPDATE_DEBOUNCE_MILLIS)

private fun ServerEvent.changesSessionList(): Boolean = when (this) {
    is ServerEvent.ExecutionStarted, is ServerEvent.ExecutionEnded -> true
    // What the widget shows of a session: that it exists, its title and whether it is archived.
    is ServerEvent.SessionChanged -> deleted || when (val change = change) {
        is ServerEvent.SessionChange.Created -> change.parentId == null
        is ServerEvent.SessionChange.Renamed, ServerEvent.SessionChange.Forked,
        ServerEvent.SessionChange.Archived, ServerEvent.SessionChange.Unarchived,
        -> true
        ServerEvent.SessionChange.Metadata, null -> false
    }
    else -> false
}

private const val UPDATE_DEBOUNCE_MILLIS = 1_000L
