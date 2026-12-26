package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEditMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcInfoDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSectionHeader
import io.github.beppe2880.opencodemobile.core.ui.components.OcSignInExpired
import io.github.beppe2880.opencodemobile.core.ui.components.OcSkeleton
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextInputDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcThisDeviceStopped
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.components.SessionMuteSheet
import io.github.beppe2880.opencodemobile.core.ui.components.editable
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.platform.sessionNotificationsSupported
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_cancel
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_close
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData
import io.github.beppe2880.opencodemobile.core.ui.text.formatMediumDate
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_group_waiting
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_view_attention
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_all_projects
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_archive
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_archived
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_bulk_delete_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_bulk_delete_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_clear_filters
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_delete
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_delete_failed_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_delete_failed_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_delete_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_delete_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_archived_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_archived_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_filter_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_filter_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_local_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_local_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_search_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_search_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_unread_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_empty_unread_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_error_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_failed
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_active
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_any_time
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_apply
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_custom_range
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_last_30_days
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_last_7_days
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_last_updated
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_outcome
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_project_folders
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_project_folders_hint
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_range_hint
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_read
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_remove
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_reset
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_show
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filter_status
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filters
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_filters_active
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_interrupted
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_mark_all_read
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_mark_all_read_count
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_mark_read
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_mark_unread
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_mute
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_show_temporary
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_show_worktrees
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_older
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_outcome_succeeded
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_pin
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_pinned
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_read
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_rename
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_rename_label
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_rename_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_running_a11y
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_save
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_search
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_search_close
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_search_local
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_selected_count
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_selection_actions
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_selection_close
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_settings
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_archive
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_delete
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_mute
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_pin
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_read
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_rename
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_unarchive
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_unmute
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_unpin
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_unread
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_this_week
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_today
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unarchive
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unmute
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unpin
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unread
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unread_count
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_untitled
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_waiting_answer
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_waiting_permission
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_yesterday
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsScreen(
    state: SessionsState,
    onEvent: (SessionsEvent) -> Unit,
    modifier: Modifier = Modifier,
    selectedSessionId: String? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    nowProvider: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    /** Drawn under the list header, above the sessions, such as the app update notice; may draw nothing. */
    banner: @Composable () -> Unit = {},
    /** Drawn at the top of the list header, above the project filter, such as the What's New button; may draw nothing. */
    headerTop: @Composable () -> Unit = {},
    /** The offline demo: the top bar names it instead of showing a connection. */
    demo: Boolean = false,
    /**
     * Shown in a drawer over a chat: the list first scrolls to [selectedSessionId], and rows do
     * not swipe to delete since that swipe closes the drawer (delete stays in the row actions).
     */
    inDrawer: Boolean = false,
    onOpenServers: (() -> Unit)? = null,
    /** Signs in to the active server again after it rejected the saved credentials; null where there is no way to. */
    onSignInAgain: (() -> Unit)? = null,
) {
    val c = OcTheme.colors
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocus = remember { FocusRequester() }
    var requestSearchFocus by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    val showSearch = state.query.isNotEmpty() || requestSearchFocus || searchFocused
    val closeEmptySearch = showSearch && state.query.isEmpty()
    val dismissSearchInput = {
        requestSearchFocus = false
        focusManager.clearFocus()
    }
    LaunchedEffect(requestSearchFocus) {
        if (requestSearchFocus) {
            if (searchFocus.requestFocus()) keyboard?.show()
            requestSearchFocus = false
        }
    }
    // Android Back dismisses the IME before reaching the app's Back handler.
    // Release focus on that transition without hiding an active query.
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(searchFocused, ime, density) {
        if (searchFocused) {
            snapshotFlow { ime.getBottom(density) > 0 }
                .dropWhile { !it }
                .first { !it }
            dismissSearchInput()
        }
    }
    LaunchedEffect(state.selectionMode) {
        if (state.selectionMode) dismissSearchInput()
    }
    // Zero while the split view hides the list: Back then belongs to the panes around it.
    var screenWidthPx by remember { mutableIntStateOf(1) }
    // After the keyboard (which Back hides first), Back clears the query and closes the search.
    OcBackHandler(enabled = !state.selectionMode && showSearch && screenWidthPx > 0) {
        if (state.query.isNotEmpty()) onEvent(SessionsEvent.QueryChanged(""))
        dismissSearchInput()
    }
    OcBackHandler(enabled = state.selectionMode) { onEvent(SessionsEvent.ExitSelection) }
    val now by produceState(nowProvider()) {
        while (true) {
            delay(30_000)
            value = nowProvider()
        }
    }
    // Kept out of the list, so the list scrolls back to where it was after a review.
    val listState = rememberLazyListState()
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(listState, selectedSessionId) {
        // The chat open beside the list keeps itself up to date.
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.filter { it.contentType == SESSION_ROW && it.key != selectedSessionId }.map { it.key as String }
        }.distinctUntilChanged().collect { currentOnEvent(SessionsEvent.RowsShown(it)) }
    }
    // Over the whole list; not in the drawer over a chat, where the list only switches chats.
    val review = state.review.takeIf { !inDrawer }
    if (review != null) {
        ReviewQueueScreen(review, state, onEvent, now, snackbarHostState, modifier.onSizeChanged { screenWidthPx = it.width })
        // The new session sheet of a shortcut, or a share, can open meanwhile.
        SessionsOverlays(state, onEvent, demo)
        return
    }
    Scaffold(
        modifier = modifier.onSizeChanged { screenWidthPx = it.width },
        containerColor = c.bgBase,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column {
                if (state.selectionMode) {
                    SelectionTopBar(state, onEvent)
                } else {
                    SessionsTopBar(
                        state = state,
                        onEvent = onEvent,
                        demo = demo,
                        closeEmptySearch = closeEmptySearch,
                        onSearch = {
                            if (closeEmptySearch) dismissSearchInput() else requestSearchFocus = true
                        },
                        onLeaveSearch = { if (showSearch) dismissSearchInput() },
                        onOpenServers = onOpenServers,
                    )
                }
                // Keep the current query visible even when the list header has scrolled away.
                if (showSearch) {
                    OcSearchField(
                        value = state.query,
                        onValueChange = { onEvent(SessionsEvent.QueryChanged(it)) },
                        placeholder = stringResource(Res.string.sessions_search),
                        modifier = Modifier
                            .padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.xs)
                            .testTag("sessions_search_field")
                            .focusRequester(searchFocus)
                            .onFocusChanged { searchFocused = it.isFocused },
                        enabled = !state.selectionMode,
                        keyboardActions = KeyboardActions(onSearch = { dismissSearchInput() }),
                    )
                }
                if (state.localSearch && !state.selectionMode) {
                    Text(
                        text = stringResource(Res.string.sessions_search_local),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.xs)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag("sessions_search_local"),
                    )
                }
                // Above the list, so it never scrolls away: the only way out of a rejected sign-in.
                val signInRejected = state.connection == ConnectionState.Unauthorized || state.connection == ConnectionState.AccessBlocked
                if (!demo && !state.selectionMode && signInRejected && onSignInAgain != null) {
                    val bannerModifier = Modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.xs)
                    // The server on this phone has no password to renew: it is just not running.
                    if (state.serverId == ThisDevice.SERVER_ID) {
                        OcThisDeviceStopped(onOpen = onSignInAgain, modifier = bannerModifier)
                    } else {
                        OcSignInExpired(
                            onSignInAgain = onSignInAgain,
                            accessBlocked = state.connection == ConnectionState.AccessBlocked,
                            modifier = bannerModifier,
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.windowInsetsPadding(WindowInsets.navigationBars)) },
        floatingActionButton = {
            if (!state.selectionMode && (!state.isEmpty || state.query.isNotEmpty() || state.directoryFilter != null || state.showsAttention)) {
                val newLabel = stringResource(Res.string.sessions_new)
                ExtendedFloatingActionButton(
                    onClick = { onEvent(SessionsEvent.StartNewSession) },
                    // Material clears the semantics of the (animated) text: the icon names the button.
                    icon = { Icon(Icons.Outlined.Add, contentDescription = newLabel) },
                    text = { Text(newLabel) },
                    containerColor = c.bgInverse,
                    contentColor = c.textInverse,
                    shape = RoundedCornerShape(OcRadius.lg),
                    elevation = FloatingActionButtonDefaults.elevation(2.dp, 2.dp, 2.dp, 2.dp),
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("sessions_new_button"),
                )
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { onEvent(SessionsEvent.Refresh) },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            var listWidthPx by remember { mutableIntStateOf(Int.MAX_VALUE) }
            if (inDrawer && selectedSessionId != null) {
                var revealed by remember(selectedSessionId) { mutableStateOf(false) }
                LaunchedEffect(selectedSessionId, state.groups, state.loading) {
                    if (revealed || state.loading || state.error != null) return@LaunchedEffect
                    val index = sessionRowIndex(state.groups, selectedSessionId) ?: return@LaunchedEffect
                    revealed = true
                    // One item above, so the row is not stuck under the top edge.
                    if (listState.layoutInfo.visibleItemsInfo.none { it.key == selectedSessionId }) listState.scrollToItem((index - 1).coerceAtLeast(0))
                }
            }
            // Narrower than any phone: the list sits beside the chat.
            val compact = with(LocalDensity.current) { listWidthPx.toDp() } < CompactListWidth
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().onSizeChanged { listWidthPx = it.width }.testTag("sessions_list"),
                contentPadding = PaddingValues(bottom = 96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            ) {
                item(key = "header", contentType = "header") {
                    // In the first item: a banner appearing later pushes the list down instead
                    // of opening above the scroll position. Right above the chats.
                    // Kept mounted while selecting, so removing it cannot move the rows under
                    // the finger; only its controls are disabled.
                    Column {
                        state.sharing?.let { ShareChoice(it, onEvent) }
                        ListHeader(state, onEvent, headerTop, enabled = !state.selectionMode, reviewable = !inDrawer)
                        banner()
                    }
                }
                when {
                    state.loading -> skeletonItems()
                    state.error != null -> item(key = "error") {
                        OcErrorState(
                            title = stringResource(Res.string.sessions_error_title),
                            message = state.error.resolve(),
                            onRetry = { onEvent(SessionsEvent.Refresh) },
                            retryTestTag = "sessions_retry_button",
                        )
                    }
                    state.isEmpty -> item(key = "empty") { EmptyContent(state, onEvent) }
                    else -> state.groups.forEach { group ->
                        item(key = "group-${group.bucket}", contentType = "group") {
                            if (group.bucket == DayBucket.Unread) {
                                UnreadGroupHeader(group.sessions.size, state.markingAllRead, state.selectionMode, onEvent)
                            } else if (group.bucket == DayBucket.Waiting) {
                                OcSectionHeader(
                                    stringResource(Res.string.review_queue_group_waiting, group.sessions.size),
                                    Modifier.padding(top = OcSpacing.sm).testTag("sessions_group_waiting"),
                                )
                            } else {
                                OcSectionHeader(
                                    stringResource(group.bucket.label()),
                                    Modifier.padding(top = OcSpacing.sm).testTag("sessions_group_${group.bucket.name.lowercase()}"),
                                )
                            }
                        }
                        items(group.sessions, key = { it.id }, contentType = { SESSION_ROW }) { session ->
                            val pinned = session.id in state.pinned
                            SessionRow(
                                session = session,
                                running = session.id in state.running,
                                selected = session.id == selectedSessionId,
                                selectionMode = state.selectionMode,
                                checked = session.id in state.selection,
                                now = now,
                                onClick = {
                                    if (state.selectionMode) {
                                        onEvent(SessionsEvent.ToggleSelection(session.id))
                                    } else {
                                        // The split view keeps the list, and the keyboard would cover the chat.
                                        if (searchFocused) dismissSearchInput()
                                        onEvent(SessionsEvent.Open(session.id))
                                    }
                                },
                                onLongClick = {
                                    if (state.selectionMode) {
                                        onEvent(SessionsEvent.ToggleSelection(session.id))
                                    } else {
                                        onEvent(SessionsEvent.StartSelection(session.id))
                                    }
                                },
                                onSwipeDelete = { onEvent(SessionsEvent.RequestDelete(session)) },
                                modifier = Modifier
                                    .animateItem(OcTheme.motion.fadeSpec, OcTheme.motion.placementSpec, OcTheme.motion.fadeSpec)
                                    .editable(SettingsPart.SessionRows, LocalEditMode.current),
                                compact = compact,
                                work = if (state.showRunningWork) state.work[session.id] ?: RunningWork() else null,
                                swipeToDelete = !inDrawer && !state.selectionMode,
                                pinned = pinned,
                                muted = session.id in state.muted,
                                onTogglePin = { onEvent(SessionsEvent.SetPinned(session.id, !pinned)) },
                                waiting = state.waiting[session.id],
                                showUnread = state.unreadSessions != UnreadSessions.Off,
                                markedUnread = session.id in state.manualUnread,
                                draft = state.drafts[session.id],
                                provisional = state.provisional,
                                project = state.projectsById[session.projectId],
                                showIcon = state.showProjectIcons,
                            )
                        }
                    }
                }
            }
        }
    }
    SessionsOverlays(state, onEvent, demo)
}

