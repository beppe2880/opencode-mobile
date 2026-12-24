package io.github.beppe2880.opencodemobile.feature.chat

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/** Serves attachment photos and copies of transcript files to other apps. */
internal class ChatImageFileProvider : FileProvider()

private const val CAMERA_CACHE = "chat-camera"

@Composable
internal actual fun rememberAttachmentPicker(onRead: (AttachmentReadResult) -> Unit): AttachmentPicker {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnRead by rememberUpdatedState(onRead)
    val readAttachments: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val read = withContext(Dispatchers.IO) { uris.map { AttachmentReader.pick(context.contentResolver, it) } }
                currentOnRead(read.toPickResult())
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(AttachmentLimits.MAX_PICKED),
        readAttachments,
    )
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), readAttachments)
    // Kept across process death: the camera app may outlive this activity.
    var photoFile by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = photoFile?.let(::File) ?: return@rememberLauncherForActivityResult
        photoFile = null
        scope.launch {
            val read = withContext(Dispatchers.IO) {
                try {
                    if (saved) AttachmentReader.pick(context.contentResolver, cameraUri(context, file), "image/jpeg") else null
                } finally {
                    file.delete()
                }
            }
            if (saved) currentOnRead(listOf(read).toPickResult())
        }
    }
    val launchCamera = {
        val file = newCameraFile(context)
        photoFile = file.path
        try {
            camera.launch(cameraUri(context, file))
        } catch (_: ActivityNotFoundException) {
            photoFile = null
            file.delete()
            currentOnRead(AttachmentReadResult.Failed)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else currentOnRead(AttachmentReadResult.CameraDenied)
    }
    val hasCamera = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    return object : AttachmentPicker {
        override fun pickPhotos() = photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

        override fun pickFiles() = filePicker.launch(arrayOf("*/*"))

        override val canTakePhoto: Boolean = hasCamera

        override fun takePhoto() {
            // The app declares the camera permission (QR pairing), so the camera intent needs it granted.
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                launchCamera()
            } else {
                permission.launch(Manifest.permission.CAMERA)
            }
        }
    }
}

/** A new file in the app cache for the camera to write the photo to; earlier leftovers are removed. */
private fun newCameraFile(context: Context): File {
    val dir = File(context.cacheDir, CAMERA_CACHE)
    dir.listFiles()?.forEach { it.delete() }
    dir.mkdirs()
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    return File(dir, "IMG_$stamp.jpg")
}

private fun cameraUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.chat-image-exports", file)

/**
 * Turns files picked from the system pickers into attachments. Images are prepared in every
 * quality (see [PickedImage]); other files become `data:` URIs, which the server accepts inline,
 * capped in size. Blocking: call off the main thread.
 */
internal object AttachmentReader {
    private const val MAX_BYTES = AttachmentLimits.MAX_BYTES
    private const val MAX_IMAGE_SIDE = AttachmentLimits.MAX_IMAGE_SIDE
    private const val KEEP_IMAGE_BYTES = AttachmentLimits.KEEP_IMAGE_BYTES
    private const val JPEG_QUALITY = AttachmentLimits.JPEG_QUALITY

    /** A received file taken into memory while the permission of the app that sent it is valid. */
    class Received(val name: String, val mime: String, val bytes: ByteArray)

    /** Null when the file cannot be read or is too large. */
    fun read(resolver: ContentResolver, uri: Uri): PromptAttachment? = snapshot(resolver, uri)?.let { encode(it) }

    /** The picked file, with an image prepared in every quality; null when it cannot be read or is too large. */
    fun pick(resolver: ContentResolver, uri: Uri, type: String? = null): PickedFile? = snapshot(resolver, uri, type)?.let { pick(it) }

