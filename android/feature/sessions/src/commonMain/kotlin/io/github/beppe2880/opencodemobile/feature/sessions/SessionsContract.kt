package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ProjectFolders
import io.github.beppe2880.opencodemobile.core.domain.ProjectIcon
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.ServerRoute
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.SessionShortcut
import io.github.beppe2880.opencodemobile.core.domain.SharedContent
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

/**
 * Groups of the list, in the order shown. [Pinned] holds the pinned sessions of any day, [Unread] the
 * unread sessions that are not pinned, both above the days. [Waiting] holds the sessions waiting for
 * a permission or an answer, only in the Needs attention view (which has no other groups but [Unread]).
 */
enum class DayBucket { Waiting, Pinned, Unread, Today, Yesterday, ThisWeek, Older }

@Immutable
data class SessionGroup(val bucket: DayBucket, val sessions: List<Session>)

@Immutable
data class FolderBrowserState(
    val path: String = "",
    val parent: String? = null,
    val folders: List<String> = emptyList(),
    val loading: Boolean = true,
    val error: UiText? = null,
    val recent: List<String> = emptyList(),
    /** The folder the browser opened at once listed; back stops there and recent folders show there. */
    val start: String? = null,
) {
    /** Recent folders are offered here: at the start folder, or while it is not listed yet. */
    val atStart: Boolean get() = start == null || path == start

    /** Where back goes: one folder up until the start folder or a root, then null (back closes the browser). */
    val backTo: String? get() = parent?.takeIf { path != start }
}

@Immutable
data class NewSessionState(
    val directory: String = "",
    val customDirectory: Boolean = false,
    /** Open while the user browses the server's folders. */
    val browser: FolderBrowserState? = null,
    val agents: List<Agent> = emptyList(),
    val models: List<ModelInfo> = emptyList(),
    /** The server answered with [models]; false while they are the ones saved on this device. */
    val modelsConfirmed: Boolean = false,
    /** Models last used on this device, then those of the most recently updated sessions; listed first in the picker. */
    val recentModels: List<ModelRef> = emptyList(),
    /** Models starred on this server; listed first in the picker. */
    val favoriteModels: List<ModelRef> = emptyList(),
    val agent: String? = null,
    /** Set explicitly in the server configuration; null when not set or not readable. */
    val configuredModel: ModelRef? = null,
    /** Picked by the user; null when not picked. */
    val model: ModelRef? = null,
    /** The model used when none is picked (Settings: model for new chats); null lets the server decide. */
    val defaultModel: ModelRef? = null,
    val pickingModel: Boolean = false,
    val creating: Boolean = false,
    val error: UiText? = null,
    /** Shared from another app: the new chat's composer gets it. */
    val shared: SharedContent? = null,
    /** How much each project directory ([directoryKey]) was used, read when the sheet opens; orders the projects. */
    val projectUse: Map<String, ProjectUse> = emptyMap(),
) {
    val canCreate: Boolean get() = directory.isNotBlank() && !creating

    /** The model the new chat starts with; null lets the server decide. */
    val effectiveModel: ModelRef? get() = model ?: defaultModel
}

/** The Projects picker of the project filter. */
@Immutable
data class ProjectPickerState(
    val query: String = "",
    /** Open while the user browses the server's folders to filter by one. */
    val browser: FolderBrowserState? = null,
)

/** A row of the Projects picker: a project, or the filtered folder that has no project. */
@Immutable
data class ProjectPickerRow(val name: String, val directory: String, val project: Project?)

/** What a running session waits for; a permission request wins over a question. */
enum class SessionWaiting { Permission, Answer }

