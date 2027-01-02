package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.ConnectTarget
import io.github.beppe2880.opencodemobile.core.domain.PairingProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class ConnectLinkParserTest {

    @Test
    fun `pairing link from a QR code`() {
        assertEquals(
            ConnectTarget.Pairing("http://192.168.1.20:4096", "AbC123"),
            ConnectLinkParser.parse("  http://192.168.1.20:4096/auth/connect/AbC123  "),
        )
    }

    @Test
    fun `opencode pair QR code keeps every address with loopback last`() {
        val qr = """{"code":"AbC-123_x","urls":["http://127.0.0.1:4096","http://192.168.1.20:4096","http://172.17.0.1:4096/","http://192.168.1.20:4096"]}"""
        assertEquals(
            ConnectTarget.Pairing(
                "http://192.168.1.20:4096",
                "AbC-123_x",
                listOf("http://172.17.0.1:4096", "http://127.0.0.1:4096"),
            ),
            ConnectLinkParser.parse(qr),
        )
    }

    @Test
    fun `OpenCode Desktop QR code carries its tunnel address`() {
        val tunnel = "https://route.abcdef123456.opentunnel.xyz"
        assertEquals(ConnectTarget.Pairing(tunnel, "AbC-123_x"), ConnectLinkParser.parse("""{"code":"AbC-123_x","urls":["$tunnel"]}"""))
        assertEquals(ConnectTarget.Pairing(tunnel, "AbC-123_x"), ConnectLinkParser.parse("$tunnel/auth/connect/AbC-123_x"))
    }

    @Test
    fun `names and relays in a QR code are ignored`() {
        val qr = """{"code":"c","urls":["http://192.168.1.20:4096"],"name":"Box","relays":["wss://relay.example.com/ws"]}"""
        assertEquals(ConnectTarget.Pairing("http://192.168.1.20:4096", "c"), ConnectLinkParser.parse(qr))
    }

    @Test
    fun `damaged QR codes are told apart from other text`() {
        assertEquals(damaged, ConnectLinkParser.parse("""{"code":"","urls":["http://host:4096"]}"""))
        assertEquals(damaged, ConnectLinkParser.parse("""{"code":"abc","urls":["not a url"]}"""))
        assertEquals(damaged, ConnectLinkParser.parse("""{"code":"abc""""))
        assertNull(ConnectLinkParser.parse("""{"ssid":"home"}"""))
    }

    @Test
    fun `a code without a server address cannot be used`() {
        assertEquals(noAddress, ConnectLinkParser.parse("""{"code":"abc","urls":[]}"""))
        assertEquals(noAddress, ConnectLinkParser.parse("""{"code":"$LINK_CODE","relays":["wss://relay.example.com/ws"]}"""))
        assertEquals(noAddress, ConnectLinkParser.parse("https://opencode.ai/pair#$LINK_CODE"))
        assertEquals(noAddress, ConnectLinkParser.parse("opencode://pair#$LINK_CODE"))
        assertEquals(noAddress, ConnectLinkParser.parse("opencode://pair?code=abc"))
    }

    @Test
    fun `pairing page link carries the QR code in its fragment`() {
        val payload = """{"code":"AbC-123_x","urls":["http://127.0.0.1:4096","http://192.168.1.20:4096"],"name":"Bücher?>"}"""
        val expected = ConnectTarget.Pairing("http://192.168.1.20:4096", "AbC-123_x", listOf("http://127.0.0.1:4096"))
        val encoder = Base64.getUrlEncoder()
        assertEquals(expected, ConnectLinkParser.parse("https://opencode.ai/pair#" + encoder.encodeToString(payload.toByteArray())))
        assertEquals(expected, ConnectLinkParser.parse("https://opencode.ai/pair/#" + encoder.withoutPadding().encodeToString(payload.toByteArray())))
    }

    @Test
    fun `damaged pairing page links are reported`() {
        listOf("", "#", "#not*base64", "#bm90IGpzb24").forEach {
            assertEquals(it, damaged, ConnectLinkParser.parse("https://opencode.ai/pair$it"))
        }
    }

    @Test
    fun `the OpenCode website is never a server`() {
        val addresses = listOf(
            "opencode.ai", "https://opencode.ai", "http://OpenCode.ai:4096/", "https://www.opencode.ai/docs",
            "https://opencode.ai/auth/connect/abc",
        )
        addresses.forEach {
            assertNull(it, ConnectLinkParser.parse(it))
            assertNull(it, ConnectLinkParser.normalizeBaseUrl(it))
        }
        assertEquals(damaged, ConnectLinkParser.parse("""{"code":"abc","urls":["https://opencode.ai"]}"""))
        assertEquals(ConnectTarget.Url("https://opencode.ai.example.com"), ConnectLinkParser.parse("https://opencode.ai.example.com"))
    }

    @Test
    fun `app links of the official app pair`() {
        val expected = ConnectTarget.Pairing("http://192.168.1.20:4096", "AbC-123_x", listOf("https://box.example.com"))
        val query = "url=http%3A%2F%2F192.168.1.20%3A4096&url=https%3A%2F%2Fbox.example.com"
        assertEquals(expected, ConnectLinkParser.parse("opencode-ios://pair?code=AbC-123_x&$query&name=Box"))
        assertEquals(expected, ConnectLinkParser.parse("opencode://connect/AbC-123_x?$query"))
        assertEquals(damaged, ConnectLinkParser.parse("opencode://pair?$query"))
        assertNull(ConnectLinkParser.parse("opencode://session/abc"))
    }

    @Test
    fun `pairing link without code is damaged`() {
        assertEquals(damaged, ConnectLinkParser.parse("http://host:4096/auth/connect/"))
    }

    @Test
    fun `bare host gets http and the default port`() {
        assertEquals(ConnectTarget.Url("http://my-box:4096"), ConnectLinkParser.parse("my-box"))
        assertEquals(ConnectTarget.Url("http://10.0.0.5:4096"), ConnectLinkParser.parse("10.0.0.5/"))
    }

    @Test
    fun `explicit port and scheme are kept`() {
        assertEquals(ConnectTarget.Url("http://my-box:8080"), ConnectLinkParser.parse("my-box:8080"))
        assertEquals(ConnectTarget.Url("https://oc.example.com"), ConnectLinkParser.parse("https://oc.example.com/"))
        assertEquals(ConnectTarget.Url("https://oc.example.com:4096"), ConnectLinkParser.parse("https://oc.example.com:4096/api"))
    }

    @Test
    fun `ipv6 hosts keep brackets`() {
        assertEquals(ConnectTarget.Url("http://[::1]:4096"), ConnectLinkParser.parse("[::1]"))
        assertEquals(ConnectTarget.Url("http://[::1]:9000"), ConnectLinkParser.parse("[::1]:9000"))
    }

    @Test
    fun `garbage is rejected`() {
        assertNull(ConnectLinkParser.parse(""))
        assertNull(ConnectLinkParser.parse("not a url"))
        assertNull(ConnectLinkParser.parse("ftp://host"))
    }

    @Test
    fun `normalizeBaseUrl drops pairing paths`() {
        assertEquals("http://host:4096", ConnectLinkParser.normalizeBaseUrl("http://host:4096/auth/connect/xyz"))
    }

    @Test
    fun `hosts are normalized like OkHttp`() {
        assertEquals(ConnectTarget.Url("http://xn--bcher-kva.de:4096"), ConnectLinkParser.parse("bücher.de"))
        assertEquals(ConnectTarget.Url("http://my-box:4096"), ConnectLinkParser.parse("MY-Box"))
        assertEquals(ConnectTarget.Url("http://my-box:4096"), ConnectLinkParser.parse("http://my%2Dbox:4096"))
        assertEquals(ConnectTarget.Url("http://host"), ConnectLinkParser.parse("http://host:+80"))
        assertEquals(ConnectTarget.Pairing("http://host:4096", "abc"), ConnectLinkParser.parse("http://host:4096\\auth\\connect\\abc"))
    }

    @Test
    fun `ipv6 hosts are canonical and mapped ipv4 becomes ipv4`() {
        assertEquals(ConnectTarget.Url("http://[::1]:4096"), ConnectLinkParser.parse("[0:0:0:0:0:0:0:1]"))
        assertEquals(ConnectTarget.Url("http://[2001:db8::1]:4096"), ConnectLinkParser.parse("[2001:DB8:0:0:0:0:0:1]"))
        assertEquals(ConnectTarget.Url("http://1.2.3.4:4096"), ConnectLinkParser.parse("[::ffff:1.2.3.4]"))
        assertNull(ConnectLinkParser.parse("http://[fe80::1%25wlan0]:4096"))
        assertNull(ConnectLinkParser.parse("http://[1:2:3]:4096"))
    }

    @Test
    fun `loopback in any ipv6 form goes last in pair codes`() {
        val qr = """{"code":"c","urls":["http://[0:0:0:0:0:0:0:1]:4096","http://192.168.1.20:4096"]}"""
        assertEquals(ConnectTarget.Pairing("http://192.168.1.20:4096", "c", listOf("http://[::1]:4096")), ConnectLinkParser.parse(qr))
    }

    private companion object {
        /** Made up, in the format of OpenCode Link. */
        const val LINK_CODE = "ABEiM0RVZneImaq7zN3u_w"
        val damaged = ConnectTarget.Unusable(PairingProblem.Damaged)
        val noAddress = ConnectTarget.Unusable(PairingProblem.NoAddress)
    }
}
