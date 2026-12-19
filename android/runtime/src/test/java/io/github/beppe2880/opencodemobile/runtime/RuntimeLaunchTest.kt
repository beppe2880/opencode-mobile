package io.github.beppe2880.opencodemobile.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RuntimeLaunchTest {

    @Test
    fun `reads the loopback port from the listening line`() {
        assertEquals(43123, parseListeningPort("""{"url":"http://127.0.0.1:43123"}"""))
        assertEquals(80, parseListeningPort("""  {"url":"http://localhost:80/","pid":12}  """))
    }

    @Test
    fun `refuses lines that are not a loopback http url`() {
        assertNull(parseListeningPort("Listening on http://127.0.0.1:4096"))
        assertNull(parseListeningPort("""{"url":"http://192.168.1.5:4096"}"""))
        assertNull(parseListeningPort("""{"url":"https://127.0.0.1:4096"}"""))
        assertNull(parseListeningPort("""{"url":"http://127.0.0.1"}"""))
        assertNull(parseListeningPort("""{"url":4096}"""))
        assertNull(parseListeningPort("""["http://127.0.0.1:4096"]"""))
        assertNull(parseListeningPort(""))
    }

    @Test
    fun `finds the listening line among bounded output lines`() {
        fun read(text: String, maxLineBytes: Int = 64, maxLines: Int = 10) = readListeningPort(text.byteInputStream(), maxLineBytes, maxLines)

        assertEquals(4321, read("booting\n{\"url\":\"http://127.0.0.1:4321\"}\nlater"))
        assertEquals(4321, read("""{"url":"http://127.0.0.1:4321"}"""))
        assertNull(read("x".repeat(100) + """{"url":"http://127.0.0.1:4321"}""" + "\n"))
        assertEquals(4321, read("x".repeat(100) + "\n" + """{"url":"http://127.0.0.1:4321"}""" + "\n"))
        assertNull(read("a\nb\nc\n" + """{"url":"http://127.0.0.1:4321"}""" + "\n", maxLines = 3))
        assertNull(read("no url\n"))
    }

    @Test
    fun `launches start sh in the workspace with private directories and the password`() {
        val root = File("/data/user/0/app")
        val directories = RuntimeDirectories(
            libraries = File("/data/app/x/lib/arm64"),
            assets = root.resolve("files/runtime/current"),
            home = root.resolve("files/home"),
            workspace = root.resolve("files/workspace"),
            temp = root.resolve("cache/tmp"),
            cache = root.resolve("cache/xdg"),
        )

        val spec = launchSpec(directories, "secret")

        assertEquals(listOf("/system/bin/sh", "/data/user/0/app/files/runtime/current/start.sh"), spec.command)
        assertEquals(File("/data/user/0/app/files/workspace"), spec.workingDirectory)
        assertEquals(
            mapOf(
                "RUNTIME_LIB_DIR" to "/data/app/x/lib/arm64",
                "RUNTIME_ASSETS" to "/data/user/0/app/files/runtime/current",
                "HOME" to "/data/user/0/app/files/home",
                "TMPDIR" to "/data/user/0/app/cache/tmp",
                "XDG_CONFIG_HOME" to "/data/user/0/app/files/home/.config",
                "XDG_DATA_HOME" to "/data/user/0/app/files/home/.local/share",
                "XDG_STATE_HOME" to "/data/user/0/app/files/home/.local/state",
                "XDG_CACHE_HOME" to "/data/user/0/app/cache/xdg",
                "SHELL" to "/system/bin/sh",
                "PATH" to "/data/user/0/app/files/runtime/current/bin:/data/app/x/lib/arm64:/system/bin",
                "OPENCODE_PASSWORD" to "secret",
            ),
            spec.environment,
        )
    }

    @Test
    fun `every launch gets a new url safe password`() {
        val first = newRuntimePassword()
        val second = newRuntimePassword()
        assertNotEquals(first, second)
        assertEquals(43, first.length)
        assertTrue(first.all { it.isLetterOrDigit() || it == '-' || it == '_' })
    }

    @Test
    fun `replies carry connection details only while running`() {
        assertEquals(mapOf("state" to "running", "port" to 4100, "password" to "pw"), RuntimeContract.reply(RuntimeStatus.Running(4100, "pw")))
        val others = listOf(
            RuntimeStatus.Unavailable to "unavailable",
            RuntimeStatus.Stopped to "stopped",
            RuntimeStatus.Starting to "starting",
            RuntimeStatus.Stopping to "stopping",
            RuntimeStatus.Error to "error",
        )
        others.forEach { (status, state) -> assertEquals(mapOf("state" to state), RuntimeContract.reply(status)) }
    }

    @Test
    fun `the running status never prints its password`() {
        assertFalse("pw-secret" in RuntimeStatus.Running(4100, "pw-secret").toString())
    }
}
