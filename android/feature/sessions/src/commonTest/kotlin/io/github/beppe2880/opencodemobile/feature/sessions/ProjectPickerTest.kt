package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Project
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProjectPickerTest {

    private fun project(id: String, directory: String, updated: Long, name: String? = null) = Project(id, directory, name, "git", updated)

    // More than the project cards show, in no particular order.
    private val projects = (1..14).map { project("p$it", "/work/p$it", it.toLong()) } + project("app", "/work/mobile", 0, name = "Mobile app")

    private fun ids(rows: List<ProjectPickerRow>) = rows.map { it.project?.id ?: it.directory }

    @Test
    fun withoutAFilterEveryProjectIsListedMostRecentActivityFirst() {
        val activity = mapOf("/work/mobile" to 100L)

        val rows = projectPickerRows(projects, activity, null, null, "")

        assertEquals(listOf("app") + (14 downTo 1).map { "p$it" }, ids(rows))
    }

    @Test
    fun theFilteredProjectComesFirstThenTheCardOrder() {
        val selected = projects.first { it.id == "p3" }

        val rows = projectPickerRows(projects, emptyMap(), "/work/p3/", selected, "")

        assertEquals(listOf("p3", "p14", "p13"), ids(rows).take(3))
        assertEquals(projects.size, rows.size)
    }

    @Test
    fun aFilteredFolderWithoutAProjectComesFirstByItsName() {
        val rows = projectPickerRows(projects, emptyMap(), "/tmp/scratch", null, "")

        assertEquals(ProjectPickerRow("scratch", "/tmp/scratch", null), rows.first())
        assertEquals(projects.size + 1, rows.size)
    }

    @Test
    fun theSearchMatchesEveryWordInTheNameOrThePath() {
        assertEquals(listOf("app"), ids(projectPickerRows(projects, emptyMap(), null, null, "MOBILE app")))
        assertEquals(listOf("app"), ids(projectPickerRows(projects, emptyMap(), null, null, "work mob")))
        assertEquals(listOf("p14", "p13", "p12", "p11", "p10", "p1"), ids(projectPickerRows(projects, emptyMap(), null, null, "p1")))
        assertEquals(emptyList(), projectPickerRows(projects, emptyMap(), "/tmp/scratch", null, "nothing"))
        // The filtered row is searched too.
        assertEquals(listOf("/tmp/scratch"), ids(projectPickerRows(projects, emptyMap(), "/tmp/scratch", null, "scr")))
    }

    @Test
    fun theFilterLabelNamesAFolderWithoutAProjectByItsLastSegment() {
        val state = SessionsState(projects = projects, directoryFilter = "/tmp/scratch/")
        assertEquals("scratch", state.filterLabel)
        assertNull(state.filteredProject)
        assertEquals("Mobile app", state.copy(directoryFilter = "/work/mobile/").filterLabel)
    }
}
