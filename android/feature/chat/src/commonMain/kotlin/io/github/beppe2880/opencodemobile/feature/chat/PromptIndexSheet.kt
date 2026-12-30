package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcSheetHeader
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index_empty
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index_here
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index_loading
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index_partial
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index_row
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index_title
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * Every prompt of the chat in a sheet, oldest first, numbered, with its start and when it was
 * sent; the prompt the transcript shows is marked. A tap moves the transcript to that prompt,
 * loading the older history up to it. Opens at the marked prompt, or at the newest.
 */
@Composable
internal fun PromptIndexSheet(index: PromptIndexState, currentId: String?, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val entries = index.entries
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val start = remember { entries.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: entries.lastIndex }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (start - 2).coerceAtLeast(0))
    val scrolled by remember { derivedStateOf { listState.canScrollBackward } }
    OcBottomSheet(onDismiss = { onEvent(ChatEvent.PromptIndex(false)) }, testTag = "chat_prompt_index_sheet") {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg).padding(bottom = OcSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            OcSheetHeader(stringResource(Res.string.chat_nav_index_title), Modifier.weight(1f))
            if (index.loading) OcSpinner(size = 12.dp)
            Text(
                formatInteger(entries.size.toLong()),
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                modifier = Modifier.testTag("chat_prompt_index_count"),
            )
        }
        val note = when {
            index.partial -> Res.string.chat_nav_index_partial
            index.loading && entries.isNotEmpty() -> Res.string.chat_nav_index_loading
            else -> null
        }
        if (note != null) {
            Text(
                stringResource(note),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = OcSpacing.lg).padding(bottom = OcSpacing.xs).testTag("chat_prompt_index_note"),
            )
        }
        if (entries.isEmpty() && !index.loading) {
            Text(
                stringResource(Res.string.chat_nav_index_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = c.textMuted,
                modifier = Modifier.padding(OcSpacing.lg),
            )
        }
        OcDivider(Modifier.alpha(if (scrolled) 1f else 0f))
        LazyColumn(
            // A fixed height keeps the sheet still while older prompts are added.
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.7f).testTag("chat_prompt_index"),
            state = listState,
            contentPadding = PaddingValues(bottom = OcSpacing.lg + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        ) {
            itemsIndexed(entries, key = { _, entry -> entry.id }) { position, entry ->
                PromptIndexRow(entry, number = position + 1, current = entry.id == currentId, now = now) {
                    onEvent(ChatEvent.JumpToPrompt(entry.id))
                }
            }
        }
    }
}

@Composable
private fun PromptIndexRow(entry: PromptEntry, number: Int, current: Boolean, now: Long, onClick: () -> Unit) {
    val c = OcTheme.colors
    val label = promptLabel(entry.text, entry.attachments)
    val numberText = formatInteger(number.toLong())
    val description = stringResource(Res.string.chat_nav_index_row, numberText, label)
    val time = matchTime(entry.createdAt, now)
    val here = stringResource(Res.string.chat_nav_index_here)
    Row(
        Modifier
            .testTag("chat_prompt_index_row")
            .fillMaxWidth()
            .background(if (current) c.layer02 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(description, time, here.takeIf { current }).joinToString(", ")
                role = Role.Button
                selected = current
            },
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        // Numbered like the turns of the chat: the number is how a prompt is found again.
        Box(
            Modifier
                .background(if (current) c.bgAccent else c.layer03, RoundedCornerShape(50))
                .sizeIn(minWidth = 26.dp, minHeight = 26.dp)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                numberText,
                style = MaterialTheme.typography.labelSmall,
                color = if (current) c.onAccent else c.textMuted,
                maxLines = 1,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (current) FontWeight.Medium else null,
                color = c.textBase,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(time, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1)
                if (current) Text(here, style = MaterialTheme.typography.labelSmall, color = c.textAccent, maxLines = 1)
            }
        }
    }
}
