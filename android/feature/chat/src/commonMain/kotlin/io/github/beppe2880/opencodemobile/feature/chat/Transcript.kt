package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEditMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcRoundIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSkeleton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.editable
import io.github.beppe2880.opencodemobile.core.ui.markdown.MarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_action_copy
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_action_fork
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_action_fork_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_action_revert
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_action_revert_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_jump_latest
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_message_actions
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_new_messages
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_older_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_older_retry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Rows from the oldest loaded one at which the next older page is requested. */
private const val LOAD_OLDER_WITHIN = 8

/** A row "Show in chat" scrolled to stands this part of the viewport below the top. */
private const val JUMP_TOP_FRACTION = 6f

/**
 * The scrolling transcript: follows new content while at the bottom, restores the saved
 * reading position, loads older pages near the top and offers the jump-to-latest button.
 */
@Composable
internal fun Transcript(
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    onCopy: (String) -> Unit,
    listState: LazyListState,
    cache: MarkdownCache,
) {
    val currentRows by rememberUpdatedState(state.items)
    val scope = rememberCoroutineScope()
    // Where the user left this chat; until it is back on screen nothing follows new messages.
    val saved = remember(state.sessionId) { state.savedScroll }
    var restored by remember(state.sessionId) { mutableStateOf(false) }
    var stickToBottom by remember(state.sessionId) { mutableStateOf(saved == null) }
    // Set when content arrives while the user reads older messages; cleared at the bottom.
    var hasNew by remember(state.sessionId) { mutableStateOf(false) }
    var actionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    // Older rows added above the one being read leave it where it is.
    val previousRows = remember(listState, state.sessionId) { arrayOfNulls<List<ChatItem>>(1) }
    if (previousRows[0] !== state.items) {
        val before = previousRows[0]
        previousRows[0] = state.items
        Snapshot.withoutReadObservation {
            // Position the first layout itself. Waiting for the scroll effect can draw the
            // oldest messages for a frame, especially when history replaces a short preview.
            val newHead = before == null || (state.items.size > before.size && before.firstOrNull()?.key != state.items.firstOrNull()?.key)
            if (newHead && state.items.isNotEmpty() && stickToBottom && state.search?.shownRow == null && !listState.isScrollInProgress) {
                listState.requestScrollToItem(state.items.lastIndex, Int.MAX_VALUE)
            } else if (before != null && restored && !stickToBottom) {
                listState.keepReading(before, state.items)
            }
        }
    }
    // An open search keeps its match on screen: after a theme change recreates the screen it
    // scrolls there again instead of to the saved place.
    val searchRow = state.search?.shownRow
    LaunchedEffect(listState, state.sessionId, state.items, state.synced) {
        if (restored || (state.items.isEmpty() && !state.synced)) return@LaunchedEffect
        val index = state.items.indexOfFirst { it.key == saved?.key }
        when {
            searchRow != null -> {
                stickToBottom = false
                restored = true
            }
            saved != null && index >= 0 -> {
                listState.scrollToItem(index, saved.offset)
                restored = true
            }
            // The row is gone (reverted, compacted, beyond the cache): start from the bottom.
            saved == null || state.synced -> {
                stickToBottom = true
                listState.scrollToLatest()
                restored = true
            }
        }
    }
    LaunchedEffect(listState, state.sessionId) {
        snapshotFlow { listState.isScrollInProgress to !listState.canScrollForward }
            .collect { (scrolling, atBottom) ->
                if (!restored) return@collect
                if (scrolling && !atBottom) stickToBottom = false
                if (!scrolling && atBottom) {
                    stickToBottom = true
                    hasNew = false
                }
            }
    }
    // Detach on the gesture itself, before another streamed update can scroll the list.
    val readingScroll = remember(listState, state.sessionId) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) stickToBottom = false
                return Offset.Zero
            }
        }
    }
    // Each move to a search match scrolls to its row; the match itself is then brought into view by
    // its text (revealMatch), which also covers a long row that is already on screen.
    val search = state.search
    val searching by rememberUpdatedState(search?.shownRow != null)
    LaunchedEffect(listState, state.sessionId, search?.jump, search?.shownRow, restored) {
        val row = search?.shownRow ?: return@LaunchedEffect
        if (!restored) return@LaunchedEffect
        // Following the newest messages would pull the list away from the match.
        stickToBottom = false
        val index = currentRows.indexOfFirst { it.key == row }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.scrollToItem(index)
    }
    // "Show in chat" of the media gallery: once per jump, the row comes into view and is marked.
    val jump = state.jump
    var shownJump by rememberSaveable(state.sessionId) { mutableIntStateOf(jump?.seq ?: 0) }
    var marked by remember(state.sessionId) { mutableStateOf<TranscriptJump?>(null) }
    LaunchedEffect(listState, state.sessionId, jump, restored) {
        if (jump == null || jump.seq == shownJump || !restored) return@LaunchedEffect
        shownJump = jump.seq
        val index = currentRows.indexOfFirst { it.key == jump.rowKey }
        if (index < 0) return@LaunchedEffect
        stickToBottom = false
        hasNew = false
        listState.scrollToItem(index)
        // A little below the top edge, so the row reads as the one arrived at.
        listState.scrollBy(-listState.layoutInfo.viewportSize.height / JUMP_TOP_FRACTION)
        marked = jump
    }
    val reducedMotion = rememberReducedMotion()
    LaunchedEffect(listState, state.sessionId) {
        snapshotFlow {
            if (!restored || !stickToBottom || searching || listState.isScrollInProgress) null
            else {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()
                // Observe measured growth too: tokens, tool output, Markdown reflow and IME.
                Triple(info.totalItemsCount, last?.let { it.offset + it.size }, info.viewportEndOffset)
            }
        }.collect { end -> if (end != null && end.first > 0) listState.scrollToLatest() }
    }
    LaunchedEffect(listState, state.sessionId) {
        snapshotFlow {
            if (!restored || !listState.canScrollForward) null
            else currentRows.getOrNull(listState.firstVisibleItemIndex)?.let {
                ScrollMemory.Anchor(it.key, listState.firstVisibleItemScrollOffset)
            }
        }
            .collect { anchor ->
                if (!restored) return@collect
                onEvent(ChatEvent.ScrollMoved(anchor))
            }
    }
    // Older history is fetched only when the user gets near the oldest loaded row, and again
    // after each page while the user is still there. After a failure the retry button is shown;
    // leaving the top and coming back also tries again.
    val canLoadOlder = state.hasOlder && !state.loadingOlder
    LaunchedEffect(listState, canLoadOlder, state.olderFailed, state.synced) {
        if (!canLoadOlder) return@LaunchedEffect
        val nearTop = snapshotFlow {
            val total = listState.layoutInfo.totalItemsCount
            // Until the rows just added are measured, the position is that of the previous list.
            restored && total > 0 && total == currentRows.size && listState.firstVisibleItemIndex <= LOAD_OLDER_WITHIN
        }
        if (state.olderFailed) nearTop.first { !it }
        nearTop.first { it }
        onEvent(ChatEvent.LoadOlder)
    }
    val newest = state.items.lastOrNull { it !is ChatItem.Working }
    // Newest row once the server transcript is in; swapping cached rows for it is not news.
    var seenNewest by remember(state.sessionId) { mutableStateOf<ChatItem?>(null) }
    LaunchedEffect(state.sessionId, newest, state.synced, restored) {
        if (!restored) return@LaunchedEffect
        if (!stickToBottom && state.synced && newest != null) {
            if (seenNewest != null && newest != seenNewest) hasNew = true
        }
        if (state.synced) seenNewest = newest
    }
    // While the agent works, its newest tool group stays open between one tool and the next.
    val liveGroupKey = remember(state.items, state.running, state.live) {
        if (!state.running || state.live == null) null
        else state.items.lastOrNull { it !is ChatItem.Working }?.takeIf { it is ChatItem.Tools || it is ChatItem.Activity }?.key
    }
    // Groups followed live in this visit; with the setting on they stay open once the answer ends.
    val followed = remember(state.sessionId) { mutableStateSetOf<String>() }
    LaunchedEffect(liveGroupKey) { liveGroupKey?.let(followed::add) }
    val keptOpen: (String) -> Boolean = { key -> state.keepLiveStepsOpen && key != liveGroupKey && key in followed }
    TranscriptLocals(state) {
        QuoteSelection(onQuote = { onEvent(ChatEvent.Quote(it)) }) {
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    // Top anchoring keeps the paragraph being read still when this same row grows.
                    modifier = Modifier.fillMaxSize().nestedScroll(readingScroll).testTag("chat_transcript"),
                    contentPadding = PaddingValues(vertical = OcSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.md, Alignment.Bottom),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    items(state.items, key = { it.key }, contentType = { it::class }) { item ->
                        val mark = marked?.takeIf { it.rowKey == item.key }?.let { jumpMark(it.seq, reducedMotion) } ?: Modifier
                        TranscriptItem(
                            item = item,
                            state = state,
                            onEvent = onEvent,
                            onCopy = onCopy,
                            cache = cache,
                            modifier = Modifier.widthIn(max = OcSpacing.contentMaxWidth).fillMaxWidth().padding(horizontal = OcSpacing.gutter).then(mark),
                            liveGroupKey = liveGroupKey,
                            keptOpen = keptOpen,
                            onUserActions = { actionsFor = it },
                        )
                    }
                }
                OlderHistoryStatus(state, onEvent, Modifier.align(Alignment.TopCenter).padding(top = OcSpacing.sm))
                state.search?.let { search ->
                    ChatSearchTicks(search, state.items, Modifier.align(Alignment.CenterEnd).padding(vertical = OcSpacing.sm))
                    ChatSearchNotice(search, Modifier.align(Alignment.TopCenter).padding(top = OcSpacing.sm))
                }
                // With a match shown it would cover the match at the end of the chat: only while there is more below.
                val belowMatch by remember(listState) { derivedStateOf { listState.canScrollForward } }
                AnimatedVisibility(
                    visible = !stickToBottom && (!searching || belowMatch),
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = OcSpacing.sm),
                ) {
                    val jump = {
                        stickToBottom = false
                        hasNew = false
                        scope.launch {
                            val last = listState.layoutInfo.totalItemsCount - 1
                            if (last >= 0) listState.animateScrollToItem(last, Int.MAX_VALUE)
                            stickToBottom = true
                            hasNew = false
                        }
                        Unit
                    }
                    if (hasNew) {
                        OcChip(
                            text = stringResource(Res.string.chat_new_messages),
                            onClick = jump,
                            selected = true,
                            leadingIcon = Icons.Outlined.ArrowDownward,
                            modifier = Modifier
                                .shadow(2.dp, RoundedCornerShape(OcRadius.md))
                                .testTag("chat_new_messages_button"),
                        )
                    } else {
                        OcRoundIconButton(
                            icon = Icons.Outlined.ArrowDownward,
                            contentDescription = stringResource(Res.string.chat_jump_latest),
                            onClick = jump,
                            container = OcTheme.colors.bgBase,
                            content = OcTheme.colors.iconBase,
                            modifier = Modifier
                                .background(OcTheme.colors.bgBase, RoundedCornerShape(50))
                                .testTag("chat_jump_latest_button"),
                        )
                    }
                }
            }
        }
        val selected = actionsFor?.let { key -> state.items.firstOrNull { it.key == key } as? ChatItem.User }
        if (selected != null) {
            MessageActionsSheet(
                onRevert = {
                    actionsFor = null
                    onEvent(ChatEvent.Revert(selected.key))
                },
                onFork = {
                    actionsFor = null
                    onEvent(ChatEvent.Fork(selected.key))
                },
                onCopy = {
                    actionsFor = null
                    onCopy(selected.text)
                },
                onDismiss = { actionsFor = null },
            )
        }
    }
}

