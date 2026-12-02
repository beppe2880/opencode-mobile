package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_paste
import org.jetbrains.compose.resources.stringResource

private data object PasteImageKey

/**
 * Adds "Paste image" to the text field's edit menu. The menu keeps its normal Paste for text;
 * this item reads the pasteboard's image through the same attachment flow.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal actual fun rememberComposerPasteMenu(onPaste: (() -> Unit)?): Modifier {
    if (onPaste == null) return Modifier
    val current by rememberUpdatedState(onPaste)
    val label = stringResource(Res.string.chat_attach_paste)
    return remember(label) {
        Modifier.appendTextContextMenuComponents {
            item(key = PasteImageKey, label = label) {
                close()
                current()
            }
        }
    }
}
