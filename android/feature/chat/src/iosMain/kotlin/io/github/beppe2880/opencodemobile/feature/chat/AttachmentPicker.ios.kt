package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfURL
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImageOrientation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UniformTypeIdentifiers.UTType
import platform.UniformTypeIdentifiers.UTTypeImage
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.UniformTypeIdentifiers.conformsToType
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy
import kotlin.coroutines.resume
import kotlin.io.encoding.Base64
import kotlin.math.max
import kotlin.math.round
import kotlin.time.Clock

@Composable
internal actual fun rememberAttachmentPicker(onRead: (AttachmentReadResult) -> Unit): AttachmentPicker {
    val scope = rememberCoroutineScope()
    val currentOnRead by rememberUpdatedState(onRead)
    return remember(scope) { IosAttachmentPicker(scope) { currentOnRead(it) } }
}

/** PHPicker for photos, the document picker for files and the system camera, presented over the top view controller. */
private class IosAttachmentPicker(
    private val scope: CoroutineScope,
    private val onRead: (AttachmentReadResult) -> Unit,
) : AttachmentPicker {

    // UIKit keeps delegates weakly: these references keep them alive while a picker is shown.
    private val photoDelegate = object : NSObject(), PHPickerViewControllerDelegateProtocol {
        override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
            picker.dismissViewControllerAnimated(true, completion = null)
            val results = didFinishPicking.filterIsInstance<PHPickerResult>()
            if (results.isEmpty()) return
            scope.launch {
                val read = results.map { result -> async { readPhoto(result) } }.awaitAll()
                onRead(read.toPickResult())
            }
        }
    }

    private val documentDelegate = object : NSObject(), UIDocumentPickerDelegateProtocol {
        override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
            val urls = didPickDocumentsAtURLs.filterIsInstance<NSURL>()
            if (urls.isEmpty()) return
            scope.launch {
                onRead(withContext(Dispatchers.IO) { urls.map { readFile(it) } }.toPickResult())
            }
        }
    }

    private val cameraDelegate = object : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
        override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
            picker.dismissViewControllerAnimated(true, completion = null)
            val photo = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage ?: return
            scope.launch {
                val read = withContext(Dispatchers.Default) {
                    // Keeps the orientation in the JPEG; the encoder redraws the photo upright.
                    UIImageJPEGRepresentation(photo, AttachmentLimits.ORIGINAL_JPEG_QUALITY / 100.0)?.let { data ->
                        AttachmentEncoder.pick(data, "image/jpeg", "IMG_${Clock.System.now().epochSeconds}.jpg")
                    }
                }
                onRead(listOf(read).toPickResult())
            }
        }

        override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
            picker.dismissViewControllerAnimated(true, completion = null)
        }
    }

    override fun pickPhotos() {
        val configuration = PHPickerConfiguration().apply {
            filter = PHPickerFilter.imagesFilter
            selectionLimit = AttachmentLimits.MAX_PICKED.toLong()
        }
        val picker = PHPickerViewController(configuration = configuration)
        picker.delegate = photoDelegate
        topViewController()?.presentViewController(picker, animated = true, completion = null)
    }

    override fun pickFiles() {
        val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeItem), asCopy = true)
        picker.allowsMultipleSelection = true
        picker.delegate = documentDelegate
        topViewController()?.presentViewController(picker, animated = true, completion = null)
    }

    override val canTakePhoto: Boolean =
        UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera)

    override fun takePhoto() {
        when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
            AVAuthorizationStatusAuthorized -> presentCamera()
            AVAuthorizationStatusNotDetermined -> AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                dispatch_async(dispatch_get_main_queue()) {
                    if (granted) presentCamera() else onRead(AttachmentReadResult.CameraDenied)
                }
            }
            else -> onRead(AttachmentReadResult.CameraDenied)
        }
    }

    private fun presentCamera() {
        val picker = UIImagePickerController()
        picker.sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        picker.delegate = cameraDelegate
        topViewController()?.presentViewController(picker, animated = true, completion = null)
    }
}

private suspend fun readPhoto(result: PHPickerResult): PickedFile? {
    val provider = result.itemProvider
    val type = provider.registeredTypeIdentifiers.filterIsInstance<String>()
        .firstOrNull { UTType.typeWithIdentifier(it)?.conformsToType(UTTypeImage) == true }
        ?: return null
    val data = suspendCancellableCoroutine<NSData?> { continuation ->
        provider.loadDataRepresentationForTypeIdentifier(type) { data, _ -> continuation.resume(data) }
    } ?: return null
    val mime = UTType.typeWithIdentifier(type)?.preferredMIMEType ?: "image/jpeg"
    val extension = UTType.typeWithIdentifier(type)?.preferredFilenameExtension ?: "jpg"
    val name = (provider.suggestedName ?: "photo") + "." + extension
    return withContext(Dispatchers.Default) { AttachmentEncoder.pick(data, mime, name) }
}

