package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.markdown.LinkIcons
import io.github.beppe2880.opencodemobile.core.ui.markdown.MarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.markdown.OcMarkdown
import io.github.beppe2880.opencodemobile.core.ui.selection.OcSelectionContainer
import io.github.beppe2880.opencodemobile.core.ui.text.TextHighlight
import io.github.beppe2880.opencodemobile.core.ui.text.formatCost
import io.github.beppe2880.opencodemobile.core.ui.text.formatDuration
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokenTotal
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokensPerSecond
import io.github.beppe2880.opencodemobile.core.ui.text.highlighted
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachments
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_compacted
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_compacting
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_copy_response
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_interrupted
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_message_actions
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_actions
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_sending
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_shell_exit
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thinking
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thought
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thought_for
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thought_times
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thoughts_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_working
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Lines of tool and shell output shown before "Show more" (setting). */
internal val LocalOutputLines = staticCompositionLocalOf { 12 }

/** Lines of a diff before "Show more" (setting). */
internal val LocalDiffLines = staticCompositionLocalOf { 60 }

/** Prompts not delivered yet are dimmed: their text and images. */
private const val PENDING_ALPHA = 0.75f

@Composable
internal fun UserBubble(
    item: ChatItem.User,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
    /** A prompt waiting in the inbox: a tap or a long press opens what can still be done with it. */
    onQueuedActions: (() -> Unit)? = null,
    onOpenImage: (Int) -> Unit = {},
    onImageLongPress: ((Int) -> Unit)? = null,
    /** Indices of the selected images while selecting images; null otherwise (taps then open the viewer). */
    selectedImages: Set<Int>? = null,
    imageGroupActions: (@Composable () -> Unit)? = null,
    directory: String = "",
    onOpenFile: (String) -> Unit = {},
    imageSize: AttachedImageSize = AttachedImageSize.Medium,
) {
    val c = OcTheme.colors
    // The bubble and what is under it keep clear of the start edge; images use the transcript width.
    val inset = Modifier.padding(start = 48.dp)
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
    ) {
        if (item.images.isNotEmpty()) {
            imageGroupActions?.invoke()
            // Sized like the images read by tools, from the same width; several scroll sideways.
            BoxWithConstraints(Modifier.alpha(if (item.pending) PENDING_ALPHA else 1f).padding(bottom = OcSpacing.xs)) {
                val available = maxWidth
                val gap = if (imageSize == AttachedImageSize.Thumbnails) OcSpacing.xs else OcSpacing.sm
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    item.images.forEachIndexed { index, image ->
                        ImageThumbnail(
                            dataUri = image.dataUri,
                            // While selecting, onOpenImage toggles the image instead.
                            onClick = { onOpenImage(index) },
                            size = imageSize,
                            count = item.images.size,
                            available = available,
                            onLongClick = onImageLongPress?.let { { it(index) } },
                            selected = selectedImages?.let { index in it },
                            name = image.name,
                            modifier = Modifier.testTag("chat_user_image_${item.key}_$index"),
                        )
                    }
                }
            }
        }
        // Quoted parts of the transcript are dimmed, so the question stands out.
        val highlight = searchHighlight(SearchTarget(item.key, SearchField.UserText))
        // A review sent with the prompt shows as a card under the text typed with it.
        val review = remember(item.text) { parseReviewMessage(item.text) }
        val text = review?.text ?: item.text
        val quoted = remember(text, c.textMuted, highlight) { highlighted(styledQuotes(text, SpanStyle(color = c.textMuted)), highlight) }
        val bubble = inset
            .revealMatch(highlight, item.text)
            .alpha(if (item.pending) PENDING_ALPHA else 1f)
            .clip(RoundedCornerShape(OcRadius.lg))
            .background(c.userBubbleBg)
        if (review != null && text.isBlank()) {
            Unit // The card below takes the long press.
        } else if (text.isBlank() && item.images.isNotEmpty()) {
            // An image-only prompt still needs a way to reach the message actions.
            if (onQueuedActions != null) {
                OcIconButton(
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(Res.string.chat_queued_actions),
                    onClick = onQueuedActions,
                    modifier = Modifier.testTag("chat_user_queued_actions_${item.key}"),
                )
            } else if (onLongPress != null) {
                OcIconButton(
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(Res.string.chat_message_actions),
                    onClick = onLongPress,
                    modifier = Modifier.testTag("chat_user_message_actions_${item.key}"),
                )
            }
        } else if (onQueuedActions != null) {
            val label = stringResource(Res.string.chat_queued_actions)
            Text(
                text = quoted,
                style = MaterialTheme.typography.bodyMedium,
                color = c.userBubbleText,
                modifier = bubble
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = label,
                        onLongClickLabel = label,
                        onLongClick = onQueuedActions,
                        onClick = onQueuedActions,
                    )
                    .padding(horizontal = OcSpacing.md, vertical = 10.dp)
                    .testTag("chat_user_queued_${item.key}"),
            )
        } else if (onLongPress != null) {
            // Long press opens the message actions (copy, undo), replacing text selection.
            Text(
                text = quoted,
                style = MaterialTheme.typography.bodyMedium,
                color = c.userBubbleText,
                modifier = bubble
                    .combinedClickable(
                        onClickLabel = null,
                        onLongClickLabel = stringResource(Res.string.chat_message_actions),
                        onLongClick = onLongPress,
                        onClick = {},
                    )
                    .padding(horizontal = OcSpacing.md, vertical = 10.dp)
                    .testTag("chat_user_message_${item.key}"),
            )
        } else {
            OcSelectionContainer {
                Text(
                    text = quoted,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.userBubbleText,
                    modifier = bubble.padding(horizontal = OcSpacing.md, vertical = 10.dp),
                )
            }
        }
        if (review != null) {
            ReviewMessageCard(
                review,
                modifier = inset
                    .padding(top = if (text.isBlank()) 0.dp else OcSpacing.xs)
                    .alpha(if (item.pending) PENDING_ALPHA else 1f)
                    .then(
                        if (onLongPress != null) {
                            Modifier.combinedClickable(
                                onClickLabel = null,
                                onLongClickLabel = stringResource(Res.string.chat_message_actions),
                                onLongClick = onLongPress,
                                onClick = {},
                            )
                        } else {
                            Modifier
                        },
                    )
                    .testTag("chat_user_review_${item.key}"),
            )
        }
        if (item.files.isNotEmpty()) {
            FlowRow(
                modifier = inset.padding(top = OcSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                item.files.forEachIndexed { index, path ->
                    OcChip(
                        text = path.removePrefix("${directory.trimEnd('/')}/"),
                        onClick = { onOpenFile(path) },
                        leadingIcon = Icons.Outlined.Description,
                        mono = true,
                        modifier = Modifier.testTag("chat_user_file_${item.key}_$index"),
                    )
                }
            }
        }
        // Images show as thumbnails above and mentioned files as chips; only uploads are counted.
        val files = item.attachments - item.images.size - item.files.size
        if (item.pending || files > 0) {
            Row(
                modifier = inset.padding(top = OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                if (item.pending) PendingLabel(item)
                if (files > 0) {
                    Text(
                        pluralStringResource(Res.plurals.chat_attachments, files, files),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textFaint,
                    )
                }
            }
        }
    }
}

