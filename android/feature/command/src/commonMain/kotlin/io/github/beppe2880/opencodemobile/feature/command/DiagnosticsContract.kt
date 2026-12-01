package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.DiagnosticsRepository
import io.github.beppe2880.opencodemobile.core.domain.HarnessAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.HarnessServerInfo
import io.github.beppe2880.opencodemobile.core.domain.HeapDump
import io.github.beppe2880.opencodemobile.core.domain.ServerLocation
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.launch

data class DiagnosticsState(
    val loading: Boolean = true,
    val error: UiText? = null,
    val info: HarnessServerInfo? = null,
    val locations: List<ServerLocation> = emptyList(),
    val heap: HeapDump? = null,
    val busy: Boolean = false,
    val confirmHeapDump: Boolean = false,
)

sealed interface DiagnosticsEvent {
    data object Back : DiagnosticsEvent
    data object Refresh : DiagnosticsEvent
    data object RequestHeapDump : DiagnosticsEvent
    data object ConfirmHeapDump : DiagnosticsEvent
    data object DismissHeapDump : DiagnosticsEvent
    data class Evict(val directory: String?) : DiagnosticsEvent
}

sealed interface DiagnosticsEffect {
    data object NavigateBack : DiagnosticsEffect
}

class DiagnosticsViewModel(
    private val diagnostics: DiagnosticsRepository,
    private val admin: HarnessAdminRepository,
) : BaseViewModel<DiagnosticsState, DiagnosticsEvent, DiagnosticsEffect>(DiagnosticsState()) {

    init {
        load()
    }

    override fun onEvent(event: DiagnosticsEvent) {
        when (event) {
            DiagnosticsEvent.Back -> sendEffect(DiagnosticsEffect.NavigateBack)
            DiagnosticsEvent.Refresh -> load()
            DiagnosticsEvent.RequestHeapDump -> updateState { it.copy(confirmHeapDump = true) }
            DiagnosticsEvent.DismissHeapDump -> updateState { it.copy(confirmHeapDump = false) }
            DiagnosticsEvent.ConfirmHeapDump -> {
                updateState { it.copy(confirmHeapDump = false) }
                run { diagnostics.heapDump() }
            }
            is DiagnosticsEvent.Evict -> run { diagnostics.evictLocation(event.directory) }
        }
    }

    private fun run(action: suspend () -> Result<Any?>) {
        if (currentState.busy) return
        viewModelScope.launch {
            updateState { it.copy(busy = true, error = null) }
            val result = action()
            val heap = result.getOrNull() as? HeapDump
            updateState { it.copy(busy = false, heap = heap ?: it.heap, error = result.exceptionOrNull()?.toUiText()) }
            loadLocations()
        }
    }

    private fun load() {
        viewModelScope.launch {
            updateState { it.copy(loading = true, error = null) }
            val info = admin.serverInfo()
            val locations = diagnostics.locations()
            updateState {
                it.copy(
                    loading = false,
                    info = info.getOrNull() ?: it.info,
                    locations = locations.getOrElse { emptyList() },
                    error = (info.exceptionOrNull() ?: locations.exceptionOrNull())?.toUiText(),
                )
            }
        }
    }

    private fun loadLocations() {
        viewModelScope.launch {
            val locations = diagnostics.locations().getOrElse { emptyList() }
            updateState { it.copy(locations = locations) }
        }
    }
}
