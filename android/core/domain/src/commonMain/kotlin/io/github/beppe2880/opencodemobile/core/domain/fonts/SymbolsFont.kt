package io.github.beppe2880.opencodemobile.core.domain.fonts

import kotlin.math.roundToInt

/**
 * Fits the symbols-only Nerd Font to the cell of a terminal font, like the Nerd Fonts patcher does
 * when it adds the icons to one font. In the original every glyph is a whole em wide, almost two
 * cells, and the powerline separators are as high as an em, less than a line. Fitted, each glyph is
 * exactly one cell wide: icons keep their shape and sit in the middle of the line, separators fill
 * the cell from edge to edge.
 */
object SymbolsFont {

    /** [symbols] (`SymbolsNerdFontMono-Regular.ttf`, TrueType outlines) with its glyphs fitted to [cell]. */
    fun fit(symbols: ByteArray, cell: FontCell): ByteArray {
        val font = SfntTables(symbols)
        val head = font.require("head")
        val glyf = font.require("glyf")
        val loca = GlyphIndex(font.require("loca"), long = head.i16(50) != 0)
        val glyphs = font.require("maxp").u16(4)
        val characters = CharacterMap(font.require("cmap"))
        val target = Target(cell, head.u16(18), font.require("hhea"))
        val marks = MARKS.map(characters::glyph).toSet() - 0
        val separators = SEPARATORS.map(characters::glyph).toSet() - 0

        val outlines = FontWriter(glyf.length)
        val index = FontWriter((glyphs + 1) * 4)
        val widths = FontWriter(glyphs * 4)
        for (glyph in 0 until glyphs) {
            index.u32(outlines.size)
            val start = loca.offset(glyph)
            val source = FontTable(glyf.bytes, glyf.start + start, loca.offset(glyph + 1) - start)
            // Composite glyphs (none in this font) would need their parts moved too: they stay empty.
            val left = if (source.length == 0 || source.i16(0) < 0) {
                0
            } else {
                val fit = when (glyph) {
                    in separators -> target.fill(source)
                    in marks -> target.contain(source)
                    else -> target.icon
                }
                outlines.outline(source, fit)
            }
            widths.u16(target.advance)
            widths.u16(left)
        }
        index.u32(outlines.size)

        return assemble(
            mapOf(
                "OS/2" to font.require("OS/2").copy().apply {
                    // Typographic and Windows line measures.
                    set16(68, target.ascent)
                    set16(70, -target.descent)
                    set16(72, 0)
                    set16(74, target.ascent)
                    set16(76, target.descent)
                },
                "cmap" to font.require("cmap").copy(),
                "glyf" to outlines.toByteArray(),
                "head" to head.copy().apply { set16(50, 1) },
                "hhea" to font.require("hhea").copy().apply {
                    set16(4, target.ascent)
                    set16(6, -target.descent)
                    set16(8, 0)
                    set16(10, target.advance)
                    set16(34, glyphs)
                },
                "hmtx" to widths.toByteArray(),
                "loca" to index.toByteArray(),
                "maxp" to font.require("maxp").copy(),
                "name" to font.require("name").copy(),
                // Version 3: without the names of the glyphs, 200 KB nobody reads.
                "post" to font.require("post").copy(32).apply {
                    set16(0, 3)
                    set16(2, 0)
                },
            ),
        )
    }

    /** Branch, line number, lock and column number: as big as the cell allows. */
    private val MARKS = 0xE0A0..0xE0A3

    /** Powerline separators: triangles, half circles, slants, flames, waves... */
    private val SEPARATORS = 0xE0B0..0xE0D7
}

/** Where an outline goes: scaled, then moved, in font units. */
private class Fit(val scaleX: Float, val moveX: Float, val scaleY: Float, val moveY: Float) {
    fun x(value: Int): Int = (value * scaleX + moveX).roundToInt()
    fun y(value: Int): Int = (value * scaleY + moveY).roundToInt()
}

/** The [cell] in the units of the symbols font, whose glyphs are drawn in a box of a whole em. */
private class Target(cell: FontCell, private val em: Int, hhea: FontTable) {
    val advance = (cell.advance * em).roundToInt()
    val ascent = (cell.ascent * em).roundToInt()
    val descent = (cell.descent * em).roundToInt()
    private val height = ascent + descent
    private val middle = (ascent - descent) / 2f
    private val boxTop = hhea.i16(4)
    private val boxBottom = hhea.i16(6)
    private val boxMiddle = (boxTop + boxBottom) / 2f

    val icon: Fit = run {
        val scale = minOf(advance, height).toFloat() / em
        Fit(scale, (advance - em * scale) / 2, scale, middle - boxMiddle * scale)
    }

    /** As large as fits without changing its shape. */
    fun contain(glyph: FontTable): Fit {
        val (left, bottom, right, top) = bounds(glyph)
        val scale = minOf(advance.toFloat() / (right - left), height.toFloat() / (top - bottom))
        return Fit(scale, (advance - (left + right) * scale) / 2, scale, middle - (top + bottom) / 2f * scale)
    }

