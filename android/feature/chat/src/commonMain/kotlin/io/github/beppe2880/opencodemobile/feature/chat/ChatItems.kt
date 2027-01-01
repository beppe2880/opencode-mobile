package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ReplySource
import io.github.beppe2880.opencodemobile.core.domain.ReplySources
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus

/**
 * A running shell command or subagent in the step still in progress: the work the server
 * can move to the background. Mirrors the TUI hint "Press ctrl+b to move running work to
 * the background", shown [HINT_DELAY_MS] after the tool started.
 */
data class BackgroundableWork(val key: String, val startedAt: Long?) {
    companion object {
        const val HINT_DELAY_MS = 3_000L
        private val NAMES = setOf("shell", "bash", "subagent", "task")

        fun find(messages: List<Message>): BackgroundableWork? {
            val step = messages.lastOrNull { it is Message.Assistant && it.isStreaming } as? Message.Assistant
                ?: return null
            val tool = step.parts.filterIsInstance<Part.Tool>()
                .firstOrNull { it.status == ToolStatus.Running && it.name in NAMES } ?: return null
            return BackgroundableWork("${step.id}:${tool.callId}", tool.startedAt)
        }
    }
}

/** Flattened, render-ready transcript rows with stable keys. */
@Immutable
sealed interface ChatItem {
    val key: String

    data class User(
        override val key: String,
        val text: String,
        val pending: Boolean,
        val attachments: Int,
        val images: List<ImageAttachment> = emptyList(),
        val files: List<String> = emptyList(),
        /** Sent from here and not acknowledged by the server yet (still uploading); also [pending]. */
        val sending: Boolean = false,
    ) : ChatItem
    data class Text(override val key: String, val text: String, val streaming: Boolean) : ChatItem
    data class Reasoning(override val key: String, val text: String, val streaming: Boolean, val durationMs: Long?) : ChatItem

    /**
     * Two or more [Reasoning] rows with nothing in between, shown as one row. The key is the
     * first thought's, so the row keeps its place (and expansion) while the run grows.
     */
    data class Thoughts(override val key: String, val thoughts: List<Reasoning>) : ChatItem {
        val streaming: Boolean get() = thoughts.any { it.streaming }
        val durationMs: Long get() = thoughts.sumOf { it.durationMs ?: 0L }
    }

    /**
     * [media]: the files the tools returned, in order, shown under the group even when folded.
     * [owners]: the id of the message of each tool, in the same order (a group spans steps).
     */
    data class Tools(
        override val key: String,
        val tools: List<Part.Tool>,
        val media: List<ToolMedia> = emptyList(),
        val owners: List<String> = emptyList(),
    ) : ChatItem {
        /** The id of the message the tool at [position] belongs to; empty when unknown. */
        fun owner(position: Int): String = owners.getOrElse(position) { "" }
        val running: Boolean get() = tools.any { it.status == ToolStatus.Running || it.status == ToolStatus.Streaming }
        val failed: Int get() = tools.count { it.status == ToolStatus.Error }
    }
    data class Error(override val key: String, val text: String) : ChatItem
    data class Notice(override val key: String, val kind: NoticeKind, val text: String) : ChatItem
    data class Shell(override val key: String, val command: String, val output: String, val status: String, val exit: String?) : ChatItem
    data class Footer(
        override val key: String,
        val agent: String,
        val model: String,
        val provider: String,
        val durationMs: Long?,
        /** Output + reasoning tokens per second of streaming, null until every step has streamed. */
        val tokensPerSecond: Double?,
        val cost: Double,
        val copyText: String,
        val interrupted: Boolean,
        /**
         * Tokens the turn added: input, output, reasoning and cache writes over every step.
         * Cache reads are left out: each step re-reads the whole context, so counting them
         * would add the context size once per step (millions in a long turn). This is the
         * TUI's per-step "new" count (`total - cache.read`).
         */
        val totalTokens: Long = 0,
        /** The public web pages linked by what the turn wrote after its last answered prompt, listed above the footer. */
        val sources: List<ReplySource> = emptyList(),
    ) : ChatItem
    data class Working(override val key: String = "working") : ChatItem

