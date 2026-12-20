package io.github.beppe2880.opencodemobile.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PayloadExtractorTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun apk(vararg entries: Pair<String, String>): File = temp.root.resolve("app.apk").also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
    }

    @Test
    fun `extracts the runtime assets once per install`() {
        val root = temp.newFolder("runtime")
        val extractor = PayloadExtractor(
            apk("assets/runtime/start.sh" to "exec serve", "assets/runtime/lib/.hidden/_x.js" to "x", "assets/other.txt" to "no", "classes.dex" to "no"),
            root,
        )

        assertTrue(extractor.isBundled())
        val current = extractor.extract()

        assertEquals("exec serve", current.resolve("start.sh").readText())
        assertEquals("x", current.resolve("lib/.hidden/_x.js").readText())
        assertFalse(root.resolve("other.txt").exists())
        current.resolve("marker").writeText("kept")
        assertTrue(extractor.extract().resolve("marker").exists())
    }

    @Test
    fun `each engine extracts only its own prefix`() {
        val file = apk("assets/runtime/start.sh" to "exec bun", "assets/runtime-debian/start.sh" to "exec proot")
        val native = PayloadExtractor(file, temp.newFolder("native"))
        val debian = PayloadExtractor(file, temp.newFolder("debian"), PayloadExtractor.DEBIAN_PREFIX)

        assertEquals("exec bun", native.extract().resolve("start.sh").readText())
        assertEquals("exec proot", debian.extract().resolve("start.sh").readText())
        assertFalse(PayloadExtractor(apk("assets/runtime/start.sh" to "x"), temp.newFolder("none"), PayloadExtractor.DEBIAN_PREFIX).isBundled())
    }

    @Test
    fun `a reinstalled apk with another payload is extracted again`() {
        val root = temp.newFolder("runtime")
        apk("assets/runtime/start.sh" to "exec old")
        val extractor = PayloadExtractor(temp.root.resolve("app.apk"), root)
        extractor.extract().resolve("marker").writeText("old")

        // Same path, version and entry names: only the content changes.
        apk("assets/runtime/start.sh" to "exec new")
        val current = extractor.extract()

        assertEquals("exec new", current.resolve("start.sh").readText())
        assertFalse(current.resolve("marker").exists())
    }

    @Test
    fun `an apk without start sh is not bundled`() {
        val extractor = PayloadExtractor(apk("assets/runtime/readme" to "x"), temp.newFolder("runtime"))

        assertFalse(extractor.isBundled())
        assertThrows(IOException::class.java) { extractor.extract() }
    }

    @Test
    fun `entries escaping the runtime directory are refused`() {
        val root = temp.newFolder("runtime")
        val extractor = PayloadExtractor(apk("assets/runtime/start.sh" to "x", "assets/runtime/../../evil" to "x"), root)

        assertThrows(SecurityException::class.java) { extractor.extract() }
        assertFalse(root.resolve("current").exists())
        assertFalse(temp.root.resolve("evil").exists())
    }

    @Test
    fun `unsafe paths are rejected`() {
        listOf("/abs", "a/../b", "./a", "a//b", "a\\b", "..").forEach { path ->
            assertThrows(path, SecurityException::class.java) { PayloadExtractor.safeRelativePath(path) }
        }
        assertEquals("a${File.separator}b", PayloadExtractor.safeRelativePath("a/b/"))
    }
}
