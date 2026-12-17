package io.github.beppe2880.opencodemobile.core.domain

/**
 * Downloads the public images markdown messages link to, without the credentials, cookies or
 * connection of any OpenCode server.
 */
fun interface PublicImageLoader {
    /** The encoded image at the https [url]; null when it cannot be downloaded or is too large. */
    suspend fun load(url: String): ByteArray?
}
