package io.github.beppe2880.opencodemobile.core.domain.fonts

/** The box a monospace font gives each character, in ems: [descent] is how far it goes below the baseline. */
data class FontCell(val advance: Float, val ascent: Float, val descent: Float) {
    /** Whether these are the measures of a real font, not of a broken one. */
    val plausible: Boolean get() = advance in 0.2f..2f && ascent in 0.2f..4f && descent in 0f..2f

    companion object {
        /** The monospace fonts of Android and iOS, which the app cannot read. */
        val Default = FontCell(advance = 0.6f, ascent = 0.93f, descent = 0.24f)
    }
}

/** What the app needs to know of a font file. */
data class FontInfo(
    /** The name the font gives itself; null without a readable one. */
    val name: String?,
    /** Every ASCII character is as wide as the others, so columns line up. */
    val monospaced: Boolean,
    val cell: FontCell,
)

/** Why a file cannot be used as the terminal font. */
enum class FontProblem {
    /** Larger than [FontFile.MAX_BYTES]. */
    TooLarge,

    /** Not a TrueType or OpenType font, or a damaged one. */
    Unsupported,

    /** A font without letters, such as one of icons only. */
    NoLetters,

    /** The file could not be read, or its copy could not be saved. */
    Unreadable,
}

class FontException(val problem: FontProblem) : Exception("Unusable font: $problem")

/** Checks `.ttf` and `.otf` files before the system or a web view gets to draw them. */
object FontFile {
    /** A font crosses to the terminal's web view as text, all in memory: patched fonts take 2-5 MB. */
    const val MAX_BYTES = 10 * 1024 * 1024

    /** Reads [bytes] as a font; fails with a [FontException]. */
    fun inspect(bytes: ByteArray): Result<FontInfo> = when {
        bytes.size > MAX_BYTES -> Result.failure(FontException(FontProblem.TooLarge))
        else -> try {
            Result.success(read(SfntTables(bytes)))
        } catch (e: FontException) {
            Result.failure(e)
        } catch (_: IndexOutOfBoundsException) {
            Result.failure(FontException(FontProblem.Unsupported))
        }
    }

    private fun read(font: SfntTables): FontInfo {
        val head = font.require("head")
        val hhea = font.require("hhea")
        val hmtx = font.require("hmtx")
        val glyphs = font.require("maxp").u16(4)
        val unitsPerEm = head.u16(18)
        val metrics = hhea.u16(34)
        supported(head.u32(12) == HEAD_MAGIC && unitsPerEm in 16..16384 && glyphs > 0 && metrics in 1..glyphs)
        supported(hmtx.length >= metrics * 4)
        checkOutlines(font, head, glyphs)

        val characters = CharacterMap(font.require("cmap"))
        fun advance(char: Int): Int? = characters.glyph(char).takeIf { it in 1 until glyphs }?.let { hmtx.u16(minOf(it, metrics - 1) * 4) }
        val letter = advance('M'.code) ?: throw FontException(FontProblem.NoLetters)
        // Browsers take the height of a line from OS/2 when the font asks for it (bit 7), else from hhea.
        val os2 = font["OS/2"]?.takeIf { it.length >= 78 && it.u16(62) and USE_TYPO_METRICS != 0 }
        val line = os2 ?: hhea
        val at = if (os2 != null) 68 else 4
        // The gap between lines is split above and below the text.
        val gap = line.i16(at + 4).coerceAtLeast(0) / 2f
        val cell = FontCell(
            advance = letter.toFloat() / unitsPerEm,
            ascent = (line.i16(at) + gap) / unitsPerEm,
            descent = (gap - line.i16(at + 2)) / unitsPerEm,
        )
        supported(cell.plausible)
        return FontInfo(name = font["name"]?.let(::fontName), monospaced = (0x20..0x7E).all { advance(it) == letter }, cell = cell)
    }

    /** The outlines are there and, for TrueType, the index of glyphs stays inside them. */
    private fun checkOutlines(font: SfntTables, head: FontTable, glyphs: Int) {
        val glyf = font["glyf"]
        if (glyf == null) return supported(font["CFF "] != null || font["CFF2"] != null)
        val loca = GlyphIndex(font.require("loca"), long = head.i16(50) != 0)
        var previous = 0
        for (glyph in 0..glyphs) {
            val offset = loca.offset(glyph)
            supported(offset in previous..glyf.length)
            previous = offset
        }
    }

    private fun supported(condition: Boolean) {
        if (!condition) throw FontException(FontProblem.Unsupported)
    }

    private const val USE_TYPO_METRICS = 0x80
    private const val HEAD_MAGIC = 0x5F0F3CF5L
}

/** Big-endian reads inside one table of a font; outside of it they fail with [IndexOutOfBoundsException]. */
internal class FontTable(val bytes: ByteArray, val start: Int, val length: Int) {
    fun u8(at: Int): Int {
        if (at !in 0 until length) throw IndexOutOfBoundsException("$at of $length")
        return bytes[start + at].toInt() and 0xFF
    }

    fun u16(at: Int): Int = (u8(at) shl 8) or u8(at + 1)
    fun i16(at: Int): Int = u16(at).toShort().toInt()
    fun u32(at: Int): Long = (u16(at).toLong() shl 16) or u16(at + 2).toLong()

