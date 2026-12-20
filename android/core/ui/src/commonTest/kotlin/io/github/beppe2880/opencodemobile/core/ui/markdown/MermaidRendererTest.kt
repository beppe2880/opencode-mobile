package io.github.beppe2880.opencodemobile.core.ui.markdown

import io.github.beppe2880.opencodemobile.core.ui.theme.OcDarkColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcLightColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private class FakePage(val listener: MermaidPageListener) : MermaidPage {
    val scripts = mutableListOf<String>()
    var destroyed = false

    override fun evaluate(script: String) {
        scripts += script
    }

    override fun destroy() {
        destroyed = true
    }

    /** The request id of the last script. */
    val lastId: String get() = Regex("""ocRender\("(\d+)"""").find(scripts.last())!!.groupValues[1]
}

@OptIn(ExperimentalCoroutinesApi::class)
class MermaidRendererTest {
    @Test
    fun theSessionWaitsForThePageAndMatchesAnswersById() = runTest {
        lateinit var page: FakePage
        val session = MermaidPageSession({ FakePage(it).also { created -> page = created } })
        val first = async { session.render("graph TD", "{}", 2f) }
        runCurrent()
        assertTrue(page.scripts.isEmpty(), "Nothing is sent before the page is ready")
        session.onReady()
        runCurrent()
        val script = page.scripts.single()
        assertTrue(script.startsWith("window.ocRender(\"1\", \"graph TD\", {}, 2.0,"), script)
        session.onDone("7", "ignored", "2")
        session.onDone("1", "cG5n", "2.5")
        val raster = first.await()!!
        assertEquals("cG5n", raster.data)
        assertEquals(2.5f, raster.scale)
        assertTrue(session.healthy)

        val second = async { session.render("graph LR", "{}", 2f) }
        runCurrent()
        session.onFail(page.lastId, "Parse error")
        assertNull(second.await())
        assertTrue(session.healthy, "A rejected source does not mean the page is broken")
    }

    @Test
    fun aPageThatNeverLoadsIsUnhealthy() = runTest {
        val session = MermaidPageSession({ FakePage(it) }, timeout = 5.seconds)
        val result = async { session.render("graph TD", "{}", 1f) }
        advanceTimeBy(6.seconds)
        assertNull(result.await())
        assertFalse(session.healthy)
    }

    @Test
    fun aDiagramIsRenderedOnceAndCached() = runTest {
        val pages = mutableListOf<FakePage>()
        val renderer = MermaidRenderer(
            { FakePage(it).also { page -> pages += page } },
            backgroundScope,
            idleTimeout = 30.seconds,
            decode = { MermaidResult.Failed },
        )
        val key = MermaidKey("graph TD", "{}", 2f)
        assertNull(renderer.cached(key))
        val first = async { renderer.render(key) }
        val second = async { renderer.render(key) }
        runCurrent()
        val page = pages.single()
        page.listener.onReady()
        runCurrent()
        assertEquals(1, page.scripts.size, "Two blocks of the same diagram render it once")
        page.listener.onDone(page.lastId, "cG5n", "2")
        assertSame(first.await(), second.await())
        assertSame(MermaidResult.Failed, renderer.cached(key))
        assertSame(MermaidResult.Failed, renderer.render(key))
        assertEquals(1, page.scripts.size)

        // Another theme is another image.
        val dark = async { renderer.render(key.copy(theme = "{\"darkMode\":true}")) }
        runCurrent()
        page.listener.onFail(page.lastId, "x")
        dark.await()
        assertEquals(2, page.scripts.size)
    }

    @Test
    fun theIdlePageIsClosedAndOpenedAgainWhenNeeded() = runTest {
        val pages = mutableListOf<FakePage>()
        val renderer = MermaidRenderer({ FakePage(it).also { page -> pages += page } }, backgroundScope, idleTimeout = 30.seconds)
        suspend fun renderFailing(source: String) {
            val result = async { renderer.render(MermaidKey(source, "{}", 1f)) }
            runCurrent()
            pages.last().listener.onReady()
            runCurrent()
            pages.last().listener.onFail(pages.last().lastId, "x")
            result.await()
        }
        renderFailing("a")
        advanceTimeBy(20.seconds)
        assertFalse(pages.single().destroyed)
        advanceTimeBy(11.seconds)
        assertTrue(pages.single().destroyed)
        renderFailing("b")
        assertEquals(2, pages.size)
    }

    @Test
    fun theCacheDropsTheLeastRecentlyUsedBeyondItsBounds() {
        val cache = MermaidCache<String, Int>(maxEntries = 3, maxWeight = 10) { it.toLong() }
        cache.put("a", 1)
        cache.put("b", 1)
        cache.put("c", 1)
        assertEquals(1, cache["a"])
        cache.put("d", 1)
        assertNull(cache["b"], "b was the least recently used")
        cache.put("big", 9)
        assertEquals(2, cache.size)
        assertEquals(9, cache["big"])
        cache.put("huge", 50)
        assertEquals(1, cache.size, "The newest stays even when too big")
    }

    @Test
    fun theConfigFollowsTheTheme() {
        val light = mermaidConfig(OcLightColors)
        val dark = mermaidConfig(OcDarkColors)
        assertNotEquals(light, dark)
        assertTrue("\"darkMode\":false" in light)
        assertTrue("\"darkMode\":true" in dark)
        assertTrue("\"htmlLabels\":false" in light)
        assertTrue("\"primaryTextColor\":\"#161616\"" in light, light)
        // Translucent colors are blended with the background: Mermaid computes its shades from them.
        assertFalse(Regex("\"#[0-9a-f]{8}\"").containsMatchIn(light))
    }
}
