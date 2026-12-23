package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderStyle
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.RunningCounts
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEditMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcModelPicker
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextInputDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.components.SessionMuteSheet
import io.github.beppe2880.opencodemobile.core.ui.components.editable
import io.github.beppe2880.opencodemobile.core.ui.markdown.MarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.markdown.rememberMarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_running
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.text.runningSummary
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.imageeditor.ImageEditorDialog
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_changes_files
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_changes_open
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_delete
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_delete_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_delete_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_empty_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_empty_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_error_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_more
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_muted
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_pinned
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_rename
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_rename_label
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_unassigned_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_save
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_terminal_open
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_untitled
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_vcs_branch_description
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_vcs_detached
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_vcs_detached_short
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_vcs_edits_short
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_vcs_files_edited
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_vcs_files_short
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_vcs_folder_description
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
internal fun ChatScreen(
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    onAttachPhoto: () -> Unit = {},
    onAttachFile: () -> Unit = {},
    /** Takes a photo for an attachment; null where there is no camera. */
    onTakePhoto: (() -> Unit)? = null,
    voice: VoiceInput? = null,
    onDictate: () -> Unit = {},
    onVoice: (VoiceInputEvent) -> Unit = {},
    onHoldVoice: () -> Unit = {},
    showBack: Boolean = true,
    /** The host's session list drawer, which [ChatSwipe.SessionDrawer] swipes pull open; null where there is none. */
    sessionDrawer: SessionDrawerPull? = null,
    /** The swipe pulls [sessionDrawer] whatever [ChatState.swipe] chooses: the session list on wide windows. */
    drawerSwipe: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    listState: LazyListState = rememberLazyListState(),
    markdownCache: MarkdownCache = rememberMarkdownCache(),
    /** Shares text through the system; null hides sharing. */
    onShare: ((String) -> Unit)? = null,
    onExportImages: (suspend (List<PreviewImage>, ImageExportMode) -> Unit)? = null,
    externalOverlayOpen: Boolean = false,
    onOpenWorktrees: (() -> Unit)? = null,
) {
    val c = OcTheme.colors
    val focus = LocalFocusManager.current
    var contextOpen by rememberSaveable { mutableStateOf(false) }
    var bottomBarHeight by remember { mutableStateOf(0) }
    var bottomAreaTop by remember { mutableFloatStateOf(Float.NaN) }
    BtwAutoOpen(state, allowed = !contextOpen && !externalOverlayOpen, onEvent)
    val selectingImages = state.imageSelection != null
    val focusManager = LocalFocusManager.current
    LaunchedEffect(selectingImages) {
        if (selectingImages) focusManager.clearFocus()
    }
    OcBackHandler(enabled = selectingImages) { onEvent(ChatEvent.ExitImageSelection) }
    // Back closes the search before it leaves the chat.
    OcBackHandler(enabled = state.search != null && !selectingImages) { onEvent(ChatEvent.CloseSearch) }
    // Scrolling by the user makes room for reading (setting): an empty message box shrinks into a pill
    // until it is tapped, and the header slides away until the scroll turns back.
    val density = LocalDensity.current
    val collapse = remember(state.sessionId, density) { ScrollCollapse(with(density) { COLLAPSE_AFTER_SCROLL.toPx() }) }
    val ime = WindowInsets.ime
    val keyboardOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    val mayCompact = state.composerMayCompact(keyboardOpen, voice.busy)
    val canCompact by rememberUpdatedState(mayCompact)
    LaunchedEffect(mayCompact) { if (!mayCompact) collapse.expand() }
    val mayHideHeader = state.fullScreenOnScroll && !keyboardOpen && state.search == null && !selectingImages
    val canHideHeader by rememberUpdatedState(mayHideHeader)
    LaunchedEffect(mayHideHeader) { if (!mayHideHeader) collapse.showHeader() }
    val collapseOnScroll = remember(collapse) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                collapse.onUserScroll(consumed.y, canCompact, canHideHeader)
                return Offset.Zero
            }
        }
    }
    val headerAway = rememberCollapseProgress(mayHideHeader && collapse.headerHidden, rememberReducedMotion())
    val header: @Composable () -> Unit = {
        val search = state.search
        if (selectingImages) {
            ImageSelectionTopBar(state, onEvent, applyStatusBarInset = false)
        } else if (search != null) {
            ChatSearchBar(search, onEvent, applyStatusBarInset = false)
        } else {
            ChatTopBar(
                state,
                showBack,
                onBack = { onEvent(ChatEvent.Back) },
                onContext = { contextOpen = true },
                onChanges = { onEvent(ChatEvent.OpenChanges) },
                onOpenWorktrees = onOpenWorktrees,
                onTerminal = { onEvent(ChatEvent.OpenTerminal) },
                onMcps = { onEvent(ChatEvent.OpenMcps) },
                onProviders = { onEvent(ChatEvent.OpenProviders) },
                onPin = { onEvent(ChatEvent.SetPinned(it)) },
                onMenuEvent = onEvent,
                bottomAreaTop = { bottomAreaTop },
                applyStatusBarInset = false,
            )
        }
        if (state.showsRunningLine) {
            RunningLine(state.displayCounts, state.headerStyle) {
                focus.clearFocus()
                onEvent(ChatEvent.RunningSheet(true))
            }
        }
    }
    // In full screen the header floats over the transcript, which runs under it: showing and hiding
    // it moves no line of what is being read. Otherwise it takes its own room above the transcript.
    val overlayHeader = state.fullScreenOnScroll
    var headerHeight by remember { mutableStateOf(0) }
    val statusTop = WindowInsets.statusBars.getTop(density)
    val topInset = if (overlayHeader) with(density) { (statusTop + headerHeight).toDp() } else 0.dp
    Scaffold(
        modifier = modifier,
        containerColor = c.bgBase,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (!overlayHeader) {
                Column(Modifier.background(c.bgBase).windowInsetsPadding(WindowInsets.statusBars)) { header() }
            }
        },
        snackbarHost = {
            SnackbarHost(
                snackbarHostState,
                // Above the bottom area, and above the keyboard when it is up: the content
                // column rises with the IME, so the snackbar must follow it.
                modifier = Modifier.imePadding().padding(bottom = with(LocalDensity.current) { bottomBarHeight.toDp() }),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // While the user reads earlier messages the running chips move into the transcript's toolbar.
                val follow = rememberTranscriptFollow(state)
                val transcriptShown = !state.loading && state.error == null && state.items.isNotEmpty()
                val searchShown by rememberUpdatedState(state.search?.shownRow != null)
                // The chips keep the toolbar's row at the latest content too: one place for them while scrolling.
                val arrowsAtBottom by rememberUpdatedState(state.promptArrowsAtBottom || state.holdsToolbarRow)
                val toolbarVisible by remember(follow, listState) {
                    derivedStateOf { toolbarShown(follow.following, searchShown, listState.canScrollForward, always = arrowsAtBottom) }
                }
                // Keyed so a chat replaced in place (list + detail) starts without a leftover drag.
                key(state.sessionId) {
                    SessionSwipe(
                        previous = state.previousSession,
                        next = state.nextSession,
                        // Without a drawer here the drawer swipe does nothing.
                        mode = if (drawerSwipe && sessionDrawer != null) ChatSwipe.SessionDrawer else state.swipe,
                        drawer = sessionDrawer,
                        onSwitch = { onEvent(ChatEvent.SwitchSession(it)) },
                        modifier = Modifier.weight(1f).fillMaxWidth().nestedScroll(collapseOnScroll),
                        sensitivity = state.swipeSensitivity,
                    ) {
                        when {
                            state.loading -> Box(Modifier.padding(top = topInset)) { TranscriptSkeleton() }
                            state.error != null -> OcErrorState(
                                title = stringResource(Res.string.chat_error_title),
                                message = state.error.resolve(),
                                onRetry = { onEvent(ChatEvent.Retry) },
                                retryTestTag = "chat_retry_button",
                                modifier = Modifier.align(Alignment.Center).padding(top = topInset),
                            )
                            state.items.isEmpty() -> OcEmptyState(
                                icon = Icons.Outlined.ChatBubbleOutline,
                                title = stringResource(Res.string.chat_empty_title),
                                message = stringResource(Res.string.chat_empty_message, state.directory.ifEmpty { "~" }),
                                modifier = Modifier.align(Alignment.Center).padding(top = topInset),
                            )
                            else -> Transcript(state, onEvent, onCopy, listState, markdownCache, follow, topInset = topInset)
                        }
                    }
                }
                Box(
                    Modifier.fillMaxWidth()
                        .onSizeChanged { bottomBarHeight = it.height }
                        .onGloballyPositioned { bottomAreaTop = it.positionInWindow().y },
                    contentAlignment = Alignment.Center,
                ) {
                    BottomArea(
                        state,
                        onEvent,
                        onAttachPhoto,
                        onAttachFile,
                        voice,
                        onDictate,
                        onVoice,
                        onHoldVoice,
                        onTakePhoto,
                        runningInToolbar = transcriptShown && state.promptToolbar && toolbarVisible,
                        composerCompact = mayCompact && collapse.collapsed,
                        backgroundInToolbar = state.backgroundInToolbar && transcriptShown && state.promptToolbar && toolbarVisible,
                        onExpandComposer = collapse::expand,
                    )
                }
            }
            if (overlayHeader) {
                // The header slides up behind the status bar's own strip, which stays where it is.
                Box(Modifier.fillMaxWidth().clipToBounds()) {
                    Column(
                        Modifier
                            .padding(top = with(density) { statusTop.toDp() })
                            .onSizeChanged { headerHeight = it.height }
                            .graphicsLayer { translationY = -headerAway.value * size.height }
                            .background(c.bgBase),
                    ) { header() }
                    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(c.bgBase))
                }
            }
        }
    }
    if (state.modelSheetOpen) {
        OcBottomSheet(onDismiss = { onEvent(ChatEvent.ModelSheet(false)) }, testTag = "chat_model_sheet") {
            OcModelPicker(
                models = state.models,
                selected = state.model,
                recent = state.recentModels,
                onSelect = { onEvent(ChatEvent.SelectModel(it)) },
                onSelectVariant = { onEvent(ChatEvent.SelectVariant(it)) },
                providerMark = { id, name -> ProviderMark(id, name, size = 20.dp) },
                onDone = if (state.closeModelPickerOnSelect) null else ({ onEvent(ChatEvent.ModelSheet(false)) }),
                favorites = state.favoriteModels,
                onToggleFavorite = { onEvent(ChatEvent.ToggleFavoriteModel(it)) },
                agents = state.agents,
                selectedAgent = state.agent,
                onSelectAgent = { onEvent(ChatEvent.SelectAgent(it)) },
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
            )
        }
    }
    state.preview?.let { preview ->
        if (onExportImages != null) {
            ChatImagePreview(preview, onEvent, onExportImages, state.imageSelection, state.exportingImages, snackbarHostState)
        } else {
            ImagePreviewDialog(
                preview,
                onPage = { onEvent(ChatEvent.PreviewPage(it)) },
                onDismiss = { onEvent(ChatEvent.ClosePreview) },
            )
        }
    }
    state.imageEditor?.let { request ->
        ImageEditorDialog(
            request = request,
            onCancel = { onEvent(ChatEvent.CloseImageEditor) },
            onSave = { edited, markers, notes -> onEvent(ChatEvent.SaveEditedImage(request.attachment.uri, edited, markers, notes)) },
        )
    }
    state.changes?.let { CompositionLocalProvider(LocalDiffLines provides state.diffPreviewLines) { ChangesSheet(state, it, onEvent) } }
    if (state.reviewOpen) ReviewSheet(state, onEvent)
    // Over the changes or the review list it was opened from.
    state.reviewEditor?.let { ReviewEditorPanel(it, state.directory, onEvent) }
    state.mcps?.let { McpSheet(state.directory, it, onEvent) }
    state.search?.let { search -> search.list?.let { ChatSearchListSheet(search, it, onEvent) } }
    state.promptIndex?.let { index ->
        // The prompt the row at the top of the transcript belongs to.
        val current = remember(state.items) {
            promptRowAt(promptRows(state.items), listState.firstVisibleItemIndex)?.let { state.items[it].key }
        }
        PromptIndexSheet(index, current, onEvent)
    }
    if (state.btwOpen) state.btw?.let { BtwPanel(it, onEvent, onCopy) }
    state.queuedActions?.let { QueuedActionsSheet(it, onEvent) }
    if (state.workOpen) RunningListSheet(state, onEvent)
    state.runningPanel?.let { panel ->
        panel.item?.let { item -> RunningItemSheet(state, panel, item, onEvent, onCopy, onShare) }
    }
    // After the sheets, so a confirmation shows over the one that asked for it.
    RunningStopDialogs(state, onEvent)
    ChatExportSheet(state, onEvent)
    if (contextOpen) {
        ContextSheet(
            context = state.context,
            compacting = state.compacting,
            onCompact = { onEvent(ChatEvent.Compact) },
            onDismiss = { contextOpen = false },
        )
    }
    if (state.renaming) {
        OcTextInputDialog(
            title = stringResource(Res.string.chat_rename),
            initialValue = state.title,
            confirmLabel = stringResource(Res.string.chat_save),
            label = stringResource(Res.string.chat_rename_label),
            onConfirm = { onEvent(ChatEvent.ConfirmRename(it)) },
            onDismiss = { onEvent(ChatEvent.DismissDialog) },
            testTagPrefix = "chat_rename",
        )
    }
    if (state.deleting) {
        OcConfirmDialog(
            title = stringResource(Res.string.chat_delete_title),
            text = stringResource(
                Res.string.chat_delete_message,
                state.title.ifBlank { stringResource(Res.string.chat_untitled) },
            ),
            confirmLabel = stringResource(Res.string.chat_delete),
            destructive = true,
            onConfirm = { onEvent(ChatEvent.ConfirmDelete) },
            onDismiss = { onEvent(ChatEvent.DismissDialog) },
            testTagPrefix = "chat_delete",
        )
    }
}