/**
 * Keeps the row being read in place when [before] becomes [after]: rows added above it move it
 * down the list. The list usually follows its first visible row by key on its own, but a page
 * of history arriving while a fling ends at the very top was seen to leave it at index 0, on
 * the oldest row of that page.
 */
private fun LazyListState.keepReading(before: List<ChatItem>, after: List<ChatItem>) {
    val index = firstVisibleItemIndex
    val key = before.getOrNull(index)?.key ?: return
    if (after.getOrNull(index)?.key == key) return
    val moved = after.indexOfFirst { it.key == key }
    if (moved >= 0) requestScrollToItem(moved, firstVisibleItemScrollOffset)
}

/** A positive offset beyond the last row is clamped to the actual bottom, including padding. */
internal suspend fun LazyListState.scrollToLatest() {
    val last = layoutInfo.totalItemsCount - 1
    if (last >= 0) scrollToItem(last, Int.MAX_VALUE)
}

/** The chat text size and the tool output length of the settings, for transcript rows. */
@Composable
internal fun TranscriptLocals(state: ChatState, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * state.chatTextScale),
        LocalOutputLines provides state.outputPreviewLines,
        LocalChatSearch provides state.search,
        content = content,
    )
}

/**
 * One transcript row as the settings in [state] show it. [liveGroupKey] is the group followed
 * live, [keptOpen] tells the groups kept open after it; [onUserActions] opens a prompt's actions.
 */