    /**
     * Thinking and tool rows that follow each other with nothing else in between, shown as
     * one summary row. [entries] are [Reasoning], [Thoughts] and [Tools] in transcript order.
     * The key is the first entry's, so the row keeps its place (and expansion) while the group grows.
     */
    data class Activity(override val key: String, val entries: List<ChatItem>) : ChatItem {
        val tools: List<Part.Tool> get() = entries.filterIsInstance<Tools>().flatMap { it.tools }
        val media: List<ToolMedia> get() = entries.filterIsInstance<Tools>().flatMap { it.media }
        val thoughts: List<Reasoning>
            get() = entries.flatMap {
                when (it) {
                    is Reasoning -> listOf(it)
                    is Thoughts -> it.thoughts
                    else -> emptyList()
                }
            }
        val thinkingMs: Long get() = thoughts.sumOf { it.durationMs ?: 0L }
        val running: Boolean
            get() = entries.any { (it is Tools && it.running) || (it is Reasoning && it.streaming) || (it is Thoughts && it.streaming) }
        val failed: Int get() = tools.count { it.status == ToolStatus.Error }
    }
}

/** Display name of a model and of its provider. */
data class ModelLabel(val name: String, val provider: String)

/**
 * Builds [ChatItem]s from a transcript. Consecutive tool calls inside one turn are
 * grouped (also across steps) until text, reasoning or an error interrupts them.
 *
 * Turns follow the OpenCode TUI: a turn is one server execution, from the first user or
 * synthetic message after the previous [Message.Idle] up to the next one, so prompts steered
 * or queued while the agent runs share the turn and its footer. Sessions without any idle
 * marker (older servers) start a new turn at every prompt.
 */
object ChatItemsBuilder {

    fun build(
        messages: List<Message>,
        running: Boolean,
        showReasoning: Boolean,
        modelLabel: (ModelRef) -> ModelLabel,
        groupActivity: Boolean = false,
        groupThoughts: Boolean = false,
    ): List<ChatItem> {
        val rows = buildRows(messages, running, showReasoning, modelLabel)
        val items = if (groupThoughts) groupThoughts(rows) else rows
        return if (groupActivity) groupActivity(items) else items
    }

    /** Merges each run of two or more consecutive [ChatItem.Reasoning] rows into [ChatItem.Thoughts]. */
    internal fun groupThoughts(items: List<ChatItem>): List<ChatItem> {
        val out = ArrayList<ChatItem>(items.size)
        var run = ArrayList<ChatItem.Reasoning>()
        fun flush() {
            when (run.size) {
                0 -> Unit
                1 -> out += run.single()
                else -> out += ChatItem.Thoughts(run.first().key, run)
            }
            run = ArrayList()
        }
        for (item in items) {
            if (item is ChatItem.Reasoning) run += item else {
                flush()
                out += item
            }
        }
        flush()
        return out
    }

    /** Merges each run of two or more consecutive [ChatItem.Reasoning] / [ChatItem.Thoughts] / [ChatItem.Tools] rows. */
    internal fun groupActivity(items: List<ChatItem>): List<ChatItem> {
        val out = ArrayList<ChatItem>(items.size)
        var run = ArrayList<ChatItem>()
        fun flush() {
            when (run.size) {
                0 -> Unit
                1 -> out += run.single()
                else -> out += ChatItem.Activity(run.first().key, run)
            }
            run = ArrayList()
        }
        for (item in items) {
            if (item is ChatItem.Reasoning || item is ChatItem.Thoughts || item is ChatItem.Tools) run += item else {
                flush()
                out += item
            }
        }
        flush()
        return out
    }

    /** Sessions without any idle marker (older servers) start a new turn at every prompt. */
    internal fun legacyTurns(messages: List<Message>): Boolean {
        for (i in messages.indices) if (messages[i] is Message.Idle) return false
        return true
    }

    /** A row a grouping can merge with the rows after it, or that a later thought can extend. */
    internal fun ChatItem.groupsWithNext(): Boolean = this is ChatItem.Reasoning || this is ChatItem.Tools

