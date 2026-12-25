package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PublicSitesTest {
    @Test
    fun onlyTheRegistrableDomainIsSent() {
        mapOf(
            "https://docs.example.dev/secret/page?q=private#part" to "example.dev",
            "http://a.b.c.example.com" to "example.com",
            "https://www.example.co.uk/x" to "example.co.uk",
            "HTTPS://WWW.Example.COM:443/" to "example.com",
            "https://example.com." to "example.com",
        ).forEach { (url, domain) -> assertEquals(domain, PublicSites.domainToSend(url), url) }
    }

    @Test
    fun nothingIsSentForPrivateAddresses() {
        listOf(
            "http://localhost:3000", "http://app.localhost/", "http://127.0.0.1", "http://192.168.1.10/x", "http://10.0.0.1:8080",
            "http://[::1]/", "http://[fd00::1]:80/", "http://127.1", "http://2130706433/", "http://0x7f.0x1", "http://1.2.3.0x4",
            "http://nas.local", "http://db.internal/x", "https://phone.tail1234.ts.net/", "http://router.lan", "http://pi.home.arpa",
            "http://intranet/wiki", "http://co.uk", "https://user:pass@example.com/", "https://token@example.com",
            "https://example.com@10.0.0.1/", "https://example.com:8443/", "https://exa%6dple.com", "https://example.com\\@evil.com/",
            "ftp://example.com", "file:///etc/hosts", "example.com", "https://", "https://-a.com", "https://xn--.-", "",
        ).forEach { assertNull(PublicSites.domainToSend(it), it) }
    }

    @Test
    fun nothingIsSentForLinksThatCarryCredentials() {
        listOf("access_token=1", "a=b&sig=2", "X-Amz-Signature=3", "api_key=4", "code=5", "%74oken=6", "client_secret=7").forEach {
            assertNull(PublicSites.domainToSend("https://example.com/file?$it"), it)
        }
        assertEquals("example.com", PublicSites.domainToSend("https://example.com/search?q=token"))
    }

    @Test
    fun nothingIsSentForTheUsersOwnServers() {
        val servers = listOf("https://opencode.mysite.dev:4096", "http://192.168.1.2:4096")
        listOf("https://opencode.mysite.dev/x", "https://mysite.dev", "https://blog.mysite.dev/post").forEach {
            assertNull(PublicSites.domainToSend(it, servers), it)
        }
        assertEquals("example.com", PublicSites.domainToSend("https://example.com", servers))
    }

    @Test
    fun hostsAreShownWithoutWww() {
        assertEquals("example.com", PublicSites.displayHost("https://www.example.com/x"))
        assertTrue(PublicSites.isPublic("https://docs.example.com"))
    }
}
