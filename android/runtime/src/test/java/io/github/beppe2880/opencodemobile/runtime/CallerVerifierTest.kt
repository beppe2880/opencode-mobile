package io.github.beppe2880.opencodemobile.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallerVerifierTest {

    private val client = "io.github.beppe2880.opencodemobile.debug"

    private fun verifier(packages: Map<Int, Array<String>> = mapOf(10100 to arrayOf(client)), clientUid: Int? = 10100, signed: Boolean = true) =
        CallerVerifier(client, packages::get, { if (it == client) clientUid else null }, { signed })

    @Test
    fun `accepts the client signed with this key`() {
        assertTrue(verifier().isTrusted(10100))
    }

    @Test
    fun `rejects other apps, unknown and missing uids`() {
        val verifier = verifier(mapOf(10100 to arrayOf(client), 10200 to arrayOf("com.example.other")))
        assertFalse(verifier.isTrusted(10200))
        assertFalse(verifier.isTrusted(10300))
        assertFalse(verifier.isTrusted(-1))
    }

    @Test
    fun `rejects a client signed with another key`() {
        assertFalse(verifier(signed = false).isTrusted(10100))
    }

    @Test
    fun `rejects a shared uid that is not the client's own`() {
        assertFalse(verifier(mapOf(10200 to arrayOf(client)), clientUid = 10100).isTrusted(10200))
    }
}
