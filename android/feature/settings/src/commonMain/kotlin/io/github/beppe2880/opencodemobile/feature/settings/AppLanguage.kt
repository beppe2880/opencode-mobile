package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.runtime.Composable

/** The system lets the user pick a language for this app alone. */
expect val appLanguageSettingsSupported: Boolean

/** Opens the page of the system settings with the language of the app. */
@Composable
internal expect fun rememberOpenAppLanguage(): () -> Unit
