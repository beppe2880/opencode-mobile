package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.io.Buffer
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlin.io.encoding.Base64

/**
 * Reads a JSON body moving its long base64 payloads to [spool] on the way, so a page full of
 * images never becomes one huge string: only the rest of the document is kept and returned.
 */
internal suspend fun ByteReadChannel.extractMedia(spool: MediaSpool): String = withContext(Dispatchers.IO) {
    val extractor = MediaExtractor(spool)
    val buffer = ByteArray(READ_BUFFER)
    try {
        while (true) {
            val read = readAvailable(buffer, 0, buffer.size)
            if (read < 0) break
            extractor.write(buffer, 0, read)
        }
        extractor.finish()
    } finally {
        extractor.close()
    }
}

private const val READ_BUFFER = 64 * 1024

/**
 * A streaming copy of a JSON document in which every string longer than [threshold] that is a
 * base64 payload is decoded chunk by chunk into a [MediaSink] and replaced by a [CachedMedia]
 * URI naming it: a `data:<mime>;base64,` URI anywhere (files a tool read), or bare base64 as the
 * value of a `data` key (prompt attachments, whose `mime` is a sibling field). Other strings and
 * the structure are copied unchanged, byte for byte.
 *
 * Only strings are tracked: outside them JSON has no quotes, and inside them a backslash escapes
 * the next byte. A payload may contain `\/` and line breaks (`\n`, `\r`). A string that stops
 * being base64 after the first [threshold] bytes, or a sink that fails, leaves the payload out:
 * the string becomes what the message cache stores for it anyway (`data:<mime>;base64,`, or empty).
 */
internal class MediaExtractor(private val spool: MediaSpool, private val threshold: Int = DEFAULT_THRESHOLD) {

    private enum class State { Outside, Head, Pass, Payload, Skip }

    private val out = Buffer()
    private var state = State.Outside

    /** The last string was `"data"`, and the next value belongs to that key once a colon follows. */
    private var lastIsDataKey = false
    private var nextIsData = false
    private var valueIsData = false

    /** The start of the current string, while undecided. */
    private val head = ByteArray(threshold)
    private var headLength = 0
    private var headEscapes = false
    private var escaped = false

    private var sink: MediaSink? = null
    private var mime = ""
    private var fallback = ""
    private val chunk = ByteArray(CHUNK)
    private var chunkLength = 0
    private var padding = 0

    /** Payloads moved to the spool, and those left out because they turned out invalid. */
    var extracted = 0
        private set
    var dropped = 0
        private set

    fun write(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset) {
        var i = offset
        val end = offset + length
        while (i < end) {
            i = when (state) {
                State.Outside -> outside(bytes, i, end)
                State.Head -> head(bytes, i, end)
                State.Pass -> pass(bytes, i, end)
                State.Payload -> payload(bytes, i, end)
                State.Skip -> skip(bytes, i, end)
            }
        }
    }

    /** The document without its payloads; a cut document stays cut and fails to parse. */
    fun finish(): String {
        if (state == State.Head) out.write(head, 0, headLength)
        close()
        return out.readString()
    }

    /** Drops a payload still being written (a failed or cancelled read). */
    fun close() {
        sink?.let { runCatching { it.discard() } }
        sink = null
    }

    private fun outside(bytes: ByteArray, from: Int, end: Int): Int {
        var j = from
        while (j < end) {
            when (bytes[j]) {
                QUOTE -> {
                    out.write(bytes, from, j + 1)
                    valueIsData = nextIsData
                    nextIsData = false
                    lastIsDataKey = false
                    headLength = 0
                    headEscapes = false
                    escaped = false
                    state = State.Head
                    return j + 1
                }
                COLON -> {
                    nextIsData = lastIsDataKey
                    lastIsDataKey = false
                }
                SPACE, NEWLINE, RETURN, TAB -> Unit
                else -> {
                    nextIsData = false
                    lastIsDataKey = false
                }
            }
            j++
        }
        out.write(bytes, from, end)
        return end
    }

    private fun head(bytes: ByteArray, from: Int, end: Int): Int {
        var j = from
        while (j < end) {
            val b = bytes[j]
            if (!escaped && b == QUOTE) {
                out.write(head, 0, headLength)
                out.writeByte(QUOTE)
                lastIsDataKey = !headEscapes && headLength == DATA_KEY.size && DATA_KEY.indices.all { head[it] == DATA_KEY[it] }
                state = State.Outside
                return j + 1
            }
            if (headLength == threshold) {
                decide()
                return j
            }
            escaped = !escaped && b == BACKSLASH
            if (escaped) headEscapes = true
            head[headLength++] = b
            j++
        }
        return end
    }

    /** The string is longer than [threshold]: a payload goes to the spool, anything else is copied. */
    private fun decide() {
        val start = payloadStart()
        val opened = if (start >= 0) runCatching { spool.begin() }.getOrNull() else null
        if (opened == null) {
            out.write(head, 0, headLength)
            state = State.Pass
            return
        }
        sink = opened
        chunkLength = 0
        padding = 0
        escaped = false
        state = State.Payload
        write(head, start, headLength - start)
    }