    /**
     * Stretched over the whole cell. What the font draws outside of its box, to overlap the colored
     * cell beside it, stays outside of the cell; above and below it goes a little further, or
     * rounding to pixels would leave a line.
     */
    fun fill(glyph: FontTable): Fit {
        val (left, _, right, _) = bounds(glyph)
        val from = left.coerceAtLeast(0)
        val scaleX = advance.toFloat() / (right.coerceAtMost(em) - from)
        val scaleY = height * OVERLAP / (boxTop - boxBottom)
        return Fit(scaleX, -from * scaleX, scaleY, middle - boxMiddle * scaleY)
    }

    private fun bounds(glyph: FontTable): List<Int> = List(4) { glyph.i16(2 + it * 2) }

    private companion object {
        const val OVERLAP = 1.04f
    }
}

/** Writes the outline of [source] placed by [fit] and returns its left edge. */
private fun FontWriter.outline(source: FontTable, fit: Fit): Int {
    val contours = source.i16(0)
    val points = source.u16(10 + (contours - 1) * 2) + 1
    var at = 10 + contours * 2
    at += 2 + source.u16(at) // Hinting instructions, made for the old shape.

    val flags = IntArray(points)
    var point = 0
    while (point < points) {
        val flag = source.u8(at++)
        val repeat = if (flag and REPEAT != 0) source.u8(at++) else 0
        for (i in 0..repeat) flags[point++] = flag
    }
    fun coordinates(short: Int, same: Int, place: (Int) -> Int): IntArray {
        var value = 0
        return IntArray(points) { i ->
            when {
                flags[i] and short != 0 -> value += source.u8(at++).let { if (flags[i] and same != 0) it else -it }
                flags[i] and same == 0 -> {
                    value += source.i16(at)
                    at += 2
                }
            }
            place(value)
        }
    }
    val xs = coordinates(SHORT_X, SAME_X, fit::x)
    val ys = coordinates(SHORT_Y, SAME_Y, fit::y)

    u16(contours)
    u16(xs.min())
    u16(ys.min())
    u16(xs.max())
    u16(ys.max())
    for (i in 0 until contours) u16(source.u16(10 + i * 2))
    u16(0)
    fun flag(values: IntArray, i: Int, short: Int, same: Int): Int {
        val delta = values[i] - (if (i == 0) 0 else values[i - 1])
        return when {
            delta == 0 -> same
            delta in 1..255 -> short or same
            delta in -255..-1 -> short
            else -> 0
        }
    }
    for (i in 0 until points) u8((flags[i] and KEPT) or flag(xs, i, SHORT_X, SAME_X) or flag(ys, i, SHORT_Y, SAME_Y))
    for (values in listOf(xs, ys)) {
        for (i in 0 until points) {
            val delta = values[i] - (if (i == 0) 0 else values[i - 1])
            if (delta in -255..255) {
                if (delta != 0) u8(if (delta < 0) -delta else delta)
            } else {
                u16(delta)
            }
        }
    }
    while (size % 4 != 0) u8(0)
    return xs.min()
}

private const val SHORT_X = 0x02
private const val SHORT_Y = 0x04
private const val REPEAT = 0x08
private const val SAME_X = 0x10
private const val SAME_Y = 0x20

/** On the curve, and overlapping contours. */
private const val KEPT = 0x41

private fun assemble(tables: Map<String, ByteArray>): ByteArray {
    val header = 12 + tables.size * 16
    val file = FontWriter(header + tables.values.sumOf { it.size + 3 })
    val power = 31 - tables.size.countLeadingZeroBits()
    file.u32(0x00010000)
    file.u16(tables.size)
    file.u16(16 shl power)
    file.u16(power)
    file.u16(tables.size * 16 - (16 shl power))
    var offset = header
    // The directory is sorted by tag.
    val sorted = tables.entries.sortedBy { it.key }
    for ((tag, bytes) in sorted) {
        tag.forEach { file.u8(it.code) }
        file.u32(checksum(bytes))
        file.u32(offset)
        file.u32(bytes.size)
        offset += (bytes.size + 3) / 4 * 4
    }
    for ((_, bytes) in sorted) {
        file.bytes(bytes)
        while (file.size % 4 != 0) file.u8(0)
    }
    return file.toByteArray()
}

private fun checksum(bytes: ByteArray): Int {
    var sum = 0
    for (i in bytes.indices) sum += (bytes[i].toInt() and 0xFF) shl (24 - i % 4 * 8)
    return sum
}

private fun FontTable.copy(length: Int = this.length): ByteArray = bytes.copyOfRange(start, start + minOf(length, this.length))

private fun ByteArray.set16(at: Int, value: Int) {
    this[at] = (value shr 8).toByte()
    this[at + 1] = value.toByte()
}

private class FontWriter(capacity: Int) {
    private var buffer = ByteArray(maxOf(capacity, 64))
    var size = 0
        private set

    fun u8(value: Int) {
        if (size == buffer.size) buffer = buffer.copyOf(size * 2)
        buffer[size++] = value.toByte()
    }

    fun u16(value: Int) {
        u8(value shr 8)
        u8(value)
    }

    fun u32(value: Int) {
        u16(value shr 16)
        u16(value)
    }

    fun bytes(value: ByteArray) {
        if (size + value.size > buffer.size) buffer = buffer.copyOf(maxOf(buffer.size * 2, size + value.size))
        value.copyInto(buffer, size)
        size += value.size
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)
}
