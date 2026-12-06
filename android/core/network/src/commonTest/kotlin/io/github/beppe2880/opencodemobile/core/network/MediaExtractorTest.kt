package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MediaExtractorTest {

    /** Keeps each committed payload in memory, named by its index. */
    private class MemorySpool : MediaSpool {
        val committed = mutableListOf<ByteArray>()
        var discarded = 0
        var open = 0

        override fun begin(): MediaSink {
            open++
            val collected = ArrayList<Byte>()
            return object : MediaSink {
                override fun write(bytes: ByteArray, offset: Int, length: Int) {
                    for (i in offset until offset + length) collected.add(bytes[i])
                }

                override fun commit(): String {
                    open--
                    committed += collected.toByteArray()
                    return "f${committed.size - 1}"
                }

                override fun discard() {
                    open--
                    discarded++
                }
            }
        }
    }

    /** Counts and checks the bytes without keeping them, for payloads of tens of megabytes. */
    private class CountingSpool(private val expected: (Long) -> Byte) : MediaSpool {
        var sizes = mutableListOf<Long>()
        var mismatches = 0

        override fun begin(): MediaSink = object : MediaSink {
            var size = 0L
            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                for (i in offset until offset + length) if (bytes[i] != expected(size++)) mismatches++
            }

            override fun commit(): String {
                sizes += size
                return "big"
            }

            override fun discard() = Unit
        }
    }

    private fun bytes(size: Int) = ByteArray(size) { (it * 31 + 7).toByte() }

    private fun extract(json: String, spool: MediaSpool, split: Int = Int.MAX_VALUE, threshold: Int = 64): String {
        val extractor = MediaExtractor(spool, threshold)
        val input = json.encodeToByteArray()
        var i = 0
        while (i < input.size) {
            val n = minOf(split, input.size - i)
            extractor.write(input, i, n)
            i += n
        }
        return extractor.finish()
    }

    @Test
    fun `data uris anywhere and bare base64 data values become cached media`() {
        val image = bytes(3_000)
        val pasted = bytes(1_001)
        val json = """{"data":[{"type":"user","files":[{"mime":"image/png","data":"${Base64.encode(pasted)}"}]},""" +
            """{"content":[{"type":"file","uri":"data:image/jpeg;base64,${Base64.encode(image)}","mime":"image/jpeg"}]}]}"""
        val spool = MemorySpool()

        val out = Json.parseToJsonElement(extract(json, spool)).jsonObject
        val messages = out.getValue("data").jsonArray

        val user = messages[0].jsonObject.getValue("files").jsonArray[0].jsonObject
        assertEquals(CachedMedia.uri("", "f0"), user.getValue("data").jsonPrimitive.content)
        assertEquals("image/png", user.getValue("mime").jsonPrimitive.content)
        val tool = messages[1].jsonObject.getValue("content").jsonArray[0].jsonObject
        assertEquals(CachedMedia.uri("image/jpeg", "f1"), tool.getValue("uri").jsonPrimitive.content)
        assertContentEquals(pasted, spool.committed[0])
        assertContentEquals(image, spool.committed[1])
        assertEquals(0, spool.open)
    }

    @Test
    fun `every chunking of the body gives the same document`() {
        val json = """{"a":"x\"y\\","data":"${Base64.encode(bytes(500))}","b":"data:image/png;base64,${Base64.encode(bytes(400))}","ü":"é"}"""
        val whole = extract(json, MemorySpool())
        for (split in listOf(1, 2, 3, 7, 64, 65, 333)) {
            val spool = MemorySpool()
            assertEquals(whole, extract(json, spool, split), "split $split")
            assertEquals(2, spool.committed.size)
        }
    }

    @Test
    fun `other strings and the structure are copied byte for byte`() {
        val long = "word ".repeat(100)
        val json = """{ "text" : "$long", "esc":"a\n\"b\"\\c\u00e9", "n": [1, 2.5, true, null], "data": "short",
            |"other":"${Base64.encode(bytes(500))}", "uri":"data:text/plain,${"x".repeat(200)}" }
        """.trimMargin()
        val spool = MemorySpool()
        assertEquals(json, extract(json, spool))
        assertTrue(spool.committed.isEmpty())
    }

    @Test
    fun `escaped slashes and line breaks are part of a payload`() {
        val image = bytes(900)
        val encoded = Base64.encode(image).chunked(76).joinToString("\\n").replace("/", "\\/")
        val spool = MemorySpool()

        val out = extract("""{"uri":"data:image/png;base64,$encoded"}""", spool)

        assertEquals("""{"uri":"${CachedMedia.uri("image/png", "f0")}"}""", out)
        assertContentEquals(image, spool.committed.single())
    }

    @Test
    fun `a payload that stops being base64 is left out like the message cache does`() {
        val head = Base64.encode(bytes(300))
        val spool = MemorySpool()

        val out = extract("""{"uri":"data:image/png;base64,$head not base64","data":"$head!","x":1}""", spool)

        assertEquals("""{"uri":"data:image/png;base64,","data":"","x":1}""", out)
        assertTrue(spool.committed.isEmpty())
        assertEquals(2, spool.discarded)
    }

    @Test
    fun `a failing sink keeps the page readable`() {
        val spool = object : MediaSpool {
            override fun begin(): MediaSink = object : MediaSink {
                override fun write(bytes: ByteArray, offset: Int, length: Int) = throw IllegalStateException("disk full")
                override fun commit(): String = error("unreachable")
                override fun discard() = Unit
            }
        }
        val out = extract("""{"uri":"data:image/png;base64,${Base64.encode(bytes(70_000))}"}""", spool)
        assertEquals("""{"uri":"data:image/png;base64,"}""", out)
    }

    @Test
    fun `a sixty megabyte payload streams through without being held`() {
        val size = 60L * 1024 * 1024
        val pattern: (Long) -> Byte = { (it * 131 + 17).toByte() }
        val spool = CountingSpool(pattern)
        val extractor = MediaExtractor(spool)
        extractor.write("""{"data":[{"files":[{"mime":"image/png","data":"""".encodeToByteArray())
        // Encodes the payload 48 KiB at a time, as a server stream would deliver it.
        val raw = ByteArray(48 * 1024)
        var produced = 0L
        while (produced < size) {
            val n = minOf(raw.size.toLong(), size - produced).toInt()
            for (i in 0 until n) raw[i] = pattern(produced + i)
            produced += n
            val encoded = if (n == raw.size) Base64.encodeToByteArray(raw) else Base64.encodeToByteArray(raw, 0, n)
            extractor.write(encoded)
        }
        extractor.write(""""}]}]}""".encodeToByteArray())

        val out = extractor.finish()

        assertEquals("""{"data":[{"files":[{"mime":"image/png","data":"${CachedMedia.uri("", "big")}"}]}]}""", out)
        assertEquals(listOf(size), spool.sizes)
        assertEquals(0, spool.mismatches)
    }
}
