package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberScreenCapabilities
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreviewContent
import io.github.beppe2880.opencodemobile.feature.settings.notificationsSupported
import io.github.beppe2880.opencodemobile.feature.settings.rememberNotificationAccess
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun AssistantRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** What to start from, like a search of Settings that found nothing. */
    initialRequest: String? = null,
    /** Draws the previews of the groups that show other screens. */
    preview: AreaPreviewContent = { _, _, _ -> },
    /** The offline demo, where notification access is simulated. */
    demo: Boolean = false,
) {
    val viewModel: AssistantViewModel = koinViewModel { if (initialRequest != null) parametersOf(initialRequest) else parametersOf() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val screen = rememberScreenCapabilities()
    val notifications = rememberNotificationAccess { }
    // Notification access can change in the system settings at any time.
    LifecycleResumeEffect(screen, state.updateTarget) {
        val device = SettingsDevice(screen, notificationsSupported, demo || notifications.allowed(), state.updateTarget.updatedByStore)
        viewModel.onEvent(AssistantEvent.DeviceChanged(device))
        onPauseOrDispose { }
    }
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            AssistantEffect.NavigateBack -> onBack()
        }
    }
    AssistantScreen(state, viewModel::onEvent, preview, modifier)
}
