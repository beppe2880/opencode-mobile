package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class ReplySourcesTest {
    private fun titles(text: String) = ReplySources.of(text).map { it.title }

    @Test
    fun linksAreListedInReadingOrderAndOnce() {
        val text = "See https://b.dev/guide-one, then [Docs](https://a.dev/x). Again [the guide](https://www.b.dev/guide-one/#top) and https://a.dev/x."
        val sources = ReplySources.of(text)
        assertEquals(listOf("https://b.dev/guide-one", "https://a.dev/x"), sources.map { it.url })
        assertEquals(listOf("The guide", "Docs"), sources.map { it.title })
        assertEquals(listOf("b.dev", "a.dev"), sources.map { it.site })
    }

    @Test
    fun codeImagesAndPrivateAddressesAreNotSources() {
        val text = """
            Run `curl https://code.dev/a` or

            ```sh
            curl https://fence.dev/b
            ```

            ![shot](https://image.dev/c.png) at http://localhost:3000 and http://192.168.1.4/x, with https://me:pw@login.dev/.

            ```
            https://open.dev/fence
        """.trimIndent()
        assertEquals(emptyList(), ReplySources.of(text))
        assertEquals(emptyList(), ReplySources.of("No links here."))
    }

    @Test
    fun titlesComeFromTheLinkOrItsAddress() {
        assertEquals(listOf("Background transfers"), titles("https://a.dev/guides/background-transfers.html"))
        assertEquals(listOf("Caffè bello"), titles("https://a.dev/caff%C3%A8_bello"))
        assertEquals(listOf("a.dev"), titles("https://a.dev/"))
        assertEquals(listOf("Posts"), titles("https://a.dev/posts/123456"))
        assertEquals(listOf("The API"), titles("[the **API**](https://a.dev/q)"))
        assertEquals(listOf("o/r #12"), titles("https://github.com/o/r/pull/12"))
        assertEquals(listOf("o/r 1234567"), titles("https://github.com/o/r/commit/1234567890abcdef"))
        assertEquals(listOf("o/r"), titles("https://github.com/o/r"))
    }
}
