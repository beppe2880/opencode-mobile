package io.github.beppe2880.opencodemobile.feature.chat

/**
 * A file to open in the read-only viewer: [path] is absolute or relative to the session folder
 * [directory]. [content] is the [io.github.beppe2880.opencodemobile.core.domain.CachedMedia] URI of a
 * file already on the device; [path] may then be blank, and [name] says how to call it.
 */
data class ViewedFile(val directory: String, val path: String, val content: String? = null, val name: String? = null)
