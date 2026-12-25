package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreviewContent
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateCheckHost
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onAddServer: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenUsage: () -> Unit = {},
    onOpenWhatsNew: () -> Unit = {},
    /** Opens "Ask AI", with a request to start from. */
    onOpenAssistant: (request: String?) -> Unit = {},
    /** Draws the previews of the groups that show other screens (chat, sessions, terminal). */
    preview: AreaPreviewContent = { _, _, _ -> },
    /** Opens the offline demo in edit mode; null where there is none. */
    onOpenLiveDemo: (() -> Unit)? = null,
    /** The offline demo: no real servers, and notification access is simulated. */
    demo: Boolean = false,
    /** The category to open first, from a link; null for the first page. */
    initialArea: SettingsArea? = null,
    /** The option to open first instead, from a link to it. */
    initialOption: SettingOption? = null,
    /** Signs in to a saved server again, with its address filled in. */
    onSignInAgain: (serverId: String) -> Unit = {},
) {
    val viewModel: SettingsViewModel = koinViewModel { parametersOf(*listOfNotNull(initialArea, initialOption).toTypedArray()) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val notifications = rememberNotificationAccess { granted ->
        viewModel.onEvent(SettingsEvent.NotificationAccess(allowed = granted, blocked = !granted))
    }
    // The user can change notification access in the system settings at any time.
    LifecycleResumeEffect(Unit) {
        viewModel.onEvent(SettingsEvent.NotificationAccess(allowed = demo || notifications.allowed()))
        onPauseOrDispose { }
    }
    val pickFont = rememberFontPicker { name, bytes -> viewModel.onEvent(SettingsEvent.FontPicked(name, bytes)) }
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            SettingsEffect.NavigateBack -> onBack()
            SettingsEffect.PickFont -> pickFont()
            SettingsEffect.OpenConnect -> onAddServer()
            is SettingsEffect.SignInAgain -> onSignInAgain(effect.serverId)
            SettingsEffect.AccessClosed -> Unit
            SettingsEffect.OpenUsage -> onOpenUsage()
            is SettingsEffect.OpenAssistant -> onOpenAssistant(effect.request)
            SettingsEffect.OpenWhatsNew -> onOpenWhatsNew()
            is SettingsEffect.OpenUrl -> runCatching { uriHandler.openUri(effect.url) }
            SettingsEffect.RequestNotificationPermission ->
                if (!demo) notifications.request() else viewModel.onEvent(SettingsEvent.NotificationAccess(allowed = true))
            SettingsEffect.OpenNotificationSettings -> if (!demo) notifications.openSettings()
        }
    }
    // The demo's update repository never finds one: the check works and says so.
    UpdateCheckHost {
        SettingsScreen(state = state, onEvent = viewModel::onEvent, preview = preview, modifier = modifier, demo = demo, onOpenLiveDemo = onOpenLiveDemo)
    }
}
