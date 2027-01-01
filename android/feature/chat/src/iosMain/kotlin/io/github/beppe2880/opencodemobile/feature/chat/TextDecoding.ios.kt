package io.github.beppe2880.opencodemobile.feature.chat

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringConvertEncodingToNSStringEncoding
import platform.CoreFoundation.CFStringConvertIANACharSetNameToEncoding
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.kCFStringEncodingInvalidId
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.create

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal actual fun decodeCharset(bytes: ByteArray, charset: String): String? {
    if (bytes.isEmpty()) return ""
    val name = CFStringCreateWithCString(null, charset, kCFStringEncodingUTF8) ?: return null
    val encoding = CFStringConvertIANACharSetNameToEncoding(name)
    CFRelease(name)
    if (encoding == kCFStringEncodingInvalidId) return null
    val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.convert()) }
    return NSString.create(data = data, encoding = CFStringConvertEncodingToNSStringEncoding(encoding))?.toString()
}
