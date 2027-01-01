package io.github.beppe2880.opencodemobile.feature.chat

import kotlin.io.encoding.Base64

private const val MAX_HEADER = 64 * 1024
private const val MAX_DEPTH = 4

/**
 * The page inside a web archive (`.mht`, what browsers save as "single file"), as light HTML with
 * its text, headings, tables and links. The archive also holds images and style sheets, and the
 * page alone can be ten times longer than what it says. Null when [bytes] are not an archive, or
 * when its page cannot be read.
 */
internal fun webArchivePage(bytes: ByteArray): String? {
    val head = bytes.latin1(0, minOf(bytes.size, MAX_HEADER))
    // Cheap check first: most files are not archives.
    if (!head.contains("multipart/related", ignoreCase = true)) return null
    val root = MimePart.parse(head, bytes.size) ?: return null
    if ("mime-version" !in root.headers || root.type != "multipart/related") return null
    val raw = bytes.latin1()
    val page = findPage(raw.substring(root.bodyStart), root, 0) ?: return null
    val light = lightHtml(page)
    if (light.replace(TAG, "").isBlank()) return null
    val source = root.headers["snapshot-content-location"]?.takeIf { it.startsWith("http") }?.replace("--", "%2D%2D")
    val note = "Page of a saved web archive, without its images and styles." + source?.let { " Source: $it" }.orEmpty()
    return "<!-- $note -->\n$light"
}

private val TAG = Regex("<[^>]*>")

private class MimePart(val headers: Map<String, String>, val bodyStart: Int) {
    private val contentType = headers["content-type"].orEmpty()
    val type = contentType.substringBefore(';').trim().lowercase()

    fun parameter(name: String): String? =
        Regex("""(?:^|;)\s*$name\s*=\s*(?:"([^"]*)"|([^;\s]+))""", RegexOption.IGNORE_CASE).find(contentType)
            ?.let { match -> match.groupValues[1].ifEmpty { match.groupValues[2] } }
            ?.takeIf { it.isNotEmpty() }

    companion object {
        /** The headers at the start of [text]; null when it does not start with headers. */
        fun parse(text: String, size: Int = text.length): MimePart? {
            val headers = mutableMapOf<String, String>()
            var last: String? = null
            var at = 0
            while (at < text.length) {
                val end = text.indexOf('\n', at).let { if (it < 0) text.length else it }
                val line = text.substring(at, end).trimEnd('\r')
                at = end + 1
                if (line.isEmpty()) return MimePart(headers, minOf(at, size))
                if (line[0] == ' ' || line[0] == '\t') {
                    val name = last ?: return null
                    headers[name] = headers.getValue(name) + " " + line.trim()
                } else {
                    val colon = line.indexOf(':')
                    if (colon <= 0) return null
                    val name = line.substring(0, colon).trim().lowercase()
                    last = name
                    headers[name] = line.substring(colon + 1).trim()
                }
            }
            return null
        }
    }
}

/** The first HTML document among the parts of [body], which may hold parts of their own. */
private fun findPage(body: String, part: MimePart, depth: Int): String? {
    val marker = "--" + (part.parameter("boundary") ?: return null)
    var start = nextMarker(body, marker, 0)
    while (start >= 0) {
        val from = body.indexOf('\n', start) + 1
        if (from == 0 || body.startsWith("--", start + marker.length)) return null
        val next = nextMarker(body, marker, from)
        val content = body.substring(from, if (next < 0) body.length else next)
        MimePart.parse(content.take(MAX_HEADER), content.length)?.let { inner ->
            val inside = content.substring(inner.bodyStart)
            when {
                inner.type == "text/html" || inner.type == "application/xhtml+xml" -> return decodePart(inside, inner)
                inner.type.startsWith("multipart/") && depth < MAX_DEPTH -> findPage(inside, inner, depth + 1)?.let { return it }
            }
        }
        start = next
    }
    return null
}

