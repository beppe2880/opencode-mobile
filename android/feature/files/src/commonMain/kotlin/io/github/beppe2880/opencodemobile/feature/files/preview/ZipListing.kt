package io.github.beppe2880.opencodemobile.feature.files.preview

import io.github.beppe2880.opencodemobile.core.domain.FileReader

/** One file or folder of a ZIP archive; [path] as the archive writes it, without a final slash. */
data class ZipEntry(val path: String, val size: Long, val isDirectory: Boolean, val encrypted: Boolean)

/** The entries of an archive, in its order; [total] counts them all, [entries] may be only the first ones. */
data class ZipListing(val entries: List<ZipEntry>, val total: Long)

/** The file is not a ZIP archive, or its index is damaged. */
internal class DamagedZipException : Exception("Not a readable ZIP archive")

/**
 * Lists a ZIP archive from the index at its end: nothing is extracted, and only the index is read,
 * whatever the size of the archive.
 */
internal suspend fun readZipListing(reader: FileReader): ZipListing {
    val tailSize = minOf(reader.size, MAX_TAIL).toInt()
    val tailStart = reader.size - tailSize
    val tail = reader.readFully(tailStart, tailSize)
    val end = (tail.size - END_SIZE downTo 0).firstOrNull { tail.u32(it) == END_SIGNATURE && it + END_SIZE + tail.u16(it + 20) <= tail.size }
        ?: throw DamagedZipException()
    var total = tail.u16(end + 10).toLong()
    var size = tail.u32(end + 12)
    var offset = tail.u32(end + 16)
    if (total == 0xFFFFL || size == 0xFFFFFFFFL || offset == 0xFFFFFFFFL) {
        // ZIP64: the real numbers are in a record that a locator, just before the end, points to.
        val locator = end - LOCATOR_SIZE
        if (locator >= 0 && tail.u32(locator) == LOCATOR_SIGNATURE) {
            val record = reader.readFully(tail.u64(locator + 8), END64_SIZE)
            if (record.u32(0) != END64_SIGNATURE) throw DamagedZipException()
            total = record.u64(32)
            size = record.u64(40)
            offset = record.u64(48)
        }
    }
    if (size < 0 || offset < 0 || total < 0 || offset > reader.size - size) throw DamagedZipException()
    val index = reader.readFully(offset, minOf(size, MAX_INDEX_BYTES).toInt())
    return ZipListing(parseIndex(index, cut = size > index.size, total), total)
}

private fun parseIndex(index: ByteArray, cut: Boolean, total: Long): List<ZipEntry> {
    val entries = ArrayList<ZipEntry>()
    var at = 0
    while (entries.size < minOf(total, MAX_ENTRIES)) {
        if (at + HEADER_SIZE > index.size) {
            if (cut) break else throw DamagedZipException()
        }
        if (index.u32(at) != HEADER_SIGNATURE) throw DamagedZipException()
        val flags = index.u16(at + 8)
        val nameLength = index.u16(at + 28)
        val extraLength = index.u16(at + 30)
        val nameAt = at + HEADER_SIZE
        val next = nameAt + nameLength + extraLength + index.u16(at + 32)
        if (next > index.size) {
            if (cut) break else throw DamagedZipException()
        }
        val name = index.decodeToString(nameAt, nameAt + nameLength).replace('\\', '/')
        var size = index.u32(at + 24)
        if (size == 0xFFFFFFFFL) size = zip64Size(index, nameAt + nameLength, extraLength) ?: size
        entries += ZipEntry(name.trimEnd('/'), size, isDirectory = name.endsWith('/'), encrypted = flags and 1 != 0)
        at = next
    }
    return entries
}

/** The uncompressed size comes first in the ZIP64 extra field. */
private fun zip64Size(bytes: ByteArray, start: Int, length: Int): Long? {
    var at = start
    while (at + 4 <= start + length) {
        val size = bytes.u16(at + 2)
        if (bytes.u16(at) == 1 && size >= 8 && at + 4 + size <= start + length) return bytes.u64(at + 4).takeIf { it >= 0 }
        at += 4 + size
    }
    return null
}

private suspend fun FileReader.readFully(position: Long, count: Int): ByteArray {
    if (position < 0 || position + count > size) throw DamagedZipException()
    val out = ByteArray(count)
    var done = 0
    while (done < count) {
        val piece = read(position + done, minOf(count - done, PIECE_BYTES))
        if (piece.isEmpty()) throw DamagedZipException()
        piece.copyInto(out, done)
        done += piece.size
    }
    return out
}

private fun ByteArray.u16(at: Int): Int = (this[at].toInt() and 0xFF) or ((this[at + 1].toInt() and 0xFF) shl 8)
private fun ByteArray.u32(at: Int): Long = u16(at).toLong() or (u16(at + 2).toLong() shl 16)
private fun ByteArray.u64(at: Int): Long = u32(at) or (u32(at + 4) shl 32)

private const val END_SIGNATURE = 0x06054b50L
private const val END_SIZE = 22
private const val END64_SIGNATURE = 0x06064b50L
private const val END64_SIZE = 56
private const val LOCATOR_SIGNATURE = 0x07064b50L
private const val LOCATOR_SIZE = 20
private const val HEADER_SIGNATURE = 0x02014b50L
private const val HEADER_SIZE = 46

/** The end record with the longest comment, and the ZIP64 locator before it. */
private const val MAX_TAIL = 65_535L + END_SIZE + LOCATOR_SIZE
private const val MAX_INDEX_BYTES = 4L * 1024 * 1024
private const val MAX_ENTRIES = 10_000L
private const val PIECE_BYTES = 1024 * 1024