/** Position of [sessionId]'s row in the list: after the header item, each group has its header and rows; null when absent. */
internal fun sessionRowIndex(groups: List<SessionGroup>, sessionId: String): Int? {
    var index = 1
    for (group in groups) {
        index++
        val row = group.sessions.indexOfFirst { it.id == sessionId }
        if (row >= 0) return index + row
        index += group.sessions.size
    }
    return null
}

@Composable
private fun SessionsTopBar(
    state: SessionsState,
    onEvent: (SessionsEvent) -> Unit,
    demo: Boolean,
    closeEmptySearch: Boolean,
    onSearch: () -> Unit,
    onLeaveSearch: () -> Unit,
    onOpenServers: (() -> Unit)?,
) {
    var pickerOpen by remember(state.serverId) { mutableStateOf(false) }
    OcTopBar(
        titleContent = {
            Box {
                SessionsServerHeader(
                    state = state,
                    demo = demo,
                    pickerOpen = pickerOpen,
                    onOpenPicker = if (onOpenServers != null) {
                        {
                            onLeaveSearch()
                            pickerOpen = true
                        }
                    } else {
                        null
                    },
                    onSwitch = { request ->
                        onLeaveSearch()
                        onEvent(request)
                    },
                )
                if (onOpenServers != null) {
                    ServerPickerMenu(
                        state = state,
                        expanded = pickerOpen,
                        onDismiss = { pickerOpen = false },
                        onSelect = { targetId ->
                            pickerOpen = false
                            val activeId = state.serverId
                            if (activeId != null && targetId != activeId) {
                                onEvent(SessionsEvent.SwitchServer(activeId, targetId))
                            }
                        },
                        onManage = {
                            pickerOpen = false
                            onOpenServers()
                        },
                    )
                }
            }
        },
        actions = {
            FilterAction(state) {
                onLeaveSearch()
                onEvent(SessionsEvent.OpenFilters)
            }
            OcIconButton(
                icon = if (closeEmptySearch) Icons.Outlined.Close else Icons.Outlined.Search,
                contentDescription = stringResource(if (closeEmptySearch) Res.string.sessions_search_close else Res.string.sessions_search),
                onClick = onSearch,
                modifier = Modifier.testTag("sessions_search_button"),
            )
            OcIconButton(
                icon = Icons.Outlined.Settings,
                contentDescription = stringResource(Res.string.sessions_settings),
                onClick = {
                    onLeaveSearch()
                    onEvent(SessionsEvent.OpenSettings)
                },
                modifier = Modifier.testTag("sessions_settings_button"),
            )
        },
    )
}

