package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ProjectFolderKind
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import io.github.beppe2880.opencodemobile.core.domain.ProjectSort
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import kotlin.test.Test
import kotlin.test.assertEquals

class ProjectRankingTest {

    private val day = 24 * 3_600_000L
    private val now = 100 * day
    private val since = now - PROJECT_USE_WINDOW_MS

    private fun project(id: String, directory: String, updated: Long = 0, name: String? = null) = Project(id, directory, name, "git", updated)

    private fun session(directory: String, updated: Long, parent: String? = null) = Session(
        id = "s$directory$updated", parentId = parent, projectId = "p", title = "t", directory = directory,
        agent = null, model = null, cost = 0.0, tokens = TokenUsage(), outcome = null,
        createdAt = updated, updatedAt = updated, archivedAt = null,
    )

    @Test
    fun moreSessionsThisWeekWinOverTheLatestOne() {
        val projects = listOf(project("once", "/once", updated = now), project("week", "/week"), project("idle", "/idle", updated = now - day))
        val use = projectUse(
            listOf(
                session("/once", now - 1),
                session("/week", now - 2 * day),
                session("/week", now - 3 * day),
                session("/week", now - 20 * day),
            ),
            since,
        )

        assertEquals(ProjectUse(recentSessions = 2, latest = now - 2 * day), use["/week"])
        assertEquals(listOf("week", "once", "idle"), sortProjects(projects, ProjectSort.MostUsed, use).map { it.id })
    }

    @Test
    fun tiesGoToTheLatestActivityThenToTheProjectUpdate() {
        val projects = listOf(
            project("a", "/a", updated = 5),
            project("b", "/b", updated = 1),
            project("old", "/old", updated = 9),
            project("new", "/new", updated = 10),
        )
        val use = projectUse(listOf(session("/a", now - 2 * day), session("/b", now - day), session("/old", now - 30 * day)), since)

        // Sessions older than the window count for nothing: /old falls back to its own update time.
        assertEquals(listOf("b", "a", "new", "old"), sortProjects(projects, ProjectSort.MostUsed, use).map { it.id })
    }

    @Test
    fun withoutRecentSessionsTheProjectUpdateTimeOrders() {
        val projects = listOf(project("a", "/a", 1), project("b", "/b", 3), project("c", "/c", 2))
        assertEquals(listOf("b", "c", "a"), sortProjects(projects, ProjectSort.MostUsed, emptyMap()).map { it.id })
    }

    @Test
    fun subagentSessionsDoNotCount() {
        val use = projectUse(listOf(session("/a", now, parent = "root"), session("/a", now - 1)), since)
        assertEquals(ProjectUse(1, now - 1), use["/a"])
    }

    @Test
    fun trailingSeparatorsNameTheSameDirectory() {
        val use = projectUse(listOf(session("/a/", now), session("/a", now - 1), session("C:\\work\\app\\", now), session("C:/work/app", now - 1)), since)

        assertEquals(2, use["/a"]?.recentSessions)
        assertEquals(2, use["C:\\work\\app"]?.recentSessions)
        val projects = listOf(project("x", "/x", updated = 5), project("app", "C:\\work\\app"), project("a", "/a/"))
        assertEquals(listOf("app", "a", "x"), sortProjects(projects, ProjectSort.MostUsed, use).map { it.id })
    }

    @Test
    fun recentAndNameOrders() {
        val projects = listOf(project("z", "/z", 50, name = "zeta"), project("a", "/a", 10, name = "Alpha"), project("m", "/m", 20, name = "mid"))
        val use = projectUse(listOf(session("/a", 100)), since)

        assertEquals(listOf("a", "z", "m"), sortProjects(projects, ProjectSort.Recent, use).map { it.id })
        assertEquals(listOf("a", "m", "z"), sortProjects(projects, ProjectSort.Name, use).map { it.id })
    }

    @Test
    fun temporaryFoldersAndWorktreesAreLeftOutUnlessShownOrSelected() {
        val projects = listOf(
            project("app", "/home/dev/app", 1),
            project("tmp", "/tmp/opencode/scratch", 2),
            project("wt", "/home/dev/.local/share/opencode/worktree/abc123/feature", 3),
            project("hid", "/home/dev/hidden", 4),
        )
        val hidden = setOf("/home/dev/hidden")

        val defaults = sheetProjects(projects, hidden, ProjectListOptions(), "/tmp/opencode", emptyMap(), selectedDirectory = "")
        assertEquals(listOf("app"), defaults.shown.map { it.id })
        assertEquals(listOf("wt", "tmp"), defaults.byRule.map { it.id })
        assertEquals(listOf("hid"), defaults.byHand.map { it.id })
        assertEquals(setOf(ProjectFolderKind.Temporary, ProjectFolderKind.Worktree), defaults.ruleKinds)

        val withTemp = sheetProjects(projects, hidden, ProjectListOptions(showTemporary = true), null, emptyMap(), selectedDirectory = null)
        assertEquals(listOf("tmp", "app"), withTemp.shown.map { it.id })
        assertEquals(setOf(ProjectFolderKind.Worktree), withTemp.ruleKinds)

        val selected = sheetProjects(projects, hidden, ProjectListOptions(), null, emptyMap(), selectedDirectory = "/tmp/opencode/scratch/")
        assertEquals(listOf("tmp", "app"), selected.shown.map { it.id })
        assertEquals(listOf("wt"), selected.byRule.map { it.id })

        val everything =
            sheetProjects(projects, emptySet(), ProjectListOptions(ProjectSort.Name, showTemporary = true, showWorktrees = true), null, emptyMap(), null)
        // By display name: app, feature, hidden, scratch.
        assertEquals(listOf("app", "wt", "hid", "tmp"), everything.shown.map { it.id })
        assertEquals(emptyList(), everything.byRule)
    }

    @Test
    fun theSheetCollapsesToTheFiveMostUsedProjects() {
        val projects = (1..8).map { project("p$it", "/p$it", updated = it.toLong()) } + project("tmp", "/tmp/x", updated = 99)
        val use = projectUse((1..8).flatMap { n -> (1..n).map { session("/p$n", now - it) } }.filter { it.directory != "/p8" }, since)
        val groups = sheetProjects(projects, emptySet(), ProjectListOptions(), null, use, selectedDirectory = "/p8")

        assertEquals(listOf("p7", "p6", "p5", "p4", "p3", "p8"), visibleProjects(groups.shown, "", showAll = false, selectedDirectory = "/p8").map { it.id })
        assertEquals(listOf("tmp"), groups.byRule.map { it.id })
    }
}
