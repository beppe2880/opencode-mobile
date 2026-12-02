package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndHatch
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.text.formatDuration
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_no_output
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_open_file
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_open_subagent
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_show_less
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_show_more
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thinking
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thought
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_thought_for
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_tool_completed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_tool_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_tool_running
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_used_tools
import org.jetbrains.compose.resources.stringResource

/** "Used 2 Read, Shell" summary row; expands into per-tool rows. */
@Composable
internal fun ToolsGroup(
    item: ChatItem.Tools,
    directory: String,
    expanded: Boolean,
    isExpanded: (String) -> Boolean,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSession: (String) -> Unit = {},
    onOpenFile: (String) -> Unit = {},
    live: LiveFollow? = null,
    fullCommands: Boolean = false,
    /** The agent is still working on this group: the tools [live] covers stay open. */
    inLiveGroup: Boolean = false,
    /** Rows open on their output when the group opens; tapping one folds it. */
    details: Boolean = false,
    /** Copies a GitHub link of a row (long press on its "Open" action). */
    onCopy: (String) -> Unit = {},
) {
    val c = OcTheme.colors
    // Work in progress stays open so it can be followed live; it folds back once done.
    val open = expanded || (live != null && (inLiveGroup || item.running) && item.tools.any(live::covers))
    Column(modifier = modifier.fillMaxWidth()) {
        GroupSummary(
            summary = toolsSummary(item.tools, thinking = null),
            running = item.running,
            failed = item.failed > 0,
            expanded = open,
            onToggle = { onToggle("g:${item.key}") },
            testTag = "chat_tools_${item.key}",
            tools = item.tools,
            onCopy = onCopy,
        )
        AnimatedVisibility(visible = open) {
            Column(
                modifier = Modifier
                    .padding(top = OcSpacing.xs)
                    .fillMaxWidth()
                    .border(1.dp, ReEndTheme.colors.border, RoundedCornerShape(OcRadius.lg))
                    .padding(vertical = OcSpacing.xs),
            ) {
                item.tools.forEachIndexed { index, tool ->
                    if (index > 0) {
                        // field-bloom: the log rows read as records, hairline-separated.
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OcSpacing.md)
                                .height(1.dp)
                                .background(ReEndTheme.colors.border),
                        )
                    }
                    // Call ids repeat across steps; the group key plus position is unique.
                    val id = "${item.key}#$index"
                    ToolRow(
                        tool = tool,
                        directory = directory,
                        expanded = isExpanded("o:$id") != details,
                        full = isExpanded("f:$id"),
                        onToggle = { onToggle("o:$id") },
                        onToggleFull = { onToggle("f:$id") },
                        onOpenSession = onOpenSession,
                        onOpenFile = onOpenFile,
                        live = live,
                        inLiveGroup = inLiveGroup,
                        fullCommand = fullCommands,
                        onCopy = onCopy,
                    )
                }
            }
        }
    }
}