@OptIn(ExperimentalForeignApi::class)
private fun readFile(url: NSURL): PickedFile? {
    val scoped = url.startAccessingSecurityScopedResource()
    try {
        val data = NSData.dataWithContentsOfURL(url) ?: return null
        val extension = url.pathExtension.orEmpty()
        val mime = UTType.typeWithFilenameExtension(extension)?.preferredMIMEType ?: "application/octet-stream"
        return AttachmentEncoder.pick(data, mime, url.lastPathComponent ?: "file")
    } finally {
        if (scoped) url.stopAccessingSecurityScopedResource()
    }
}

/**
 * Turns file data into attachments, with the same limits as on Android. Images are prepared in
 * every quality (see [PickedImage]): formats that models rarely accept (HEIC) and rotated photos
 * are redrawn as upright JPEGs, the optimized quality at most [AttachmentLimits.MAX_IMAGE_SIDE]
 * pixels on the longer side.
 */
@OptIn(ExperimentalForeignApi::class)
internal object AttachmentEncoder {
    fun pick(data: NSData, mime: String, name: String): PickedFile? {
        val length = data.length.toLong()
        if (AttachmentLimits.prepared(mime) && length <= AttachmentLimits.MAX_IMAGE_READ_BYTES) {
            UIImage.imageWithData(data)?.let { image -> return prepare(data, image, mime, name)?.let { PickedFile.Image(it) } }
        }
        if (length > AttachmentLimits.MAX_BYTES) return null
        val attachment = PromptAttachment(uri = "data:$mime;base64," + Base64.Default.encode(data.toByteArray()), name = name, mime = mime)
        return PickedFile.Ready(attachment)
    }

    private fun prepare(data: NSData, image: UIImage, mime: String, name: String): PickedImage? {
        val (width, height) = image.size.useContents { (width * image.scale).toInt() to (height * image.scale).toInt() }
        val jpegName = name.substringBeforeLast('.') + ".jpg"
        val passthrough = mime.lowercase() in AttachmentLimits.PASSTHROUGH_IMAGES && image.imageOrientation == UIImageOrientation.UIImageOrientationUp
        val fits = data.length.toLong() <= AttachmentLimits.MAX_BYTES
        // The picked file goes as it is only when it fits the upload limit; a larger one is not copied.
        val asIs = if (passthrough && fits) ImageVariant(data.toByteArray(), mime, name, width, height) else null
        // Another format is redrawn whole only when its pixels can be decoded safely; otherwise only
        // the downscaled qualities are offered, never a resized "original".
        val original = asIs ?: if (!passthrough && fits && AttachmentLimits.originalDecodable(width, height)) {
            render(image, Double.MAX_VALUE, AttachmentLimits.ORIGINAL_JPEG_QUALITY, jpegName)
        } else {
            null
        }
        val small = asIs != null && data.length.toLong() <= AttachmentLimits.KEEP_IMAGE_BYTES && max(width, height) <= AttachmentLimits.MAX_IMAGE_SIDE
        val optimized = if (small) asIs else render(image, AttachmentLimits.MAX_IMAGE_SIDE.toDouble(), AttachmentLimits.JPEG_QUALITY, jpegName)
        val compressed = render(image, AttachmentLimits.COMPRESSED_IMAGE_SIDE.toDouble(), AttachmentLimits.COMPRESSED_JPEG_QUALITY, jpegName)
        return pickedImageOf(original, optimized, compressed)
    }

    /** Redraws [image] (applying its orientation) with the longer side at most [maxSide] pixels, as a JPEG. */
    private fun render(image: UIImage, maxSide: Double, quality: Int, name: String): ImageVariant? {
        val (width, height) = image.size.useContents { width to height }
        val side = max(width, height) * image.scale
        val scale = if (side > maxSide) maxSide / side else 1.0
        val targetWidth = max(1.0, round(width * image.scale * scale))
        val targetHeight = max(1.0, round(height * image.scale * scale))
        val format = UIGraphicsImageRendererFormat.defaultFormat().apply { this.scale = 1.0 }
        val renderer = UIGraphicsImageRenderer(size = CGSizeMake(targetWidth, targetHeight), format = format)
        val output = renderer.imageWithActions { _ -> image.drawInRect(CGRectMake(0.0, 0.0, targetWidth, targetHeight)) }
        val jpeg = UIImageJPEGRepresentation(output, quality / 100.0) ?: return null
        return ImageVariant(jpeg.toByteArray(), "image/jpeg", name, targetWidth.toInt(), targetHeight.toInt())
    }
}

@OptIn(ExperimentalForeignApi::class)
internal fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    return ByteArray(size).apply { usePinned { memcpy(it.addressOf(0), bytes, length) } }
}

/** The view controller currently on top of the key window, to present pickers from. */
internal fun topViewController(): UIViewController? {
    val window = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
        .firstOrNull { it.isKeyWindow() }
    var controller = window?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}
