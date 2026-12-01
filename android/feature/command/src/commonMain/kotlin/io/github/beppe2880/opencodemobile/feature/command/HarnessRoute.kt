package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HarnessRoute(
    onBack: () -> Unit,
    onOpenDesignLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: HarnessViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            HarnessEffect.NavigateBack -> onBack()
        }
    }
    HarnessScreen(state = state, onEvent = viewModel::onEvent, onOpenDesignLab = onOpenDesignLab, modifier = modifier)
}