/** "Thought for 9s · Used 6 Shell, Edit" summary; expands into the thinking and tool rows in order. */
@Composable
internal fun ActivityGroup(
    item: ChatItem.Activity,
    directory: String,
    expanded: Boolean,
    defaultToolsExpanded: Boolean,
    isExpanded: (String) -> Boolean,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSession: (String) -> Unit = {},
    onOpenFile: (String) -> Unit = {},
    live: LiveFollow? = null,
    fullCommands: Boolean = false,
    /** The agent is still working on this group: its newest tools stay open between calls. */
    inLiveGroup: Boolean = false,
    /** Inner tool groups open with every tool's output when this group opens. */
    details: Boolean = false,
    /** Copies a GitHub link of a row (long press on its "Open" action). */
    onCopy: (String) -> Unit = {},
) {
    val thinking = when {
        item.thoughts.isEmpty() -> null
        item.thoughts.any { it.streaming } -> stringResource(Res.string.chat_thinking)
        item.thinkingMs >= 1_000 -> stringResource(Res.string.chat_thought_for, formatDuration(item.thinkingMs))
        else -> stringResource(Res.string.chat_thought)
    }
    val followed = live != null &&
        (item.tools.any(live::covers) || (live.thinking && item.thoughts.any { it.streaming }))
    val open = expanded || (followed && (inLiveGroup || item.running))
    Column(modifier = modifier.fillMaxWidth()) {
        GroupSummary(
            summary = toolsSummary(item.tools, thinking),
            running = item.running,
            failed = item.failed > 0,
            expanded = open,
            onToggle = { onToggle("a:${item.key}") },
            testTag = "chat_activity_${item.key}",
            tools = item.tools,
            onCopy = onCopy,
        )
        AnimatedVisibility(visible = open) {
            Column(
                modifier = Modifier.padding(start = OcSpacing.md, top = OcSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                val latestTools = item.entries.lastOrNull { it is ChatItem.Tools }
                item.entries.forEach { entry ->
                    when (entry) {
                        is ChatItem.Reasoning -> ReasoningBlock(
                            item = entry,
                            expanded = isExpanded("r:${entry.key}"),
                            onToggle = { onToggle("r:${entry.key}") },
                            live = live,
                        )
                        is ChatItem.Thoughts -> ThoughtsGroup(
                            item = entry,
                            expanded = isExpanded("t:${entry.key}"),
                            isExpanded = isExpanded,
                            onToggle = onToggle,
                            live = live,
                        )
                        is ChatItem.Tools -> ToolsGroup(
                            item = entry,
                            directory = directory,
                            expanded = isExpanded("g:${entry.key}") != (defaultToolsExpanded || details),
                            isExpanded = isExpanded,
                            onToggle = onToggle,
                            onOpenSession = onOpenSession,
                            onOpenFile = onOpenFile,
                            live = live,
                            fullCommands = fullCommands,
                            inLiveGroup = inLiveGroup && entry === latestTools,
                            details = details,
                            onCopy = onCopy,
                        )
                        else -> Unit
                    }
                }
            }
        }
    }
}

/** "[thinking · ]Used N Title, Title" with the counts and titles emphasized. */
@Composable
private fun toolsSummary(tools: List<Part.Tool>, thinking: String?): AnnotatedString {
    val c = OcTheme.colors
    val used = stringResource(Res.string.chat_used_tools)
    return buildAnnotatedString {
        thinking?.let { append(it) }
        if (tools.isNotEmpty()) {
            if (thinking != null) append(" · ")
            append("$used ")
            withStyle(SpanStyle(color = c.textBase, fontWeight = FontWeight.Medium)) {
                append("${tools.size} ")
                append(tools.map { ToolInfo.title(it.name) }.distinct().joinToString(", "))
            }
        }
    }
}

@Composable
private fun GroupSummary(
    summary: AnnotatedString,
    running: Boolean,
    failed: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    tools: List<Part.Tool>,
    onCopy: (String) -> Unit,
) {
    val c = OcTheme.colors
    // Folded, the group offers the GitHub link its rows would show; open, each row has its own.
    val github = remember(tools) { GitHubLinks.forTools(tools) }?.takeUnless { expanded }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            DisclosureRow(expanded = expanded, onToggle = onToggle, testTag = testTag) {
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                when {
                    running -> OcSpinner(size = 10.dp)
                    // field-bloom: the failed mark is the amber accent token, readable on light paper.
                    failed -> ToolDiamond(ReEndTheme.colors.textAccent, description = stringResource(Res.string.chat_tool_failed), size = 10.dp)
                }
            }
        }
        if (github != null) GitHubLinkActions(github.links, partId = github.partId, onCopy = onCopy)
    }
}

