@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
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
import platform.UIKit.UIPasteboard
import platform.UIKit.popoverPresentationController

@Composable
internal actual fun rememberImageExport(): suspend (List<PreviewImage>, ImageExportMode) -> Unit =
    remember { { images, mode -> exportImages(images, mode) } }

private fun ByteArray.nativeData(): NSData = usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

private suspend fun exportImages(images: List<PreviewImage>, mode: ImageExportMode) {
    require(images.isNotEmpty())
    if (mode == ImageExportMode.Copy) {
        val (type, bytes) = withContext(Dispatchers.Default) { images.single().originalImage() }
        UIPasteboard.generalPasteboard.setData(bytes.nativeData(), forPasteboardType = type.uniformType)
        return
    }
    val path = NSTemporaryDirectory() + "chat-image-exports/" + NSUUID().UUIDString + "/"
    val manager = NSFileManager.defaultManager
    var handedOff = false
    try {
        val urls = withContext(Dispatchers.IO) {
            check(manager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null))
            images.mapIndexed { index, image ->
                val (type, bytes) = image.originalImage()
                val target = path + imageExportName(image.name, index, type)
                check(bytes.nativeData().writeToFile(target, atomically = true))
                NSURL.fileURLWithPath(target)
            }
        }
        val host = checkNotNull(topViewController())
        val sheet = UIActivityViewController(activityItems = urls, applicationActivities = null)
        sheet.popoverPresentationController?.let { popover ->
            val view = host.view
            popover.sourceView = view
            view.bounds.useContents { popover.sourceRect = CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
        }
        sheet.completionWithItemsHandler = { _, _, _, _ -> manager.removeItemAtPath(path, error = null) }
        host.presentViewController(sheet, animated = true, completion = null)
        handedOff = true
    } finally {
        if (!handedOff) withContext(Dispatchers.IO + NonCancellable) { manager.removeItemAtPath(path, error = null) }
    }
}
