package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberScreenCapabilities
import org.koin.compose.viewmodel.koinViewModel

/** The existing server management page, opened directly from Sessions. */
@Composable
fun ServersRoute(
    demo: Boolean,
    onBack: () -> Unit,
    onAddServer: () -> Unit,
    onSignInAgain: (serverId: String) -> Unit = {},
    /** The saved server whose Cloudflare Access service token to enter at once, after Access refused it. */
    accessServerId: String? = null,
    /** The token asked for with [accessServerId] was saved or left as it was. */
    onAccessClosed: () -> Unit = {},
) {
    val viewModel: SettingsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(accessServerId) {
        accessServerId?.let { viewModel.onEvent(SettingsEvent.EditAccess(it)) }
    }
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            SettingsEffect.NavigateBack -> onBack()
            SettingsEffect.OpenConnect -> onAddServer()
            is SettingsEffect.SignInAgain -> onSignInAgain(effect.serverId)
            SettingsEffect.AccessClosed -> if (accessServerId != null) onAccessClosed()
            else -> Unit
        }
    }
    CategoryScreen(
        area = SettingsArea.Servers,
        state = state,
        onEvent = { event ->
            when (event) {
                SettingsEvent.CloseArea -> onBack()
                is SettingsEvent.SelectServer -> viewModel.onEvent(event.copy(returnToSessions = true))
                else -> viewModel.onEvent(event)
            }
        },
        showBack = true,
        wide = isWideWindow(),
        screen = rememberScreenCapabilities(),
        demo = demo,
        selectActiveServer = true,
    )
    ServerDialogs(state, viewModel::onEvent)
}