/**
 * The state of a prompt not delivered yet: "Sending…" with a spinner (still when the system asks
 * for less motion) until the server has it, then "Queued" until the session takes it. Announced
 * politely when it appears or changes.
 */
@Composable
private fun PendingLabel(item: ChatItem.User) {
    val c = OcTheme.colors
    val reducedMotion = rememberReducedMotion()
    Row(
        modifier = Modifier
            .testTag("chat_user_pending_${item.key}")
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        if (item.sending && !reducedMotion) {
            OcSpinner(Modifier.clearAndSetSemantics { }, size = 12.dp, color = c.textFaint)
        } else {
            Icon(Icons.Outlined.Schedule, null, tint = c.textFaint, modifier = Modifier.size(12.dp))
        }
        Text(
            stringResource(if (item.sending) Res.string.chat_sending else Res.string.chat_queued),
            style = MaterialTheme.typography.labelSmall,
            color = c.textFaint,
        )
    }
}

@Composable
internal fun AssistantText(
    item: ChatItem.Text,
    cache: MarkdownCache,
    modifier: Modifier = Modifier,
    /** Copies a long-pressed link. */
    onCopy: ((String) -> Unit)? = null,
    siteIcons: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (item.text.isNotEmpty()) {
            OcSelectionContainer {
                val highlight = searchHighlight(SearchTarget(item.key, SearchField.Text))
                OcMarkdown(
                    id = item.key,
                    content = item.text,
                    cache = cache,
                    highlight = highlight,
                    modifier = Modifier.revealMatch(highlight, item.text),
                    onLinkLongPress = onCopy,
                    linkIcons = if (!siteIcons) LinkIcons.Off else if (item.streaming) LinkIcons.Reserved else LinkIcons.Shown,
                )
            }
        }
        if (item.streaming) {
            OcPulsingDot(OcTheme.colors.textMuted, Modifier.padding(top = OcSpacing.xs), size = 6.dp)
        }
    }
}

