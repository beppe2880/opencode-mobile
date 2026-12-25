package io.github.beppe2880.opencodemobile.core.ui.components

/**
 * [source] rewritten so that both platforms' renderers draw it alike and safely, or null when it cannot be:
 *
 * - scripts, animations, foreign content and links to anything outside the document are left out;
 * - the simple rules of `<style>` become `style` attributes, because Skia ignores style sheets;
 * - the root fills the canvas, whatever unit its size is in;
 * - references that loop or multiply (`<use>` of `<use>`…) are refused: they would hang the renderer
 *   or, on iOS, end the app with a stack overflow nothing can catch.
 */
internal fun safeSvg(source: String): String? {
    val root = SvgReader(source).read() ?: return null
    if (root.name != "svg") return null
    val rules = mutableListOf<CssRule>()
    root.visit { node -> if (node.name == "style") rules += cssRules(node.text.toString()) }
    root.prune()
    root.visit { node -> node.applyRules(rules) }
    if (!root.fillCanvas()) return null
    val byId = HashMap<String, SvgNode>()
    root.visit { node -> node.attributes["id"]?.let { byId.getOrPut(it) { node } } }
    if (SvgCost(byId).of(root, 0) == null) return null
    return buildString { root.write(this) }
}

private class SvgNode(val name: String, val attributes: MutableMap<String, String>) {
    val children = mutableListOf<SvgNode>()
    val text = StringBuilder()

    fun visit(block: (SvgNode) -> Unit) {
        block(this)
        children.forEach { it.visit(block) }
    }

    fun prune() {
        children.removeAll { it.name in DROPPED_ELEMENTS || ':' in it.name }
        attributes.keys.removeAll { it.startsWith("on") || it.startsWith("xmlns") || (':' in it && it != "xlink:href") }
        for (key in LINKS) {
            val target = attributes[key]?.trim() ?: continue
            val embedded = name == "image" && target.startsWith("data:image/") && !target.startsWith("data:image/svg")
            if (!target.startsWith("#") && !embedded) attributes.remove(key)
        }
        // SVG 2 writes href; the renderers read the older name.
        attributes.remove("href")?.let { attributes["xlink:href"] = it }
        children.forEach { it.prune() }
    }

    fun applyRules(rules: List<CssRule>) {
        if (rules.isEmpty()) return
        val classes = attributes["class"]?.split(' ', '\n', '\t').orEmpty()
        val matching = rules.filter { rule ->
            when (rule.selector[0]) {
                '.' -> rule.selector.drop(1) in classes
                '#' -> rule.selector.drop(1) == attributes["id"]
                else -> rule.selector == name
            }
        }.sortedBy { ".#".indexOf(it.selector[0]) }
        if (matching.isEmpty()) return
        attributes["style"] = (matching.map { it.body } + listOfNotNull(attributes["style"])).joinToString(";")
    }

    /** Drops the root's size, keeping it as the view box when there is none; false without either. */
    fun fillCanvas(): Boolean {
        val width = attributes.remove("width")?.let(::length)
        val height = attributes.remove("height")?.let(::length)
        if ("viewBox" in attributes) return true
        if (width == null || height == null) return false
        attributes["viewBox"] = "0 0 $width $height"
        return true
    }

    private fun length(value: String): Float? =
        value.trim().takeIf { !it.endsWith("%") }?.trimEnd { it.isLetter() }?.toFloatOrNull()?.takeIf { it > 0 }

    fun references(): List<String> = attributes.flatMap { (key, value) ->
        if (key == "xlink:href") listOf(value.trim().removePrefix("#")) else LOCAL_URL.findAll(value).map { it.groupValues[1] }.toList()
    }

    fun write(out: StringBuilder, root: Boolean = true) {
        out.append('<').append(name)
        if (root) out.append(" xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\"")
        for ((key, value) in attributes) out.append(' ').append(key).append("=\"").append(value.replace("\"", "&quot;")).append('"')
        out.append('>').append(text)
        children.forEach { it.write(out, root = false) }
        out.append("</").append(name).append('>')
    }
}

private class CssRule(val selector: String, val body: String)

/** The rules with a single tag, class or id as selector; at-rules such as dark mode variants are left out. */
private fun cssRules(css: String): List<CssRule> {
    val rules = mutableListOf<CssRule>()
    var at = 0
    while (true) {
        val open = css.indexOf('{', at)
        if (open < 0) return rules
        val head = css.substring(at, open).substringAfterLast(';').substringAfterLast("*/").trim()
        var end = open + 1
        var depth = 1
        while (end < css.length && depth > 0) {
            if (css[end] == '{') depth++ else if (css[end] == '}') depth--
            end++
        }
        val body = css.substring(open + 1, maxOf(open + 1, end - 1)).trim().trimEnd(';')
        if (!head.startsWith("@") && '<' !in body && '&' !in body) {
            head.split(',').map { it.trim() }.filter(SIMPLE_SELECTOR::matches).forEach { rules += CssRule(it, body) }
        }
        at = end
    }
}

