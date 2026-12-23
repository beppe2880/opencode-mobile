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
    fun `the recommended engine follows the add-on until the user chooses`() {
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
    fun `the add-on is used only when installed, signed alike and built for this cpu`() {
        val sha = "a".repeat(64)

        assertEquals(DebianAddon.NotInstalled, DebianAddon.decide(installed = false, sameKey = false, abi = "arm64-v8a", checksum = null))
        assertEquals(DebianAddon.Untrusted, DebianAddon.decide(installed = true, sameKey = false, abi = "arm64-v8a", checksum = sha))
        assertEquals(DebianAddon.OtherAbi, DebianAddon.decide(installed = true, sameKey = true, abi = null, checksum = sha))
        assertEquals(DebianAddon.OtherAbi, DebianAddon.decide(installed = true, sameKey = true, abi = "arm64-v8a", checksum = null))
        assertEquals(DebianAddon.Available(sha), DebianAddon.decide(installed = true, sameKey = true, abi = "arm64-v8a", checksum = "$sha\n"))
    }

    @Test
    fun `only a lowercase hex sha-256 is accepted`() {
        assertEquals("0".repeat(64), DebianAddon.parseSha256(" ${"0".repeat(64)}\n"))
        assertNull(DebianAddon.parseSha256("A".repeat(64)))
        assertNull(DebianAddon.parseSha256("0".repeat(63)))
        assertNull(DebianAddon.parseSha256("${"0".repeat(64)}  rootfs.bin"))
    }

    @Test
    fun `cpu architectures map to payload abis like start_sh`() {
        assertEquals("arm64-v8a", DebianAddon.abiOf("aarch64"))
        assertEquals("x86_64", DebianAddon.abiOf("x86_64"))
        assertNull(DebianAddon.abiOf("armv7l"))
        assertNull(DebianAddon.abiOf(null))
    }
}
