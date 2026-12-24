package io.github.beppe2880.opencodemobile.core.domain

/**
 * A file read in pieces from any position, so a long video plays without being downloaded or
 * held in memory whole.
 */
interface FileReader {
    /** Size of the whole file in bytes. */
    val size: Long

    /** The media type, without parameters; empty when not known. */
    val mime: String

    /**
     * Up to [maxBytes] from [position]; empty only at the end of the file. Fails with
     * [OpenCodeError], also when the file changed since it was opened.
     */
    suspend fun read(position: Long, maxBytes: Int): ByteArray
}
