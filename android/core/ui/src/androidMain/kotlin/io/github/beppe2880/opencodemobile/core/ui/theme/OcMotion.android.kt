package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.runtime.Composable

/** With animations turned off the system already ends them at once, through the animator duration scale. */
@Composable
internal actual fun rememberPlatformMotion(): OcMotion = OcMotion.Standard