private const val SESSION_ROW = "session"
private val SelectionTouchTarget = 48.dp
private val MarkReadIcon get() = Icons.Outlined.Drafts

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(state: SessionsState, onEvent: (SessionsEvent) -> Unit) {
    val c = OcTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    var choosingMute by remember { mutableStateOf(false) }
    val count = state.selectedSessions.size
    val single = state.selectedSessions.singleOrNull()
    val available = selectionActions(state, sessionNotificationsSupported)
    val title = pluralStringResource(Res.plurals.sessions_selected_count, count, count)
    val textMeasurer = rememberTextMeasurer()
    val titleWidth = textMeasurer.measure(title, style = MaterialTheme.typography.titleSmall, maxLines = 1).size.width
    val runAction: (SelectionAction) -> Unit = { action ->
        menuOpen = false
        if (action == SelectionAction.Mute && single != null) choosingMute = true else onEvent(action.event)
    }

    BoxWithConstraints {
        val slots = with(LocalDensity.current) {
            // OcTopBar's row padding, title start padding, and our trailing action padding.
            val fixed = SelectionTouchTarget.roundToPx() + 3 * OcSpacing.xs.roundToPx() + OcSpacing.sm.roundToPx()
            // Labeled shortcuts are wider; the overflow button stays icon-only.
            val free = constraints.maxWidth - fixed - titleWidth - SelectionTouchTarget.roundToPx()
            free.coerceAtLeast(0) / LabeledActionWidth.roundToPx() + 1
        }
        val (toolbar, overflow) = placeSelectionActions(available, state.sessionShortcuts, slots)
        LaunchedEffect(overflow.isEmpty()) {
            if (overflow.isEmpty()) menuOpen = false
        }
        OcTopBar(
            title = title,
            leading = {
                OcIconButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(Res.string.sessions_selection_close),
                    onClick = { onEvent(SessionsEvent.ExitSelection) },
                    modifier = Modifier.testTag("sessions_selection_close"),
                )
            },
            actions = {
                Row(Modifier.padding(end = OcSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    toolbar.forEach { action ->
                        key(action) {
                            val label = stringResource(action.label)
                            TooltipBox(
                                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                                tooltip = { PlainTooltip { Text(label) } },
                                state = rememberTooltipState(),
                                focusable = false,
                            ) {
                                LabeledAction(
                                    icon = action.icon,
                                    label = stringResource(action.shortLabel),
                                    contentDescription = label,
                                    onClick = { runAction(action) },
                                    enabled = action != SelectionAction.MarkRead || !state.markingAllRead,
                                    danger = action == SelectionAction.Delete,
                                    modifier = Modifier.testTag("sessions_bulk_${action.id}"),
                                )
                            }
                        }
                    }
                    if (overflow.isNotEmpty()) {
                        Box {
                            OcIconButton(
                                icon = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(Res.string.sessions_selection_actions),
                                onClick = { menuOpen = true },
                                modifier = Modifier.testTag("sessions_selection_menu_button"),
                            )
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                containerColor = c.bgBase,
                                modifier = Modifier.exposeTestTags(),
                            ) {
                                overflow.forEach { action ->
                                    val delete = action == SelectionAction.Delete
                                    if (delete && overflow.size > 1) OcDivider(Modifier.padding(vertical = OcSpacing.xs))
                                    val tint = if (delete) c.danger.fg else c.iconBase
                                    DropdownMenuItem(
                                        text = { Text(stringResource(action.label), color = if (delete) tint else Color.Unspecified) },
                                        onClick = { runAction(action) },
                                        enabled = action != SelectionAction.MarkRead || !state.markingAllRead,
                                        leadingIcon = { Icon(action.icon, contentDescription = null, tint = tint) },
                                        modifier = Modifier.testTag("sessions_bulk_${action.id}"),
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )
    }
    if (choosingMute && single != null) {
        SessionMuteSheet(
            running = single.id in state.running && state.connection == ConnectionState.Connected,
            onDismiss = { choosingMute = false },
        ) { untilFinished ->
            choosingMute = false
            onEvent(SessionsEvent.SetMuted(single.id, true, untilFinished = untilFinished))
        }
    }
}

private val SelectionAction.label
    get() = when (this) {
        SelectionAction.Rename -> Res.string.sessions_rename
        SelectionAction.Mute -> Res.string.sessions_mute
        SelectionAction.Unmute -> Res.string.sessions_unmute
        SelectionAction.MarkUnread -> Res.string.sessions_mark_unread
        SelectionAction.MarkRead -> Res.string.sessions_mark_read
        SelectionAction.Pin -> Res.string.sessions_pin
        SelectionAction.Unpin -> Res.string.sessions_unpin
        SelectionAction.Archive -> Res.string.sessions_archive
        SelectionAction.Unarchive -> Res.string.sessions_unarchive
        SelectionAction.Delete -> Res.string.sessions_delete
    }

/** One or two words that fit under the toolbar icon; [label] stays the accessible name. */
private val SelectionAction.shortLabel
    get() = when (this) {
        SelectionAction.Rename -> Res.string.sessions_short_rename
        SelectionAction.Mute -> Res.string.sessions_short_mute
        SelectionAction.Unmute -> Res.string.sessions_short_unmute
        SelectionAction.MarkUnread -> Res.string.sessions_short_unread
        SelectionAction.MarkRead -> Res.string.sessions_short_read
        SelectionAction.Pin -> Res.string.sessions_short_pin
        SelectionAction.Unpin -> Res.string.sessions_short_unpin
        SelectionAction.Archive -> Res.string.sessions_short_archive
        SelectionAction.Unarchive -> Res.string.sessions_short_unarchive
        SelectionAction.Delete -> Res.string.sessions_short_delete
    }

private val LabeledActionWidth = 64.dp

/** A toolbar action with its name under the icon, as tall as the top bar. */
@Composable
private fun LabeledAction(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean,
    danger: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val iconTint = when {
        !enabled -> c.textFaint
        danger -> c.danger.fg
        else -> c.iconBase
    }
    Column(
        modifier
            .width(LabeledActionWidth)
            .height(56.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                role = Role.Button
                if (!enabled) disabled()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (danger || !enabled) iconTint else c.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp),
        )
    }
}

private val SelectionAction.icon
    get() = when (this) {
        SelectionAction.Rename -> Icons.Outlined.DriveFileRenameOutline
        SelectionAction.Mute -> Icons.Outlined.NotificationsOff
        SelectionAction.Unmute -> Icons.Outlined.NotificationsActive
        SelectionAction.MarkUnread -> Icons.Outlined.MailOutline
        SelectionAction.MarkRead -> MarkReadIcon
        SelectionAction.Pin -> Icons.Outlined.PushPin
        SelectionAction.Unpin -> UnpinIcon
        SelectionAction.Archive -> Icons.Outlined.Archive
        SelectionAction.Unarchive -> Icons.Outlined.Unarchive
        SelectionAction.Delete -> Icons.Outlined.Delete
    }

// Pin outline split along the diagonal so the slash remains distinct at toolbar size.
private val UnpinIcon = ImageVector.Builder("Unpin", 24.dp, 24.dp, 24f, 24f)
    .addPath(
        pathData = PathParser().parsePathString(
            "M4 2.6 21.4 20 20 21.4 13 14.4V22L12 23 11 22V16H6V14L8 12V9.4L2.6 4ZM8 14H12.6L10 11.4V12.8ZM8 3H16V5H15V11.2L18 14V16H17.4L13 11.6V5H10Z",
        ).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()

@Composable
private fun ListHeader(
    state: SessionsState,
    onEvent: (SessionsEvent) -> Unit,
    top: @Composable () -> Unit,
    enabled: Boolean = true,
    /** Offers the quick review; not in the drawer over a chat. */
    reviewable: Boolean = true,
) {
    Column(
        modifier = Modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        top()
        ProjectBar(state, onEvent, enabled)
        // A search looks through every session: the view does not apply to it.
        if (state.query.isBlank() && state.attentionEnabled) AttentionBar(state, onEvent, enabled, reviewable)
        if (state.filters.isActive) ActiveFilterSummary(state, onEvent, enabled)
    }
}

@Composable
private fun FilterAction(state: SessionsState, onClick: () -> Unit) {
    val c = OcTheme.colors
    val count = state.filters.activeCount
    Box {
        OcIconButton(
            icon = Icons.Outlined.FilterAlt,
            contentDescription = if (count > 0) {
                stringResource(Res.string.sessions_filters_active, count)
            } else {
                stringResource(Res.string.sessions_filters)
            },
            onClick = onClick,
            tint = if (count > 0) c.textAccent else c.iconBase,
            modifier = Modifier.testTag("sessions_filters_button"),
        )
        if (count > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(c.bgAccent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onAccent,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveFilterSummary(state: SessionsState, onEvent: (SessionsEvent) -> Unit, enabled: Boolean = true) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().testTag("sessions_filter_summary"),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        val statuses = state.filters.effectiveStatuses
        if (SessionStatus.Active in statuses && statuses.size > 1) {
            FilterSummaryChip(
                label = stringResource(Res.string.sessions_filter_active),
                onClick = { onEvent(SessionsEvent.OpenFilters) },
                onRemove = { onEvent(SessionsEvent.ToggleStatus(SessionStatus.Active)) },
                testTag = "sessions_filter_active_chip",
                enabled = enabled,
            )
        }
        if (state.archiveSupported && SessionStatus.Archived in statuses) {
            FilterSummaryChip(
                label = stringResource(Res.string.sessions_archived),
                onClick = { onEvent(SessionsEvent.OpenFilters) },
                onRemove = { onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived)) },
                testTag = "sessions_filter_archived_chip",
                enabled = enabled,
            )
        }
        state.filters.readState?.let { read ->
            FilterSummaryChip(
                label = readStateLabel(read),
                onClick = { onEvent(SessionsEvent.OpenFilters) },
                onRemove = { onEvent(SessionsEvent.ToggleRead(read)) },
                testTag = "sessions_filter_read_chip",
                enabled = enabled,
            )
        }
        if (state.filters.date != SessionDateFilter.AnyTime) {
            FilterSummaryChip(
                label = dateFilterLabel(state.filters.date),
                onClick = { onEvent(SessionsEvent.OpenFilters) },
                onRemove = { onEvent(SessionsEvent.SetDateFilter(SessionDateFilter.AnyTime)) },
                testTag = "sessions_filter_date_chip",
                enabled = enabled,
            )
        }
        state.filters.outcomes.forEach { outcome ->
            FilterSummaryChip(
                label = outcomeLabel(outcome),
                onClick = { onEvent(SessionsEvent.OpenFilters) },
                onRemove = { onEvent(SessionsEvent.ToggleOutcome(outcome)) },
                testTag = "sessions_filter_outcome_${outcome.name.lowercase()}",
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun FilterSummaryChip(
    label: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    testTag: String,
    enabled: Boolean = true,
) {
    OcChip(
        text = label,
        onClick = onClick,
        enabled = enabled,
        selected = true,
        trailingIcon = Icons.Outlined.Close,
        onTrailingClick = onRemove,
        trailingContentDescription = stringResource(Res.string.sessions_filter_remove, label),
        modifier = Modifier.testTag(testTag),
    )
}

@Composable
private fun dateFilterLabel(filter: SessionDateFilter): String = when (filter) {
    SessionDateFilter.AnyTime -> stringResource(Res.string.sessions_filter_any_time)
    SessionDateFilter.Today -> stringResource(Res.string.sessions_today)
    SessionDateFilter.Yesterday -> stringResource(Res.string.sessions_yesterday)
    SessionDateFilter.Last7Days -> stringResource(Res.string.sessions_filter_last_7_days)
    SessionDateFilter.Last30Days -> stringResource(Res.string.sessions_filter_last_30_days)
    is SessionDateFilter.Custom -> "${formatMediumDate(filter.from)} – ${formatMediumDate(filter.to)}"
}

@Composable
private fun outcomeLabel(outcome: SessionOutcome): String = when (outcome) {
    SessionOutcome.Succeeded -> stringResource(Res.string.sessions_outcome_succeeded)
    SessionOutcome.Failed -> stringResource(Res.string.sessions_failed)
    SessionOutcome.Interrupted -> stringResource(Res.string.sessions_interrupted)
}

@Composable
private fun readStateLabel(state: SessionRead): String = when (state) {
    SessionRead.Read -> stringResource(Res.string.sessions_read)
    SessionRead.Unread -> stringResource(Res.string.sessions_unread)
}

/**
 * The project filter followed by the project cards, in one row that scrolls edge to edge. A card
 * filters the list to its project, like the Projects picker; the selected card shows every project again.
 */
@Composable
private fun ProjectBar(state: SessionsState, onEvent: (SessionsEvent) -> Unit, enabled: Boolean) {
    val c = OcTheme.colors
    val cards = remember(
        state.projects,
        state.hiddenDirectories,
        state.projectActivity,
        state.showProjectCards,
        state.projectListOptions,
        state.temporaryDirectory,
    ) { state.projectCards }
    val busy = remember(state.running, state.waiting, state.sessionDirectories) { state.projectBusy }
    val selected = state.directoryFilter?.let(::directoryKey)
    // The selected card is the highlight; the filter keeps its label, so the cards do not move under the finger.
    val cardSelected = cards.any { directoryKey(it.directory) == selected }
    val rowState = rememberLazyListState()
    // A project picked in the Projects picker comes into view; a tapped card is in view already and stays put.
    LaunchedEffect(selected, cards) {
        val index = cards.indexOfFirst { directoryKey(it.directory) == selected }
        if (index < 0) return@LaunchedEffect
        val item = index + 1
        val layout = rowState.layoutInfo
        val shown = layout.visibleItemsInfo.firstOrNull { it.index == item }
        if (shown == null || shown.offset < layout.viewportStartOffset || shown.offset + shown.size > layout.viewportEndOffset) {
            rowState.animateScrollToItem(item)
        }
    }
    LazyRow(
        state = rowState,
        modifier = Modifier
            .bleedHorizontally(OcSpacing.gutter)
            .fillMaxWidth()
            .selectableGroup()
            .testTag("sessions_project_bar"),
        contentPadding = PaddingValues(horizontal = OcSpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A lazy row does not bound its items: the chip's label needs a maximum width to show.
        item(key = "filter", contentType = "filter") {
            ProjectFilter(state, onEvent, enabled, Modifier.widthIn(max = ProjectFilterMaxWidth), showsSelection = !cardSelected)
        }
        items(cards, key = { it.id }, contentType = { "project" }) { project ->
            val key = directoryKey(project.directory)
            val isSelected = key == selected
            val activity = busy[key]
            OcProjectChip(
                name = project.displayName,
                icon = state.iconOf(project),
                selected = isSelected,
                onClick = { onEvent(SessionsEvent.FilterChanged(if (isSelected) null else project.directory)) },
                enabled = enabled,
                dotColor = when (activity) {
                    null -> null
                    ProjectBusy.Working -> c.info.fg
                    ProjectBusy.Answer, ProjectBusy.Permission -> c.warning.fg
                },
                dotDescription = when (activity) {
                    null -> null
                    ProjectBusy.Working -> stringResource(Res.string.sessions_running_a11y)
                    ProjectBusy.Answer -> stringResource(Res.string.sessions_waiting_answer)
                    ProjectBusy.Permission -> stringResource(Res.string.sessions_waiting_permission)
                },
                modifier = Modifier.testTag("sessions_project_card_${project.id}"),
            )
        }
    }
}

private val ProjectFilterMaxWidth = 240.dp

/** Widens the content by [padding] on both sides, over the padding of its parent. */
private fun Modifier.bleedHorizontally(padding: Dp): Modifier = layout { measurable, constraints ->
    val extra = padding.roundToPx() * 2
    val placeable = measurable.measure(constraints.offset(horizontal = extra))
    val width = constraints.constrainWidth(placeable.width - extra)
    layout(width, placeable.height) { placeable.placeRelative(-extra / 2, 0) }
}

@Composable
private fun ProjectFilter(
    state: SessionsState,
    onEvent: (SessionsEvent) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    /** Names and highlights the selected project; off while its project card shows the selection. */
    showsSelection: Boolean = true,
) {
    val label = state.filterLabel.takeIf { showsSelection }
    OcChip(
        text = label ?: stringResource(Res.string.sessions_all_projects),
        onClick = { onEvent(SessionsEvent.OpenProjectPicker) },
        enabled = enabled,
        selected = label != null,
        leadingIcon = Icons.Outlined.Folder,
        trailingIcon = Icons.Outlined.ExpandMore,
        modifier = modifier.testTag("sessions_project_filter"),
    )
}

@Composable
private fun EmptyContent(state: SessionsState, onEvent: (SessionsEvent) -> Unit) {
    if (state.showsAttention) return AttentionEmpty(state, onEvent)
    val filtered = state.query.isNotBlank() || state.directoryFilter != null
    val unreadOnly = state.filters.readState == SessionRead.Unread && state.filters.activeCount == 1 && !filtered
    val archivedOnly = state.filters.effectiveStatuses == setOf(SessionStatus.Archived) &&
        state.filters.date == SessionDateFilter.AnyTime &&
        state.filters.outcomes.isEmpty() &&
        !filtered
    OcEmptyState(
        icon = when {
            unreadOnly -> Icons.Outlined.MarkEmailRead
            archivedOnly -> Icons.Outlined.Archive
            state.localSearch -> Icons.Outlined.SearchOff
            state.filters.isActive -> Icons.Outlined.FilterAlt
            filtered -> Icons.Outlined.SearchOff
            else -> Icons.Outlined.ChatBubbleOutline
        },
        title = stringResource(
            when {
                state.localSearch -> Res.string.sessions_empty_local_title
                unreadOnly -> Res.string.sessions_empty_unread_title
                archivedOnly -> Res.string.sessions_empty_archived_title
                state.filters.isActive -> Res.string.sessions_empty_filter_title
                filtered -> Res.string.sessions_empty_search_title
                else -> Res.string.sessions_empty_title
            },
        ),
        message = stringResource(
            when {
                state.localSearch -> Res.string.sessions_empty_local_message
                unreadOnly -> Res.string.sessions_empty_unread_message
                archivedOnly -> Res.string.sessions_empty_archived_message
                state.filters.isActive -> Res.string.sessions_empty_filter_message
                filtered -> Res.string.sessions_empty_search_message
                else -> Res.string.sessions_empty_message
            },
        ),
        action = when {
            state.filters.isActive -> {
                {
                    OcButton(
                        text = stringResource(Res.string.sessions_clear_filters),
                        onClick = { onEvent(SessionsEvent.ResetFilters) },
                        variant = OcButtonVariant.Secondary,
                        compact = true,
                        modifier = Modifier.testTag("sessions_empty_clear_filters"),
                    )
                }
            }
            filtered -> null
            else -> {
                {
                    OcButton(
                        text = stringResource(Res.string.sessions_new),
                        onClick = { onEvent(SessionsEvent.StartNewSession) },
                        leadingIcon = Icons.Outlined.Add,
                        modifier = Modifier.testTag("sessions_empty_new_button"),
                    )
                }
            }
        },
    )
}

private fun LazyListScope.skeletonItems() {
    items(8, key = { "skeleton-$it" }, contentType = { "skeleton" }) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            OcSkeleton(Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OcSkeleton(Modifier.width((140 + (it * 37) % 120).dp).height(12.dp))
                OcSkeleton(Modifier.width(72.dp).height(10.dp))
            }
        }
    }
}

/**
 * The Unread group's header, with its count and the action that marks them all as read. The action
 * is only its icon when both texts do not fit on one line, as in a narrow list pane.
 */
@Composable
private fun UnreadGroupHeader(
    count: Int,
    marking: Boolean,
    selectionMode: Boolean,
    onEvent: (SessionsEvent) -> Unit,
) {
    val title = stringResource(Res.string.sessions_unread_count, count)
    val action = stringResource(Res.string.sessions_mark_all_read)
    val style = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textsWidth = remember(title, action, style, density, measurer) {
        with(density) { listOf(title, action).sumOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = OcSpacing.sm, end = OcSpacing.gutter - OcSpacing.sm)) {
        val showText = textsWidth + UnreadHeaderSpacing <= maxWidth
        Row(verticalAlignment = Alignment.CenterVertically) {
            OcSectionHeader(title, Modifier.weight(1f).testTag("sessions_group_unread"))
            val onClick = { onEvent(SessionsEvent.MarkUnreadGroupRead) }
            val buttonModifier = Modifier.testTag("sessions_mark_all_read")
            val tint = if (marking) OcTheme.colors.textFaint else OcTheme.colors.textAccent
            when {
                // Keep the row height stable while the action is unavailable.
                selectionMode -> Spacer(Modifier.height(48.dp))
                showText -> TextButton(onClick = onClick, enabled = !marking, modifier = buttonModifier) {
                    Icon(MarkReadIcon, contentDescription = null, tint = tint, modifier = Modifier.size(MarkReadIconSize))
                    Spacer(Modifier.width(OcSpacing.xs))
                    Text(action, style = style, color = tint)
                }
                else -> OcIconButton(MarkReadIcon, action, onClick, buttonModifier, enabled = !marking, tint = tint)
            }
        }
    }
}

private val MarkReadIconSize = 16.dp

/** What the Unread header needs besides its two texts: the title's padding, the icon and the button's padding (12 dp a side). */
private val UnreadHeaderSpacing = OcSpacing.gutter * 2 + 12.dp * 2 + MarkReadIconSize + OcSpacing.xs

private fun DayBucket.label(): StringResource = when (this) {
    DayBucket.Waiting -> Res.string.review_queue_view_attention
    DayBucket.Pinned -> Res.string.sessions_pinned
    DayBucket.Unread -> Res.string.sessions_unread
    DayBucket.Today -> Res.string.sessions_today
    DayBucket.Yesterday -> Res.string.sessions_yesterday
    DayBucket.ThisWeek -> Res.string.sessions_this_week
    DayBucket.Older -> Res.string.sessions_older
}

@Composable
private fun SessionsOverlays(state: SessionsState, onEvent: (SessionsEvent) -> Unit, demo: Boolean) {
    state.renaming?.let { session ->
        OcTextInputDialog(
            title = stringResource(Res.string.sessions_rename_title),
            initialValue = session.title,
            confirmLabel = stringResource(Res.string.sessions_save),
            label = stringResource(Res.string.sessions_rename_label),
            onConfirm = { onEvent(SessionsEvent.ConfirmRename(it)) },
            onDismiss = { onEvent(SessionsEvent.DismissDialog) },
            testTagPrefix = "sessions_rename",
        )
    }
    state.deleting?.let { session ->
        OcConfirmDialog(
            title = stringResource(Res.string.sessions_delete_title),
            text = stringResource(Res.string.sessions_delete_message, session.displayTitle()),
            confirmLabel = stringResource(Res.string.sessions_delete),
            destructive = true,
            onConfirm = { onEvent(SessionsEvent.ConfirmDelete) },
            onDismiss = { onEvent(SessionsEvent.DismissDialog) },
            testTagPrefix = "sessions_delete",
        )
    }
    state.bulkDeleteCount?.takeIf { it > 1 }?.let { count ->
        OcConfirmDialog(
            title = pluralStringResource(Res.plurals.sessions_bulk_delete_title, count, count),
            text = pluralStringResource(Res.plurals.sessions_bulk_delete_message, count),
            confirmLabel = stringResource(Res.string.sessions_delete),
            destructive = true,
            onConfirm = { onEvent(SessionsEvent.ConfirmDelete) },
            onDismiss = { onEvent(SessionsEvent.DismissDialog) },
            testTagPrefix = "sessions_bulk_delete",
        )
    }
    if (state.deleteFailures.isNotEmpty()) {
        val untitled = stringResource(Res.string.sessions_untitled)
        val names = state.deleteFailures.joinToString("\n") { it.title.ifBlank { untitled } }
        OcInfoDialog(
            title = stringResource(Res.string.sessions_delete_failed_title),
            text = stringResource(Res.string.sessions_delete_failed_message, names),
            confirmLabel = stringResource(UiRes.string.oc_close),
            onDismiss = { onEvent(SessionsEvent.DismissDeleteFailures) },
            testTagPrefix = "sessions_delete_failed",
        )
    }
    state.newSession?.let { new ->
        var gitHubOpen by rememberSaveable { mutableStateOf(false) }
        NewSessionSheet(
            state = new,
            projects = state.projects,
            onEvent = onEvent,
            showIcons = state.showProjectIcons,
            hidden = state.hiddenDirectories,
            options = state.projectListOptions,
            temporaryDirectory = state.temporaryDirectory,
            // Only the server on this phone: on others the projects are already there.
            onGitHub = { gitHubOpen = true }.takeIf { !demo && state.serverId == ThisDevice.SERVER_ID },
        )
        if (gitHubOpen) {
            GitHubSheet(
                onDismiss = { gitHubOpen = false },
                onCloned = { path ->
                    gitHubOpen = false
                    onEvent(SessionsEvent.NewSessionDirectory(path, custom = true))
                },
            )
        }
    }
    if (state.filterSheetOpen) SessionsFilterSheet(state, onEvent)
    state.projectPicker?.let { ProjectPickerSheet(state, it, onEvent) }
}

/**
 * Whether the project cards and the Projects picker list temporary folders and worktrees, the
 * folders OpenCode creates by itself; saved per server with the New session sheet's options, and
 * not reset with the session filters.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectFoldersFilter(options: ProjectListOptions, onEvent: (SessionsEvent) -> Unit) {
    Text(
        text = stringResource(Res.string.sessions_filter_project_folders),
        style = MaterialTheme.typography.labelLarge,
        color = OcTheme.colors.textMuted,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        OcChip(
            text = stringResource(Res.string.sessions_new_show_temporary),
            onClick = { onEvent(SessionsEvent.SetProjectListOptions(options.copy(showTemporary = !options.showTemporary))) },
            selected = options.showTemporary,
            modifier = Modifier.testTag("sessions_filter_show_temporary"),
        )
        OcChip(
            text = stringResource(Res.string.sessions_new_show_worktrees),
            onClick = { onEvent(SessionsEvent.SetProjectListOptions(options.copy(showWorktrees = !options.showWorktrees))) },
            selected = options.showWorktrees,
            modifier = Modifier.testTag("sessions_filter_show_worktrees"),
        )
    }
    Text(
        text = stringResource(Res.string.sessions_filter_project_folders_hint),
        style = MaterialTheme.typography.bodySmall,
        color = OcTheme.colors.textFaint,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SessionsFilterSheet(state: SessionsState, onEvent: (SessionsEvent) -> Unit) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    OcBottomSheet(onDismiss = { onEvent(SessionsEvent.DismissFilters) }, testTag = "sessions_filter_sheet") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = OcSpacing.lg)
                .padding(bottom = OcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Text(
                text = stringResource(Res.string.sessions_filters),
                style = MaterialTheme.typography.titleSmall,
                color = OcTheme.colors.textBase,
            )
            // Without archiving, active is the only status: the whole section would be a no-op.
            if (state.archiveSupported) {
                Text(
                    text = stringResource(Res.string.sessions_filter_status),
                    style = MaterialTheme.typography.labelLarge,
                    color = OcTheme.colors.textMuted,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    OcChip(
                        text = stringResource(Res.string.sessions_filter_active),
                        onClick = { onEvent(SessionsEvent.ToggleStatus(SessionStatus.Active)) },
                        selected = SessionStatus.Active in state.filters.effectiveStatuses,
                        modifier = Modifier.testTag("sessions_filter_active"),
                    )
                    OcChip(
                        text = stringResource(Res.string.sessions_archived),
                        onClick = { onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived)) },
                        selected = SessionStatus.Archived in state.filters.effectiveStatuses,
                        modifier = Modifier.testTag("sessions_filter_archived"),
                    )
                }
            }
            // Hidden when the setting turns unread state off.
            if (state.unreadSessions != UnreadSessions.Off) {
                Text(
                    text = stringResource(Res.string.sessions_filter_read),
                    style = MaterialTheme.typography.labelLarge,
                    color = OcTheme.colors.textMuted,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    SessionRead.entries.forEach { read ->
                        OcChip(
                            text = readStateLabel(read),
                            onClick = { onEvent(SessionsEvent.ToggleRead(read)) },
                            selected = state.filters.readState == read,
                            modifier = Modifier.testTag("sessions_filter_read_${read.name.lowercase()}"),
                        )
                    }
                }
                // Also where there is no Unread group (dot only) or it is out of sight.
                if (state.unreadShown.isNotEmpty()) {
                    OcButton(
                        text = stringResource(Res.string.sessions_mark_all_read_count, state.unreadShown.size),
                        onClick = { onEvent(SessionsEvent.MarkAllRead) },
                        variant = OcButtonVariant.Secondary,
                        compact = true,
                        loading = state.markingAllRead,
                        leadingIcon = MarkReadIcon,
                        modifier = Modifier.testTag("sessions_filter_mark_all_read"),
                    )
                }
            }
            Text(
                text = stringResource(Res.string.sessions_filter_last_updated),
                style = MaterialTheme.typography.labelLarge,
                color = OcTheme.colors.textMuted,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                DateFilterChip(SessionDateFilter.AnyTime, "sessions_filter_date_any", state, onEvent)
                DateFilterChip(SessionDateFilter.Today, "sessions_filter_date_today", state, onEvent)
                DateFilterChip(SessionDateFilter.Yesterday, "sessions_filter_date_yesterday", state, onEvent)
                DateFilterChip(SessionDateFilter.Last7Days, "sessions_filter_date_last_7", state, onEvent)
                DateFilterChip(SessionDateFilter.Last30Days, "sessions_filter_date_last_30", state, onEvent)
                val custom = state.filters.date as? SessionDateFilter.Custom
                OcChip(
                    text = custom?.let { dateFilterLabel(it) } ?: stringResource(Res.string.sessions_filter_custom_range),
                    onClick = { showDatePicker = true },
                    selected = custom != null,
                    modifier = Modifier.testTag("sessions_filter_date_custom"),
                )
            }
            Text(
                text = stringResource(Res.string.sessions_filter_outcome),
                style = MaterialTheme.typography.labelLarge,
                color = OcTheme.colors.textMuted,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                SessionOutcome.entries.forEach { outcome ->
                    OcChip(
                        text = outcomeLabel(outcome),
                        onClick = { onEvent(SessionsEvent.ToggleOutcome(outcome)) },
                        selected = outcome in state.filters.outcomes,
                        modifier = Modifier.testTag("sessions_filter_outcome_${outcome.name.lowercase()}"),
                    )
                }
            }
            ProjectFoldersFilter(state.projectListOptions, onEvent)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = OcSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { onEvent(SessionsEvent.ResetFilters) },
                    enabled = state.filters.isActive,
                ) {
                    Text(stringResource(Res.string.sessions_filter_reset))
                }
                Spacer(Modifier.weight(1f))
                OcButton(
                    text = stringResource(Res.string.sessions_filter_show),
                    onClick = { onEvent(SessionsEvent.DismissFilters) },
                    modifier = Modifier.testTag("sessions_filter_show"),
                )
            }
            Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(OcSpacing.xs))
        }
    }
    if (showDatePicker) {
        val custom = state.filters.date as? SessionDateFilter.Custom
        val picker = rememberDateRangePickerState(
            initialSelectedStartDateMillis = custom?.from?.let { it.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds() },
            initialSelectedEndDateMillis = custom?.to?.let { it.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds() },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = picker.selectedStartDateMillis
                        val end = picker.selectedEndDateMillis
                        if (start != null && end != null) {
                            onEvent(
                                SessionsEvent.SetDateFilter(
                                    SessionDateFilter.Custom(utcDate(start), utcDate(end)),
                                ),
                            )
                        }
                        showDatePicker = false
                    },
                    enabled = picker.selectedStartDateMillis != null && picker.selectedEndDateMillis != null,
                ) {
                    Text(stringResource(Res.string.sessions_filter_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(UiRes.string.oc_cancel))
                }
            },
        ) {
            DateRangePicker(
                state = picker,
                modifier = Modifier.heightIn(max = 500.dp),
                title = {},
                headline = {
                    val start = picker.selectedStartDateMillis
                    val end = picker.selectedEndDateMillis
                    Text(
                        text = if (start != null && end != null) {
                            "${formatMediumDate(utcDate(start))} – ${formatMediumDate(utcDate(end))}"
                        } else {
                            stringResource(Res.string.sessions_filter_range_hint)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = OcTheme.colors.textBase,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun DateFilterChip(
    filter: SessionDateFilter,
    testTag: String,
    state: SessionsState,
    onEvent: (SessionsEvent) -> Unit,
) {
    OcChip(
        text = dateFilterLabel(filter),
        onClick = { onEvent(SessionsEvent.SetDateFilter(filter)) },
        selected = state.filters.date == filter,
        modifier = Modifier.testTag(testTag),
    )
}

private fun utcDate(epochMillis: Long): LocalDate =
    Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.UTC).date

@PreviewLightDark
@Composable
private fun SessionsScreenPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        val vm = SessionsState(
            serverName = "Desktop",
            connection = ConnectionState.Connected,
            projects = SampleData.projects,
            groups = listOf(
                SessionGroup(DayBucket.Today, SampleData.sessions.take(4)),
                SessionGroup(DayBucket.Yesterday, SampleData.sessions.subList(4, 6)),
                SessionGroup(DayBucket.Older, SampleData.sessions.drop(6)),
            ),
            running = setOf("ses_1"),
            loading = false,
        )
        SessionsScreen(state = vm, onEvent = {}, nowProvider = { SampleData.NOW })
    }
}

@PreviewLightDark
@Composable
private fun SessionsLoadingPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        SessionsScreen(state = SessionsState(serverName = "Desktop", connection = ConnectionState.Connecting), onEvent = {})
    }
}

@PreviewLightDark
@Composable
private fun SessionsEmptyPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        SessionsScreen(state = SessionsState(serverName = "Desktop", loading = false), onEvent = {})
    }
}

/** Below this width the session rows show their time under the title. */
private val CompactListWidth = 360.dp
