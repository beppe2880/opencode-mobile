package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import kotlin.test.Test
import kotlin.test.assertEquals

/** The project cards and the Projects picker leave out the folders OpenCode creates by itself, as the New session sheet does. */
class ListedProjectsTest {

    private fun project(id: String, directory: String, updated: Long) = Project(id, directory, null, "git", updated)

    private val app = project("app", "/home/me/app", 10)
    private val scratch = project("scratch", "/tmp/opencode/trailer-lab", 40)
    private val worktree = project("wt", "/home/me/.local/share/opencode/worktree/abc123/feature", 30)
    private val serverTemp = project("temp", "/srv/tmp/opencode/run", 20)

    private val state = SessionsState(projects = listOf(app, scratch, worktree, serverTemp), temporaryDirectory = "/srv/tmp/opencode")

    @Test
    fun temporaryFoldersAndWorktreesGetNoCardByDefault() {
        assertEquals(listOf("app"), state.projectCards.map { it.id })
        assertEquals(listOf("app"), state.projectPickerRows.map { it.project?.id })
    }

    @Test
    fun theFilterShowsThemAgainKindByKind() {
        val temporary = state.copy(projectListOptions = ProjectListOptions(showTemporary = true))
        assertEquals(listOf("scratch", "temp", "app"), temporary.projectCards.map { it.id })

        val worktrees = state.copy(projectListOptions = ProjectListOptions(showWorktrees = true))
        assertEquals(listOf("wt", "app"), worktrees.projectCards.map { it.id })
    }

    @Test
    fun theProjectSearchStillFindsThem() {
        val searching = state.copy(projectPicker = ProjectPickerState(query = "trailer"))
        assertEquals(listOf("scratch"), searching.projectPickerRows.map { it.project?.id })
    }

    @Test
    fun aFilteredTemporaryFolderStaysFirstInThePicker() {
        val filtered = state.copy(directoryFilter = scratch.directory, projectPicker = ProjectPickerState())
        assertEquals(listOf("scratch", "app"), filtered.projectPickerRows.map { it.project?.id })
    }
}