@Immutable
data class SessionsState(
    val serverId: String? = null,
    val serverName: String = "",
    val savedServers: List<SavedServer> = emptyList(),
    /** The saved servers connected now (the one shown included), by id. */
    val serverActivity: Map<String, ServerActivity> = emptyMap(),
    val failedServerSwitches: Int = 0,
    /** Local or OpenTunnel; null when the server has a single kind of address. */
    val serverRoute: ServerRoute? = null,
    val connection: ConnectionState = ConnectionState.Disconnected,
    val query: String = "",
    /**
     * The rows answer [query] from the sessions known on this device only, because the server did not
     * answer it: older sessions may be missing.
     */
    val localSearch: Boolean = false,
    val projects: List<Project> = emptyList(),
    /** Every project the server lists, by id, those left out of [projects] included: the rows take name and icon from it. */
    val projectsById: Map<String, Project> = emptyMap(),
    /** Projects show their icon and color (setting). */
    val showProjectIcons: Boolean = true,
    val hiddenDirectories: Set<String> = emptySet(),
    /**
     * Order of the New session sheet's projects and the folder kinds listed there, on the project
     * cards and in the Projects picker; one choice for every server (setting).
     */
    val projectListOptions: ProjectListOptions = ProjectListOptions(),
    /** The project cards shown, at most (setting). */
    val maxProjectCards: Int = 10,
    /** How long archiving can be undone, in seconds (setting). */
    val undoSeconds: Int = 5,
    /** The server's temp folder, which marks temporary projects; null until read or when not reported. */
    val temporaryDirectory: String? = null,
    val directoryFilter: String? = null,
    /**
     * Latest session update per project directory ([directoryKey]) that orders the project cards.
     * Taken from an unfiltered list only when the server changes, on refresh and when the list comes
     * back into view, so live updates never move the cards under the finger.
     */
    val projectActivity: Map<String, Long> = emptyMap(),
    /** Directory ([directoryKey]) of every session listed since the server changed, for the dots of the project cards. */
    val sessionDirectories: Map<String, String> = emptyMap(),
    /** The filters chosen in the filter sheet. */
    val filters: SessionFilters = SessionFilters(),
    /** Needs attention or every session; a search always looks through every session. */
    val listView: SessionListView = SessionListView.All,
    /** Off in Settings (the default): the list shows every session plainly, without Needs attention, All or the review. */
    val attentionEnabled: Boolean = false,
    /** The quick review of the sessions that need the user; null when it is closed. */
    val review: ReviewState? = null,
    /** False on servers before OpenCode 2.1.0: archive and the archived filter are hidden. */
    val archiveSupported: Boolean = true,
    val filterSheetOpen: Boolean = false,
    /** The Projects picker of the project filter; null when it is closed. */
    val projectPicker: ProjectPickerState? = null,
    val groups: List<SessionGroup> = emptyList(),
    /** Sessions pinned on this server; those listed are in the [DayBucket.Pinned] group. */
    val pinned: Set<String> = emptySet(),
    val muted: Set<String> = emptySet(),
    val running: Set<String> = emptySet(),
    val work: Map<String, RunningWork> = emptyMap(),
    /** Running sessions blocked on the user (their own requests or their subagents'). */
    val waiting: Map<String, SessionWaiting> = emptyMap(),
    /**
     * What runs and waits is shown as last known and not confirmed yet: the event stream is down,
     * or the app just came back. The markers stay, dimmed, until the server answers.
     */
    val provisional: Boolean = false,
    /** Rows show running subagents and commands (setting). */
    val showRunningWork: Boolean = true,
    /** Project cards next to the project filter (setting). */
    val showProjectCards: Boolean = true,
    /** How unread sessions are marked and grouped (setting). */
    val unreadSessions: UnreadSessions = UnreadSessions.DotAndGroup,
    /** Preferred toolbar slots in order; the selection bar may move them into its overflow menu. */
    val sessionShortcuts: List<SessionShortcut> = SessionShortcut.defaults,
    /** Marking every listed unread session as read is under way. */
    val markingAllRead: Boolean = false,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: UiText? = null,
    val newSession: NewSessionState? = null,
    /**
     * Shared from another app, waiting for the user to pick its chat (Settings: sharing opens
     * Choose a chat): tapping a session sends it there, a new session takes it too.
     */
    val sharing: SharedContent? = null,
    /** Sessions selected for bulk actions; empty outside selection mode. */
    val selection: Set<String> = emptySet(),
    /** Sessions marked unread by hand on this device, on top of the server's unread state. */
    val manualUnread: Set<String> = emptySet(),
    /** Unsent messages of the active server, by session ID. */
    val drafts: Map<String, String> = emptyMap(),
    /** How many sessions the bulk delete confirmation covers; null when it is closed. */
    val bulkDeleteCount: Int? = null,
    /** Sessions a bulk delete could not remove; shown in a dialog until dismissed. */
    val deleteFailures: List<Session> = emptyList(),
    val renaming: Session? = null,
    val deleting: Session? = null,
) {
    val isEmpty: Boolean get() = groups.isEmpty()

    /** The list shows only what needs the user: the Needs attention view, outside a search. */
    val showsAttention: Boolean get() = listView == SessionListView.NeedsAttention && query.isBlank()

    /** Whether [session] waits for a permission or an answer, or has an unread turn. */
    fun needsAttention(session: Session): Boolean =
        attentionReason(session, waiting, unreadSessions, manualUnread) != null

    /** The listed sessions (project, filters and search applied) that need the user. */
    val attentionCount: Int get() = groups.sumOf { group -> group.sessions.count(::needsAttention) }
    val canSwitchServers: Boolean get() = savedServers.size > 1 && serverId != null

    /** Other connected servers where something runs or waits for the user. */
    val busyServers: List<SavedServer> get() = savedServers.filter { it.id != serverId && serverActivity[it.id]?.busy == true }

    /** Whether one of [busyServers] waits for the user, not only works. */
    val otherServerWaiting: Boolean get() = serverActivity.any { (id, activity) -> id != serverId && activity.waiting > 0 }

    fun adjacentServer(direction: ServerSwitchDirection): SavedServer? =
        adjacentServerIndex(savedServers.size, savedServers.indexOfFirst { it.id == serverId }, direction)?.let(savedServers::get)

    /**
     * The unread sessions the list shows, those [SessionsEvent.MarkAllRead] marks; none while unread
     * state is off. Sessions waiting for a permission or an answer are left out: marking them read
     * would hide that they need the user.
     */
    val unreadShown: List<Session>
        get() = if (unreadSessions == UnreadSessions.Off) {
            emptyList()
        } else {
            groups.flatMap { it.sessions }.filter { isUnread(it) && it.id !in waiting }
        }

    /** The sessions of the Unread group, those [SessionsEvent.MarkUnreadGroupRead] marks. */
    val unreadGroup: List<Session> get() = groups.firstOrNull { it.bucket == DayBucket.Unread }?.sessions.orEmpty()

    /** Whether [session] counts as unread here: the server says so, or it was marked unread on this device. */
    fun isUnread(session: Session): Boolean = session.isUnread || session.id in manualUnread
    val visibleProjects: List<Project> get() = projects.filter { it.directory !in hiddenDirectories }

    /**
     * The visible projects the [projectListOptions] list: temporary folders and worktrees are left
     * out unless shown (filter sheet or New session sheet). Their sessions stay in the list.
     */
    val listedProjects: List<Project>
        get() = visibleProjects.filter { projectListOptions.shows(ProjectFolders.kind(it.directory, temporaryDirectory)) }

    /** The icon of [project], unless Settings hide them. */
    fun iconOf(project: Project?): ProjectIcon? = project?.icon?.takeIf { showProjectIcons }

    /** The listed projects shown as cards, most recent activity first. */
    val projectCards: List<Project> get() = if (showProjectCards) projectCards(listedProjects, projectActivity, maxProjectCards) else emptyList()

    /** What the sessions of each project directory ([directoryKey]) are doing, for the card dots. */
    val projectBusy: Map<String, ProjectBusy> get() = projectBusy(running, waiting, sessionDirectories)
    val filterLabel: String? get() = directoryFilter?.let { dir -> filteredProject?.displayName ?: folderName(dir) }

    /** The project of [directoryFilter]; null without a filter or for a folder that has no project. */
    val filteredProject: Project? get() = directoryFilter?.let { dir -> projects.firstOrNull { directoryKey(it.directory) == directoryKey(dir) } }

    /**
     * The rows of the Projects picker for its search, see [projectPickerRows]: the listed projects,
     * and while searching also the temporary folders and worktrees left out of the list.
     */
    val projectPickerRows: List<ProjectPickerRow>
        get() {
            val query = projectPicker?.query.orEmpty()
            val projects = if (query.isBlank()) listedProjects else visibleProjects
            return projectPickerRows(projects, projectActivity, directoryFilter, filteredProject, query)
        }

    /** The selected sessions of the list shown, in list order. */
    val selectedSessions: List<Session>
        get() = groups.flatMap { it.sessions }.filter { it.id in selection }

    /** Selection mode is on while at least one visible session is selected. */
    val selectionMode: Boolean get() = selectedSessions.isNotEmpty()
}