    /** Where the base64 starts in [head]; -1 when the string is not a payload. */
    private fun payloadStart(): Int {
        if (startsWithData()) {
            var comma = -1
            for (k in DATA_PREFIX.size until minOf(headLength, MAX_HEADER)) {
                if (head[k] == COMMA) {
                    comma = k
                    break
                }
            }
            if (comma < 0) return -1
            val header = head.decodeToString(DATA_PREFIX.size, comma)
            if (!header.endsWith(";base64", ignoreCase = true)) return -1
            val type = header.substringBefore(';')
            if (!type.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "/+.-_" }) return -1
            if (!isBase64(comma + 1)) return -1
            mime = type.lowercase()
            fallback = head.decodeToString(0, comma + 1)
            return comma + 1
        }
        if (!valueIsData || !isBase64(0)) return -1
        mime = ""
        fallback = ""
        return 0
    }

    private fun startsWithData(): Boolean =
        headLength > DATA_PREFIX.size && DATA_PREFIX.indices.all { head[it] == DATA_PREFIX[it] }

    private fun isBase64(from: Int): Boolean {
        var k = from
        while (k < headLength) {
            val b = head[k]
            if (b == BACKSLASH) {
                if (k + 1 < headLength && head[k + 1] != SLASH && head[k + 1] != LETTER_N && head[k + 1] != LETTER_R) return false
                k += 2
                continue
            }
            if (!isBase64Byte(b) && b != EQUALS) return false
            k++
        }
        return true
    }

    private fun pass(bytes: ByteArray, from: Int, end: Int): Int {
        var j = from
        while (j < end) {
            val b = bytes[j]
            if (escaped) {
                escaped = false
            } else if (b == BACKSLASH) {
                escaped = true
            } else if (b == QUOTE) {
                out.write(bytes, from, j + 1)
                state = State.Outside
                return j + 1
            }
            j++
        }
        out.write(bytes, from, end)
        return end
    }

    private fun payload(bytes: ByteArray, from: Int, end: Int): Int {
        var j = from
        while (j < end) {
            val b = bytes[j]
            if (escaped) {
                escaped = false
                val kept = when (b) {
                    SLASH -> take(SLASH)
                    LETTER_N, LETTER_R -> true
                    else -> false
                }
                if (!kept) return drop(j + 1)
            } else if (b == QUOTE) {
                complete()
                return j + 1
            } else if (b == BACKSLASH) {
                escaped = true
            } else if (!take(b)) {
                return drop(j + 1)
            }
            j++
        }
        return end
    }

    private fun skip(bytes: ByteArray, from: Int, end: Int): Int {
        var j = from
        while (j < end) {
            val b = bytes[j]
            if (escaped) {
                escaped = false
            } else if (b == BACKSLASH) {
                escaped = true
            } else if (b == QUOTE) {
                out.writeByte(QUOTE)
                state = State.Outside
                return j + 1
            }
            j++
        }
        return end
    }

    private fun take(b: Byte): Boolean {
        if (b == EQUALS) {
            if (++padding > 2) return false
        } else if (padding > 0 || !isBase64Byte(b)) {
            return false
        }
        chunk[chunkLength++] = b
        return chunkLength < CHUNK || flush()
    }

    /** Decodes the base64 collected so far into the sink; false when it is not valid. */
    private fun flush(): Boolean {
        if (chunkLength == 0) return true
        if (chunkLength % 4 == 1) return false
        val decoded = try {
            DECODER.decode(chunk, 0, chunkLength)
        } catch (_: IllegalArgumentException) {
            return false
        }
        chunkLength = 0
        return runCatching { sink?.write(decoded, 0, decoded.size) }.isSuccess
    }

    private fun complete() {
        val flushed = flush()
        val current = sink
        sink = null
        val name = if (current != null && flushed) runCatching { current.commit() }.getOrNull() else null
        if (name != null) {
            out.writeString(CachedMedia.uri(mime, name))
            extracted++
        } else {
            current?.let { runCatching { it.discard() } }
            out.writeString(fallback)
            dropped++
        }
        out.writeByte(QUOTE)
        state = State.Outside
    }

    /** Leaves the payload out; the rest of the string is skipped. */
    private fun drop(next: Int): Int {
        sink?.let { runCatching { it.discard() } }
        sink = null
        out.writeString(fallback)
        dropped++
        state = State.Skip
        return next
    }

    private fun isBase64Byte(b: Byte): Boolean {
        val c = b.toInt()
        return c in 'A'.code..'Z'.code || c in 'a'.code..'z'.code || c in '0'.code..'9'.code || c == '+'.code || c == '/'.code
    }

    internal companion object {
        /** Shorter strings stay inline: small icons are not worth a file. */
        const val DEFAULT_THRESHOLD = 16 * 1024

        /** Base64 characters decoded at once; a multiple of 4. */
        private const val CHUNK = 64 * 1024

        /** Longest `data:<mime>;base64,` header. */
        private const val MAX_HEADER = 256

        private val DECODER = Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)
        private val DATA_PREFIX = "data:".encodeToByteArray()
        private val DATA_KEY = "data".encodeToByteArray()

        private const val QUOTE = '"'.code.toByte()
        private const val BACKSLASH = '\\'.code.toByte()
        private const val COLON = ':'.code.toByte()
        private const val COMMA = ','.code.toByte()
        private const val SLASH = '/'.code.toByte()
        private const val EQUALS = '='.code.toByte()
        private const val LETTER_N = 'n'.code.toByte()
        private const val LETTER_R = 'r'.code.toByte()
        private const val SPACE = ' '.code.toByte()
        private const val NEWLINE = '\n'.code.toByte()
        private const val RETURN = '\r'.code.toByte()
        private const val TAB = '\t'.code.toByte()
    }
}
