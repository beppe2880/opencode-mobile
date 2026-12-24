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

    /** The system player, which reads the file in pieces ([FileRepository.open]). */
    Video(wholeFile = false),
    Audio(wholeFile = false),

    /** Office and similar documents: in the system's viewer where there is one, otherwise in another app. */
    Document(wholeFile = systemShowsDocuments),

    /** Comma or tab separated text, as a table. */
    Table(wholeFile = false),

    /** What a ZIP archive holds, read from its index. */
    Archive(wholeFile = false),
    ;

    /** Read in pieces, only as much as it shows ([FileRepository.open]), however large it is. */
    val streamed: Boolean get() = !wholeFile && this != Content

    companion object {
        /** The preview of a file called [name]; [mime] wins over the extension unless it says nothing. */
        fun of(name: String, mime: String = ""): FilePreview {
            val type = typeOf(name, mime)
            return when {
                type == "application/pdf" || type == "application/x-pdf" -> Pdf
                // The type servers give to TypeScript files, from their extension.
                type == "video/mp2t" -> Content
                type.startsWith("video/") -> Video
                type.startsWith("audio/") -> Audio
                type in SessionMediaIndex.TABLE_MIMES -> Table
                type == "application/zip" || type == "application/x-zip-compressed" -> Archive
                SessionMediaIndex.isDocument(type) -> Document
                else -> Content
            }
        }

        /** The media type of a file without parameters, lower case; empty when unknown. */
        fun typeOf(name: String, mime: String): String =
            mime.substringBefore(';').trim().lowercase().takeUnless { it.isEmpty() || it == "application/octet-stream" }
                ?: SessionMediaIndex.mimeOf(name.substringAfterLast('/').substringAfterLast('\\'))
    }
}
