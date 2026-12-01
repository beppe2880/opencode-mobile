package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun OpsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: OpsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            OpsEffect.NavigateBack -> onBack()
            is OpsEffect.OpenArtifact -> Unit
        }
    }
    OpsScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
