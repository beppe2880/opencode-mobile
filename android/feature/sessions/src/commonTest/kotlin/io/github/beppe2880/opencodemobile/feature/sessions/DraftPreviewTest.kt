package io.github.beppe2880.opencodemobile.feature.sessions

import kotlin.test.Test
import kotlin.test.assertEquals

class DraftPreviewTest {
    @Test
    fun draftIsShownOnOneLine() {
        assertEquals("Fix the feed and add tests", draftPreview("  Fix the feed\n\nand   add tests\t"))
    }

    @Test
    fun blankDraftIsEmpty() {
        assertEquals("", draftPreview(" \n "))
    }
}