@Composable
internal fun ChatTopBar(
    state: ChatState,
    showBack: Boolean,
    onBack: () -> Unit,
    onContext: () -> Unit,
    onChanges: () -> Unit,
    onTerminal: () -> Unit,
    onMcps: () -> Unit,
    onProviders: () -> Unit = {},
    /** Pins the session to the top of the session list (true) or unpins it. */
    onPin: (Boolean) -> Unit = {},
    onMenuEvent: (ChatEvent) -> Unit = {},
    applyStatusBarInset: Boolean = true,
    bottomAreaTop: () -> Float = { Float.NaN },
    onOpenWorktrees: (() -> Unit)? = null,
) {
    val c = OcTheme.colors
    val editMode = LocalEditMode.current
    var menuOpen by remember { mutableStateOf(false) }
    OcTopBar(
        // Blank until the session is known, then a placeholder until the server names it.
        title = state.title.ifBlank { if (state.directory.isEmpty()) " " else stringResource(Res.string.chat_untitled) },
        subtitle = state.directory.takeIf { it.isNotEmpty() },
        subtitleContent = state.vcs?.let { line ->
            val worktrees = onOpenWorktrees?.takeUnless { line.agentEdits }
            val subtitle: @Composable () -> Unit = {
                VcsSubtitle(line, state.headerStyle, worktrees != null, worktrees ?: onChanges)
            }
            subtitle
        }
            ?: editMode?.takeIf { it.active && state.directory.isNotEmpty() }?.let { mode ->
                // The folder path alone, marked so its setting can bring the branch line back.
                {
                    Text(
                        state.directory,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.editable(SettingsPart.Header, mode),
                    )
                }
            },
        leading = if (showBack) {
            {
                OcIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(UiRes.string.oc_back),
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_back_button"),
                )
            }
        } else {
            null
        },
        titleAccessory = {
            if (state.muted) Icon(
                Icons.Outlined.NotificationsOff,
                contentDescription = stringResource(Res.string.chat_muted),
                tint = c.textFaint,
                modifier = Modifier.size(14.dp).testTag("chat_muted_mark"),
            )
            if (state.pinned) {
                Icon(
                    Icons.Filled.PushPin,
                    contentDescription = stringResource(Res.string.chat_pinned),
                    tint = c.textFaint,
                    modifier = Modifier.size(14.dp).testTag("chat_pinned_mark"),
                )
            }
            if (state.running) OcPulsingDot(c.agents.forAgent(state.agent), Modifier.testTag("chat_running_indicator"))
        },
        actions = {
            state.context?.let { ContextIndicator(it, state.compacting, onClick = onContext) }
            OcIconButton(
                icon = Icons.Outlined.Difference,
                contentDescription = stringResource(Res.string.chat_changes_open),
                onClick = onChanges,
                modifier = Modifier.testTag("chat_changes_button"),
            )
            OcIconButton(
                icon = Icons.Outlined.Terminal,
                contentDescription = stringResource(Res.string.chat_terminal_open),
                onClick = onTerminal,
                enabled = state.directory.isNotEmpty(),
                modifier = Modifier.testTag("chat_terminal_button"),
            )
            var menuAnchorBottom by remember { mutableFloatStateOf(Float.NaN) }
            Box(Modifier.onGloballyPositioned { menuAnchorBottom = it.positionInWindow().y + it.size.height }) {
                OcIconButton(
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(Res.string.chat_more),
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("chat_more_button"),
                )
                var choosingMute by remember(state.sessionId) { mutableStateOf(false) }
                ChatActionsMenu(
                    state,
                    menuOpen,
                    // Read layout positions only while open so streaming and IME movement don't invalidate the closed menu.
                    availableHeightPx = if (menuOpen) bottomAreaTop() - menuAnchorBottom else Float.NaN,
                    onDismiss = { menuOpen = false },
                    onOpenWorktrees = onOpenWorktrees,
                ) { event ->
                    when (event) {
                        is ChatEvent.SetMuted -> if (event.muted) choosingMute = true else onMenuEvent(event)
                        is ChatEvent.SetPinned -> onPin(event.pinned)
                        ChatEvent.OpenProviders -> onProviders()
                        ChatEvent.OpenMcps -> onMcps()
                        else -> onMenuEvent(event)
                    }
                }
                if (choosingMute) {
                    SessionMuteSheet(state.running && state.connection == ConnectionState.Connected, onDismiss = { choosingMute = false }) { temporary ->
                        choosingMute = false
                        onMenuEvent(ChatEvent.SetMuted(true, untilFinished = temporary))
                    }
                }
            }
        },
        applyStatusBarInset = applyStatusBarInset,
    )
}

