package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_empty
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_filter_agents
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_filter_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_filter_files
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_filter_sessions
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_filter_skills
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_filters
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_group_recent
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_kind_agent
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_kind_file
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_kind_session
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_kind_skill
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_preview_added
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_preview_agent
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_preview_as_text
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_preview_server_text
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_preview_session
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_preview_skill
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_preview_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_preview_toggle
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_searching
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_session_hint
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private fun MentionKind?.filterLabel(): StringResource = when (this) {
    null -> Res.string.mentions_filter_all
    MentionKind.File -> Res.string.mentions_filter_files
    MentionKind.Agent -> Res.string.mentions_filter_agents
    MentionKind.Skill -> Res.string.mentions_filter_skills
    MentionKind.Session -> Res.string.mentions_filter_sessions
}

private fun MentionKind.icon(): ImageVector = when (this) {
    MentionKind.File -> Icons.Outlined.Description
    MentionKind.Agent -> Icons.Outlined.SmartToy
    MentionKind.Skill -> Icons.Outlined.AutoAwesome
    MentionKind.Session -> Icons.Outlined.ChatBubbleOutline
}

private fun MentionKind.label(): StringResource = when (this) {
    MentionKind.File -> Res.string.mentions_kind_file
    MentionKind.Agent -> Res.string.mentions_kind_agent
    MentionKind.Skill -> Res.string.mentions_kind_skill
    MentionKind.Session -> Res.string.mentions_kind_session
}

private val PromptReference.kind: MentionKind
    get() = when (this) {
        is PromptReference.Agent -> MentionKind.Agent
        is PromptReference.Skill -> MentionKind.Skill
        is PromptReference.Session -> MentionKind.Session
    }

/** A row of the `@` menu: a group title or a suggestion. */
private sealed interface MentionRow {
    val key: String

    data class Header(val title: StringResource) : MentionRow {
        override val key: String get() = "header:${title.key}"
    }

    data class Item(val suggestion: Suggestion) : MentionRow {
        override val key: String get() = suggestion.key
    }
}

/** Group titles before each run of recent choices or of one kind. */
private fun rows(suggestions: List<Suggestion>): List<MentionRow> {
    val rows = ArrayList<MentionRow>(suggestions.size + 5)
    var group: Any? = null
    for (suggestion in suggestions) {
        val kind = suggestion.mentionKind ?: continue
        val next: Any = if (suggestion.recent) "recent" else kind
        if (next != group) {
            rows += MentionRow.Header(if (suggestion.recent) Res.string.mentions_group_recent else kind.filterLabel())
            group = next
        }
        rows += MentionRow.Item(suggestion)
    }
    return rows
}

