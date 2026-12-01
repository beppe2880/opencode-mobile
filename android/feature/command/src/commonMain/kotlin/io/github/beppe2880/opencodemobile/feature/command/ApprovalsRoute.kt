package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ApprovalsRoute(
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ApprovalsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            ApprovalsEffect.NavigateBack -> onBack()
            is ApprovalsEffect.NavigateSession -> onOpenSession(effect.sessionId)
        }
    }
    ApprovalsScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
