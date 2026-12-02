package io.github.beppe2880.opencodemobile.core.data.server

/** An IPv4 subnet of one of the phone's Wi-Fi or Ethernet networks. */
internal data class LocalSubnet(val network: UInt, val prefix: Int) {

    fun contains(address: UInt): Boolean = prefix == 0 || (address xor network) shr (32 - prefix) == 0u

    override fun toString(): String = "${dotted(network)}/$prefix"

    companion object {
        /** [address] is the interface address in network order (4 bytes). */
        fun of(address: ByteArray, prefix: Int): LocalSubnet {
            val value = address.fold(0u) { acc, byte -> (acc shl 8) or (byte.toUInt() and 0xFFu) }
            val mask = if (prefix == 0) 0u else UInt.MAX_VALUE shl (32 - prefix)
            return LocalSubnet(value and mask, prefix)
        }

        fun parseIpv4(host: String): UInt? {
            val parts = host.split('.')
            if (parts.size != 4) return null
            return parts.fold(0u) { acc, part -> (acc shl 8) or (part.toUIntOrNull()?.takeIf { it <= 255u } ?: return null) }
        }

        private fun dotted(value: UInt) = (3 downTo 0).joinToString(".") { ((value shr (8 * it)) and 0xFFu).toString() }
    }
}

/** The networks the phone is on now, to tell which server addresses it can reach directly. */
internal fun interface LocalNetworks {
    /** The phone's Wi-Fi and Ethernet subnets (empty on mobile data only), or null when unknown. */
    fun subnets(): List<LocalSubnet>?

    companion object {
        val Unknown = LocalNetworks { null }
    }
}

/**
 * Whether a direct address may answer from the networks the phone is on: one of its local
 * subnets, a VPN range (Tailscale), loopback (an emulator through `adb reverse`) or a hostname.
 * Other private addresses belong to networks the phone is not on, such as the server's Docker
 * bridges or a home LAN while away; probing them only adds waiting. Without Wi-Fi or Ethernet,
 * plain HTTP is never probed (the password would cross networks the user does not control),
 * except the address in use when it is on a VPN such as Tailscale, which encrypts it.
 * Unknown networks allow all.
 */
internal fun worthProbing(url: String, subnets: List<LocalSubnet>?, inUse: Boolean = false): Boolean {
    if (subnets == null) return true
    if (subnets.isEmpty() && url.startsWith("http://", ignoreCase = true)) return inUse && isVpnAddress(url)
    val authority = url.substringAfter("://").substringBefore('/')
    if (authority.startsWith("[")) {
        val host = authority.substring(1, authority.indexOf(']').coerceAtLeast(1)).lowercase()
        // Link-local addresses need a zone the URL cannot carry.
        return !host.startsWith("fe8") && !host.startsWith("fe9") && !host.startsWith("fea") && !host.startsWith("feb")
    }
    val address = LocalSubnet.parseIpv4(authority.substringBefore(':')) ?: return true
    val first = address shr 24
    val second = (address shr 16) and 0xFFu
    return first == 127u ||
        (first == 100u && second in 64u..127u) ||
        subnets.any { it.contains(address) } ||
        !isPrivate(first, second)
}

/** Tailscale addresses: the CGNAT range, its IPv6 prefix and MagicDNS names. */
internal fun isVpnAddress(url: String): Boolean {
    val authority = url.substringAfter("://").substringBefore('/').lowercase()
    if (authority.startsWith("[")) return authority.startsWith("[fd7a:115c:a1e0:")
    val host = authority.substringBefore(':')
    if (host.endsWith(".ts.net")) return true
    val address = LocalSubnet.parseIpv4(host) ?: return false
    return address shr 24 == 100u && ((address shr 16) and 0xFFu) in 64u..127u
}

private fun isPrivate(first: UInt, second: UInt): Boolean =
    first == 10u || (first == 172u && second in 16u..31u) || (first == 192u && second == 168u) || (first == 169u && second == 254u)

/** Identifies the network the phone is on, to remember the route that worked there. */
internal fun networkKey(subnets: List<LocalSubnet>?): String? = when {
    subnets == null -> null
    subnets.isEmpty() -> "mobile"
    else -> subnets.map { it.toString() }.sorted().joinToString(",")
}