/** The `@` menu: kind filters, then files, agents, skills and sessions grouped and ranked. */
@Composable
internal fun MentionSuggestions(
    menu: MentionMenu,
    suggestions: List<Suggestion>,
    onFilter: (MentionKind?) -> Unit,
    onPick: (Suggestion) -> Unit,
) {
    val c = OcTheme.colors
    val filtersLabel = stringResource(Res.string.mentions_filters)
    OcCard(modifier = Modifier.fillMaxWidth().testTag("chat_mentions"), shape = RoundedCornerShape(OcRadius.lg)) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs)
                    .semantics { contentDescription = filtersLabel },
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                (listOf(null) + MentionKind.entries).forEach { kind ->
                    OcChip(
                        text = stringResource(kind.filterLabel()),
                        onClick = { onFilter(kind) },
                        selected = menu.filter == kind,
                        // A bounded width: in a scrolling row the chip's text would otherwise get none.
                        modifier = Modifier.widthIn(max = 200.dp).testTag("chat_mention_filter_${kind?.name?.lowercase() ?: "all"}"),
                    )
                }
            }
            val rows = rows(suggestions)
            if (rows.isEmpty()) {
                Text(
                    stringResource(if (menu.searching) Res.string.mentions_searching else Res.string.mentions_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm).testTag("chat_mentions_empty"),
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(rows.size, key = { rows[it].key }) { index ->
                        when (val row = rows[index]) {
                            is MentionRow.Header -> Text(
                                stringResource(row.title),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textMuted,
                                modifier = Modifier
                                    .padding(start = OcSpacing.md, end = OcSpacing.md, top = OcSpacing.sm, bottom = OcSpacing.xxs)
                                    .semantics { heading() },
                            )
                            is MentionRow.Item -> MentionItem(row.suggestion, onPick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MentionItem(suggestion: Suggestion, onPick: (Suggestion) -> Unit) {
    val c = OcTheme.colors
    val kind = suggestion.mentionKind ?: return
    val (label, detail) = when (suggestion) {
        is Suggestion.File -> suggestion.path to null
        is Suggestion.Agent -> "@${suggestion.name}" to suggestion.description
        is Suggestion.Skill -> "@${suggestion.name}" to suggestion.description
        is Suggestion.Session -> suggestion.title to stringResource(Res.string.mentions_session_hint)
        is Suggestion.Slash -> return
    }
    val kindLabel = stringResource(kind.label())
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPick(suggestion) }
            .heightIn(min = 44.dp)
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs)
            .testTag("chat_suggestion_${suggestion.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(kind.icon(), kindLabel, tint = c.iconMuted, modifier = Modifier.size(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = if (kind == MentionKind.Session) MaterialTheme.typography.bodyMedium else OcTheme.mono.codeSmall,
                color = c.textBase,
                maxLines = 1,
                overflow = if (kind == MentionKind.File) TextOverflow.StartEllipsis else TextOverflow.Ellipsis,
            )
            detail?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * The agents, skills and sessions picked with `@` above the message box. Each can be removed;
 * "What is sent" says how each one reaches the server and shows any text added to the prompt.
 */
@Composable
internal fun ReferenceBar(
    references: List<PromptReference>,
    native: Boolean,
    onRemove: (String) -> Unit,
    // Folded while the `@` menu is open, so the menu, the chips and the message box fit above the keyboard.
    showPreview: Boolean = true,
) {
    if (references.isEmpty()) return
    val c = OcTheme.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().testTag("chat_references")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = OcSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            references.forEach { reference ->
                OcChip(
                    text = reference.mention,
                    onClick = { expanded = !expanded },
                    leadingIcon = reference.kind.icon(),
                    secondaryText = stringResource(reference.kind.label()),
                    trailingIcon = Icons.Outlined.Close,
                    onTrailingClick = { onRemove(reference.mention) },
                    trailingContentDescription = stringResource(Res.string.mentions_remove, reference.mention),
                    modifier = Modifier.widthIn(max = 240.dp).testTag("chat_reference_${reference.mention}"),
                )
            }
            OcChip(
                text = stringResource(Res.string.mentions_preview_toggle),
                onClick = { expanded = !expanded },
                selected = expanded,
                leadingIcon = Icons.Outlined.Info,
                modifier = Modifier.widthIn(max = 200.dp).testTag("chat_references_preview"),
            )
        }
        if (expanded && showPreview) {
            OcCard(modifier = Modifier.fillMaxWidth().testTag("chat_references_sent"), shape = RoundedCornerShape(OcRadius.md)) {
                Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    Text(stringResource(Res.string.mentions_preview_title), style = MaterialTheme.typography.labelLarge, color = c.textBase)
                    if (!native) {
                        Text(stringResource(Res.string.mentions_preview_server_text), style = MaterialTheme.typography.bodySmall, color = c.warning.fg)
                    }
                    references.forEach { reference ->
                        val how = when {
                            reference is PromptReference.Session -> Res.string.mentions_preview_session
                            !native -> Res.string.mentions_preview_as_text
                            reference is PromptReference.Agent -> Res.string.mentions_preview_agent
                            else -> Res.string.mentions_preview_skill
                        }
                        Column {
                            Text(reference.mention, style = OcTheme.mono.codeSmall, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(how), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                        }
                    }
                    ReferenceText.block(references, native)?.let { block ->
                        Text(stringResource(Res.string.mentions_preview_added), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                        Text(
                            block,
                            style = OcTheme.mono.codeSmall,
                            color = c.textBase,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(c.layer02, RoundedCornerShape(OcRadius.sm))
                                .padding(OcSpacing.sm),
                        )
                    }
                }
            }
        }
    }
}
