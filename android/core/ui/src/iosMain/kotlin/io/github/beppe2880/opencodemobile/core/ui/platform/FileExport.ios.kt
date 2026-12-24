@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package io.github.beppe2880.opencodemobile.core.ui.platform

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
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.popoverPresentationController

/** Share and copy; the share sheet itself offers Save Image and Save to Files, so there is no separate save. */
@Composable
actual fun rememberFileExport(): FileExport = remember { IosFileExport }

private object IosFileExport : FileExport {
    override val canSave = false

    override suspend fun share(files: List<ExportFile>) {
        require(files.isNotEmpty())
        val path = NSTemporaryDirectory() + "oc-exports/" + NSUUID().UUIDString + "/"
        val manager = NSFileManager.defaultManager
        var handedOff = false
        try {
            val urls = withContext(Dispatchers.IO) {
                check(manager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null))
                files.map { file ->
                    val target = path + file.name
                    check(file.bytes.nativeData().writeToFile(target, atomically = true))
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

    override suspend fun copyImage(file: ExportFile) {
        UIPasteboard.generalPasteboard.setData(file.bytes.nativeData(), forPasteboardType = file.uniformType)
    }

    override suspend fun saveToGallery(file: ExportFile): Boolean = throw UnsupportedOperationException("Saved through the share sheet")

    override suspend fun saveFile(file: ExportFile): Boolean = throw UnsupportedOperationException("Saved through the share sheet")
}

private fun ByteArray.nativeData(): NSData = usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

/** The view controller on top of the key window, to present system screens from. */
internal fun topViewController(): UIViewController? {
    val window = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
        .firstOrNull { it.isKeyWindow() }
    var controller = window?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
