@file:OptIn(ExperimentalForeignApi::class)

package io.github.beppe2880.opencodemobile.feature.files.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitViewController
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFile
import io.github.beppe2880.opencodemobile.core.ui.platform.exportCopy
import io.github.beppe2880.opencodemobile.feature.files.LocalFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.QuickLook.QLPreviewController
import platform.QuickLook.QLPreviewControllerDataSourceProtocol
import platform.QuickLook.QLPreviewItemProtocol
import platform.darwin.NSInteger
import platform.darwin.NSObject

/** Quick Look picks its viewer by the extension, which files of the media cache do not have: it gets a named copy. */
@Composable
internal actual fun DocumentPreview(file: LocalFile, onFailed: () -> Unit, modifier: Modifier) {
    val currentOnFailed by rememberUpdatedState(onFailed)
    var preview by remember(file) { mutableStateOf<QuickLook?>(null) }
    LaunchedEffect(file) {
        val copy = try {
            withContext(Dispatchers.IO) { exportCopy(MediaFile(file.name, file.mime, file.uri)) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val item = copy?.let(::DocumentItem)
        if (item != null && QLPreviewController.canPreviewItem(item)) {
            preview = QuickLook(item)
        } else {
            item?.delete()
            currentOnFailed()
        }
    }
    val shown = preview
    if (shown == null) {
        Box(modifier, contentAlignment = Alignment.Center) { OcSpinner(size = 20.dp) }
        return
    }
    DisposableEffect(shown) { onDispose { shown.item.delete() } }
    UIKitViewController(
        factory = { shown.controller },
        modifier = modifier,
        properties = UIKitInteropProperties(
            // Quick Look scrolls, zooms and reads its content aloud itself.
            interactionMode = UIKitInteropInteractionMode.NonCooperative,
            isNativeAccessibilityEnabled = true,
        ),
    )
}

private class DocumentItem(private val path: String) : NSObject(), QLPreviewItemProtocol {
    override fun previewItemURL(): NSURL = NSURL.fileURLWithPath(path)

    fun delete() {
        NSFileManager.defaultManager.removeItemAtPath(path.substringBeforeLast('/'), error = null)
    }
}

/** The controller keeps its data source only weakly. */
private class QuickLook(val item: DocumentItem) {
    private val source = object : NSObject(), QLPreviewControllerDataSourceProtocol {
        override fun numberOfPreviewItemsInPreviewController(controller: QLPreviewController): NSInteger = 1

        override fun previewController(controller: QLPreviewController, previewItemAtIndex: NSInteger): QLPreviewItemProtocol = item
    }
    val controller = QLPreviewController().apply { dataSource = source }
}
