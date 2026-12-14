package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.text.TextHighlight
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.text.rememberSearchHighlightStyles
import io.github.beppe2880.opencodemobile.core.ui.text.searchRanges
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_close
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_list_open
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_loading
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_min_chars
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_newer
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_none
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_older
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_position
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The open "search in chat", for the transcript rows that mark its matches; null when closed. */
internal val LocalChatSearch = compositionLocalOf<ChatSearchState?> { null }

/**
 * The highlight of the open search for the text [target]: every match marked, and the shown match
 * marked as current when it lies in this text. Null when no search is typed.
 */
@Composable
internal fun searchHighlight(target: SearchTarget): TextHighlight? {
    val search = LocalChatSearch.current ?: return null
    val needle = remember(search.query) { searchNeedle(search.query) }
    if (needle.length < MIN_QUERY) return null
    val (match, current) = rememberSearchHighlightStyles()
    val shown = search.shown
    return TextHighlight(needle, if (shown != null && shown.target == target) shown.occurrence else -1, match, current)
}

/** Whether the shown search match is in [target]: its block shows it whole (no preview cut, no ellipsis). */
@Composable
internal fun showsSearchMatch(target: SearchTarget): Boolean = LocalChatSearch.current?.shown?.target == target

/** The laid-out text of a block that may show the current match, so [revealMatch] finds it exactly. */
@Stable
internal class MatchLayout {
    var result: TextLayoutResult? by mutableStateOf(null)
}

/**
 * Scrolls the shown match into view once its folds have opened, with room above and below it:
 * [text] is the text the highlight marks. With the [layout] of a plain text the match is found
 * exactly, and a [horizontal] scroll (unwrapped tool output) moves sideways to it; without one
 * (Markdown) its place is estimated from its position in [text]. Nothing for a block without it.
 */
@Composable
internal fun Modifier.revealMatch(
    highlight: TextHighlight?,
    text: String,
    layout: MatchLayout? = null,
    horizontal: ScrollState? = null,
): Modifier {
    val current = highlight?.current ?: -1
    if (highlight == null || current < 0) return this
    val needle = highlight.needle
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val jump = LocalChatSearch.current?.jump
    val density = LocalDensity.current
    val margin = with(density) { REVEAL_MARGIN.toPx() }
    val side = with(density) { REVEAL_SIDE.toPx() }
    LaunchedEffect(jump, current, needle) {
        // The folds of the match animate open first; the block has its final size after.
        delay(REVEAL_DELAY_MS)
        val range = searchRanges(text, needle).getOrNull(current) ?: return@LaunchedEffect
        val laid = layout?.result?.takeIf { range.last < it.layoutInput.text.length }
        val (top, bottom) = if (laid != null) {
            val box = laid.getBoundingBox(range.first)
            horizontal?.animateScrollTo((box.left - side).toInt().coerceAtLeast(0))
            box.top to box.bottom
        } else {
            val y = size.height * (range.first.toFloat() / text.length.coerceAtLeast(1))
            y to y
        }
        requester.bringIntoView(Rect(0f, top - margin, size.width.toFloat(), bottom + margin))
    }
    return bringIntoViewRequester(requester).onSizeChanged { size = it }
}

/** Space kept above and below the shown match. */
private val REVEAL_MARGIN = 96.dp

/** Space kept left of the shown match when unwrapped text scrolls sideways to it. */
private val REVEAL_SIDE = 32.dp

/** Folds open with a short animation; the match is brought into view after it. */
private const val REVEAL_DELAY_MS = 350L

/**
 * Replaces the top bar while searching: back (leaves the search), the query field (its X only
 * clears it), then "3 / 120" with the older and newer match. Nothing floats over the transcript.
 */
@Composable
internal fun ChatSearchBar(search: ChatSearchState, onEvent: (ChatEvent) -> Unit, applyStatusBarInset: Boolean = true) {
    val c = OcTheme.colors
    val focus = remember { FocusRequester() }
    // Only when the search opens: a theme change that recreates the screen leaves the keyboard closed.
    LaunchedEffect(search.focus) {
        if (search.focus) {
            focus.requestFocus()
            onEvent(ChatEvent.SearchFocused)
        }
    }
    val count = search.matches.size
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.bgBase)
            .then(if (applyStatusBarInset) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = OcSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OcIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(Res.string.chat_search_close),
                onClick = { onEvent(ChatEvent.CloseSearch) },
                modifier = Modifier.testTag("chat_search_close"),
            )
            OcSearchField(
                value = search.query,
                onValueChange = { onEvent(ChatEvent.SearchQuery(it)) },
                placeholder = stringResource(Res.string.chat_search_hint),
                // The keyboard's search key steps to the next older match, like a browser's Enter.
                keyboardActions = KeyboardActions(onSearch = { onEvent(ChatEvent.SearchNext) }),
                clearTestTag = "chat_search_clear",
                modifier = Modifier.weight(1f).focusRequester(focus).testTag("chat_search_field"),
            )
            SearchCount(search, onOpenList = { onEvent(ChatEvent.SearchList(true)) }, Modifier.padding(start = OcSpacing.xs))
            // One match can be stepped to as well: it scrolls back to it.
            OcIconButton(
                icon = Icons.Outlined.KeyboardArrowUp,
                contentDescription = stringResource(Res.string.chat_search_older),
                onClick = { onEvent(ChatEvent.SearchNext) },
                enabled = count > 0,
                modifier = Modifier.testTag("chat_search_older"),
            )
            OcIconButton(
                icon = Icons.Outlined.KeyboardArrowDown,
                contentDescription = stringResource(Res.string.chat_search_newer),
                onClick = { onEvent(ChatEvent.SearchPrevious) },
                enabled = count > 0,
                modifier = Modifier.testTag("chat_search_newer"),
            )
        }
        OcDivider()
    }
}

