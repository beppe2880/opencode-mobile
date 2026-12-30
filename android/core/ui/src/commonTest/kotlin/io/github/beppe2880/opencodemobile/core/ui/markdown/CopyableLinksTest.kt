package io.github.beppe2880.opencodemobile.core.ui.markdown

import kotlin.test.Test
import kotlin.test.assertEquals

class CopyableLinksTest {
    private fun links(content: String) = copyableLinks(MarkdownCache().parsedFor("id", content))

    @Test
    fun linksKeepReadingOrderAndRepeatedOnesAreListedOnce() {
        assertEquals(
            listOf("https://a.example.com/x" to "Guide", "https://b.example.com/?q=1&r=2" to "https://b.example.com/?q=1&r=2"),
            links("Read the [**Guide**](https://a.example.com/x), https://b.example.com/?q=1&r=2 and [again](https://a.example.com/x)."),
        )
    }

    @Test
    fun addressesAreCopiedAsTheyAreWritten() {
        assertEquals(
            listOf(
                "https://a.example.com/x_" to "one",
                "https://b.example.com/y" to "two",
                "mailto:hi@example.com" to "mail",
                "www.example.org/w" to "www.example.org/w",
            ),
            links("[one](https://a.example.com/x_), [two](https://b.example.com/y \"Title\"), [mail](mailto:hi@example.com) and www.example.org/w"),
        )
    }

    @Test
    fun linksInsideListsTablesAndQuotesAreFound() {
        assertEquals(
            listOf("https://a.example.com", "https://b.example.com", "https://c.example.com"),
            links("- [a](https://a.example.com)\n\n| T |\n| --- |\n| [b](https://b.example.com) |\n\n> [c](https://c.example.com)").map { it.first },
        )
    }

    @Test
    fun codeBlocksHaveNoLinks() {
        assertEquals(emptyList(), links("```sh\ncurl https://a.example.com/install.sh\n```\n\nNo links here."))
    }

    @Test
    fun imagesAreNamedByTheirAlternateText() {
        assertEquals(
            listOf("https://a.example.com/logo.png" to "logo", "https://b.example.com" to "badge"),
            links("See ![logo](https://a.example.com/logo.png) and [![badge](https://i.example.com/b.png)](https://b.example.com)"),
        )
    }
}
