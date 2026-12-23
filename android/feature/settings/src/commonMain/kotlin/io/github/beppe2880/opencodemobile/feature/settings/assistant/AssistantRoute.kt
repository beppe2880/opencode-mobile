package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberScreenCapabilities
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreviewContent
import io.github.beppe2880.opencodemobile.feature.settings.notificationsSupported
import io.github.beppe2880.opencodemobile.feature.settings.rememberNotificationAccess
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun AssistantRoute(
    start: AssistantStart,
    onBack: () -> Unit,
    /** Opens the chat where an agent answers, in place of this page. */
    onOpenChat: (sessionId: String) -> Unit,
    /** Draws the message box: the chat's own one. */
    composer: AssistantComposerContent,
    modifier: Modifier = Modifier,
    /** Draws the previews of the groups that show other screens. */
    preview: AreaPreviewContent = { _, _, _ -> },
) {
    val screen = rememberScreenCapabilities()
    val notifications = rememberNotificationAccess { }
    val updatedByStore = koinInject<AppInfo>().updateTarget.updatedByStore
    val device = { SettingsDevice(screen, notificationsSupported, start.demo || notifications.allowed(), updatedByStore) }
    val viewModel: AssistantViewModel = koinViewModel { parametersOf(start.copy(device = device())) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Notification access can change in the system settings at any time.
    LifecycleResumeEffect(screen) {
        viewModel.onEvent(AssistantEvent.DeviceChanged(device()))
        onPauseOrDispose { }
    }
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            AssistantEffect.NavigateBack -> onBack()
            is AssistantEffect.OpenChat -> onOpenChat(effect.sessionId)
        }
    }
    AssistantScreen(state, viewModel::onEvent, preview, composer, modifier)
}
