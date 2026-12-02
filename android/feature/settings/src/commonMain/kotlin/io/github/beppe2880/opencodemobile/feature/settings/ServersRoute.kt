package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberScreenCapabilities
import org.koin.compose.viewmodel.koinViewModel

/** The existing server management page, opened directly from Sessions. */
@Composable
fun ServersRoute(demo: Boolean, onBack: () -> Unit, onAddServer: () -> Unit) {
    val viewModel: SettingsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffect(viewModel.effect) { effect ->
        if (effect == SettingsEffect.OpenConnect) onAddServer()
    }
    CategoryScreen(
        area = SettingsArea.Servers,
        state = state,
        onEvent = { if (it == SettingsEvent.CloseArea) onBack() else viewModel.onEvent(it) },
        showBack = true,
        wide = isWideWindow(),
        screen = rememberScreenCapabilities(),
        demo = demo,
    )
    ServerDialogs(state, viewModel::onEvent)
}
