package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcSheetHeader
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.text.formatMediumDate
import io.github.beppe2880.opencodemobile.core.ui.text.formatMonthDay
import io.github.beppe2880.opencodemobile.core.ui.text.formatShortTime
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import io.github.beppe2880.opencodemobile.core.ui.text.rememberSearchHighlightStyles
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_kind_assistant
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_kind_error
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_kind_notice
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_kind_shell
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_kind_you
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_list
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_list_capped
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_list_yesterday
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_search_none
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thought
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Every match of the search in a sheet, newest first like the count: who wrote it (or which tool),
 * a snippet with the match marked, and when. Opens at the shown match; a tap shows that match in
 * the transcript, in older history or in a folded block alike. Rows are built only when drawn.
 */
@Composable
internal fun ChatSearchListSheet(search: ChatSearchState, list: ChatSearchList, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val matches = search.matches
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    // The shown match near the top, with the newer matches above it in reach.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (search.current - 2).coerceAtLeast(0))
    // Near the end of a short list the first row can sit cut at the top: a line marks the edge.
    val scrolled by remember { derivedStateOf { listState.canScrollBackward } }
    OcBottomSheet(onDismiss = { onEvent(ChatEvent.SearchList(false)) }, testTag = "chat_search_list_sheet") {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg).padding(bottom = OcSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            OcSheetHeader(stringResource(Res.string.chat_search_list), Modifier.weight(1f))
            if (search.searching) OcSpinner(size = 12.dp)
            Text(
                formatInteger(matches.size.toLong()) + if (search.capped) "+" else "",
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                modifier = Modifier.testTag("chat_search_list_count"),
            )
        }
        if (search.capped) {
            Text(
                stringResource(Res.string.chat_search_list_capped, formatInteger(matches.size.toLong())),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = OcSpacing.lg).padding(bottom = OcSpacing.xs),
            )
        }
        if (matches.isEmpty()) {
            Text(
                stringResource(Res.string.chat_search_none),
                style = MaterialTheme.typography.bodyMedium,
                color = c.textMuted,
                modifier = Modifier.padding(OcSpacing.lg),
            )
        }
        // Always laid out, so showing it does not move the list.
        OcDivider(Modifier.alpha(if (scrolled) 1f else 0f))
        LazyColumn(
            // A fixed height keeps the sheet still while the count grows.
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.7f).testTag("chat_search_list"),
            state = listState,
            contentPadding = PaddingValues(bottom = OcSpacing.lg + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        ) {
            items(count = matches.size, key = { matchKey(matches[it]) }) { index ->
                val match = matches[index]
                SearchMatchRow(list, match, number = index + 1, current = index == search.current, now = now) {
                    onEvent(ChatEvent.SelectSearchMatch(match))
                }
            }
        }
    }
}

/** A key a lazy list can save: what makes the match the same one. */
private fun matchKey(match: ChatSearchMatch): String =
    "${match.messageId}\u0000${match.target.key}\u0000${match.target.field.ordinal}\u0000${match.occurrence}"

@Composable
private fun SearchMatchRow(list: ChatSearchList, match: ChatSearchMatch, number: Int, current: Boolean, now: Long, onClick: () -> Unit) {
    val c = OcTheme.colors
    val row = remember(list, match) { list.row(match) }
    if (row == null) {
        Spacer(Modifier.fillMaxWidth().height(ROW_HEIGHT))
        return
    }
    val (matchStyle, currentStyle) = rememberSearchHighlightStyles()
    val snippet = remember(row, current, matchStyle, currentStyle) {
        val builder = AnnotatedString.Builder(row.snippet)
        if (!row.highlight.isEmpty()) builder.addStyle(if (current) currentStyle else matchStyle, row.highlight.first, row.highlight.last + 1)
        builder.toAnnotatedString()
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (current) c.layer02 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)
            .testTag("chat_search_list_row"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            // Its number, as the count shows it ("8 / 12").
            Text(
                formatInteger(number.toLong()),
                style = MaterialTheme.typography.labelMedium,
                color = if (current) c.textBase else c.textMuted,
                maxLines = 1,
                modifier = Modifier.testTag("chat_search_list_number"),
            )
            Text(
                kindLabel(row),
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(matchTime(row.time, now), style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1)
        }
        Text(snippet, style = MaterialTheme.typography.bodySmall, color = c.textBase, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun kindLabel(row: SearchListRow): String = when (row.kind) {
    SearchRowKind.User -> stringResource(Res.string.chat_search_kind_you)
    SearchRowKind.Assistant -> stringResource(Res.string.chat_search_kind_assistant)
    SearchRowKind.Thought -> stringResource(Res.string.chat_thought)
    SearchRowKind.Tool -> row.tool.orEmpty()
    SearchRowKind.Error -> stringResource(Res.string.chat_search_kind_error)
    SearchRowKind.Notice -> stringResource(Res.string.chat_search_kind_notice)
    SearchRowKind.Shell -> stringResource(Res.string.chat_search_kind_shell)
}

/**
 * When a match was written: "5 min ago" within the hour, the time today ("11:29"), then the day
 * with the time ("Yesterday 11:29", "Sep 30 11:29"), so the rows of one long session can be told apart.
 */
@Composable
internal fun matchTime(time: Long, now: Long): String {
    if (now - time < HOUR_MILLIS) return relativeTime(time, now)
    val zone = TimeZone.currentSystemDefault()
    val clock = formatShortTime(time)
    val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date
    val day = Instant.fromEpochMilliseconds(time).toLocalDateTime(zone).date
    return when {
        day == today -> clock
        day == today.minus(1, DateTimeUnit.DAY) -> stringResource(Res.string.chat_search_list_yesterday, clock)
        day.year == today.year -> formatMonthDay(day) + " " + clock
        else -> formatMediumDate(day) + " " + clock
    }
}

private const val HOUR_MILLIS = 60 * 60 * 1000L

/** Height kept for a row whose match is gone until the count catches up. */
private val ROW_HEIGHT = 56.dp
