package io.github.beppe2880.opencodemobile.core.domain.fonts

/** A minimal TrueType font with empty glyphs for the printable ASCII characters. */
internal fun testFont(
    name: String = "Test Mono Regular",
    widthOf: (Char) -> Int = { 600 },
    first: Char = ' ',
    replace: Map<String, ByteArray?> = emptyMap(),
): ByteArray {
    val characters = first..'~'
    val glyphs = characters.count() + 1
    val title = name.encodeToByteArray()
    val tables = mapOf(
        "cmap" to words(0, 1, 3, 1, 0, 12) + words(4, 32, 0, 4, 0, 0, 0, '~'.code, 0xFFFF, 0, first.code, 0xFFFF, (1 - first.code) and 0xFFFF, 1, 0, 0),
        "glyf" to ByteArray(4),
        "head" to words(1, 0, 0, 0, 0, 0, 0x5F0F, 0x3CF5, 0, 1000) + ByteArray(34),
        "hhea" to words(1, 0, 900, -200, 100) + ByteArray(24) + words(glyphs),
        "hmtx" to characters.fold(words(500, 0)) { all, char -> all + words(widthOf(char), 0) },
        "loca" to ByteArray((glyphs + 1) * 2),
        "maxp" to words(1, 0, glyphs) + ByteArray(26),
        "name" to words(0, 1, 18, 1, 0, 0, 4, title.size, 0) + title,
    ).toMutableMap()
    replace.forEach { (tag, bytes) -> if (bytes == null) tables -= tag else tables[tag] = bytes }
    var offset = 12 + tables.size * 16
    var directory = words(1, 0, tables.size, 0, 0, 0)
    var body = ByteArray(0)
    tables.forEach { (tag, bytes) ->
        directory += tag.encodeToByteArray() + words(0, 0, offset shr 16, offset, bytes.size shr 16, bytes.size)
        body += bytes
        offset += bytes.size
    }
    return directory + body
}

internal fun words(vararg values: Int): ByteArray = ByteArray(values.size * 2) { i -> (values[i / 2] shr (if (i % 2 == 0) 8 else 0)).toByte() }