@Composable
internal fun TranscriptItem(
    item: ChatItem,
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    onCopy: (String) -> Unit,
    cache: MarkdownCache,
    modifier: Modifier = Modifier,
    liveGroupKey: String? = null,
    keptOpen: (String) -> Boolean = { false },
    onUserActions: ((String) -> Unit)? = null,
) {
    val defaultToolsExpanded = state.expandToolsByDefault
    // Folds the search opened to show its matches; the rows keep their own state otherwise.
    val revealed = state.searchOpened
    val isExpanded: (String) -> Boolean = { key -> state.isExpanded(key) || key in revealed }
    // Rows show a part of the chat settings: the live demo's edit mode opens its options.
    val modifier = item.part()?.let { modifier.editable(it, LocalEditMode.current) } ?: modifier
    val onToggle: (String) -> Unit = { key -> onEvent(ChatEvent.Toggle(key)) }
    val onSetGroupExpanded: (String, Boolean) -> Unit = { key, expanded -> onEvent(ChatEvent.SetGroupExpanded(key, expanded)) }
    when (item) {
        is ChatItem.User -> UserBubble(
            item = item,
            modifier = modifier,
            onLongPress = if (item.pending || onUserActions == null) null else { { onUserActions(item.key) } },
            onOpenImage = { index ->
                val ref = ChatImageRef.Prompt(item.key, index)
                onEvent(if (state.imageSelection != null && !item.pending) ChatEvent.ToggleImage(ref) else ChatEvent.OpenImage(item.key, index))
            },
            onImageLongPress = if (item.pending) null else { { onEvent(ChatEvent.SelectImage(ChatImageRef.Prompt(item.key, it))) } },
            selectedImages = state.imageSelection?.takeIf { !item.pending }?.let { selection ->
                selection.mapNotNullTo(HashSet()) { ref -> (ref as? ChatImageRef.Prompt)?.takeIf { it.messageId == item.key }?.index }
            },
            imageGroupActions = if (!item.pending && item.images.size > 1 && state.imageSelection != null) {
                {
                    ImageGroupToggle(
                        item.key,
                        allSelected = item.images.indices.all { ChatImageRef.Prompt(item.key, it) in state.imageSelection.orEmpty() },
                        enabled = !state.exportingImages,
                        onSelect = { onEvent(ChatEvent.SelectMessageImages(item.key, it)) },
                    )
                }
            } else {
                null
            },
            imageSize = state.attachedImageSize,
            directory = state.directory,
            onOpenFile = { onEvent(ChatEvent.OpenFile(it)) },
        )
        is ChatItem.Text -> AssistantText(item, cache, modifier)
        is ChatItem.Reasoning -> ReasoningBlock(
            item = item,
            expanded = isExpanded("r:${item.key}"),
            onToggle = { onToggle("r:${item.key}") },
            modifier = modifier,
            live = state.live,
        )
        is ChatItem.Thoughts -> ThoughtsGroup(
            item = item,
            expanded = isExpanded("t:${item.key}"),
            isExpanded = isExpanded,
            onToggle = onToggle,
            modifier = modifier,
            live = state.live,
        )
        is ChatItem.Tools -> WithToolMedia(item.media, state, onEvent, modifier) { groupModifier ->
            val key = "g:${item.key}"
            ToolsGroup(
                item = item,
                directory = state.directory,
                defaultExpanded = defaultToolsExpanded || keptOpen(item.key),
                manual = state.groupExpansion[key],
                onExpandedChange = { onSetGroupExpanded(key, it) },
                isExpanded = isExpanded,
                onToggle = onToggle,
                onOpenSession = { onEvent(ChatEvent.OpenSession(it)) },
                onOpenFile = { onEvent(ChatEvent.OpenFile(it)) },
                modifier = groupModifier,
                live = state.live,
                fullCommands = state.showFullCommands,
                inLiveGroup = item.key == liveGroupKey,
                details = state.showToolDetails || keptOpen(item.key),
                onCopy = onCopy,
                revealed = revealed,
            )
        }
        is ChatItem.Activity -> WithToolMedia(item.media, state, onEvent, modifier) { groupModifier ->
            ActivityGroup(
                item = item,
                directory = state.directory,
                defaultExpanded = defaultToolsExpanded || keptOpen(item.key),
                manual = state.groupExpansion["a:${item.key}"],
                toolGroupExpansion = state.groupExpansion,
                onSetGroupExpanded = onSetGroupExpanded,
                inLiveGroup = item.key == liveGroupKey,
                details = state.showToolDetails || keptOpen(item.key),
                defaultToolsExpanded = defaultToolsExpanded,
                isExpanded = isExpanded,
                onToggle = onToggle,
                onOpenSession = { onEvent(ChatEvent.OpenSession(it)) },
                onOpenFile = { onEvent(ChatEvent.OpenFile(it)) },
                modifier = groupModifier,
                live = state.live,
                fullCommands = state.showFullCommands,
                onCopy = onCopy,
                revealed = revealed,
            )
        }
        is ChatItem.Error -> ErrorRow(item, modifier)
        is ChatItem.Notice -> NoticeRow(
            item = item,
            cache = cache,
            expanded = isExpanded("n:${item.key}"),
            onToggle = { onToggle("n:${item.key}") },
            modifier = modifier,
        )
        is ChatItem.Shell -> ShellBlock(item, modifier)
        is ChatItem.Footer -> TurnFooter(item, onCopy, modifier.padding(bottom = OcSpacing.md), showCost = state.showCost)
        is ChatItem.Working -> WorkingRow(modifier)
    }
}

