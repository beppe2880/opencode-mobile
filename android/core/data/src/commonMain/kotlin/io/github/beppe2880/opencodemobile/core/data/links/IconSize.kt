package io.github.beppe2880.opencodemobile.core.data.links

/** Pixels of the longer side of the largest picture in a PNG, ICO, JPEG or WebP; 0 when [bytes] are none of them. */
internal fun iconSide(bytes: ByteArray): Int {
    fun at(index: Int) = if (index < bytes.size) bytes[index].toInt() and 0xFF else 0
    fun big(index: Int, size: Int) = (0 until size).fold(0) { value, i -> (value shl 8) or at(index + i) }
    fun small(index: Int, size: Int) = (size - 1 downTo 0).fold(0) { value, i -> (value shl 8) or at(index + i) }
    fun has(text: String, index: Int) = text.indices.all { at(index + it) == text[it].code }
    return when {
        bytes.size < 22 -> 0
        has("PNG", 1) -> maxOf(big(16, 4), big(20, 4))
        small(0, 4) == ICO -> (0 until minOf(small(4, 2), MAX_IMAGES)).maxOfOrNull { image ->
            val entry = 6 + image * 16
            maxOf(at(entry).let { if (it == 0) 256 else it }, at(entry + 1).let { if (it == 0) 256 else it })
        } ?: 0
        has("RIFF", 0) && has("WEBP", 8) -> when {
            has("VP8X", 12) -> maxOf(small(24, 3), small(27, 3)) + 1
            has("VP8L", 12) -> small(21, 4).let { maxOf(it and 0x3FFF, (it shr 14) and 0x3FFF) + 1 }
            else -> maxOf(small(26, 2) and 0x3FFF, small(28, 2) and 0x3FFF)
        }
        at(0) == 0xFF && at(1) == 0xD8 -> jpegSide(::big, bytes.size)
        else -> 0
    }
}

private fun jpegSide(big: (Int, Int) -> Int, size: Int): Int {
    var index = 2
    while (index + 9 < size) {
        val marker = big(index, 2)
        // Start of frame, but for the tables that share its range (C4, C8, CC).
        if (marker in 0xFFC0..0xFFCF && marker != 0xFFC4 && marker != 0xFFC8 && marker != 0xFFCC) return maxOf(big(index + 5, 2), big(index + 7, 2))
        if (marker shr 8 != 0xFF) return 0
        index += 2 + big(index + 2, 2)
    }
    return 0
}

private const val ICO = 0x00010000
private const val MAX_IMAGES = 64
