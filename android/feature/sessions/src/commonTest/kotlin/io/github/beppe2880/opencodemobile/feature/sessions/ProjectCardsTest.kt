package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import kotlin.test.Test
import kotlin.test.assertEquals

class ProjectCardsTest {

    private fun project(id: String, directory: String, updated: Long) = Project(id, directory, null, "git", updated)

    private fun session(id: String, directory: String, updated: Long) = Session(
        id = id, parentId = null, projectId = "p", title = id, directory = directory,
        agent = null, model = null, cost = 0.0, tokens = TokenUsage(), outcome = null,
        createdAt = updated, updatedAt = updated, archivedAt = null,
    )

    @Test
    fun cardsPutTheProjectWithTheLatestSessionFirst() {
        val projects = listOf(project("a", "/a", 30), project("b", "/b", 20), project("c", "/c", 10))
        val activity = projectActivity(listOf(session("s1", "/c", 100), session("s2", "/b", 50), session("s3", "/c", 40)))

        assertEquals(mapOf("/c" to 100L, "/b" to 50L), activity)
        assertEquals(listOf("c", "b", "a"), projectCards(projects, activity, limit = 10).map { it.id })
    }

    @Test
    fun projectsWithoutListedSessionsFallBackToTheirOwnUpdateTime() {
        val projects = listOf(project("a", "/a", 300), project("b", "/b", 20), project("c", "/c", 10))
        val activity = mapOf("/c" to 100L)

        assertEquals(listOf("a", "c", "b"), projectCards(projects, activity, limit = 10).map { it.id })
        assertEquals(listOf("a", "b", "c"), projectCards(projects, emptyMap(), limit = 10).map { it.id })
    }

    @Test
    fun tiesKeepTheProjectOrderAndTheCardsStopAtTheLimit() {
        val projects = (1..12).map { project("p$it", "/p$it", 5) }

        assertEquals((1..10).map { "p$it" }, projectCards(projects, emptyMap(), limit = 10).map { it.id })
    }

    @Test
    fun directoriesMatchWithOrWithoutATrailingSlash() {
        val projects = listOf(project("a", "/a/", 1), project("b", "/b", 2))
        val activity = projectActivity(listOf(session("s", "/a", 9)))

        assertEquals(listOf("a", "b"), projectCards(projects, activity, limit = 10).map { it.id })
        assertEquals("/", directoryKey("/"))
        assertEquals("/", directoryKey(""))
    }

    @Test
    fun windowsDirectoriesMatchWithOrWithoutATrailingBackslash() {
        assertEquals(directoryKey("C:\\Users\\dev\\app"), directoryKey("C:\\Users\\dev\\app\\"))
        assertEquals(directoryKey("C:\\Users\\dev\\app"), directoryKey("C:/Users/dev/app/"))
        assertEquals("C:\\", directoryKey("C:\\"))
        assertEquals(directoryKey("\\\\host\\share\\app"), directoryKey("\\\\host\\share\\app\\"))

        val projects = listOf(project("a", "C:\\work\\a\\", 1), project("b", "C:\\work\\b", 2))
        val activity = projectActivity(listOf(session("s", "C:\\work\\a", 9)))
        assertEquals(listOf("a", "b"), projectCards(projects, activity, limit = 10).map { it.id })
    }

    @Test
    fun theDotShowsTheMostUrgentStateOfTheRunningSessions() {
        val directories = mapOf("w" to "/a", "q" to "/a", "p" to "/b", "x" to "/b", "idle" to "/c")
        val busy = projectBusy(
            running = setOf("w", "q", "p", "x", "unknown"),
            waiting = mapOf("q" to SessionWaiting.Answer, "p" to SessionWaiting.Permission),
            directories = directories,
        )

        assertEquals(mapOf("/a" to ProjectBusy.Answer, "/b" to ProjectBusy.Permission), busy)
        assertEquals(mapOf("/a" to ProjectBusy.Working), projectBusy(setOf("w"), emptyMap(), directories))
    }
}
