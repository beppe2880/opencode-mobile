package io.github.beppe2880.opencodemobile.core.ui.platform

import androidx.compose.runtime.Composable

/** Hands plain text to the system share sheet: Android's chooser, iOS's activity sheet. */
@Composable
expect fun rememberTextShare(): (String) -> Unit