/**
 * "folder · branch · 3 files changed" under the title. In a repository the branch line opens
 * the worktree picker. On narrow screens the folder name shrinks first.
 */
@Composable
private fun VcsSubtitle(line: VcsLine, style: ChatHeaderStyle, opensWorktrees: Boolean, onClick: () -> Unit) {
    val n = line.files
    val detached = stringResource(Res.string.chat_vcs_detached)
    val strings = VcsStrings(
        detached = detached,
        detachedShort = stringResource(Res.string.chat_vcs_detached_short),
        count = formatInteger(n.toLong()),
        filesShort = pluralStringResource(Res.plurals.chat_vcs_files_short, n, n),
        filesFull = pluralStringResource(Res.plurals.chat_changes_files, n, n),
        editsShort = pluralStringResource(Res.plurals.chat_vcs_edits_short, n, n),
        editsFull = pluralStringResource(Res.plurals.chat_vcs_files_edited, n, n),
        folderDescription = stringResource(Res.string.chat_vcs_folder_description, line.folder.orEmpty()),
        branchDescription = line.branch?.let { stringResource(Res.string.chat_vcs_branch_description, it) } ?: detached,
    )
    val text = line.text(style, strings)
    val description = line.description(strings)
    val textStyle = MaterialTheme.typography.bodySmall
    val color = OcTheme.colors.textMuted
    // Icons follow the text size, font scale included.
    val iconSize = with(LocalDensity.current) { textStyle.fontSize.toDp() }
    val icons = style == ChatHeaderStyle.Icons
    val modifier = Modifier
        .editable(SettingsPart.Header, LocalEditMode.current)
        .testTag("chat_vcs_line")
        .clickable(
            onClickLabel = stringResource(if (opensWorktrees) Res.string.chat_worktrees_title else Res.string.chat_changes_open),
            role = Role.Button,
            onClick = onClick,
        )
        // One sentence for screen readers instead of the icons and fragments.
        .clearAndSetSemantics { contentDescription = description }
    val part: @Composable (VcsPart) -> Unit = { VcsPartView(it, textStyle, color, iconSize) }
    val rest: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            if (icons) {
                Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) { text.rest.forEach { part(it) } }
            } else {
                part(VcsPart(null, text.rest.joinToString(SEPARATOR) { it.text }))
            }
            // At the end, so it reads as belonging to the whole line rather than to the folder.
            if (opensWorktrees) Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(iconSize), tint = color)
        }
    }
    val folder = text.folder
    if (folder == null) {
        Box(modifier) { rest() }
        return
    }
    ShrinkFirstRow(
        first = { part(folder) },
        separator = { if (icons) Spacer(Modifier.width(OcSpacing.sm)) else part(VcsPart(null, SEPARATOR)) },
        second = rest,
        firstMinWidth = with(LocalDensity.current) { FOLDER_MIN_WIDTH.toDp() },
        modifier = modifier,
    )
}

