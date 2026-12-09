package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.text.TextHighlight
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.text.rememberSearchHighlightStyles
import io.github.beppe2880.opencodemobile.core.ui.text.searchFold
import io.github.beppe2880.opencodemobile.core.ui.text.searchRanges
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_close
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_loading
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_newer
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_none
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_older
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_position
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The open "search in chat", for the transcript rows that mark its matches; null when closed. */
internal val LocalChatSearch = compositionLocalOf<ChatSearchState?> { null }

/**
 * The highlight of the open search for one text of a row: every match marked, and the shown match
 * marked as current when [isShown] says it lies in this text. Null when no search is typed.
 */
@Composable
internal fun searchHighlight(isShown: (ChatSearchMatch) -> Boolean): TextHighlight? {
    val search = LocalChatSearch.current ?: return null
    val needle = remember(search.query) { searchFold(search.query.trim()) }
    if (needle.length < 2) return null
    val (match, current) = rememberSearchHighlightStyles()
    val shown = search.shown
    return TextHighlight(needle, if (shown != null && isShown(shown)) shown.occurrence else -1, match, current)
}

/** The highlight of a text that is a whole [field] of the row [rowKey] (a prompt, an answer, an error). */
@Composable
internal fun searchHighlight(rowKey: String, field: SearchField): TextHighlight? =
    searchHighlight { it.rowKey == rowKey && it.field == field }

/** The highlight of a thought: [thoughtKey] is in the reveal keys of its matches. */
@Composable
internal fun thoughtHighlight(thoughtKey: String): TextHighlight? =
    searchHighlight { it.field == SearchField.Reasoning && "r:$thoughtKey" in it.reveal }

/**
 * Scrolls the shown match into view once its folds have opened, with room above the composer and
 * the pill: [text] is the text the highlight marks, the match's place in this block is estimated
 * from its position in [text]. Nothing for a block without the shown match.
 */
@Composable
internal fun Modifier.revealMatch(highlight: TextHighlight?, text: String): Modifier {
    val current = highlight?.current ?: -1
    if (current < 0) return this
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val search = LocalChatSearch.current
    val margin = with(LocalDensity.current) { REVEAL_MARGIN.toPx() }
    LaunchedEffect(search?.current, search?.query, current) {
        // The folds of the match animate open first; the block has its final height after.
        delay(REVEAL_DELAY_MS)
        val range = searchRanges(text, highlight!!.needle).getOrNull(current) ?: return@LaunchedEffect
        val y = size.height * (range.first.toFloat() / text.length.coerceAtLeast(1))
        requester.bringIntoView(Rect(0f, y - margin, size.width.toFloat(), y + margin))
    }
    return bringIntoViewRequester(requester).onSizeChanged { size = it }
}

/** Space kept above and below the shown match: clears the pill and the composer. */
private val REVEAL_MARGIN = 120.dp

/** Folds open with a short animation; the match is brought into view after it. */
private const val REVEAL_DELAY_MS = 350L

/** Replaces the top bar while searching: the query field, focused on open, and Close. */
@Composable
internal fun ChatSearchBar(search: ChatSearchState, onEvent: (ChatEvent) -> Unit, applyStatusBarInset: Boolean = true) {
    val c = OcTheme.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.bgBase)
            .then(if (applyStatusBarInset) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(start = OcSpacing.xs, end = OcSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            OcIconButton(
                icon = Icons.Outlined.Close,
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
        }
        OcDivider()
    }
}

/**
 * Floating over the transcript's bottom end: older and newer match around "3 / 120". The count
 * uses tabular figures so it does not jitter while stepping, groups thousands, ends in "+" when the
 * search stopped at its cap, and a spinner follows it while older history is still searched.
 */
@Composable
internal fun ChatSearchPill(search: ChatSearchState, onEvent: (ChatEvent) -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val count = search.matches.size
    val total = formatInteger(count.toLong()) + if (search.capped) "+" else ""
    val position = formatInteger((search.current + 1).toLong())
    val typed = searchFold(search.query.trim()).length >= 2
    val label = when {
        !typed -> null
        count == 0 && !search.loadingOlder -> stringResource(Res.string.chat_search_none)
        count == 0 -> "0"
        else -> "$position / $total"
    }
    val spoken = when {
        count > 0 -> stringResource(Res.string.chat_search_position, position, total)
        search.loadingOlder -> stringResource(Res.string.chat_search_loading)
        else -> label.orEmpty()
    }
    Row(
        modifier = modifier
            .background(c.bgBase, RoundedCornerShape(percent = 50))
            .border(1.dp, c.borderBase, RoundedCornerShape(percent = 50))
            .padding(horizontal = OcSpacing.xxs)
            .testTag("chat_search_pill"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OcIconButton(
            icon = Icons.Outlined.KeyboardArrowUp,
            contentDescription = stringResource(Res.string.chat_search_older),
            onClick = { onEvent(ChatEvent.SearchNext) },
            enabled = count > 1,
            modifier = Modifier.testTag("chat_search_older"),
        )
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TABULAR),
                color = if (count == 0 && !search.loadingOlder) c.textMuted else c.textBase,
                maxLines = 1,
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .clearAndSetSemantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite }
                    .testTag("chat_search_count"),
            )
        }
        if (search.loadingOlder) OcSpinner(size = 12.dp, modifier = Modifier.padding(start = OcSpacing.xs))
        OcIconButton(
            icon = Icons.Outlined.KeyboardArrowDown,
            contentDescription = stringResource(Res.string.chat_search_newer),
            onClick = { onEvent(ChatEvent.SearchPrevious) },
            enabled = count > 1,
            modifier = Modifier.testTag("chat_search_newer"),
        )
    }
}

/**
 * Where the matches are along the right edge of the transcript, one tick per row with matches at
 * its place in the list; the shown match's row is drawn in the current-match color.
 */
@Composable
internal fun ChatSearchTicks(search: ChatSearchState, items: List<ChatItem>, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val rows = remember(search.matches, items) {
        val index = HashMap<String, Int>(items.size).apply { items.forEachIndexed { i, item -> put(item.key, i) } }
        search.matches.mapNotNullTo(HashSet()) { index[it.rowKey] }
    }
    val shownRow = remember(search.shown, items) { search.shown?.let { shown -> items.indexOfFirst { it.key == shown.rowKey } } ?: -1 }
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
