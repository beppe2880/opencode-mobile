package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Android pastes images through [rememberComposerContentReceiver]; the text menu needs no item. */
@Composable
internal actual fun rememberComposerPasteMenu(onPaste: (() -> Unit)?): Modifier = Modifier