    /**
     * The rows of [messages] from the message at [from] on. With [from] above zero the caller
     * ([ChatItemsMemo]) already has the rows of the messages before it, which end at a turn
     * boundary with the row [before]. [legacyTurns] is always that of the whole transcript:
     * the messages from [from] on alone can look like a session without idle markers.
     *
     * [boundaries] collects the turn boundaries passed on the way: places where the rows so
     * far are final, whatever follows.
     */
    internal fun buildRows(
        messages: List<Message>,
        running: Boolean,
        showReasoning: Boolean,
        modelLabel: (ModelRef) -> ModelLabel,
        from: Int = 0,
        before: ChatItem? = null,
        legacyTurns: Boolean = legacyTurns(messages),
        boundaries: TurnBoundaries? = null,
    ): List<ChatItem> {
        val out = ArrayList<ChatItem>((messages.size - from) * 2)
        var tools = ArrayList<Part.Tool>()
        var media = ArrayList<ToolMedia>()
        var owners = ArrayList<String>()
        // Call ids are only unique per message (some providers restart at call_0 every step).
        var toolsKey = ""
        var turn = ArrayList<Message.Assistant>()
        var turnStart: Long? = null
        // The first step of [turn] after its last prompt: the sources are those of that answer.
        var answerFrom = 0
        var prompted = false
        // Position right after the turn's last assistant item; the footer goes there even when
        // notices or prompts follow before the turn closes.
        var turnEnd = 0

        /**
         * The turn before the message at [index] is closed and no tool group is open. Rows that
         * could still merge with later ones (a grouping, a split thought) make no boundary.
         */
        fun boundary(index: Int) {
            if (boundaries == null || index == 0) return
            val last = out.lastOrNull() ?: before
            if (last == null || !last.groupsWithNext()) boundaries.add(index, out.size)
        }

        fun addTurnItem(item: ChatItem) {
            out += item
            turnEnd = out.size
        }

        fun flushTools() {
            if (tools.isNotEmpty()) {
                addTurnItem(ChatItem.Tools(toolsKey, tools, media, owners))
                tools = ArrayList()
                media = ArrayList()
                owners = ArrayList()
            }
        }

        fun closeTurn(isLast: Boolean, idle: Message.Idle? = null) {
            flushTools()
            val last = turn.lastOrNull()
            if (last != null && !(isLast && running) && !last.isStreaming) {
                val end = last.completedAt
                val start = turnStart ?: turn.first().createdAt
                val label = modelLabel(last.model)
                val text = textOf(turn)
                out.add(
                    turnEnd,
                    ChatItem.Footer(
                        key = "footer-${last.id}",
                        agent = last.agent,
                        model = label.name,
                        provider = label.provider,
                        durationMs = end?.let { (it - start).coerceAtLeast(0) },
                        tokensPerSecond = tokensPerSecond(turn),
                        cost = turn.sumOf { it.cost },
                        copyText = text,
                        interrupted = last.error != null || idle?.outcome == SessionOutcome.Interrupted,
                        totalTokens = turn.sumOf { it.tokens.total - it.tokens.cacheRead },
                        sources = ReplySources.of(if (answerFrom == 0) text else textOf(turn.drop(answerFrom))),
                    ),
                )
            }
            turn = ArrayList()
            turnStart = null
            answerFrom = 0
            prompted = false
        }

        /** Handles a prompt; [render] adds its row. A prompt opening a new turn also anchors [turnEnd]. */
        fun startTurn(index: Int, at: Long, render: () -> Unit = {}) {
            if (legacyTurns) {
                closeTurn(isLast = false)
                boundary(index)
            } else {
                flushTools()
            }
            val opensTurn = legacyTurns || turnStart == null
            if (opensTurn) turnStart = at
            render()
            if (opensTurn) turnEnd = out.size
        }

        for (index in from..messages.lastIndex) {
            val message = messages[index]
            when (message) {
                is Message.User -> startTurn(index, message.createdAt) {
                    prompted = !message.pending
                    out += ChatItem.User(
                        message.id,
                        message.text,
                        message.pending,
                        message.attachments,
                        message.images,
                        message.files,
                        sending = message.pending && message.id.startsWith(LOCAL_PREFIX),
                    )
                }
                is Message.Synthetic -> startTurn(index, message.createdAt)
                is Message.Idle -> {
                    closeTurn(isLast = false, idle = message)
                    message.error?.let { out += ChatItem.Notice(message.id, NoticeKind.Error, it) }
                    turnEnd = out.size
                    boundary(index + 1)
                }
                is Message.Assistant -> {
                    if (prompted) answerFrom = turn.size
                    prompted = false
                    turn += message
                    var previous: Part? = null
                    message.parts.forEach { part ->
                        when (part) {
                            is Part.Tool -> {
                                if (tools.isEmpty()) toolsKey = "tools-${message.id}/${part.callId}"
                                tools += part
                                owners += message.id
                                part.files.forEachIndexed { i, file -> media += ToolMedia(message.id, part.callId, i, file) }
                            }
                            is Part.Text -> if (part.text.isNotBlank() || part.streaming) {
                                flushTools()
                                addTurnItem(ChatItem.Text("${message.id}/${part.key}", part.text, part.streaming))
                            }
                            is Part.Reasoning -> if (showReasoning && (part.text.isNotBlank() || part.streaming)) {
                                flushTools()
                                val duration = if (part.startedAt != null && part.completedAt != null) part.completedAt!! - part.startedAt!! else null
                                val before = out.lastOrNull() as? ChatItem.Reasoning
                                if (previous is Part.Reasoning && before != null && !before.streaming && isContinuation(part, duration)) {
                                    val text = part.text.trim()
                                    out[out.lastIndex] = before.copy(
                                        // Each part may repeat the summary title of the one before.
                                        text = if (text.isEmpty() || before.text.endsWith(text)) before.text else "${before.text}\n\n$text",
                                        durationMs = (before.durationMs ?: 0L) + duration!!,
                                    )
                                } else {
                                    addTurnItem(ChatItem.Reasoning("${message.id}/${part.key}", part.text.trim(), part.streaming, duration))
                                }
                            }
                        }
                        previous = part
                    }
                    message.error?.let {
                        flushTools()
                        addTurnItem(ChatItem.Error("${message.id}/error", it))
                    }
                }
                is Message.Notice -> {
                    flushTools()
                    out += ChatItem.Notice(message.id, message.kind, message.text)
                }
                is Message.Shell -> {
                    flushTools()
                    out += ChatItem.Shell(message.id, message.command, message.output, message.status, message.exit)
                }
            }
            if (index == messages.lastIndex) closeTurn(isLast = true)
        }
        if (running) {
            val last = out.lastOrNull() ?: before
            val activelyStreaming = (last is ChatItem.Text && last.streaming) || (last is ChatItem.Reasoning && last.streaming) ||
                (last is ChatItem.Tools && last.running)
            if (!activelyStreaming) out += ChatItem.Working()
        }
        return out
    }