@Composable
private fun ToolRow(
    tool: Part.Tool,
    directory: String,
    expanded: Boolean,
    full: Boolean,
    onToggle: () -> Unit,
    onToggleFull: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    live: LiveFollow?,
    inLiveGroup: Boolean,
    fullCommand: Boolean,
    onCopy: (String) -> Unit,
) {
    val c = OcTheme.colors
    val child = SessionInsights.childSession(tool)
    val file = ToolInfo.filePath(tool)
    val github = remember(tool.name, tool.status == ToolStatus.Streaming, tool.input, tool.output, tool.error) { GitHubLinks.forTool(tool) }
    val argument = ToolInfo.primaryArgument(tool.input)?.let { arg ->
        if (directory.isNotEmpty() && arg.startsWith("$directory/")) arg.removePrefix("$directory/") else arg
    }
    val running = tool.status == ToolStatus.Running || tool.status == ToolStatus.Streaming
    // One-shot done pass: when a row leaves "working" a signal band sweeps left→right once
    // (600ms mech) and stops; under reduced motion it snaps to the final, band-free state.
    val reduceMotion = ReEndTheme.reduceMotion
    val signal = ReEndTheme.colors.trace
    val sweep = remember { Animatable(0f) }
    var wasWorking by remember { mutableStateOf(false) }
    LaunchedEffect(tool.status) {
        val was = wasWorking
        wasWorking = running
        if (!was || running || reduceMotion) return@LaunchedEffect
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(DONE_PASS_MS, easing = ReEndEasing.mech))
        sweep.snapTo(1f)
    }
    // Followed kinds open while they run and, in the group the agent is still working on, once done.
    val open = expanded || (live?.covers(tool) == true && (running || inLiveGroup))
    val statusLabel = when (tool.status) {
        ToolStatus.Streaming, ToolStatus.Running -> stringResource(Res.string.chat_tool_running)
        ToolStatus.Completed -> stringResource(Res.string.chat_tool_completed)
        ToolStatus.Error -> stringResource(Res.string.chat_tool_failed)
    }
    // With full commands on, the argument gets its own full-width lines under the title.
    val wrapArgument = fullCommand && !argument.isNullOrEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .drawWithContent {
                drawContent()
                val value = sweep.value
                if (value <= 0f || value >= 1f) return@drawWithContent
                // A soft signal band crossing the row from the left and leaving on the right.
                val band = size.width * DONE_PASS_BAND
                val x = (size.width + band) * value - band
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.3f to signal,
                        0.7f to signal,
                        1f to Color.Transparent,
                        startX = x,
                        endX = x + band,
                    ),
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = statusLabel }
                .testTag("chat_tool_${tool.callId}"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                Icon(ToolInfo.icon(tool.name), contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
                Text(ToolInfo.title(tool.name), style = OcTheme.mono.label, color = c.textBase)
                if (wrapArgument) {
                    Spacer(Modifier.weight(1f))
                } else {
                    Text(
                        text = argument.orEmpty(),
                        style = OcTheme.mono.codeSmall,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (tool.diffs.isNotEmpty()) {
                    DiffStats(tool.diffs.sumOf { it.additions }, tool.diffs.sumOf { it.deletions })
                }
                if (file != null) {
                    OcIconButton(
                        icon = Icons.Outlined.FileOpen,
                        contentDescription = stringResource(Res.string.chat_open_file),
                        onClick = { onOpenFile(file) },
                        modifier = Modifier.size(36.dp).testTag("chat_open_file_${tool.callId}"),
                    )
                }
                if (child != null) {
                    OcIconButton(
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = stringResource(Res.string.chat_open_subagent),
                        onClick = { onOpenSession(child) },
                        modifier = Modifier.size(36.dp).testTag("chat_open_subagent_${tool.callId}"),
                    )
                }
                if (github.isNotEmpty()) GitHubLinkActions(github, partId = tool.callId, onCopy = onCopy)
                // field-bloom "trabajando": the status area hatches while the tool runs.
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .let { if (running) it.reEndHatch(ReEndTheme.colors.foreground) else it },
                    contentAlignment = Alignment.Center,
                ) {
                    ToolStatusIcon(tool.status)
                }
            }
            if (wrapArgument) {
                Text(
                    text = argument.orEmpty(),
                    style = OcTheme.mono.codeSmall,
                    color = c.textMuted,
                    modifier = Modifier.padding(start = OcSpacing.md, end = OcSpacing.md, bottom = OcSpacing.sm),
                )
            }
        }
        // A running tool has nothing to show until its output starts arriving.
        AnimatedVisibility(visible = open && !(running && tool.output.isNullOrEmpty())) {
            if (tool.diffs.isNotEmpty() && tool.error == null) {
                // Patches change several files and have no button of their own: each diff gets one.
                ToolDiffs(tool, directory, full, onToggleFull, onOpenFile.takeIf { file == null })
            } else {
                ToolOutput(tool, full, onToggleFull, live = running)
            }
        }
    }
}

