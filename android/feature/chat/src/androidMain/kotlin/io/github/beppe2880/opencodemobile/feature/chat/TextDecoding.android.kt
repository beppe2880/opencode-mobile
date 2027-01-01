package io.github.beppe2880.opencodemobile.feature.chat

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

internal actual fun decodeCharset(bytes: ByteArray, charset: String): String? = try {
    // A new decoder reports bytes that do not fit instead of replacing them.
    Charset.forName(charset).newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
} catch (_: CharacterCodingException) {
    null
} catch (_: IllegalArgumentException) {
    null
}