/** Where [marker] starts a line at or after [from]; -1 when it does not. */
private fun nextMarker(body: String, marker: String, from: Int): Int {
    var at = body.indexOf(marker, from)
    while (at > 0 && body[at - 1] != '\n') at = body.indexOf(marker, at + 1)
    return at
}

private fun decodePart(content: String, part: MimePart): String? {
    val bytes = when (part.headers["content-transfer-encoding"]?.trim()?.lowercase()) {
        "base64" -> try {
            Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(content.filterNot { it.isWhitespace() })
        } catch (_: IllegalArgumentException) {
            return null
        }
        "quoted-printable" -> quotedPrintable(content)
        else -> content.toBytes()
    }
    return decodeText(bytes, part.parameter("charset"))
}

private fun String.toBytes() = ByteArray(length) { this[it].code.toByte() }

private fun quotedPrintable(text: String): ByteArray {
    val out = ByteArray(text.length)
    var size = 0
    var at = 0
    while (at < text.length) {
        val c = text[at]
        if (c == '=') {
            val lineEnd = when {
                text.startsWith("\r\n", at + 1) -> 3
                text.startsWith("\n", at + 1) -> 2
                else -> 0
            }
            if (lineEnd > 0) {
                at += lineEnd
                continue
            }
            val code = if (at + 2 < text.length) text.substring(at + 1, at + 3).toIntOrNull(16) else null
            if (code != null) {
                out[size++] = code.toByte()
                at += 3
                continue
            }
        }
        out[size++] = c.code.toByte()
        at++
    }
    return out.copyOf(size)
}

/** Left out with everything inside them. */
private val DROPPED = setOf("script", "style", "svg", "noscript", "iframe", "object")

/** Kept, because they say something about the text; other tags go and leave their content. */
private val KEPT = setOf(
    "html", "head", "title", "body", "h1", "h2", "h3", "h4", "h5", "h6", "p", "br", "hr", "a", "img", "ul", "ol", "li", "dl", "dt", "dd",
    "table", "caption", "thead", "tbody", "tfoot", "tr", "th", "td", "pre", "code", "kbd", "blockquote", "q", "figcaption",
    "strong", "b", "em", "i", "u", "s", "del", "ins", "sub", "sup", "mark", "time",
)

/** Removed without breaking the line they are in. */
private val INLINE = setOf("span", "font", "label", "small", "abbr", "cite", "bdi", "bdo", "wbr", "ruby", "rt", "rp")
private val KEPT_ATTRIBUTES = setOf("href", "src", "alt", "title", "colspan", "rowspan")
private val ATTRIBUTE = Regex("""([A-Za-z_:][\w:.-]*)\s*=\s*("[^"]*"|'[^']*'|[^\s"'>]+)""")
private val ARIA_HIDDEN = Regex("""\saria-hidden\s*=\s*["']?true""", RegexOption.IGNORE_CASE)
private val EMBEDDED = listOf("data:", "cid:", "blob:", "javascript:")

