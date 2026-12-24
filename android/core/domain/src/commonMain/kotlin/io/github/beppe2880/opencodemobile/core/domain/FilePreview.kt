package io.github.beppe2880.opencodemobile.core.domain

/**
 * How the file viewer shows a file, chosen from its type by [of]. The chat's gallery asks it too, so a
 * file with a preview opens in the viewer from everywhere. A new format adds its entry here, its
 * types to [of] and its content to `LocalFilePreview` in `feature:files`.
 */
enum class FilePreview(
    /** Needs the whole file on this device ([FileRepository.localCopy]), not the part [FileRepository.read] returns. */
    val wholeFile: Boolean,
) {
    /** Text, images and diffs, or a note that there is no preview. */
    Content(wholeFile = false),

    /** The pages, drawn by the system. */
    Pdf(wholeFile = true),
    ;

    companion object {
        /** The preview of a file called [name]; [mime] wins over the extension unless it says nothing. */
        fun of(name: String, mime: String = ""): FilePreview = when (typeOf(name, mime)) {
            "application/pdf", "application/x-pdf" -> Pdf
            else -> Content
        }

        /** The media type of a file without parameters, lower case; empty when unknown. */
        fun typeOf(name: String, mime: String): String =
            mime.substringBefore(';').trim().lowercase().takeUnless { it.isEmpty() || it == "application/octet-stream" }
                ?: SessionMediaIndex.mimeOf(name.substringAfterLast('/').substringAfterLast('\\'))
    }
}
