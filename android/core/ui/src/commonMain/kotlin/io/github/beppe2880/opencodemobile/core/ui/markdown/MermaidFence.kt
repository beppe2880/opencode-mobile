package io.github.beppe2880.opencodemobile.core.ui.markdown

/** A fenced code block in Mermaid: its [source] without the fences, [closed] once its closing fence has arrived. */
internal data class MermaidFence(val source: String, val closed: Boolean) {
    /** The diagram type, the first word of the definition (`flowchart`, `sequenceDiagram`, ...). */
    val type: String
        get() {
            var frontMatter = false
            for (line in source.lineSequence().map { it.trim() }) {
                when {
                    line == "---" -> frontMatter = !frontMatter
                    frontMatter || line.isEmpty() || line.startsWith("%%") -> Unit
                    else -> return line.substringBefore(' ').substringBefore(':')
                }
            }
            return ""
        }
}

private val MERMAID_LANGUAGES = setOf("mermaid", "mmd")

/**
 * The Mermaid diagram of a fenced code block, from its text as written in the markdown; null when
 * the fence is in another language. A fence still streaming has no closing line yet.
 */
internal fun mermaidFenceOf(fence: String): MermaidFence? =
    fencedBlockOf(fence)?.takeIf { it.language in MERMAID_LANGUAGES }?.let { MermaidFence(it.source, it.closed) }

/** A fenced code block: its [language] in lower case, its [source] without the fences, [closed] once its closing fence has arrived. */
internal data class FencedBlock(val language: String, val source: String, val closed: Boolean)

/** The parts of a fenced code block, from its text as written in the markdown; null when it is not one. */
internal fun fencedBlockOf(fence: String): FencedBlock? {
    val lines = fence.trimEnd('\n', '\r').lines()
    val first = lines.firstOrNull() ?: return null
    val indent = first.length - first.trimStart(' ').length
    if (indent > 3) return null
    val opening = first.substring(indent)
    val marker = opening.firstOrNull()?.takeIf { it == '`' || it == '~' } ?: return null
    val length = opening.takeWhile { it == marker }.length
    if (length < 3) return null
    val language = opening.substring(length).trim().substringBefore(' ').substringBefore('{').lowercase()
    val body = lines.drop(1)
    val last = body.lastOrNull()?.trim()
    val closed = last != null && last.length >= length && last.all { it == marker }
    val content = if (closed) body.dropLast(1) else body
    val source = content.joinToString("\n") { line -> line.drop(minOf(indent, line.length - line.trimStart(' ').length)) }
    return FencedBlock(language, source.trimEnd(), closed)
}

/** What a Mermaid block shows. */
internal enum class MermaidView {
    /** The fence is still streaming: its code, as any other block. */
    Streaming,

    /** Complete and being rendered: its code until the diagram is ready. */
    Rendering,
    Diagram,

    /** The diagram is ready and the code was chosen instead. */
    Code,

    /** Mermaid rejected the source: its code. */
    Failed,
}

/** [rendered] is null while the diagram is rendering, then whether it could be. */
internal fun mermaidView(closed: Boolean, showCode: Boolean, rendered: Boolean?): MermaidView = when {
    !closed -> MermaidView.Streaming
    rendered == null -> MermaidView.Rendering
    !rendered -> MermaidView.Failed
    showCode -> MermaidView.Code
    else -> MermaidView.Diagram
}
