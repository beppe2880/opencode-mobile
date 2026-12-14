package io.github.beppe2880.opencodemobile.feature.sessions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MissingDirectoriesTest {

    @Test
    fun aMissingDirectorySitsOutMorePassesEachTimeItFails() {
        val missing = MissingDirectories()
        val asked = mutableListOf<Int>()
        repeat(40) { pass ->
            if ("/gone" !in missing.sitOut()) {
                asked += pass
                missing.failed("/gone")
            }
        }
        // 1, 2 and 4 passes sat out, then never more than 8.
        assertEquals(listOf(0, 2, 5, 10, 19, 28, 37), asked)
    }

    @Test
    fun activityAndReconnectsAskAtOnceAndAnAnswerForgetsIt() {
        val missing = MissingDirectories()
        missing.failed("/gone")
        missing.failed("/gone")
        missing.failed("/other")
        assertTrue(missing.isSkipped("/gone"))

        missing.retry("/gone")
        assertFalse(missing.isSkipped("/gone"))
        assertTrue(missing.isSkipped("/other"))
        // Still missing: it backs off further than before, not from the start.
        missing.failed("/gone")
        assertEquals(setOf("/gone", "/other"), missing.sitOut())
        assertEquals(setOf("/gone"), missing.sitOut())

        missing.retryAll()
        assertEquals(emptySet(), missing.sitOut())

        missing.failed("/gone")
        missing.answered("/gone")
        assertFalse(missing.isSkipped("/gone"))
        assertEquals(emptySet(), missing.sitOut())
    }

    @Test
    fun aDirectoryThatNeverFailedIsNeverSkipped() {
        val missing = MissingDirectories()
        assertFalse(missing.isSkipped("/fine"))
        missing.retry("/fine")
        missing.answered("/fine")
        assertEquals(emptySet(), missing.sitOut())
    }
}