/**
 * A tool group with the files its tools returned right under it, folded or not, so a screenshot
 * the agent read shows without opening the group. Without files the group is drawn alone.
 */
@Composable
private fun WithToolMedia(
    media: List<ToolMedia>,
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    modifier: Modifier,
    group: @Composable (Modifier) -> Unit,
) {
    if (media.isEmpty()) {
        group(modifier)
        return
    }
    val uriHandler = LocalUriHandler.current
    Column(modifier) {
        group(Modifier)
        val selection = state.imageSelection
        val groupSelection = if (selection == null) {
            emptyMap()
        } else {
            remember(state.items, media, selection) {
                val stripRefs = media.mapTo(HashSet()) { it.ref }
                selectableImages(state.items).groupBy { it.messageId }.values
                    .filter { it.size > 1 && it.first() in stripRefs }
                    .associate { it.first() to it.all { ref -> ref in selection } }
            }
        }
        ToolMediaStrip(
            media = media,
            size = state.toolMediaSize,
            loaded = state.toolMediaLoaded,
            onLoad = { onEvent(ChatEvent.LoadToolMedia(it.messageId, it.callId)) },
            onImageLongPress = { onEvent(ChatEvent.SelectImage(it.ref)) },
            selection = selection,
            groupSelection = groupSelection,
            groupToggleEnabled = !state.exportingImages,
            onSelectMessageImages = { messageId, all -> onEvent(ChatEvent.SelectMessageImages(messageId, all)) },
            onToggle = { onEvent(ChatEvent.ToggleImage(it.ref)) },
            onOpen = { item, target ->
                when (target) {
                    MediaOpen.Viewer -> onEvent(ChatEvent.OpenToolImage(item.messageId, item.callId, item.index))
                    is MediaOpen.ServerFile -> onEvent(ChatEvent.OpenFile(target.path))
                    // A malformed link or no app to open it: nothing happens, as for links in text.
                    is MediaOpen.Web -> runCatching { uriHandler.openUri(target.url) }
                }
            },
        )
    }
}

