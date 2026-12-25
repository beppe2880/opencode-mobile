package io.github.beppe2880.opencodemobile.core.domain

/**
 * What of a link may be told to an icon service: the registrable domain of a public site, and
 * nothing else. The table of suffixes and the credential names are adapted from
 * anomalyco/opencode-mobile (MIT, see NOTICE).
 */
object PublicSites {
    /** Whether [url] is a web page anyone could open: not a local, private or signed-in address. */
    fun isPublic(url: String): Boolean = hostOf(url)?.let(::registrableDomain) != null

    /**
     * The registrable domain of [url] (`docs.example.co.uk/page?q=1` gives `example.co.uk`); null
     * when nothing may be sent for it: private hosts, addresses, custom ports, credentials in the
     * address or its query, and every domain of the user's own servers ([ownServers], their addresses).
     */
    fun domainToSend(url: String, ownServers: Collection<String> = emptyList()): String? {
        val authority = authorityOf(url) ?: return null
        val port = authority.substringAfter(':', "")
        if (port.isNotEmpty() && port != "443" && port != "80") return null
        if (hasCredentialQuery(url)) return null
        val domain = registrableDomain(authority.substringBefore(':')) ?: return null
        val own = ownServers.mapNotNull { address -> hostOf(address)?.let(::registrableDomain) }
        return domain.takeIf { it !in own }
    }

    /** The host of [url] as people read it, without `www.`; null when it is not a plain web address. */
    fun displayHost(url: String): String? = hostOf(url)?.removePrefix("www.")

    /** The lower case host of [url]; null with credentials in the address or anything unusual. */
    fun hostOf(url: String): String? = authorityOf(url)?.substringBefore(':')?.trimEnd('.')?.takeIf { it.isNotEmpty() }

    private fun authorityOf(url: String): String? {
        val start = when {
            url.startsWith("https://", ignoreCase = true) -> 8
            url.startsWith("http://", ignoreCase = true) -> 7
            else -> return null
        }
        val authority = url.substring(start).takeWhile { it != '/' && it != '?' && it != '#' }.lowercase()
        return authority.takeIf { text -> text.isNotEmpty() && text.none { it == '@' || it == '\\' || it == '%' || it == '[' || it.isWhitespace() } }
    }

    private fun registrableDomain(host: String): String? {
        val name = host.trimEnd('.')
        if (PRIVATE_SUFFIXES.any { name == it || name.endsWith(".$it") }) return null
        val labels = name.split('.')
        if (labels.size < 2 || !labels.all(::isLabel)) return null
        // An IP address, whole or shortened, ends with a number; no public domain does.
        if (labels.last().none { it in 'a'..'z' } || HEX_NUMBER.matches(labels.last())) return null
        val suffix = if (SECOND_LEVEL[labels.last()]?.contains(labels[labels.size - 2]) == true) 2 else 1
        if (labels.size <= suffix) return null
        return labels.takeLast(suffix + 1).joinToString(".")
    }

    private fun isLabel(label: String): Boolean =
        label.length in 1..63 && !label.startsWith('-') && !label.endsWith('-') && label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }

    private fun hasCredentialQuery(url: String): Boolean {
        val query = url.substringBefore('#').substringAfter('?', "")
        if (query.isEmpty()) return false
        return query.split('&', ';').any { parameter ->
            val name = parameter.substringBefore('=').lowercase()
            '%' in name || name in CREDENTIAL_NAMES || CREDENTIAL_PARTS.any { it in name }
        }
    }

    private val HEX_NUMBER = Regex("0x[0-9a-f]*")

    private val PRIVATE_SUFFIXES = listOf(
        "localhost", "local", "localdomain", "internal", "intranet", "private", "lan", "home", "corp", "arpa",
        "test", "example", "invalid", "ts.net", "onion",
    )

    private val CREDENTIAL_NAMES = setOf(
        "key", "apikey", "api_key", "auth", "authorization", "code", "sig", "sid", "session", "sessionid",
        "jwt", "otp", "ticket", "pass", "pwd", "x-amz-credential", "x-goog-credential",
    )
    private val CREDENTIAL_PARTS = listOf("token", "signature", "secret", "password", "credential")

    /**
     * Second-level suffixes under which sites register. One missing here only sends less of the
     * address (`co.za` instead of `example.co.za`).
     */
    private val SECOND_LEVEL: Map<String, Set<String>> = mapOf(
        "ae" to setOf("ac", "co", "gov", "net", "org"),
        "ar" to setOf("com", "edu", "gob", "gov", "net", "org"),
        "au" to setOf("asn", "com", "edu", "gov", "id", "net", "org"),
        "br" to setOf("com", "edu", "gov", "net", "org"),
        "cn" to setOf("ac", "com", "edu", "gov", "net", "org"),
        "co" to setOf("com", "edu", "gov", "net", "org"),
        "eg" to setOf("com", "edu", "gov", "net", "org"),
        "es" to setOf("com", "edu", "gob", "nom", "org"),
        "gr" to setOf("com", "edu", "gov", "net", "org"),
        "hk" to setOf("com", "edu", "gov", "idv", "net", "org"),
        "id" to setOf("ac", "co", "go", "net", "or", "sch", "web"),
        "il" to setOf("ac", "co", "gov", "muni", "net", "org"),
        "in" to setOf("ac", "co", "edu", "firm", "gen", "gov", "ind", "net", "org", "res"),
        "jp" to setOf("ac", "ad", "co", "ed", "go", "gr", "lg", "ne", "or"),
        "ke" to setOf("ac", "co", "go", "ne", "or"),
        "kr" to setOf("ac", "co", "go", "ne", "or", "re"),
        "mx" to setOf("com", "edu", "gob", "net", "org"),
        "my" to setOf("com", "edu", "gov", "name", "net", "org"),
        "ng" to setOf("com", "edu", "gov", "net", "org"),
        "nz" to setOf("ac", "co", "geek", "gen", "govt", "net", "org", "school"),
        "pe" to setOf("com", "edu", "gob", "net", "org"),
        "ph" to setOf("com", "edu", "gov", "net", "org"),
        "pk" to setOf("com", "edu", "gov", "net", "org"),
        "pl" to setOf("com", "net", "org"),
        "pt" to setOf("com", "edu", "gov", "org"),
        "qa" to setOf("com", "edu", "gov", "net", "org"),
        "sa" to setOf("com", "edu", "gov", "net", "org"),
        "sg" to setOf("com", "edu", "gov", "net", "org", "per"),
        "th" to setOf("ac", "co", "go", "in", "net", "or"),
        "tr" to setOf("av", "bel", "biz", "com", "edu", "gen", "gov", "info", "net", "org"),
        "tw" to setOf("com", "edu", "gov", "idv", "net", "org"),
        "ua" to setOf("com", "edu", "gov", "in", "net", "org"),
        "uk" to setOf("ac", "co", "gov", "ltd", "me", "mod", "net", "nhs", "org", "plc", "police", "sch"),
        "vn" to setOf("com", "edu", "gov", "net", "org"),
        "za" to setOf("ac", "co", "gov", "net", "org", "web"),
    )
}