@Composable
private fun ToolDiffs(tool: Part.Tool, directory: String, full: Boolean, onToggleFull: () -> Unit, onOpenFile: ((String) -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = OcSpacing.md, end = OcSpacing.md, bottom = OcSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        tool.diffs.forEach { diff ->
            FileDiffView(diff, directory, full, onToggleFull, onOpenFile = onOpenFile?.takeIf { diff.status != "deleted" }?.let { open -> { open(diff.path) } })
        }
    }
}

/** Duration of the one-shot done pass across a completed tool row. */
private const val DONE_PASS_MS = 600

/** Width of the done-pass band, relative to the row. */
private const val DONE_PASS_BAND = 0.22f

/**
 * field-bloom: tool rows are log records. The status is a diamond — ink for running/waiting
 * work, the amber accent token for a failed call; completed rows keep a quiet ink diamond.
 * Never red: `primary` itself never draws a line or mark in the light theme.
 */
@Composable
private fun ToolDiamond(color: Color, size: Dp = 8.dp, description: String? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .rotate(45f)
            .background(color)
            .let { m -> if (description != null) m.semantics { contentDescription = description } else m },
    )
}

@Composable
private fun ToolStatusIcon(status: ToolStatus) {
    val re = ReEndTheme.colors
    when (status) {
        ToolStatus.Streaming, ToolStatus.Running -> ToolDiamond(re.foreground)
        ToolStatus.Completed -> ToolDiamond(re.textSecondary)
        ToolStatus.Error -> ToolDiamond(re.textAccent)
    }
}

@Composable
private fun ToolOutput(tool: Part.Tool, full: Boolean, onToggleFull: () -> Unit, live: Boolean = false) {
    val re = ReEndTheme.colors
    // field-bloom: an opaque island on the paper; an error is attention (ink border), not red.
    val error = tool.error != null
    val raw = (tool.error ?: tool.output).orEmpty().trimEnd()
    val lines = raw.lines()
    val previewLines = LocalOutputLines.current
    val truncated = !full && lines.size > previewLines
    // While the tool runs, the newest lines are the interesting ones.
    val shown = when {
        !truncated -> raw
        live -> lines.takeLast(previewLines).joinToString("\n")
        else -> lines.take(previewLines).joinToString("\n")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = OcSpacing.md, end = OcSpacing.md, bottom = OcSpacing.sm)
            // field-bloom: nested inside the group's island, the output tints surface2 instead of white.
            .background(re.surface2)
            .border(1.dp, if (error) re.foreground else re.border),
    ) {
        SelectionContainer {
            Text(
                text = shown.ifEmpty { stringResource(Res.string.chat_no_output) },
                style = OcTheme.mono.codeSmall,
                color = if (error) re.textPrimary else re.textMuted,
                softWrap = false,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(OcSpacing.sm),
            )
        }
        if (lines.size > previewLines) {
            Text(
                text = stringResource(if (full) Res.string.chat_show_less else Res.string.chat_show_more),
                style = MaterialTheme.typography.labelMedium,
                color = re.trace,
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onToggleFull)
                    .heightIn(min = 40.dp)
                    .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.sm)
                    .testTag("chat_tool_more_${tool.callId}"),
            )
        }
    }
}
