package io.github.beppe2880.opencodemobile.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PublicImageClientTest {

    private val server = MockWebServer().apply { start() }

    // MockWebServer speaks plain http: the https-only rule is tested on its own.
    private val images = PublicImageClient(maxBytes = 16, allowed = { true })

    @After
    fun tearDown() = server.shutdown()

    private fun url(path: String = "/o/r/sha/image.png") = server.url(path).toString()

    @Test
    fun `an image is downloaded without credentials or cookies`() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody(Buffer().write(PNG)))

        assertArrayEquals(PNG, images.load(url()))
        val request = server.takeRequest()
        assertNull(request.getHeader("Authorization"))
        assertNull(request.getHeader("Cookie"))
        assertEquals("image/*", request.getHeader("Accept"))
    }

    @Test
    fun `redirects are not followed`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", url("/elsewhere.png")))
        server.enqueue(MockResponse().setBody(Buffer().write(PNG)))

        assertNull(images.load(url()))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `failed answers give no image`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("missing"))

        assertNull(images.load(url()))
    }

    @Test
    fun `bodies over the limit are refused, with or without a length`() = runBlocking {
        server.enqueue(MockResponse().setBody(Buffer().write(ByteArray(17))))
        server.enqueue(MockResponse().setChunkedBody(Buffer().write(ByteArray(40)), 8))

        assertNull(images.load(url()))
        assertNull(images.load(url()))
    }

    @Test
    fun `only https addresses without credentials are requested by default`() = runBlocking {
        val strict = PublicImageClient()

        assertNull(strict.load(url()))
        assertNull(strict.load("https://user:secret@example.com/a.png"))
        assertNull(strict.load("file:///etc/hosts"))
        assertEquals(0, server.requestCount)
    }

    private companion object {
        val PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)
    }
}
