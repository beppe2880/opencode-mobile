package io.github.beppe2880.opencodemobile.feature.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DecodedImagesTest {

    // The value is the image's pixel count.
    private fun images(maxCount: Int = 3, maxPixels: Long = 100) = DecodedImages<String, Long>(maxCount, maxPixels) { it }

    @Test
    fun `an image used again stays while older ones are evicted by count`() {
        val images = images()
        images.put("a", 10)
        images.put("b", 10)
        images.put("c", 10)
        assertEquals(10L, images.get("a"))

        images.put("d", 10)

        assertNull(images.get("b"))
        assertEquals(listOf(10L, 10L, 10L), listOf("a", "c", "d").map { images.get(it) })
    }

    @Test
    fun `the least recently used images go when the pixels exceed the budget`() {
        val images = images(maxCount = 10)
        images.put("a", 40)
        images.put("b", 40)
        images.put("c", 40)

        assertNull(images.get("a"))
        assertEquals(40L, images.get("b"))
        assertEquals(40L, images.get("c"))
    }

    @Test
    fun `replacing an image counts only its new size`() {
        val images = images(maxCount = 10)
        images.put("a", 60)
        images.put("a", 30)
        images.put("b", 60)

        assertEquals(30L, images.get("a"))
        assertEquals(60L, images.get("b"))
    }

    @Test
    fun `an image larger than the budget still stays as the newest`() {
        val images = images()
        images.put("a", 10)
        images.put("huge", 500)

        assertNull(images.get("a"))
        assertEquals(500L, images.get("huge"))
    }
}