enum class ServerSwitchDirection { Previous, Next }

@Immutable
data class SavedServer(val id: String, val name: String, val host: String?)

private fun adjacentServerIndex(size: Int, active: Int, direction: ServerSwitchDirection): Int? {
    if (size < 2 || active < 0) return null
    val step = if (direction == ServerSwitchDirection.Next) 1 else -1
    return (active + step + size) % size
}

sealed interface SessionsEvent {
    data class Visible(val visible: Boolean) : SessionsEvent

    /** The sessions whose rows are on screen now, top to bottom. */
    data class RowsShown(val sessionIds: List<String>) : SessionsEvent
    data object Refresh : SessionsEvent
    data class SwitchServer(val fromServerId: String, val targetServerId: String) : SessionsEvent
    data class QueryChanged(val query: String) : SessionsEvent

    /** Filters the list to [directory] (null: every project); closes the Projects picker. */
    data class FilterChanged(val directory: String?) : SessionsEvent
    data object OpenProjectPicker : SessionsEvent
    data object DismissProjectPicker : SessionsEvent
    data class ProjectPickerQuery(val query: String) : SessionsEvent

    /** Opens the folder browser in the Projects picker; the folder picked there becomes the filter. */
    data object ChooseFilterFolder : SessionsEvent
    data object OpenFilters : SessionsEvent
    data object DismissFilters : SessionsEvent