    /**
     * The file taken into memory with its name and type, while the sending app's permission is
     * still valid: the downsample and the encoding can wait. Null when it cannot be read or is
     * too large. Blocking, but it only copies bytes.
     */
    fun snapshot(resolver: ContentResolver, uri: Uri, type: String? = null): Received? = try {
        val mime = type ?: resolver.getType(uri) ?: "application/octet-stream"
        val name = displayName(resolver, uri) ?: uri.lastPathSegment ?: "file"
        val limit = if (AttachmentLimits.prepared(mime)) AttachmentLimits.MAX_IMAGE_READ_BYTES else MAX_BYTES
        readBounded(resolver, uri, limit)?.let { Received(name, mime, it) }
    } catch (e: IOException) {
        null
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    /** The attachment for [received] at the optimized quality; large images are downscaled and re-encoded. Blocking. */
    fun encode(received: Received): PromptAttachment? = when (val picked = pick(received)) {
        is PickedFile.Ready -> picked.attachment
        is PickedFile.Image -> picked.image.attachment(ImageQuality.Optimized, caption = "")
        null -> null
    }

    /** [received] as a picked file: an image in every quality, any other file as it is. Blocking. */
    fun pick(received: Received): PickedFile? = try {
        val image = if (AttachmentLimits.prepared(received.mime)) prepare(received) else null
        when {
            image != null -> PickedFile.Image(image)
            received.bytes.size > MAX_BYTES -> null
            else -> PickedFile.Ready(
                PromptAttachment(
                    uri = "data:${received.mime};base64," + Base64.encodeToString(received.bytes, Base64.NO_WRAP),
                    name = received.name,
                    mime = received.mime,
                ),
            )
        }
    } catch (e: IOException) {
        null
    } catch (e: RuntimeException) {
        // Whatever the image decoder or an untrusted provider throws, only this file is lost.
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    /** The image in every quality; null when it cannot be decoded. */
    private fun prepare(received: Received): PickedImage? {
        val bytes = received.bytes
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        // A rotated camera photo is redrawn upright: not every model applies its EXIF orientation.
        val passthrough = received.mime.lowercase() in AttachmentLimits.PASSTHROUGH_IMAGES && width > 0 && height > 0 && upright(bytes)
        val stem = received.name.substringBeforeLast('.')
        val jpegName = "$stem.jpg"
        // The picked file goes as it is only when it fits the upload limit; a larger one is not kept.
        val asIs = if (passthrough && bytes.size <= MAX_BYTES) ImageVariant(bytes, received.mime, received.name, width, height) else null
        // Another format becomes a full-resolution JPEG only when its pixels can be decoded safely;
        // otherwise only the downscaled qualities are offered, never a resized "original".
        val original = asIs ?: if (!passthrough && bytes.size <= MAX_BYTES && AttachmentLimits.originalDecodable(width, height)) {
            decode(bytes, Int.MAX_VALUE)?.toVariant(AttachmentLimits.ORIGINAL_JPEG_QUALITY, jpegName)
        } else {
            null
        }
        val small = asIs != null && bytes.size <= KEEP_IMAGE_BYTES && max(width, height) <= MAX_IMAGE_SIDE
        val decoded = decode(bytes, MAX_IMAGE_SIDE) ?: return null
        try {
            val optimized = if (small) asIs else decoded.toVariant(JPEG_QUALITY, jpegName, recycle = false)
            val compressed = decoded.scaledTo(AttachmentLimits.COMPRESSED_IMAGE_SIDE)
                .toVariant(AttachmentLimits.COMPRESSED_JPEG_QUALITY, jpegName)
            return pickedImageOf(original, optimized, compressed)
        } finally {
            decoded.recycle()
        }
    }

    private fun upright(bytes: ByteArray): Boolean = try {
        val orientation = ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED
    } catch (e: IOException) {
        true
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String? =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    /** The file content, or null beyond [limit] bytes. */
    private fun readBounded(resolver: ContentResolver, uri: Uri, limit: Int): ByteArray? =
        resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                if (out.size() > limit) return null
            }
            out.toByteArray()
        }

    /** [bytes] decoded with the longer side at most [maxSide]; null when the format is not supported. */
    private fun decode(bytes: ByteArray, maxSide: Int): Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // ImageDecoder also applies the EXIF rotation of camera photos.
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = max(info.size.width, info.size.height)
            if (side > maxSide) {
                val scale = maxSide.toFloat() / side
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            }
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** This bitmap with its longer side at most [maxSide]: itself when already small enough. */
    private fun Bitmap.scaledTo(maxSide: Int): Bitmap {
        val side = max(width, height)
        if (side <= maxSide) return this
        val scale = maxSide.toFloat() / side
        return Bitmap.createScaledBitmap(this, (width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1), true)
    }

    private fun Bitmap.toVariant(quality: Int, name: String, recycle: Boolean = true): ImageVariant {
        val bytes = ByteArrayOutputStream().use { out ->
            compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
        val variant = ImageVariant(bytes, "image/jpeg", name, width, height)
        if (recycle) recycle()
        return variant
    }
}

/**
 * Reads an image another app shared, as the photo picker's are read (downscaled, at most
 * [AttachmentLimits.MAX_BYTES]). The sender is untrusted: the provider must call it an image,
 * whatever the share said. Null otherwise or when it cannot be read. Blocking.
 */
fun readSharedImage(resolver: ContentResolver, uri: Uri): PromptAttachment? {
    // Whatever the other app's provider throws, the share only loses this image.
    return try {
        val type = resolver.getType(uri)
        if (type == null || !type.lowercase().startsWith("image/")) {
            null
        } else {
            AttachmentReader.read(resolver, uri)?.let { it.copy(name = sharedFileName(it.name)) }
        }
    } catch (_: RuntimeException) {
        null
    }
}

/** The display name another app gave a shared file, cut to a plain bounded file name. */
internal fun sharedFileName(raw: String): String {
    val name = raw.substringAfterLast('/').substringAfterLast('\\')
        .filterNot { it.isISOControl() }
        .trim()
        .take(MAX_SHARED_NAME)
    return name.ifEmpty { "image" }
}

private const val MAX_SHARED_NAME = 120
