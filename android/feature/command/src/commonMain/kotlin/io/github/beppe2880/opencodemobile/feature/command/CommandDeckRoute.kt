package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CommandDeckRoute(
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenHarness: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenApprovals: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onOpenOps: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSessions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: CommandDeckViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            CommandDeckEffect.NavigateBack -> onBack()
            CommandDeckEffect.NavigateHarness -> onOpenHarness()
            CommandDeckEffect.NavigateUsage -> onOpenUsage()
            CommandDeckEffect.NavigateApprovals -> onOpenApprovals()
            CommandDeckEffect.NavigateWorkspace -> onOpenWorkspace()
            CommandDeckEffect.NavigateOps -> onOpenOps()
            CommandDeckEffect.NavigateStudio -> onOpenStudio()
            CommandDeckEffect.NavigateDiagnostics -> onOpenDiagnostics()
            CommandDeckEffect.NavigateSessions -> onOpenSessions()
            is CommandDeckEffect.NavigateSession -> onOpenSession(effect.sessionId)
        }
    }
    CommandDeckScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