    /** Adds or removes a status from the list; reloads it. */
    data class ToggleStatus(val status: SessionStatus) : SessionsEvent
    data class SetDateFilter(val filter: SessionDateFilter) : SessionsEvent
    data class ToggleOutcome(val outcome: SessionOutcome) : SessionsEvent

    /** Narrows the list to [state], or clears the filter when it is already picked. */
    data class ToggleRead(val state: SessionRead) : SessionsEvent

    /** Marks every unread session the list shows (filters and search applied) as viewed. */
    data object MarkAllRead : SessionsEvent

    /** Marks exactly the sessions of the Unread group as viewed, the count its header shows. */
    data object MarkUnreadGroupRead : SessionsEvent
    data object ResetFilters : SessionsEvent

    data class HideProject(val directory: String) : SessionsEvent
    data class UnhideProject(val directory: String) : SessionsEvent

    /** Changes and saves for this server how the New session sheet, the project cards and the Projects picker list projects. */
    data class SetProjectListOptions(val options: ProjectListOptions) : SessionsEvent
    data class Open(val sessionId: String) : SessionsEvent

    /** Shows the sessions that need the user, or every session; the choice is kept. */
    data class SetListView(val view: SessionListView) : SessionsEvent

    /** Starts the quick review of the sessions that need the user, one card at a time. */
    data object StartReview : SessionsEvent

    /** Marks the card's session read (on the server, like opening it) and shows the next card. */
    data class ReviewMarkRead(val sessionId: String) : SessionsEvent

