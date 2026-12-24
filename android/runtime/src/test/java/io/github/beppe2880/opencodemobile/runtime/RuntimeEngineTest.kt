package io.github.beppe2880.opencodemobile.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeEngineTest {

    @Test
    fun `a missing or unknown value is no choice`() {
        assertNull(EnginePreference.parse(null))
        assertNull(EnginePreference.parse("debian"))
        assertEquals(RuntimeEngine.DEBIAN, EnginePreference.parse("DEBIAN"))
    }

    @Test
    fun `the recommended engine follows the app until the user chooses`() {
        var recommended = RuntimeEngine.NATIVE
        var stored: String? = null
        val preference = EnginePreference(load = { stored }, save = { stored = it }, recommended = { recommended })
        assertEquals(RuntimeEngine.NATIVE, preference.engine.value)

        recommended = RuntimeEngine.DEBIAN
        preference.refresh()
        assertEquals(RuntimeEngine.DEBIAN, preference.engine.value)
        assertNull(stored)

        preference.select(RuntimeEngine.NATIVE)
        preference.refresh()
        assertEquals(RuntimeEngine.NATIVE, preference.engine.value)
    }

    @Test
    fun `a selection is stored once and survives a reload`() {
        var stored: String? = null
        val preference = EnginePreference(load = { stored }, save = { stored = it })

        assertTrue(preference.select(RuntimeEngine.DEBIAN))
        assertFalse(preference.select(RuntimeEngine.DEBIAN))

        assertEquals(RuntimeEngine.DEBIAN, preference.engine.value)
        assertEquals(RuntimeEngine.DEBIAN, EnginePreference(load = { stored }, save = {}).engine.value)
    }

    @Test
    fun `only a lowercase hex sha-256 is accepted`() {
        assertEquals("0".repeat(64), DebianArchive.parseSha256(" ${"0".repeat(64)}\n"))
        assertNull(DebianArchive.parseSha256("A".repeat(64)))
        assertNull(DebianArchive.parseSha256("0".repeat(63)))
        assertNull(DebianArchive.parseSha256("${"0".repeat(64)}  rootfs.bin"))
    }

    @Test
    fun `cpu architectures map to payload abis like start_sh`() {
        assertEquals("arm64-v8a", DebianArchive.abiOf("aarch64"))
        assertEquals("x86_64", DebianArchive.abiOf("x86_64"))
        assertNull(DebianArchive.abiOf("armv7l"))
        assertNull(DebianArchive.abiOf(null))
    }
}