/**
 * "3 / 120": tabular figures so it does not jitter while stepping, thousands grouped, "+" when the
 * search stopped at its cap, and a spinner while the count can still grow. Empty until a query
 * is long enough; "0" when nothing matches ([ChatSearchNotice] says so in words). Once something
 * matched, a tap opens the list of every match ([ChatSearchListSheet]).
 */
@Composable
private fun SearchCount(search: ChatSearchState, onOpenList: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    if (!search.typed) return
    val count = search.matches.size
    val total = formatInteger(count.toLong()) + if (search.capped) "+" else ""
    val position = formatInteger((search.current + 1).toLong())
    val spoken = when {
        count > 0 -> stringResource(Res.string.chat_search_position, position, total)
        search.searching -> stringResource(Res.string.chat_search_loading)
        else -> stringResource(Res.string.chat_search_none)
    }
    val openLabel = stringResource(Res.string.chat_search_list_open)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(OcRadius.sm))
            .clickable(enabled = count > 0, onClick = onOpenList)
            .heightIn(min = 40.dp)
            .padding(horizontal = OcSpacing.xs)
            .testTag("chat_search_count")
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
                if (count > 0) {
                    role = Role.Button
                    onClick(label = openLabel) {
                        onOpenList()
                        true
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        if (search.searching) OcSpinner(size = 12.dp)
        if (count > 0 || !search.searching) {
            Text(
                if (count > 0) "$position / $total" else "0",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TABULAR),
                color = if (count == 0) c.textMuted else c.textBase,
                maxLines = 1,
            )
        }
        // Says the count opens the list of matches; described by the row's semantics.
        if (count > 0) {
            Icon(
                Icons.AutoMirrored.Outlined.List,
                contentDescription = null,
                tint = c.iconMuted,
                modifier = Modifier.size(16.dp).testTag("chat_search_count_list_icon"),
            )
        }
    }
}

/**
 * Under the search bar, over the transcript: why the count is empty, while the query is one
 * character ("type at least 2") or once nothing matched.
 */
@Composable
internal fun ChatSearchNotice(search: ChatSearchState, modifier: Modifier = Modifier) {
    val text = when {
        search.query.isBlank() -> null
        !search.typed -> stringResource(Res.string.chat_search_min_chars)
        search.matches.isEmpty() && !search.searching -> stringResource(Res.string.chat_search_none)
        else -> null
    } ?: return
    val c = OcTheme.colors
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = c.textMuted,
        modifier = modifier
            .background(c.bgBase, RoundedCornerShape(percent = 50))
            .border(1.dp, c.borderBase, RoundedCornerShape(percent = 50))
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs)
            .testTag("chat_search_notice"),
    )
}

/**
 * Where the matches are along the right edge of the transcript, one tick per row with matches at
 * its place in the list; the shown match's row is drawn in the current-match color.
 */
@Composable
internal fun ChatSearchTicks(search: ChatSearchState, items: List<ChatItem>, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val rows = remember(search.rows, items) {
        items.withIndex().filter { it.value.key in search.rows }.mapTo(HashSet()) { it.index }
    }
    val shownRow = remember(search.shownRow, items) { search.shownRow?.let { row -> items.indexOfFirst { it.key == row } } ?: -1 }
    if (rows.isEmpty() || items.isEmpty()) return
    val match = c.warning.border
    val current = c.warning.fg
    Canvas(modifier.width(TICK_WIDTH).fillMaxHeight().clearAndSetSemantics { }) {
        val tick = 3.dp.toPx()
        fun yOf(row: Int) = ((row + 0.5f) / items.size * size.height).coerceIn(tick / 2, size.height - tick / 2)
        rows.forEach { row ->
            if (row != shownRow) drawLine(match, Offset(0f, yOf(row)), Offset(size.width, yOf(row)), strokeWidth = tick)
        }
        if (shownRow >= 0) drawLine(current, Offset(0f, yOf(shownRow)), Offset(size.width, yOf(shownRow)), strokeWidth = tick)
    }
}

private val TICK_WIDTH = 4.dp

/** Every digit as wide as the others, so the count keeps its width while stepping. */
private const val TABULAR: String = "tnum"
