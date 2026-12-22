package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSFileHandle
import platform.Foundation.NSURL
import platform.Foundation.closeFile
import platform.Foundation.fileHandleForReadingAtPath
import platform.Foundation.readDataOfLength
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UniformTypeIdentifiers.UTTypeFont
import platform.darwin.NSObject
import platform.posix.memcpy

@Composable
internal actual fun rememberFontPicker(onPicked: (name: String, bytes: ByteArray?) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val picked by rememberUpdatedState(onPicked)
    val picker = remember(scope) { IosFontPicker(scope) { name, bytes -> picked(name, bytes) } }
    return picker::open
}

private class IosFontPicker(private val scope: CoroutineScope, private val onPicked: (String, ByteArray?) -> Unit) {
    // UIKit keeps the delegate weakly.
    private val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol {
        override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
            val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL ?: return
            scope.launch { onPicked(url.lastPathComponent.orEmpty(), withContext(Dispatchers.IO) { readFont(url) }) }
        }
    }

    fun open() {
        // As a copy: the app needs no lasting access to the original.
        val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeFont), asCopy = true)
        picker.delegate = delegate
        topViewController()?.presentViewController(picker, animated = true, completion = null)
    }
}

private fun readFont(url: NSURL): ByteArray? {
    val scoped = url.startAccessingSecurityScopedResource()
    try {
        val file = url.path?.let { NSFileHandle.fileHandleForReadingAtPath(it) } ?: return null
        return try {
            file.readDataOfLength((FontFile.MAX_BYTES + 1).toULong()).toByteArray()
        } finally {
            file.closeFile()
        }
    } finally {
        if (scoped) url.stopAccessingSecurityScopedResource()
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    return ByteArray(size).also { bytes -> bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) } }
}

/** The view controller on top of the key window, to present the picker from. */
private fun topViewController(): UIViewController? {
    val window = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
        .firstOrNull { it.isKeyWindow() }
    var controller = window?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
