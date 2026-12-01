package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun OperationBriefRoute(
    sessionId: String,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: OperationBriefViewModel = koinViewModel { parametersOf(sessionId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            OperationBriefEffect.NavigateBack -> onBack()
            is OperationBriefEffect.NavigateChat -> onOpenChat(effect.sessionId)
        }
    }
    OperationBriefScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