private const val SEPARATOR = " · "

/**
 * The running summary under the header is the entry point when the composer chips are off.
 */
@Composable
internal fun RunningLine(work: RunningWork, style: ChatHeaderStyle, onClick: () -> Unit) =
    RunningLine(RunningCounts(work.commands.size, work.agents.size), style, onClick)

@Composable
private fun RunningLine(work: RunningCounts, style: ChatHeaderStyle, onClick: () -> Unit) {
    val c = OcTheme.colors
    val textStyle = MaterialTheme.typography.bodySmall
    val iconSize = with(LocalDensity.current) { textStyle.fontSize.toDp() }
    val unassignedCount = work.unassigned
    val unassigned = if (unassignedCount > 0) pluralStringResource(Res.plurals.chat_running_unassigned_count, unassignedCount, unassignedCount) else ""
    val summary = listOf(runningSummary(work.agents, work.commands), unassigned).filter { it.isNotEmpty() }.joinToString(" · ")
    Column(Modifier.editable(SettingsPart.RunningLine, LocalEditMode.current)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_running_button")
                .clickable(onClickLabel = stringResource(UiRes.string.oc_running), role = Role.Button, onClick = onClick)
                .semantics { contentDescription = summary }
                .heightIn(min = 48.dp)
                .padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            OcPulsingDot(c.info.fg)
            if (style == ChatHeaderStyle.Icons) {
                // Unassigned commands have no session link; counted like the others, read from the description.
                val counts = listOf(
                    Icons.Outlined.SmartToy to work.agents,
                    Icons.Outlined.Terminal to work.commands,
                    Icons.Outlined.LinkOff to unassignedCount,
                )
                for ((icon, count) in counts) {
                    if (count == 0) continue
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xxs)) {
                        Icon(icon, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(iconSize))
                        Text(formatInteger(count.toLong()), style = textStyle, color = c.textMuted, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
                    }
                }
            } else {
                RunningLineText(summary, textStyle)
            }
        }
        OcDivider()
    }
}