/** How many elements drawing a node takes, following its references; null for loops and beyond [MAX_COST]. */
private class SvgCost(private val byId: Map<String, SvgNode>) {
    private val known = HashMap<SvgNode, Long>()
    private val open = HashSet<SvgNode>()

    fun of(node: SvgNode, depth: Int): Long? {
        known[node]?.let { return it }
        if (depth > MAX_DEPTH || !open.add(node)) return null
        var total = 1L
        for (next in node.children + node.references().mapNotNull(byId::get)) {
            total += of(next, depth + 1) ?: return null
            if (total > MAX_COST) return null
        }
        open.remove(node)
        known[node] = total
        return total
    }
}

/** Reads the elements of an SVG; anything malformed ends it with null. */
private class SvgReader(private val source: String) {
    private var at = 0

    fun read(): SvgNode? {
        at = source.indexOf("<svg")
        if (at < 0) return null
        val stack = ArrayList<SvgNode>()
        while (at < source.length) {
            when {
                source[at] != '<' -> {
                    val end = source.indexOf('<', at).takeIf { it >= 0 } ?: return null
                    stack.last().text.append(source, at, end)
                    at = end
                }
                source.startsWith("<!--", at) -> if (!skipPast("-->")) return null
                source.startsWith("<![CDATA[", at) -> {
                    val start = at + "<![CDATA[".length
                    if (!skipPast("]]>")) return null
                    // Only style sheets need it; elsewhere it would have to be escaped again.
                    if (stack.last().name == "style") stack.last().text.append(source, start, at - "]]>".length)
                }
                source.startsWith("<!", at) || source.startsWith("<?", at) -> if (!skipPast(">")) return null
                source.startsWith("</", at) -> {
                    val name = source.substring(at + 2, source.indexOf('>', at).takeIf { it >= 0 } ?: return null).trim()
                    if (!skipPast(">") || stack.last().name != name) return null
                    val closed = stack.removeAt(stack.lastIndex)
                    if (stack.isEmpty()) return closed
                }
                else -> {
                    val (node, closed) = tag() ?: return null
                    stack.lastOrNull()?.children?.add(node)
                    if (closed) {
                        if (stack.isEmpty()) return node
                    } else {
                        stack.add(node)
                        if (stack.size > MAX_DEPTH) return null
                    }
                }
            }
        }
        return null
    }

    private fun skipPast(end: String): Boolean {
        val found = source.indexOf(end, at)
        at = found + end.length
        return found >= 0
    }

    private fun tag(): Pair<SvgNode, Boolean>? {
        at++
        val name = word().ifEmpty { return null }
        val attributes = LinkedHashMap<String, String>()
        while (true) {
            blanks()
            when (source.getOrNull(at) ?: return null) {
                '>' -> {
                    at++
                    return SvgNode(name, attributes) to false
                }
                '/' -> {
                    if (source.getOrNull(at + 1) != '>') return null
                    at += 2
                    return SvgNode(name, attributes) to true
                }
            }
            val key = word().ifEmpty { return null }
            blanks()
            if (source.getOrNull(at) != '=') return null
            at++
            blanks()
            val quote = source.getOrNull(at)?.takeIf { it == '"' || it == '\'' } ?: return null
            val end = source.indexOf(quote, at + 1)
            if (end < 0) return null
            val value = source.substring(at + 1, end)
            if ('<' in value) return null
            attributes[key] = value
            at = end + 1
        }
    }

    private fun word(): String {
        val start = at
        while (at < source.length && (source[at].isLetterOrDigit() || source[at] in "-_:.")) at++
        return source.substring(start, at)
    }

    private fun blanks() {
        while (at < source.length && source[at].isWhitespace()) at++
    }
}

private val DROPPED_ELEMENTS = setOf(
    "script", "style", "foreignObject", "metadata", "title", "desc",
    "animate", "animateTransform", "animateMotion", "animateColor", "set",
)
private val LINKS = listOf("href", "xlink:href")
private val LOCAL_URL = Regex("url\\(\\s*['\"]?#([^'\")\\s]+)")
private val SIMPLE_SELECTOR = Regex("[.#]?[A-Za-z_][\\w-]*")
private const val MAX_DEPTH = 64
private const val MAX_COST = 10_000L