    /** Leaves the card's session as it is, still needing the user, and shows the next card. */
    data class ReviewLater(val sessionId: String) : SessionsEvent

    /** Opens the card's chat, where requests are answered; the review goes on after it. */
    data class ReviewOpen(val sessionId: String) : SessionsEvent

    /** Takes the last review action back; a session marked read is marked unread again on this device. */
    data object ReviewUndo : SessionsEvent

    /** Reviews again the cards left for later. */
    data object ReviewAgain : SessionsEvent
    data object CloseReview : SessionsEvent
    data object OpenSettings : SessionsEvent

    /** Pins the session to the top of the list or unpins it. */
    data class SetPinned(val sessionId: String, val pinned: Boolean) : SessionsEvent
    data class SetMuted(val sessionId: String, val muted: Boolean, val untilFinished: Boolean = false) : SessionsEvent

    /** Mutes or unmutes every selected session, permanently. */
    data class SetSelectedMuted(val muted: Boolean) : SessionsEvent

    /** Archives the session or restores it. */
    data class SetArchived(val session: Session, val archived: Boolean) : SessionsEvent
    data class ConfirmRename(val title: String) : SessionsEvent
    data class RequestDelete(val session: Session) : SessionsEvent
    data object ConfirmDelete : SessionsEvent
    data object DismissDialog : SessionsEvent

    /** Starts selection mode with this session selected. */
    data class StartSelection(val sessionId: String) : SessionsEvent

    /** Adds or removes a session from the selection; an empty selection leaves selection mode. */
    data class ToggleSelection(val sessionId: String) : SessionsEvent
    data object ExitSelection : SessionsEvent

    /** Pins or unpins every selected session, then leaves selection mode. */
    data class SetSelectedPinned(val pinned: Boolean) : SessionsEvent

    /** Archives or restores every selected session, then leaves selection mode. */
    data class SetSelectedArchived(val archived: Boolean) : SessionsEvent

    /** Marks every selected session read, also on the server; leaves selection mode. */
    data object MarkSelectedRead : SessionsEvent

    /** Marks every selected session unread on this device; leaves selection mode. */
    data object MarkSelectedUnread : SessionsEvent

    /** Opens the rename dialog for the only selected session. */
    data object RenameSelected : SessionsEvent

    /** Asks to delete the selected sessions; one saves its title, several show the count. */
    data object RequestDeleteSelected : SessionsEvent

    /** Closes the list of sessions a bulk delete could not remove. */
    data object DismissDeleteFailures : SessionsEvent

    data object StartNewSession : SessionsEvent
    data object DismissNewSession : SessionsEvent
    data class NewSessionDirectory(val directory: String, val custom: Boolean) : SessionsEvent
    data object BrowseFolders : SessionsEvent

    /** Null opens the server's own folder. */
    data class BrowseTo(val path: String?) : SessionsEvent
    data object CloseFolderBrowser : SessionsEvent
    data object PickBrowsedFolder : SessionsEvent

    /** Picks [path] (e.g. a recent folder) without browsing to it first. */
    data class PickFolder(val path: String) : SessionsEvent

    data class NewSessionAgent(val agent: String) : SessionsEvent
    data class NewSessionModelPicker(val open: Boolean) : SessionsEvent
    data class NewSessionModel(val model: ModelRef) : SessionsEvent

    /** Stars or unstars [model] in the new chat's model picker, on this server. */
    data class ToggleFavoriteModel(val model: ModelRef) : SessionsEvent
    data object CreateSession : SessionsEvent

    /** Drops the content shared from another app. */
    data object DiscardShare : SessionsEvent
}

sealed interface SessionsEffect {
    data class OpenChat(val sessionId: String) : SessionsEffect
    data object OpenSettings : SessionsEffect
    data class ShowMessage(val message: UiText) : SessionsEffect

    /** Shows the archive/restore confirmation with an Undo action. */
    data class ShowArchiveUndo(val session: Session, val archived: Boolean) : SessionsEffect
}
