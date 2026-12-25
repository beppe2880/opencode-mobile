package io.github.beppe2880.opencodemobile.core.ui.selection

import kotlin.test.Test
import kotlin.test.assertEquals

class SpeechChunksTest {
    @Test
    fun longTextsAreCutAtSpaces() {
        assertEquals(listOf("one two"), speechChunks(" one two ", 10))
        assertEquals(listOf("one two", "three four", "five"), speechChunks("one two three four five", 10))
        assertEquals(listOf("abcde", "fgh"), speechChunks("abcdefgh", 5))
        assertEquals(emptyList(), speechChunks("  ", 5))
    }
}