@Composable
private fun RunningLineText(text: String, style: TextStyle) {
    Text(
        text,
        style = style,
        color = OcTheme.colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clearAndSetSemantics { },
    )
}

@Composable
private fun VcsPartView(part: VcsPart, style: TextStyle, color: Color, iconSize: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xxs)) {
        part.icon?.let { Icon(it.vector, contentDescription = null, tint = color, modifier = Modifier.size(iconSize)) }
        // Measured after the icon, so a narrow part ellipsizes its text and keeps the icon; no
        // wrapping, so "vcs-header" is cut at its end rather than after the hyphen.
        Text(part.text, style = style, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

private val VcsIcon.vector: ImageVector
    get() = when (this) {
        VcsIcon.Folder -> Icons.Outlined.Folder
        VcsIcon.Branch -> Icons.Outlined.AccountTree
        VcsIcon.Changes -> Icons.Outlined.Difference
        VcsIcon.Edits -> Icons.Outlined.Edit
    }

/** Width the folder (icon and "openc…") keeps at the text size, when it is that long; below it the folder is left out. */
private val FOLDER_MIN_WIDTH = 40.sp

/**
 * [first], [separator] and [second] on one line. When they do not fit, [first] shrinks down to
 * [firstMinWidth] (or its own width when shorter); with even less room it is left out with the
 * separator, and only then [second] shrinks.
 */
@Composable
private fun ShrinkFirstRow(
    first: @Composable () -> Unit,
    separator: @Composable () -> Unit,
    second: @Composable () -> Unit,
    firstMinWidth: Dp,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(first, separator, second), modifier = modifier) { (firsts, separators, seconds), constraints ->
        val loose = constraints.copy(minWidth = 0)
        val total = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity
        val height = constraints.maxHeight
        val firstWidth = firsts.single().maxIntrinsicWidth(height)
        val separatorWidth = separators.single().maxIntrinsicWidth(height)
        val secondWidth = seconds.single().maxIntrinsicWidth(height)
        val keepFirst = minOf(firstWidth, firstMinWidth.roundToPx()) + separatorWidth + secondWidth <= total
        val placeables = if (keepFirst) {
            val firstMax = (total - separatorWidth - secondWidth).coerceAtLeast(0)
            listOf(
                firsts.single().measure(loose.copy(maxWidth = minOf(firstWidth, firstMax))),
                separators.single().measure(loose),
                seconds.single().measure(loose),
            )
        } else {
            listOf(seconds.single().measure(loose))
        }
        layout(placeables.sumOf { it.width }, placeables.maxOf { it.height }) {
            var x = 0
            placeables.forEach {
                it.placeRelative(x, 0)
                x += it.width
            }
        }
    }
}

private fun previewState(running: Boolean = false) = ChatState(
    sessionId = "ses_1",
    title = "Native Android client for OpenCode",
    directory = "/home/user/projects/opencode-mobile",
    agent = "build",
    model = SampleData.haiku,
    models = SampleData.models,
    agents = SampleData.agents.filter { !it.hidden },
    items = ChatItemsBuilder.build(SampleData.transcript, running, showReasoning = true, SampleData.models::labelFor),
    loading = false,
    running = running,
    draft = if (running) "Also add tests" else "",
    permissions = if (running) listOf(SampleData.permission) else emptyList(),
    vcs = VcsLine("opencode-mobile", "feat/vcs-header", files = if (running) 3 else 0),
)

@PreviewLightDark
@Composable
private fun ChatScreenPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        ChatScreen(state = previewState(), onEvent = {}, onCopy = {})
    }
}

@PreviewLightDark
@Composable
private fun ChatScreenRunningPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        ChatScreen(state = previewState(running = true), onEvent = {}, onCopy = {})
    }
}

/** How far the user scrolls the transcript before the message box shrinks: a touch that barely moves it does not. */
private val COLLAPSE_AFTER_SCROLL = 24.dp
