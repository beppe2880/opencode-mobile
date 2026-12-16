@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.popoverPresentationController
import platform.darwin.NSObject

/**
 * Save exports to Files through the document picker; Open and Share present the activity sheet,
 * whose "Open in" and app entries open the file where it belongs.
 */
@Composable
internal actual fun rememberMediaFiles(onSaved: () -> Unit, onFailed: () -> Unit): (MediaFile, MediaFileAction) -> Unit {
    val saved = rememberUpdatedState(onSaved)
    val failed = rememberUpdatedState(onFailed)
    val scope = rememberCoroutineScope()
    // UIKit's delegate is weak: kept here while the picker is open.
    val delegate = remember {
        object : NSObject(), UIDocumentPickerDelegateProtocol {
            override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
                if (didPickDocumentsAtURLs.any { it is NSURL }) saved.value() else failed.value()
            }
        }
    }
    return { file, action ->
        scope.launch {
            try {
                val path = withContext(Dispatchers.IO) { exportCopy(file) }
                val host = topViewController()
                if (host == null) {
                    failed.value()
                } else {
                    val url = NSURL.fileURLWithPath(path)
                    if (action == MediaFileAction.Save) {
                        val picker = UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)
                        picker.delegate = delegate
                        host.presentViewController(picker, animated = true, completion = null)
                    } else {
                        val sheet = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
                        sheet.popoverPresentationController?.let { popover ->
                            val view = host.view
                            popover.sourceView = view
                            view.bounds.useContents { popover.sourceRect = CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
                        }
                        host.presentViewController(sheet, animated = true, completion = null)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed.value()
            }
        }
    }
}

/** The gallery is presented in the app's own view controller, whose status bar follows the theme. */
@Composable
internal actual fun MediaWindowBars(dark: Boolean) = Unit

/** A copy of [file] named for other apps, in an OS-managed temporary folder of its own. */
private fun exportCopy(file: MediaFile): String {
    val manager = NSFileManager.defaultManager
    val folder = NSTemporaryDirectory() + "media-exports/" + NSUUID().UUIDString + "/"
    check(manager.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null))
    val target = folder + mediaFileName(file.name, file.mime)
    val cached = cachedMediaPath(file.uri)
    if (cached != null) {
        check(manager.copyItemAtPath(cached, toPath = target, error = null))
    } else {
        val bytes = inlineMediaBytes(file.uri)
        val data = if (bytes.isEmpty()) NSData() else bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        check(data.writeToFile(target, atomically = true))
    }
    return target
}
