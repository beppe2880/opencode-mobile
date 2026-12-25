package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProjectIconTest {

    @Test
    fun theChosenIconWinsOverTheOneFound() {
        assertEquals(ProjectIcon("data:image/png,b", "blue"), ProjectIcon.of("data:image/png,a", "data:image/png,b", "blue"))
        assertEquals(ProjectIcon("data:image/png,a"), ProjectIcon.of("data:image/png,a", "", null))
    }

    @Test
    fun remoteAndVeryLargeImagesAreLeftOut() {
        assertNull(ProjectIcon.of("https://example.com/icon.png", null, null))
        assertNull(ProjectIcon.of("data:image/png;base64," + "A".repeat(ProjectIcon.MAX_LENGTH), null, ""))
        assertEquals(ProjectIcon(color = "red"), ProjectIcon.of(null, null, "red"))
    }
}