    /** A 32-bit offset or count; values no table can hold are out of bounds. */
    fun offset(at: Int): Int = u32(at).let { if (it <= length) it.toInt() else throw IndexOutOfBoundsException("$it of $length") }
}

/** The directory of tables of a TrueType or OpenType file. */
internal class SfntTables(bytes: ByteArray) {
    private val tables: Map<String, FontTable>

    init {
        val file = FontTable(bytes, 0, bytes.size)
        if (bytes.size < 12 || file.u32(0) !in VERSIONS) throw FontException(FontProblem.Unsupported)
        tables = (0 until file.u16(4)).associate { i ->
            val entry = 12 + i * 16
            val tag = (0 until 4).map { file.u8(entry + it).toChar() }.joinToString("")
            val start = file.u32(entry + 8)
            val length = file.u32(entry + 12)
            if (start + length > bytes.size) throw FontException(FontProblem.Unsupported)
            tag to FontTable(bytes, start.toInt(), length.toInt())
        }
    }

    operator fun get(tag: String): FontTable? = tables[tag]

    fun require(tag: String): FontTable = tables[tag] ?: throw FontException(FontProblem.Unsupported)

    private companion object {
        /** TrueType (1.0 and Apple's "true") and "OTTO", OpenType with CFF outlines. */
        val VERSIONS = setOf(0x00010000L, 0x74727565L, 0x4F54544FL)
    }
}

/** The `loca` table: where each glyph starts in `glyf`. */
internal class GlyphIndex(private val loca: FontTable, private val long: Boolean) {
    fun offset(glyph: Int): Int = if (long) loca.u32(glyph * 4).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() else loca.u16(glyph * 2) * 2
}

/** The Unicode character map of a font (`cmap` formats 4 and 12, which every current font has). */
internal class CharacterMap(cmap: FontTable) {
    private val table: FontTable
    private val format: Int

    init {
        val found = (0 until cmap.u16(2)).mapNotNull { i ->
            val entry = 4 + i * 8
            val unicode = when (cmap.u16(entry)) {
                0 -> true
                3 -> cmap.u16(entry + 2) in setOf(1, 10)
                else -> false
            }
            val start = cmap.offset(entry + 4)
            FontTable(cmap.bytes, cmap.start + start, cmap.length - start).takeIf { unicode && it.u16(0) in setOf(4, 12) }
        }
        // Format 12 also has the characters above U+FFFF.
        table = found.maxByOrNull { it.u16(0) } ?: throw FontException(FontProblem.Unsupported)
        format = table.u16(0)
    }

    /** The glyph of [char], 0 when the font has none. */
    fun glyph(char: Int): Int = if (format == 12) segmented(char) else compact(char)

    private fun segmented(char: Int): Int {
        var low = 0
        var high = table.offset(12) - 1
        while (low <= high) {
            val middle = (low + high) / 2
            val group = 16 + middle * 12
            when {
                char < table.u32(group) -> high = middle - 1
                char > table.u32(group + 4) -> low = middle + 1
                else -> return (table.u32(group + 8) + char - table.u32(group)).toInt()
            }
        }
        return 0
    }

    private fun compact(char: Int): Int {
        if (char > 0xFFFF) return 0
        val segments = table.u16(6) / 2
        val segment = (0 until segments).firstOrNull { char <= table.u16(14 + it * 2) } ?: return 0
        val starts = 16 + segments * 2
        val start = table.u16(starts + segment * 2)
        if (char < start) return 0
        val delta = table.u16(starts + (segments + segment) * 2)
        val rangeAt = starts + (segments * 2 + segment) * 2
        val range = table.u16(rangeAt)
        if (range == 0) return (char + delta) and 0xFFFF
        val glyph = table.u16(rangeAt + range + (char - start) * 2)
        return if (glyph == 0) 0 else (glyph + delta) and 0xFFFF
    }
}

/** The full name of a font, e.g. "Hack Nerd Font Mono", without the "Regular" of its style. */
private fun fontName(table: FontTable): String? = try {
    val storage = table.u16(4)
    (0 until table.u16(2)).mapNotNull { i ->
        val entry = 6 + i * 12
        val platform = table.u16(entry)
        val rank = NAME_IDS.indexOf(table.u16(entry + 6))
        if (rank < 0 || platform !in setOf(1, 3)) return@mapNotNull null
        val length = table.u16(entry + 8)
        val start = storage + table.u16(entry + 10)
        val text = if (platform == 3) {
            (0 until length / 2).map { table.u16(start + it * 2).toChar() }.joinToString("")
        } else {
            (0 until length).map { table.u8(start + it).toChar() }.joinToString("")
        }
        // English first (0x409 on Windows, 0 on the Mac), as other languages may use another script.
        val english = table.u16(entry + 4) == (if (platform == 3) 0x409 else 0)
        Triple(rank * 2 + (if (english) 0 else 1), platform, text)
    }.sortedWith(compareBy({ it.first }, { -it.second })).firstNotNullOfOrNull { (_, _, text) ->
        text.filterNot { it.isISOControl() }.trim().removeSuffix(" Regular").take(MAX_NAME).takeIf { it.isNotBlank() }
    }
} catch (_: IndexOutOfBoundsException) {
    null
}

/** Full name, then the family. */
private val NAME_IDS = listOf(4, 16, 1)
private const val MAX_NAME = 60
