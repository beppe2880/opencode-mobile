package io.github.beppe2880.opencodemobile.core.network

/**
 * Where [MediaExtractor] puts the payloads it takes out of a message page, decoded. Calls block
 * on file IO; the extractor runs on [kotlinx.coroutines.Dispatchers.IO].
 */
interface MediaSpool {
    /** Starts one payload. */
    fun begin(): MediaSink
}

/** One payload being written. Exactly one of [commit] and [discard] ends it. */
interface MediaSink {
    fun write(bytes: ByteArray, offset: Int, length: Int)

    /** Keeps the payload and returns the name messages refer to it by (`[0-9a-z-]` only). */
    fun commit(): String

    fun discard()
}