/** [html] without scripts, styles, drawings, layout tags and most attributes. */
internal fun lightHtml(html: String): String {
    val out = StringBuilder()
    var at = 0
    var pre = 0
    while (at < html.length) {
        val open = html.indexOf('<', at).let { if (it < 0) html.length else it }
        out.appendText(html, at, open, pre > 0)
        if (open == html.length) break
        if (html.startsWith("<!--", open)) {
            at = html.after("-->", open + 4)
            continue
        }
        val next = html.getOrNull(open + 1)
        if (next == '!' || next == '?') {
            at = html.after(">", open)
            continue
        }
        val closing = next == '/'
        val nameStart = if (closing) open + 2 else open + 1
        if (html.getOrNull(nameStart)?.isLetter() != true) {
            out.append('<')
            at = open + 1
            continue
        }
        var nameEnd = nameStart
        while (nameEnd < html.length && (html[nameEnd].isLetterOrDigit() || html[nameEnd] == '-' || html[nameEnd] == ':')) nameEnd++
        val name = html.substring(nameStart, nameEnd).lowercase()
        val end = tagEnd(html, nameEnd)
        at = minOf(end + 1, html.length)
        val selfClosing = html.getOrNull(end - 1) == '/'
        when {
            name in DROPPED -> if (!closing && !selfClosing) {
                val close = html.indexOf("</$name", at, ignoreCase = true)
                at = if (close < 0) html.length else html.after(">", close)
            }
            // Decorations inside a line, such as icon letters. A whole block can be marked too, while a dialog covers it.
            name in INLINE && !closing && !selfClosing && ARIA_HIDDEN.containsMatchIn(html.substring(nameEnd, minOf(end, html.length))) ->
                at = elementEnd(html, name, at)
            name in KEPT -> {
                if (name == "pre") pre = (pre + if (closing) -1 else 1).coerceAtLeast(0)
                if (closing) out.append("</").append(name).append('>') else out.appendTag(name, html.substring(nameEnd, minOf(end, html.length)))
            }
            name !in INLINE -> out.appendBreak()
        }
    }
    return out.toString().trim()
}

private fun String.after(text: String, from: Int): Int = indexOf(text, from).let { if (it < 0) length else it + text.length }

/** The `>` that ends the tag whose attributes start at [from], skipping the ones inside quotes. */
private fun tagEnd(html: String, from: Int): Int {
    var quote: Char? = null
    for (i in from until html.length) {
        val c = html[i]
        when {
            quote != null -> if (c == quote) quote = null
            (c == '"' || c == '\'') && html[i - 1].let { it == '=' || it.isWhitespace() } -> quote = c
            c == '>' -> return i
        }
    }
    return html.length
}

/** The end of the element [name] whose content starts at [from], past the ones of the same name inside it. */
private fun elementEnd(html: String, name: String, from: Int): Int {
    var depth = 1
    var at = from
    while (at < html.length) {
        val open = html.indexOf('<', at)
        if (open < 0) break
        val closing = html.startsWith("</$name", open, ignoreCase = true)
        val opening = html.startsWith("<$name", open, ignoreCase = true)
        val after = open + name.length + if (closing) 2 else 1
        if ((closing || opening) && html.getOrNull(after)?.isLetterOrDigit() != true) {
            val end = tagEnd(html, after)
            depth += if (closing) -1 else 1
            if (depth == 0) return minOf(end + 1, html.length)
            at = end + 1
        } else {
            at = open + 1
        }
    }
    // Never closed: nothing is left out rather than the rest of the page.
    return from
}

private fun StringBuilder.appendTag(name: String, attributes: String) {
    val kept = ATTRIBUTE.findAll(attributes).mapNotNull { match ->
        val (key, value) = match.destructured
        val text = value.trim('"', '\'')
        val embedded = EMBEDDED.any { text.trimStart().startsWith(it, ignoreCase = true) }
        if (key.lowercase() !in KEPT_ATTRIBUTES || text.isBlank() || embedded) null else "${key.lowercase()}=$value"
    }.joinToString(" ")
    if (name == "img" && kept.isEmpty()) return
    append('<').append(name)
    if (kept.isNotEmpty()) append(' ').append(kept)
    append('>')
}

private fun StringBuilder.appendBreak() {
    if (isNotEmpty() && last() != '\n') append('\n')
}

private fun StringBuilder.appendText(text: String, from: Int, to: Int, verbatim: Boolean) {
    if (verbatim) {
        append(text, from, to)
        return
    }
    for (i in from until to) {
        val c = text[i]
        if (c != ' ' && c != '\n' && c != '\r' && c != '\t') {
            append(c)
        } else if (isNotEmpty() && last() != ' ' && last() != '\n') {
            append(if (c == ' ' || c == '\t') ' ' else '\n')
        }
    }
}
