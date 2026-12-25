package io.github.beppe2880.opencodemobile.core.domain

/** A web page a reply links to: [title] from the link itself, [site] the host as people read it. */
data class ReplySource(val url: String, val title: String, val site: String) {
    val onGitHub: Boolean get() = site == "github.com" || site.endsWith(".github.com")
}

/** Finds the pages a finished reply relies on. */
object ReplySources {
    /**
     * The public web pages [text] links to, in reading order and each once. Addresses inside code,
     * images and private or local addresses are not sources.
     */
    fun of(text: String): List<ReplySource> {
        if ("://" !in text) return emptyList()
        val prose = text.replace(FENCE, "\n").replace(INLINE_CODE, " ").replace(IMAGE, " ")
        val found = LinkedHashMap<String, ReplySource>()
        val labelled = HashSet<String>()
        for ((url, label) in SessionMediaIndex.linksIn(prose)) {
            if (!PublicSites.isPublic(url)) continue
            val site = PublicSites.displayHost(url) ?: continue
            val key = keyOf(url)
            val title = label?.let(::plainLabel)?.takeIf { it.isNotEmpty() && "://" !in it && !it.equals(site, ignoreCase = true) }
            when {
                key !in found -> found[key] = ReplySource(url, title ?: titleFrom(url, site), site)
                title != null && key !in labelled -> found[key] = found.getValue(key).copy(title = title)
            }
            if (title != null) labelled += key
        }
        return found.values.toList()
    }

    /** The same page with another anchor, a final slash, `www.` or plain http is the same source. */
    private fun keyOf(url: String): String {
        val address = url.substringBefore('#').substringAfter("://")
        val host = address.takeWhile { it != '/' && it != '?' }
        return host.lowercase().removePrefix("www.") + address.drop(host.length).trimEnd('/')
    }

    private fun plainLabel(label: String): String = label.replace(MARKS, "").trim().replaceFirstChar { it.uppercase() }

    /** The name the address of [url] gives its page. */
    fun titleOf(url: String): String = titleFrom(url, PublicSites.displayHost(url).orEmpty())

    /** "Background transfers" for `/guides/background-transfers.html`; the site when the path says nothing. */
    internal fun titleFrom(url: String, site: String): String {
        val segments = url.substringBefore('#').substringBefore('?').substringAfter("://").split('/').drop(1).filter { it.isNotEmpty() }
        if (site == "github.com" && segments.size >= 2) {
            val repo = "${segments[0]}/${segments[1]}"
            return when (segments.getOrNull(2)) {
                "issues", "pull", "discussions" -> segments.getOrNull(3)?.let { "$repo #$it" } ?: repo
                "commit" -> segments.getOrNull(3)?.let { "$repo ${it.take(7)}" } ?: repo
                "blob", "tree" -> segments.drop(4).lastOrNull()?.let { "$repo: $it" } ?: repo
                else -> repo
            }
        }
        val name = segments.lastOrNull { segment -> decoded(segment).count { it.isLetter() } > segment.length / 2 && !HASH.matches(segment) } ?: return site
        val words = decoded(name).replace(EXTENSION, "").replace('-', ' ').replace('_', ' ').replace('+', ' ').trim()
        return words.replaceFirstChar { it.uppercase() }.ifEmpty { site }
    }

    private fun decoded(segment: String): String {
        if ('%' !in segment) return segment
        val source = segment.encodeToByteArray()
        val out = ArrayList<Byte>(source.size)
        var at = 0
        while (at < source.size) {
            val byte = if (source[at] == '%'.code.toByte() && at + 2 < source.size) source.decodeToString(at + 1, at + 3).toIntOrNull(16) else null
            out += byte?.toByte() ?: source[at]
            at += if (byte == null) 1 else 3
        }
        return out.toByteArray().decodeToString()
    }

    private val FENCE = Regex("""(?ms)^[ \t>]*(```+|~~~+).*?(?:^[ \t>]*\1[`~]*[ \t]*$|\z)""")
    private val INLINE_CODE = Regex("""(`+)(?!`)[^\n]*?[^`]\1(?!`)""")
    private val IMAGE = Regex("""!\[[^\]\n]*]\([^)\n]*\)""")
    private val MARKS = Regex("""[*_`]""")
    private val EXTENSION = Regex("""\.(html?|php|aspx?|md|pdf)$""", RegexOption.IGNORE_CASE)
    private val HASH = Regex("""[0-9a-fA-F-]{12,}""")
}
