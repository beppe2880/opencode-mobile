package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Adds a "Paste image" item to the text field's own context menu on platforms that have one.
 * Android returns [Modifier] unchanged: its `contentReceiver` already handles pasted images.
 */
@Composable
internal expect fun rememberComposerPasteMenu(onPaste: (() -> Unit)?): Modifier