    private fun textOf(steps: List<Message.Assistant>): String =
        steps.flatMap { it.parts }.filterIsInstance<Part.Text>().joinToString("\n\n") { it.text.trim() }.trim()

    /**
     * Some providers (OpenAI reasoning summaries) split one thought into several parts: the
     * first spans the whole thinking time, the others arrive within milliseconds of its end.
     * Shown alone they would read "Thought" with no duration, so they extend the thought before.
     */
    private fun isContinuation(part: Part.Reasoning, duration: Long?): Boolean =
        !part.streaming && duration != null && duration < CONTINUATION_MS

    private const val CONTINUATION_MS = 1_000L

    /**
     * Same metric as the OpenCode TUI: output + reasoning tokens over the summed streaming time
     * (`streamed - created`) of the turn's provider steps, so tool execution after streaming and
     * gaps between steps are excluded. Unknown until every step has finished streaming.
     */
    internal fun tokensPerSecond(turn: List<Message.Assistant>): Double? {
        if (turn.isEmpty()) return null
        var tokens = 0L
        var millis = 0L
        for (step in turn) {
            val streamed = step.streamedAt ?: return null
            tokens += step.tokens.output + step.tokens.reasoning
            millis += (streamed - step.createdAt).coerceAtLeast(0)
        }
        if (tokens <= 0 || millis <= 0) return null
        return tokens * 1_000.0 / millis
    }
}