/**
 * Loading or failing older history, floating over the top of the transcript. As a row of the
 * list it could become the row the list keeps in place, and the page arriving under it would
 * move what the user reads.
 */
@Composable
private fun OlderHistoryStatus(state: ChatState, onEvent: (ChatEvent) -> Unit, modifier: Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    if (state.loadingOlder) {
        Box(
            modifier.shadow(2.dp, CircleShape).background(c.bgBase, CircleShape).padding(OcSpacing.sm).testTag("chat_loading_older"),
            contentAlignment = Alignment.Center,
        ) {
            OcSpinner(size = 16.dp)
        }
    } else if (state.olderFailed) {
        Column(
            modifier
                .padding(horizontal = OcSpacing.gutter)
                .shadow(2.dp, shape)
                .background(c.bgBase, shape)
                .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm)
                .testTag("chat_older_failed"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            Text(stringResource(Res.string.chat_older_failed), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            OcChip(
                text = stringResource(Res.string.chat_older_retry),
                onClick = { onEvent(ChatEvent.LoadOlder) },
                modifier = Modifier.testTag("chat_older_retry_button"),
            )
        }
    }
}

@Composable
private fun MessageActionsSheet(onRevert: () -> Unit, onFork: () -> Unit, onCopy: () -> Unit, onDismiss: () -> Unit) {
    val c = OcTheme.colors
    OcBottomSheet(onDismiss = onDismiss, testTag = "chat_message_actions") {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = OcSpacing.md)) {
            Text(
                stringResource(Res.string.chat_message_actions),
                style = MaterialTheme.typography.titleSmall,
                color = c.textBase,
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
            )
            OcListRow(
                title = stringResource(Res.string.chat_action_revert),
                subtitle = stringResource(Res.string.chat_action_revert_hint),
                onClick = onRevert,
                leading = { Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = c.iconBase) },
                modifier = Modifier.testTag("chat_action_revert"),
            )
            OcListRow(
                title = stringResource(Res.string.chat_action_fork),
                subtitle = stringResource(Res.string.chat_action_fork_hint),
                onClick = onFork,
                leading = { Icon(Icons.AutoMirrored.Outlined.CallSplit, null, tint = c.iconBase) },
                modifier = Modifier.testTag("chat_action_fork"),
            )
            OcListRow(
                title = stringResource(Res.string.chat_action_copy),
                onClick = onCopy,
                leading = { Icon(Icons.Outlined.ContentCopy, null, tint = c.iconBase) },
                modifier = Modifier.testTag("chat_action_copy"),
            )
        }
    }
}

@Composable
internal fun TranscriptSkeleton() {
    Column(
        modifier = Modifier.fillMaxSize().padding(OcSpacing.gutter).testTag("chat_loading"),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.lg, Alignment.Bottom),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            OcSkeleton(Modifier.widthIn(max = 240.dp).fillMaxWidth(0.7f).height(56.dp), RoundedCornerShape(OcRadius.lg))
        }
        OcSkeleton(Modifier.fillMaxWidth(0.4f).height(12.dp))
        OcSkeleton(Modifier.fillMaxWidth().height(12.dp))
        OcSkeleton(Modifier.fillMaxWidth(0.85f).height(12.dp))
        OcSkeleton(Modifier.fillMaxWidth(0.6f).height(12.dp))
    }
}