@Composable
internal fun ReasoningBlock(
    item: ChatItem.Reasoning,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    live: LiveFollow? = null,
) {
    val c = OcTheme.colors
    val label = when {
        item.streaming -> stringResource(Res.string.chat_thinking)
        item.durationMs != null && item.durationMs >= 1_000 -> stringResource(Res.string.chat_thought_for, formatDuration(item.durationMs))
        else -> stringResource(Res.string.chat_thought)
    }
    // Thinking in progress stays open so it can be followed live.
    val open = expanded || (live?.thinking == true && item.streaming)
    Column(modifier = modifier.fillMaxWidth()) {
        DisclosureRow(
            expanded = open,
            onToggle = onToggle,
            testTag = "chat_reasoning_${item.key}",
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            if (item.streaming) OcSpinner(size = 10.dp)
        }
        // Summarized thinking only arrives at the end: no empty box while it streams.
        AnimatedVisibility(visible = open && item.text.isNotBlank(), enter = OcTheme.motion.expand(), exit = OcTheme.motion.collapse()) {
            ThoughtText(item.text, searchHighlight(SearchTarget(item.key, SearchField.Reasoning)))
        }
    }
}

/**
 * "Thinking… · 6 thoughts · 2m 4s" while running, "Thought 6 times · 2m 4s" once done;
 * expands into the individual thoughts. Folded, it follows only the latest thought live.
 */
