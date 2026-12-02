package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment

/**
 * A [Modifier] that turns images pasted into the composer, or inserted by the keyboard, into
 * [PromptAttachment]s. Android reads them; iOS returns [Modifier] unchanged.
 *
 * [onRead] gets one result per read: the files it could take, and how many it could not.
 */
@Composable
internal expect fun rememberComposerContentReceiver(onRead: (AttachmentReadResult) -> Unit): Modifier
