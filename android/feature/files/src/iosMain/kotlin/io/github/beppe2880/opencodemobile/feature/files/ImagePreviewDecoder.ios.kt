@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import org.jetbrains.compose.resources.decodeToImageBitmap
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.kCFBooleanFalse
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFNumberIntType
import platform.CoreGraphics.CGImageRef
import platform.ImageIO.CGImageSourceCreateThumbnailAtIndex
import platform.ImageIO.CGImageSourceCreateWithData
import platform.ImageIO.kCGImageSourceCreateThumbnailFromImageAlways
import platform.ImageIO.kCGImageSourceShouldCache
import platform.ImageIO.kCGImageSourceThumbnailMaxPixelSize
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.posix.memcpy

internal actual fun decodeImagePreview(bytes: ByteArray): ImageBitmap? = autoreleasepool {
    if (bytes.isEmpty()) return@autoreleasepool null
    val data = bytes.usePinned { CFDataCreate(null, it.addressOf(0).reinterpret(), bytes.size.toLong()) } ?: return@autoreleasepool null
    val thumbnail = try {
        createThumbnail(data)
    } finally {
        CFRelease(data)
    } ?: return@autoreleasepool null

    try {
        // Encode only the thumbnail for Compose, preserving alpha.
        val png = UIImagePNGRepresentation(UIImage.imageWithCGImage(thumbnail)) ?: return@autoreleasepool null
        val preview = ByteArray(png.length.toInt())
        if (preview.isEmpty()) return@autoreleasepool null
        preview.usePinned { memcpy(it.addressOf(0), png.bytes, png.length) }
        preview.decodeToImageBitmap()
    } finally {
        CFRelease(thumbnail)
    }
}

private fun createThumbnail(data: CFDataRef): CGImageRef? {
    val maxPixels = memScoped {
        val side = alloc<IntVar>().apply { value = MAX_PREVIEW_SIDE }
        CFNumberCreate(null, kCFNumberIntType, side.ptr)
    } ?: return null
    try {
        val options = CFDictionaryCreateMutable(null, 3, null, null) ?: return null
        try {
            CFDictionarySetValue(options, kCGImageSourceShouldCache, kCFBooleanFalse)
            val source = CGImageSourceCreateWithData(data, options) ?: return null
            try {
                CFDictionarySetValue(options, kCGImageSourceCreateThumbnailFromImageAlways, kCFBooleanTrue)
                CFDictionarySetValue(options, kCGImageSourceThumbnailMaxPixelSize, maxPixels)
                return CGImageSourceCreateThumbnailAtIndex(source, 0uL, options)
            } finally {
                CFRelease(source)
            }
        } finally {
            CFRelease(options)
        }
    } finally {
        CFRelease(maxPixels)
    }
}
