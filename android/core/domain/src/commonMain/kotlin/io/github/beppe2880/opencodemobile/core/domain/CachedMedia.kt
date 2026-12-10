package io.github.beppe2880.opencodemobile.core.domain

/**
 * A media payload (an image a tool read, a pasted photo) kept as a file in the app's media
 * cache instead of inline in its message: `ocmedia:<mime>,<location>`. Messages loaded from the
 * server carry the file name as location; transcripts get the absolute path of a file that is
 * still cached, so the UI decodes it from disk. The mime may be empty when the message names it
 * elsewhere (prompt attachments).
 */
object CachedMedia {
    const val SCHEME = "ocmedia:"

    fun uri(mime: String, location: String): String = "$SCHEME$mime,$location"

    fun isCached(uri: String?): Boolean = uri != null && uri.startsWith(SCHEME)

    /** The media type before the comma; empty when not known. */
    fun mime(uri: String): String = uri.substring(SCHEME.length).substringBefore(',')

    /** The file name or path after the comma. */
    fun location(uri: String): String = uri.substringAfter(',')

    /** Decoded size in bytes, the suffix of the file name (`<hash>-<size>`); null when unknown. */
    fun size(uri: String): Long? = location(uri).substringAfterLast('/').substringAfterLast('-', "").toLongOrNull()
}
