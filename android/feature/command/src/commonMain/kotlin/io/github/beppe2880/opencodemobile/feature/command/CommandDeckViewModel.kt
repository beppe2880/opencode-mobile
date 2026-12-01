package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.UsageStats
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

class CommandDeckViewModel(
    private val sessions: SessionRepository,
    private val servers: ServerRepository,
    private val events: EventRepository,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val zone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) : BaseViewModel<CommandDeckState, CommandDeckEvent, CommandDeckEffect>(CommandDeckState()) {

    private var loadJob: Job? = null
    private var feedSequence = 0L

    init {
        val profile = servers.activeServer.value
        updateState {
            it.copy(
                serverName = profile?.name ?: "OPENCODE",
                connection = profile?.baseUrl ?: "NO UPLINK",
            )
        }
        load()
        viewModelScope.launch {
            events.events.collect(::onServerEvent)
        }
    }

    override fun onEvent(event: CommandDeckEvent) {
        when (event) {
            CommandDeckEvent.Refresh -> load()
            CommandDeckEvent.Back -> sendEffect(CommandDeckEffect.NavigateBack)
            CommandDeckEvent.OpenHarness -> sendEffect(CommandDeckEffect.NavigateHarness)
            CommandDeckEvent.OpenUsage -> sendEffect(CommandDeckEffect.NavigateUsage)
            CommandDeckEvent.OpenApprovals -> sendEffect(CommandDeckEffect.NavigateApprovals)
            CommandDeckEvent.OpenWorkspace -> sendEffect(CommandDeckEffect.NavigateWorkspace)
            CommandDeckEvent.OpenOps -> sendEffect(CommandDeckEffect.NavigateOps)
            CommandDeckEvent.OpenStudio -> sendEffect(CommandDeckEffect.NavigateStudio)
            CommandDeckEvent.OpenDiagnostics -> sendEffect(CommandDeckEffect.NavigateDiagnostics)
            CommandDeckEvent.OpenSessions -> sendEffect(CommandDeckEffect.NavigateSessions)
            is CommandDeckEvent.OpenSession -> sendEffect(CommandDeckEffect.NavigateSession(event.sessionId))
            is CommandDeckEvent.DismissFeed -> updateState { state ->
                state.copy(feed = state.feed.filterNot { it.id == event.id })
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        updateState { it.copy(refreshing = !it.loading, error = null) }
        loadJob = viewModelScope.launch {
            val now = clock()
            val zoneId = zone()
            val from = Instant.fromEpochMilliseconds(now)
                .toLocalDateTime(zoneId).date
                .minus(6, DateTimeUnit.DAY)
                .atStartOfDayIn(zoneId)
                .toEpochMilliseconds()

            val sessionsResult = sessions.list(limit = 40)
            val activeResult = sessions.active()
            val usageResult = sessions.usage(from, now, zoneId.id)

            val loadedSessions: List<Session> = sessionsResult.getOrElse { emptyList() }
            val active: Set<String> = activeResult.getOrElse { emptySet() }
            val usage: UsageStats? = usageResult.getOrNull()
            val error = sessionsResult.exceptionOrNull() ?: activeResult.exceptionOrNull()

            updateState {
                it.copy(
                    loading = false,
                    refreshing = false,
                    error = error?.toUiText(),
                    sessions = loadedSessions,
                    runningIds = active,
                    usage = usage,
                    loadedAt = now,
                )
            }
            addFeed(
                when {
                    error != null -> "Telemetry degraded: ${error.message ?: "uplink error"}"
                    else -> "Telemetry sync complete: ${loadedSessions.size} operations, ${active.size} active"
                },
                if (error != null) CommandFeedTone.Warning else CommandFeedTone.Data,
            )
        }
    }

    private fun onServerEvent(event: ServerEvent) {
        when (event) {
            ServerEvent.Connected -> {
                addFeed("Uplink restored", CommandFeedTone.Data)
                load()
            }
            is ServerEvent.ExecutionStarted -> {
                updateState { it.copy(runningIds = it.runningIds + event.sessionId) }
                addFeed("Operation started: ${shortId(event.sessionId)}", CommandFeedTone.Classified)
            }
            is ServerEvent.ExecutionEnded -> {
                updateState { it.copy(runningIds = it.runningIds - event.sessionId) }
                val outcome = event.outcome.name.lowercase()
                addFeed("Operation $outcome: ${shortId(event.sessionId)}", if (outcome == "succeeded") CommandFeedTone.Data else CommandFeedTone.Warning)
            }
            is ServerEvent.SessionChanged -> {
                if (!event.deleted) addFeed("Operation updated: ${shortId(event.sessionId)}", CommandFeedTone.System)
            }
            is ServerEvent.PermissionChanged -> addFeed("Permission channel: ${shortId(event.sessionId)}", CommandFeedTone.Classified)
            is ServerEvent.FormsChanged -> addFeed("Form channel: ${shortId(event.sessionId)}", CommandFeedTone.Classified)
            else -> Unit
        }
    }

    private fun addFeed(text: String, tone: CommandFeedTone) {
        val entry = CommandFeedEntry(feedSequence++, text, tone)
        updateState { it.copy(feed = (it.feed + entry).takeLast(12)) }
    }

    private fun shortId(id: String): String =
        if (id.length <= 12) id.uppercase() else id.take(8).uppercase()
}