@Composable
internal fun ThoughtsGroup(
    item: ChatItem.Thoughts,
    expanded: Boolean,
    isExpanded: (String) -> Boolean,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    live: LiveFollow? = null,
) {
    val c = OcTheme.colors
    val count = item.thoughts.size
    val label = buildList {
        if (item.streaming) {
            add(stringResource(Res.string.chat_thinking))
            add(pluralStringResource(Res.plurals.chat_thoughts_count, count, count))
        } else {
            add(pluralStringResource(Res.plurals.chat_thought_times, count, count))
        }
        if (item.durationMs >= 1_000) add(formatDuration(item.durationMs))
    }.joinToString(" · ")
    val latest = item.thoughts.last()
    val followLatest = !expanded && live?.thinking == true && latest.streaming && latest.text.isNotBlank()
    Column(modifier = modifier.fillMaxWidth()) {
        DisclosureRow(
            expanded = expanded,
            onToggle = { onToggle("t:${item.key}") },
            testTag = "chat_thoughts_${item.key}",
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (item.streaming) OcSpinner(size = 10.dp)
        }
        AnimatedVisibility(visible = followLatest, enter = OcTheme.motion.expand(), exit = OcTheme.motion.collapse()) {
            ThoughtText(latest.text, searchHighlight(SearchTarget(latest.key, SearchField.Reasoning)))
        }
        AnimatedVisibility(visible = expanded, enter = OcTheme.motion.expand(), exit = OcTheme.motion.collapse()) {
            Column(
                modifier = Modifier.padding(start = OcSpacing.md, top = OcSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                item.thoughts.forEach { thought ->
                    ReasoningBlock(
                        item = thought,
                        expanded = isExpanded("r:${thought.key}"),
                        onToggle = { onToggle("r:${thought.key}") },
                        live = live,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThoughtText(text: String, highlight: TextHighlight? = null) {
    val c = OcTheme.colors
    val layout = remember { MatchLayout() }
    Text(
        text = remember(text, highlight) { highlighted(text, highlight) },
        style = MaterialTheme.typography.bodySmall,
        color = c.textMuted,
        onTextLayout = { layout.result = it },
        modifier = Modifier
            .revealMatch(highlight, text, layout)
            .padding(start = OcSpacing.xs, top = OcSpacing.xs)
            .background(c.layer01, RoundedCornerShape(OcRadius.md))
            .padding(OcSpacing.md),
    )
}

/** A collapsible summary row with a chevron that turns when [expanded]. */
@Composable
internal fun DisclosureRow(
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable RowScope.() -> Unit,
) {
    val c = OcTheme.colors
    val rotation by animateFloatAsState(if (expanded) 0f else -90f, label = "chevron")
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(OcRadius.sm))
            .clickable(role = Role.Button, onClickLabel = null, onClick = onToggle)
            .heightIn(min = 36.dp)
            .padding(end = OcSpacing.sm)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        content()
        Icon(
            Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = c.iconMuted,
            modifier = Modifier.size(16.dp).rotate(rotation),
        )
    }
}

/** An inline divider notice; a completed compaction expands to show its summary. */
@Composable
internal fun NoticeRow(
    item: ChatItem.Notice,
    cache: MarkdownCache,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    /** Copies a long-pressed link of the summary. */
    onCopy: ((String) -> Unit)? = null,
) {
    val c = OcTheme.colors
    val color = if (item.kind == NoticeKind.Error) c.danger.fg else c.textFaint
    val summary = item.text.takeIf { item.kind == NoticeKind.Compaction && it.isNotBlank() }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = OcSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Box(Modifier.weight(1f).heightIn(min = 1.dp, max = 1.dp).background(c.borderMuted))
            val icon = if (item.kind == NoticeKind.Error) Icons.Outlined.ErrorOutline else Icons.Outlined.Info
            val label: @Composable () -> Unit = {
                Icon(icon, null, tint = color, modifier = Modifier.size(12.dp))
                Text(
                    when (item.kind) {
                        // The completed notice carries the whole summary: too long for a divider label.
                        NoticeKind.Compacting -> stringResource(Res.string.chat_compacting)
                        NoticeKind.Compaction -> stringResource(Res.string.chat_compacted)
                        else -> item.text
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 280.dp),
                )
            }
            if (summary != null) {
                DisclosureRow(expanded = expanded, onToggle = onToggle, testTag = "chat_compaction_${item.key}") { label() }
            } else {
                label()
            }
            Box(Modifier.weight(1f).heightIn(min = 1.dp, max = 1.dp).background(c.borderMuted))
        }
        if (summary != null) {
            AnimatedVisibility(visible = expanded, enter = OcTheme.motion.expand(), exit = OcTheme.motion.collapse()) {
                Box(
                    Modifier
                        .padding(top = OcSpacing.xs)
                        .fillMaxWidth()
                        .background(c.layer01, RoundedCornerShape(OcRadius.md))
                        .padding(OcSpacing.md)
                        .testTag("chat_compaction_summary_${item.key}"),
                ) {
                    OcSelectionContainer {
                        val highlight = searchHighlight(SearchTarget(item.key, SearchField.Notice))
                        OcMarkdown(
                            id = "${item.key}/summary",
                            content = summary,
                            cache = cache,
                            highlight = highlight,
                            modifier = Modifier.revealMatch(highlight, summary),
                            onLinkLongPress = onCopy,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ErrorRow(item: ChatItem.Error, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.danger.bg, RoundedCornerShape(OcRadius.md))
            .border(1.dp, c.danger.border, RoundedCornerShape(OcRadius.md))
            .padding(OcSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(Icons.Outlined.ErrorOutline, null, tint = c.danger.fg, modifier = Modifier.size(16.dp))
        val highlight = searchHighlight(SearchTarget(item.key, SearchField.Error))
        OcSelectionContainer {
            Text(
                remember(item.text, highlight) { highlighted(item.text, highlight) },
                style = MaterialTheme.typography.bodySmall,
                color = c.danger.fg,
                modifier = Modifier.revealMatch(highlight, item.text),
            )
        }
    }
}

@Composable
internal fun ShellBlock(item: ChatItem.Shell, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.layer01, RoundedCornerShape(OcRadius.md))
            .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.md))
            .padding(OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            val commandHighlight = searchHighlight(SearchTarget(item.key, SearchField.ShellCommand))
            Text(
                remember(item.command, commandHighlight) { AnnotatedString("$ ") + highlighted(item.command, commandHighlight) },
                style = OcTheme.code.code,
                color = c.textBase,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (item.status == "running") OcSpinner(Modifier.testTag("chat_shell_running"))
        }
        if (item.output.isNotBlank()) {
            val target = SearchTarget(item.key, SearchField.ShellOutput)
            val lines = item.output.trimEnd().lines()
            // Cut to its last lines, unless the shown search match is in it: then it is shown whole.
            val previewLines = if (showsSearchMatch(target)) Int.MAX_VALUE else LocalOutputLines.current
            // Cut, the output no longer numbers its matches like the search does.
            val outputHighlight = searchHighlight(target)?.let { if (lines.size > previewLines) it.copy(current = -1) else it }
            val shown = lines.takeLast(previewLines).joinToString("\n")
            val layout = remember { MatchLayout() }
            Text(
                remember(shown, outputHighlight) { highlighted(shown, outputHighlight) },
                onTextLayout = { layout.result = it },
                modifier = Modifier.revealMatch(outputHighlight, shown, layout),
                style = OcTheme.code.codeSmall,
                color = c.textMuted,
            )
        }
        item.exit?.let { Text(stringResource(Res.string.chat_shell_exit, it), style = OcTheme.mono.codeSmall, color = c.textFaint) }
    }
}

/** "Build · Claude Haiku 5.5 · Anthropic · 3s · 48 tok/s · $0.002" with a copy action. */
@Composable
internal fun TurnFooter(
    item: ChatItem.Footer,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    showCost: Boolean = true,
) {
    val c = OcTheme.colors
    val parts = buildList {
        add(item.agent.replaceFirstChar { it.uppercase() })
        add(item.model)
        add(item.provider)
        item.durationMs?.let { add(formatDuration(it)) }
        if (item.totalTokens > 0) add(formatTokenTotal(item.totalTokens))
        item.tokensPerSecond?.let { add(formatTokensPerSecond(it)) }
        if (showCost) formatCost(item.cost).takeIf { it.isNotEmpty() }?.let { add(it) }
    }
    val interrupted = stringResource(Res.string.chat_interrupted)
    val label = buildAnnotatedString {
        append(parts.joinToString(" · "))
        if (item.interrupted) {
            append(" · ")
            withStyle(SpanStyle(color = c.warning.fg)) { append(interrupted) }
        }
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.copyText.isNotEmpty()) {
            OcIconButton(
                icon = Icons.Outlined.ContentCopy,
                contentDescription = stringResource(Res.string.chat_copy_response),
                onClick = { onCopy(item.copyText) },
                tint = c.iconMuted,
                iconSize = 14.dp,
                modifier = Modifier.offset(x = (-14).dp).testTag("chat_copy_${item.key}"),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.textFaint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(x = if (item.copyText.isNotEmpty()) (-14).dp else 0.dp),
        )
    }
}

@Composable
internal fun WorkingRow(modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = OcSpacing.xs).testTag("chat_working"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        OcPulsingDot(c.agents.build, size = 8.dp)
        Text(stringResource(Res.string.chat_working), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
    }
}
