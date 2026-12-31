package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.RunningCommand
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionAttention
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import io.github.beppe2880.opencodemobile.core.domain.isFresh
import io.github.beppe2880.opencodemobile.core.domain.runningCounts
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionProjectionTest {

    private class RecordingWrites : SessionWrites {
        val log = mutableListOf<String>()
        override fun update(serverId: String, session: Session, urgent: Boolean) {
            log += "update $serverId ${session.id}${if (urgent) " urgent" else ""}"
        }
        override fun delete(serverId: String, sessionId: String) {
            log += "delete $serverId $sessionId"
        }
    }

    private var now = 1_000L
    private val writes = RecordingWrites()
    private val projection = SessionProjection(writes, clock = { now })
    private val state get() = projection.flow(S).value

    private fun connect(serverId: String = S) = projection.onStream(serverId, connected = true)
    private fun event(event: ServerEvent, serverId: String = S) = projection.onEvent(serverId, event)
    private fun permission(id: String, session: String = "root") = PermissionRequest(id, session, "edit", listOf("a.kt"), null, canSave = false)
    private fun shell(id: String, owner: String? = "root", directory: String = "/repo") = RunningCommand(id, "sleep 60", directory, 5, owner)

    private fun read(session: Session) = projection.sessionRead(projection.begin(S), session)

    @Test
    fun unknownIsNotEmptyAndAConfirmedEmptyAnswerIsNotStale() {
        connect()
        assertEquals(Tracked.Unknown, state.running)
        assertNull(state.permissions["root"])
        read(testSession("root"))
        assertEquals(Tracked.Unknown, state.workOf(testSession("root")))
        assertNull(state.attentionOf(listOf("root")))

        projection.activeRead(projection.begin(S), emptySet())
        projection.permissionsRead(projection.begin(S), "root", emptyList())
        projection.formsRead(projection.begin(S), "root", emptyList())
        projection.shellsRead(projection.begin(S), "/repo", emptyList())

        assertEquals(Tracked.Known(emptySet<String>()), state.running)
        assertEquals(Tracked.Known(emptyList<PermissionRequest>()), state.permissions["root"])
        assertEquals(Tracked.Known(RunningWork()), state.workOf(testSession("root")))
        assertEquals(Tracked.Known(SessionAttention.None), state.attentionOf(listOf("root")))
    }

    @Test
    fun anAnswerConfirmsWhatItReadUnlessItWasAskedBeforeEverythingBecameProvisional() {
        // No stream yet: what the server just answered is what is known, and not in doubt.
        projection.activeRead(projection.begin(S), setOf("a"))
        assertEquals(Tracked.Known(setOf("a")), state.running)

        val before = projection.begin(S)
        connect()
        assertEquals(Tracked.Known(setOf("a"), stale = true), state.running)
        // Asked before the stream connected: events between its answer and the connection were missed.
        projection.activeRead(before, setOf("a"))
        assertTrue((state.running as Tracked.Known).stale)
        projection.activeRead(projection.begin(S), setOf("a"))
        assertFalse((state.running as Tracked.Known).stale)

        // The stream drops: provisional until the server is asked again, which it can be without a stream.
        projection.onStream(S, connected = false)
        assertEquals(Tracked.Known(setOf("a"), stale = true), state.running)
        projection.activeRead(projection.begin(S), setOf("a"))
        assertEquals(Tracked.Known(setOf("a")), state.running)
        // Further attempts to reconnect are no news; a return to the app is.
        projection.onStream(S, connected = false)
        assertFalse((state.running as Tracked.Known).stale)
        projection.markStale(S)
        assertTrue((state.running as Tracked.Known).stale)
    }

    @Test
    fun howLongAgoWorkWasKnownIsCountedForTheSessionsOwnFolderOnly() {
        connect()
        read(testSession("root"))
        read(testSession("elsewhere", directory = "/other"))
        projection.activeRead(projection.begin(S), emptySet())
        projection.shellsRead(projection.begin(S), "/repo", listOf(shell("sh1")))
        projection.shellsRead(projection.begin(S), "/other", emptyList())

        // Confirmed and kept current by events: as good now as when it was read.
        now += 120_000
        assertEquals(1, state.runningCounts("root", now)?.commands)

        // The stream drops: from here on the values only age.
        projection.onStream(S, connected = false)
        now += 20_000
        assertEquals(1, state.runningCounts("root", now)?.commands)
        // Another project is read again meanwhile: that says nothing about this one.
        projection.shellsRead(projection.begin(S), "/other", emptyList())
        projection.shellsRead(projection.begin(S), "/third", listOf(shell("x", owner = null, directory = "/third")))
        now += 20_000
        assertNull(state.runningCounts("root", now))
        assertTrue(state.shellsAt.getValue("/other") > state.shellsAt.getValue("/repo"))
        // Nor does it make the other project's work recent: the running sessions were not read again.
        assertEquals(state.runningAt, state.workKnownAt(testSession("elsewhere", directory = "/other")))

        // Its own folder and the running sessions read again: known as of now.
        projection.activeRead(projection.begin(S), emptySet())
        projection.shellsRead(projection.begin(S), "/repo/", listOf(shell("sh1")))
        assertEquals(1, state.runningCounts("root", now)?.commands)
    }

    @Test
    fun aFolderIsOneListHoweverItsPathIsWrittenAndACommandThatEndedDoesNotPutEveryFolderInDoubt() {
        connect()
        read(testSession("root", directory = "/repo/"))
        projection.activeRead(projection.begin(S), emptySet())
        projection.shellsRead(projection.begin(S), "/repo", listOf(shell("sh1"), shell("sh2")))
        projection.shellsRead(projection.begin(S), "/other", listOf(shell("o1", owner = null, directory = "/other")))

        assertEquals(listOf("sh1", "sh2"), state.work.getValue("root").commands.map { it.id })
        assertEquals(setOf("/repo", "/other"), state.shells.keys)
        assertEquals(listOf("o1"), state.unassignedIn("/other/").map { it.id })

        // The event does not say where the command ran: it leaves by its id, and nothing else is in doubt.
        event(ServerEvent.ShellsChanged(null, endedId = "sh1"))
        val left = RunningWork(commands = listOf(shell("sh2").copy(sessionId = "root")))
        assertEquals(Tracked.Known(left), state.workOf(testSession("root", directory = "/repo/")))
        assertTrue(state.shells.getValue("/other").isFresh)

        // A command that started somewhere unknown does put every list in doubt.
        event(ServerEvent.ShellsChanged(null))
        assertFalse(state.shells.getValue("/other").isFresh)
        assertFalse(state.shells.getValue("/repo").isFresh)
    }

    @Test
    fun foldersSomeoneIsAboutToListAreTheirsUntilListedGivenBackOrTooOld() {
        connect()
        projection.shellsRead(projection.begin(S), "/a", listOf(shell("a1", directory = "/a")))
        projection.shellsRead(projection.begin(S), "/b", listOf(shell("b1", directory = "/b")))
        projection.shellsRead(projection.begin(S), "/c", emptyList())
        projection.markStale(S)

        // The list starts scanning its folders, however their paths are written.
        val claim = projection.claimShells(S, listOf("/a/", "/b", "/c", "/never-read"))
        assertEquals(setOf("/a", "/b", "/c", "/never-read"), projection.claimedShells(S))
        assertTrue(projection.claimedShells("other").isEmpty())

        // One listed since is no longer waited for; an event about it afterwards is someone else's to read.
        projection.shellsRead(projection.begin(S), "/a", listOf(shell("a1", directory = "/a")))
        assertEquals(setOf("/b", "/c", "/never-read"), projection.claimedShells(S))
        // A list asked before the claim was taken does not count as the scan's.
        val before = SessionProjection(clock = { now })
        before.onStream(S, connected = true)
        val early = before.begin(S)
        val taken = before.claimShells(S, listOf("/a"))
        before.shellsRead(early, "/a", emptyList())
        assertEquals(setOf("/a"), before.claimedShells(S))
        assertFalse(before.release(taken))

        // Given back with /b never listed and still showing a command nobody confirmed: someone has to read it.
        // /c shows nothing and /never-read was never known: nothing to read there.
        assertTrue(projection.release(claim))
        assertTrue(projection.claimedShells(S).isEmpty())
        // Giving it back twice is giving it back once.
        assertFalse(projection.release(claim))

        // A scan that got to everything leaves nothing to anyone.
        val complete = projection.claimShells(S, listOf("/b"))
        projection.shellsRead(projection.begin(S), "/b", emptyList())
        assertFalse(projection.release(complete))

        // Two scans overlap: the folder stays claimed until the last gives it back.
        projection.markStale(S)
        projection.shellsRead(projection.begin(S), "/b", listOf(shell("b2", directory = "/b")))
        projection.markStale(S)
        val first = projection.claimShells(S, listOf("/b"))
        val second = projection.claimShells(S, listOf("/b"))
        assertFalse(projection.release(first))
        assertEquals(setOf("/b"), projection.claimedShells(S))
        assertTrue(projection.release(second))

        // A holder that went away without a word cannot keep a folder from being read for ever.
        projection.claimShells(S, listOf("/b"))
        now += 14_000
        assertEquals(setOf("/b"), projection.claimedShells(S))
        now += 2_000
        assertTrue(projection.claimedShells(S).isEmpty())
    }

    @Test
    fun aSessionTheServerDoesNotFindIsNotADeletedOne() {
        connect()
        read(testSession("a"))
        writes.log.clear()
        val older = projection.begin(S)

        projection.sessionGone(projection.begin(S), "a")

        // Gone from memory, so nothing shows it as known; not told as deleted, and not taken out of the device's lists.
        assertNull(state.sessions["a"])
        assertFalse("a" in state.deleted)
        assertTrue(writes.log.isEmpty())
        // An answer asked before that one does not bring it back.
        assertNull(projection.sessionRead(older, testSession("a", title = "Older")))
        // The next answer that has it is the server's word again, as is a row of the device.
        assertEquals("Back", projection.sessionRead(projection.begin(S), testSession("a", title = "Back"))?.title)

        // A deletion the server confirmed is another matter.
        event(ServerEvent.SessionChanged("a", deleted = true))
        assertTrue("a" in state.deleted)
        assertEquals("delete $S a", writes.log.last())
        // A "not found" that an event about the session followed is the older of the two.
        read(testSession("b"))
        val asked = projection.begin(S)
        event(ServerEvent.SessionChanged("b", change = ServerEvent.SessionChange.Renamed("Alive")))
        projection.sessionGone(asked, "b")
        assertEquals("Alive", state.sessions["b"]?.title)
    }

    @Test
    fun anAnswerDoesNotUndoWhatAnEventSaidAfterItWasAsked() {
        connect()
        val ticket = projection.begin(S)
        event(ServerEvent.ExecutionStarted("late"))
        event(ServerEvent.ExecutionEnded("done", SessionOutcome.Succeeded))

        val reconciled = projection.activeRead(ticket, setOf("done", "other"))

        assertEquals(setOf("other", "late"), reconciled)
        assertEquals(setOf("other", "late"), state.running.valueOrNull)
    }

    @Test
    fun anOlderAnswerArrivingAfterANewerOneIsDropped() {
        connect()
        val older = projection.begin(S)
        val newer = projection.begin(S)
        projection.activeRead(newer, setOf("b"))

        assertEquals(setOf("b"), projection.activeRead(older, setOf("a")))
        assertEquals(setOf("b"), state.running.valueOrNull)

        projection.permissionsRead(newer, "root", emptyList())
        assertEquals(emptyList(), projection.permissionsRead(older, "root", listOf(permission("p1"))))
    }

    @Test
    fun requestsFollowEventsAndAnAnswerOnItsWayKeepsThem() {
        connect()
        projection.permissionsRead(projection.begin(S), "root", emptyList())
        val ticket = projection.begin(S)
        event(ServerEvent.PermissionChanged("root", asked = permission("p2")))
        event(ServerEvent.PermissionChanged("root", repliedId = "p1"))

        // Asked before both events: it still lists the answered one and misses the new one.
        val reconciled = projection.permissionsRead(ticket, "root", listOf(permission("p1")))

        assertEquals(listOf("p2"), reconciled.map { it.id })
        assertEquals(Tracked.Known(SessionAttention.Permission), state.attentionOf(listOf("root")))

        // Answered from a chat: gone for everyone before any event.
        projection.permissionAnswered(S, "root", "p2")
        assertEquals(Tracked.Known(emptyList<PermissionRequest>()), state.permissions["root"])
    }

    @Test
    fun aRequestKnownOnlyFromItsEventIsProvisional() {
        connect()
        event(ServerEvent.PermissionChanged("child", asked = permission("p1", "child")))

        assertEquals(Tracked.Known(listOf(permission("p1", "child")), stale = true), state.permissions["child"])
        // The root was never read: its own requests are unknown, but the child's is a sure answer.
        assertEquals(SessionAttention.Permission, state.attentionOf(listOf("root", "child"))?.valueOrNull)
        assertNull(state.attentionOf(listOf("root")))
    }

    @Test
    fun aStoppedCommandReachesZeroAtOnceForTheRootAndItsWaitingSubagent() {
        connect()
        read(testSession("root"))
        read(testSession("child", parentId = "root"))
        projection.activeRead(projection.begin(S), emptySet())
        projection.shellsRead(projection.begin(S), "/repo", listOf(shell("sh1", owner = "child")))

        val work = state.work.getValue("root")
        assertEquals(listOf("sh1"), work.commands.map { it.id })
        assertEquals("child", work.commands.single().subagentId)
        // The subagent ended its turn, but its command still runs.
        assertEquals(listOf("child" to true), work.agents.map { it.session.id to it.waiting })

        val scan = projection.begin(S)
        event(ServerEvent.ShellsChanged("/repo", endedId = "sh1"))

        assertEquals(Tracked.Known(RunningWork()), state.workOf(testSession("root")))
        // A list of commands asked before the command ended does not bring it back.
        assertEquals(emptyList(), projection.shellsRead(scan, "/repo", listOf(shell("sh1", owner = "child"))))
        assertTrue(state.work.isEmpty())
    }

    @Test
    fun aCommandStoppedFromAChatIsGoneBeforeItsEvent() {
        connect()
        read(testSession("root"))
        projection.activeRead(projection.begin(S), emptySet())
        projection.shellsRead(projection.begin(S), "/repo", listOf(shell("sh1"), shell("sh2")))

        projection.shellStopped(S, "sh1")

        assertEquals(listOf("sh2"), state.work.getValue("root").commands.map { it.id })
    }

    @Test
    fun commandsWithoutAProvenOwnerAreNeverAttributedByDirectory() {
        connect()
        read(testSession("root"))
        projection.activeRead(projection.begin(S), emptySet())
        projection.shellsRead(projection.begin(S), "/repo", listOf(shell("orphan", owner = null), shell("unknown", owner = "nobody")))

        // Neither the command nobody owns nor the one of a session not known to be under this one.
        assertNull(state.work["root"])
        assertEquals(Tracked.Known(RunningWork()), state.workOf(testSession("root")))
        assertEquals(listOf("orphan"), state.unassignedIn("/repo").map { it.id })

        // A transcript proves the owner (servers that do not put the session on the shell).
        projection.noteShellOwners(S, mapOf("orphan" to "root"))
        assertEquals(listOf("orphan"), state.work.getValue("root").commands.map { it.id })
        assertTrue(state.unassignedIn("/repo").isEmpty())
    }

    @Test
    fun aDirectoryThatWasNotReadLeavesItsCommandsAsTheyWere() {
        connect()
        read(testSession("root"))
        read(testSession("elsewhere", directory = "/other"))
        projection.activeRead(projection.begin(S), emptySet())
        projection.shellsRead(projection.begin(S), "/repo", listOf(shell("sh1")))

        // Nothing was listed in /other: that is not a zero.
        assertEquals(Tracked.Unknown, state.workOf(testSession("elsewhere", directory = "/other")))
        assertEquals(listOf("sh1"), state.work.getValue("root").commands.map { it.id })

        // The stream dropped: the commands stay, as provisional.
        projection.onStream(S, connected = false)
        val kept = state.workOf(testSession("root")) as Tracked.Known
        assertTrue(kept.stale)
        assertEquals(listOf("sh1"), kept.value.commands.map { it.id })
    }

    @Test
    fun runningSubagentsCountUnderTheirRootAtAnyKnownDepth() {
        connect()
        read(testSession("root"))
        event(ServerEvent.SessionChanged("child", change = ServerEvent.SessionChange.Created("root")))
        event(ServerEvent.SessionChanged("grandchild", change = ServerEvent.SessionChange.Created("child")))
        projection.activeRead(projection.begin(S), setOf("root", "child", "stranger"))
        projection.shellsRead(projection.begin(S), "/repo", listOf(shell("deep", owner = "grandchild")))

        val work = state.work.getValue("root")
        assertEquals(listOf("child"), work.agents.map { it.session.id })
        assertEquals("child", work.commands.single().subagentId)
        assertEquals("grandchild", work.commands.single().sessionId)
        assertEquals(1, state.runningCounts("root", now)?.agents)
        // Known only by id: its parent's model says nothing about its own.
        assertNull(work.agents.single().session.model)
    }

    @Test
    fun aRunningSubagentCarriesTheModelItWasSwitchedTo() {
        connect()
        read(testSession("root"))
        read(testSession("child").copy(parentId = "root"))
        projection.activeRead(projection.begin(S), setOf("child"))
        fun model() = state.work.getValue("root").agents.single().session.model
        assertEquals(testSession("child").model, model())

        val fable = ModelRef("fable", "anthropic")
        event(ServerEvent.TranscriptChanged("child", "session.model.selected", model = fable))
        assertEquals(fable, model())
    }

    @Test
    fun aDeletedSessionIsNotBroughtBackByAnAnswerOnItsWay() {
        connect()
        projection.sessionsRead(projection.begin(S), listOf(testSession("a"), testSession("b")))
        projection.activeRead(projection.begin(S), setOf("a"))
        val list = projection.begin(S)
        val active = projection.begin(S)

        event(ServerEvent.SessionChanged("a", deleted = true))

        assertEquals(listOf("b"), projection.sessionsRead(list, listOf(testSession("a"), testSession("b"))).map { it.id })
        assertNull(projection.sessionRead(list, testSession("a")))
        assertEquals(emptySet(), projection.activeRead(active, setOf("a")))
        assertEquals(setOf("b"), state.sessions.keys)
        assertTrue("a" in state.deleted)
        assertEquals("delete $S a", writes.log.last())
        assertTrue(projection.restored(S, listOf(testSession("a"), testSession("b"))).map { it.id } == listOf("b"))
    }

    @Test
    fun aRenameAnArchiveAndAViewSurviveAnAnswerAskedBeforeThem() {
        connect()
        read(testSession("a", title = "Old", idleAt = 50, viewedAt = 40))
        val ticket = projection.begin(S)
        event(ServerEvent.SessionChanged("a", change = ServerEvent.SessionChange.Renamed("New"), at = 70))
        projection.archived(S, "a", archived = true)
        projection.viewed(S, "a", 50)

        val reconciled = projection.sessionRead(ticket, testSession("a", title = "Old", updatedAt = 60, idleAt = 45, viewedAt = 40))!!

        assertEquals("New", reconciled.title)
        assertEquals(now, reconciled.archivedAt)
        assertEquals(50L, reconciled.viewedAt)
        // The idle watermark is the server's alone.
        assertEquals(45L, reconciled.idleAt)
        assertEquals(70L, reconciled.updatedAt)

        // The agent a step confirmed is not lost to a session listed without one.
        event(ServerEvent.StepStarted("a", "m1", "plan", testSession("a").model!!, 5))
        assertEquals("plan", read(testSession("a").copy(agent = null))!!.agent)

        // An answer asked after them is the server's word again.
        val fresh = read(testSession("a", title = "Newer", updatedAt = 90, idleAt = 80, viewedAt = 50))!!
        assertEquals("Newer", fresh.title)
        assertNull(fresh.archivedAt)
        assertEquals(80L, fresh.idleAt)
    }

    @Test
    fun usageAndTheConfirmedAgentAndModelAreKeptInMemoryWithoutAWrite() {
        connect()
        read(testSession("a"))
        // A list is stored as a whole by whoever read it, not session by session.
        projection.sessionsRead(projection.begin(S), listOf(testSession("b"), testSession("a", title = "Listed")))
        assertEquals(listOf("update $S a"), writes.log)
        read(testSession("a"))
        writes.log.clear()

        event(ServerEvent.UsageUpdated("a", cost = 1.5, tokens = TokenUsage(input = 10)))
        // The same session read again with only its usage changed stores nothing either.
        read(testSession("a").copy(cost = 2.0, tokens = TokenUsage(input = 20)))

        assertEquals(2.0, state.sessions.getValue("a").cost, 0.0)
        assertTrue(writes.log.isEmpty())

        // The agent the server confirmed is stored once, not at every step that repeats it.
        event(ServerEvent.TranscriptChanged("a", "session.agent.selected", agent = "plan"))
        event(ServerEvent.StepStarted("a", "m1", "plan", testSession("a").model!!, 5))
        event(ServerEvent.StepStarted("a", "m2", "plan", testSession("a").model!!, 6))
        assertEquals("plan", state.sessions.getValue("a").agent)
        assertEquals(listOf("update $S a"), writes.log)

        event(ServerEvent.SessionChanged("a", change = ServerEvent.SessionChange.Renamed("Renamed"), at = 20))
        assertEquals("update $S a urgent", writes.log.last())
    }

    @Test
    fun aRenameAnArchiveAndAMoveToldDuringTheFirstReadOfASessionAreNotLost() {
        connect()
        // The session was never read: its first answer is on its way.
        val ticket = projection.begin(S)
        val version = projection.version(S, ReadKey.Session("a"))
        event(ServerEvent.SessionChanged("a", change = ServerEvent.SessionChange.Renamed("Renamed"), at = 70))
        event(ServerEvent.SessionChanged("a", change = ServerEvent.SessionChange.Renamed("Renamed twice"), at = 71))
        event(ServerEvent.SessionChanged("a", relocation = ServerEvent.SessionLocation("/moved", "p2"), at = 72))
        event(ServerEvent.SessionChanged("a", change = ServerEvent.SessionChange.Archived, at = 73))
        event(ServerEvent.Viewed("a", 60))
        event(ServerEvent.ExecutionEnded("a", SessionOutcome.Interrupted, at = 74))
        // A reader asking now does not join the request sent before the events.
        assertTrue(projection.version(S, ReadKey.Session("a")) > version)

        // The answer was read before all of them.
        val reconciled = projection.sessionRead(ticket, testSession("a", title = "Old", updatedAt = 10, viewedAt = 40))!!

        assertEquals("Renamed twice", reconciled.title)
        assertEquals("/moved", reconciled.directory)
        assertEquals("p2", reconciled.projectId)
        assertEquals(73L, reconciled.archivedAt)
        assertEquals(60L, reconciled.viewedAt)
        assertEquals(SessionOutcome.Interrupted, reconciled.outcome)
        assertEquals(74L, reconciled.updatedAt)
        assertEquals(reconciled, state.sessions["a"])

        // The same for a whole list read before the event, and for rows restored from the device.
        val list = projection.begin(S)
        event(ServerEvent.SessionChanged("b", change = ServerEvent.SessionChange.Renamed("In the list")))
        event(ServerEvent.SessionChanged("c", change = ServerEvent.SessionChange.Renamed("From the device")))
        assertEquals(listOf("In the list"), projection.sessionsRead(list, listOf(testSession("b"))).map { it.title })
        assertEquals(listOf("From the device"), projection.restored(S, listOf(testSession("c"))).map { it.title })

        // An answer asked after the event already has it: the event is not applied a second time.
        event(ServerEvent.SessionChanged("d", change = ServerEvent.SessionChange.Renamed("Before the answer")))
        assertEquals("After", projection.sessionRead(projection.begin(S), testSession("d", title = "After"))!!.title)
        // A deletion ends what was told of the session.
        event(ServerEvent.SessionChanged("e", change = ServerEvent.SessionChange.Renamed("Gone")))
        event(ServerEvent.SessionChanged("e", deleted = true))
        assertNull(projection.sessionRead(list, testSession("e")))
    }

    @Test
    fun aCommandThatStartsDuringTheFirstListOfItsFolderIsNotLost() {
        connect()
        read(testSession("root"))
        projection.activeRead(projection.begin(S), emptySet())
        // The folder was never listed: its first list is on its way.
        val ticket = projection.begin(S)
        val version = projection.version(S, ReadKey.Shells("/repo"))
        event(ServerEvent.ShellsChanged("/repo", started = shell("sh_new")))
        assertTrue(projection.version(S, ReadKey.Shells("/repo")) > version)
        // One command is not the list: nothing is shown of the folder until it is read.
        assertEquals(Tracked.Unknown, state.workOf(testSession("root")))
        assertEquals(Tracked.Unknown, state.shells["/repo"])

        // Listed before the command started.
        val reconciled = projection.shellsRead(ticket, "/repo", emptyList())

        assertEquals(listOf("sh_new"), reconciled.map { it.id })
        assertEquals(listOf("sh_new"), state.work.getValue("root").commands.map { it.id })

        // One that started and ended before its folder was read leaves nothing waiting.
        val other = projection.begin(S)
        event(ServerEvent.ShellsChanged("/other", started = shell("sh_brief", directory = "/other")))
        event(ServerEvent.ShellsChanged("/other", endedId = "sh_brief"))
        assertEquals(emptyList(), projection.shellsRead(other, "/other", listOf(shell("sh_brief", directory = "/other"))))
    }

    @Test
    fun aNewConnectionOfTheSameServerVoidsWhatWasAskedThroughTheOldOne() {
        connect()
        val old = projection.begin(S, generation = 1)
        projection.activeRead(projection.begin(S, generation = 1), setOf("known"))
        assertTrue(projection.accepts(old))

        // The server was paired again: another secret, perhaps another machine behind the address.
        projection.connectionChanged(S, generation = 2)

        assertFalse(projection.accepts(old))
        // The answer of the old connection is kept nowhere; what was known stays, as provisional.
        assertEquals(setOf("theirs"), projection.activeRead(old, setOf("theirs")))
        assertEquals(Tracked.Known(setOf("known"), stale = true), state.running)
        assertEquals(testSession("a"), projection.sessionRead(old, testSession("a")))
        assertTrue(state.sessions.isEmpty())

        // A request through the new connection is taken, and one that still starts through the old is not.
        val current = projection.begin(S, generation = 2)
        val late = projection.begin(S, generation = 1)
        assertTrue(projection.accepts(current))
        assertFalse(projection.accepts(late))
        projection.activeRead(late, setOf("late"))
        assertEquals(setOf("new"), projection.activeRead(current, setOf("new")).also { assertEquals(setOf("new"), state.running.valueOrNull) })
        // The first request through a newer connection announces it by itself.
        val newer = projection.begin(S, generation = 3)
        assertFalse(projection.accepts(current))
        assertTrue(projection.accepts(newer))
    }

    @Test
    fun nothingIsKeptOrBuiltUpAgainForAServerThatIsNoLongerSaved() {
        val saved = mutableSetOf(S, "other")
        val kept = SessionProjection(writes, isSaved = { it in saved })
        val ticket = kept.begin(S)
        kept.sessionRead(kept.begin(S), testSession("a"))
        kept.activeRead(kept.begin("other"), setOf("theirs"))
        writes.log.clear()

        saved -= S
        kept.retainServers(saved)

        assertFalse(kept.alive(S))
        assertFalse(kept.accepts(ticket))
        // A screen still watching, an event and an answer still on their way leave no trace.
        assertTrue(kept.flow(S).value.sessions.isEmpty())
        kept.onStream(S, connected = true)
        kept.onEvent(S, ServerEvent.ExecutionStarted("a"))
        val late = kept.begin(S)
        assertFalse(kept.accepts(late))
        kept.sessionRead(late, testSession("b"))
        assertEquals(Tracked.Unknown, kept.flow(S).value.running)
        assertTrue(kept.flow(S).value.sessions.isEmpty())
        assertEquals(0, kept.watchers(S))
        assertTrue(writes.log.none { it.startsWith("update") })
        assertEquals(setOf("theirs"), kept.flow("other").value.running.valueOrNull)
    }

    @Test
    fun marksKeptForAnswersOnTheirWayAreBoundedAndAnAnswerOlderThanThemIsProvisional() {
        val small = SessionProjection(limits = ProjectionLimits(runningMarks = 4, requests = 3, directories = 2))
        small.onStream(S, connected = true)
        val early = small.begin(S)
        // Sessions start and end without the running sessions ever being read.
        repeat(50) { i ->
            small.onEvent(S, ServerEvent.ExecutionStarted("s$i"))
            if (i % 2 == 0) small.onEvent(S, ServerEvent.ExecutionEnded("s$i", SessionOutcome.Succeeded))
        }

        // Asked before marks that were dropped: applied as far as known, and to be read again.
        val reconciled = small.activeRead(early, setOf("s0", "old"))
        assertTrue("s49" in reconciled)
        assertTrue((small.flow(S).value.running as Tracked.Known).stale)
        // Asked after them: nothing is missing.
        small.activeRead(small.begin(S), setOf("s49"))
        assertFalse((small.flow(S).value.running as Tracked.Known).stale)

        // Requests and commands known only from events, never read: the oldest go, however non-empty.
        repeat(20) { i -> small.onEvent(S, ServerEvent.PermissionChanged("p$i", asked = permission("per$i", "p$i"))) }
        repeat(20) { i -> small.onEvent(S, ServerEvent.ShellsChanged("/d$i", started = shell("sh$i", directory = "/d$i"))) }
        small.permissionsRead(small.begin(S), "fresh", listOf(permission("kept", "fresh")))
        val bounded = small.flow(S).value
        assertTrue(bounded.permissions.size <= 3)
        assertTrue(bounded.shells.size <= 2)
        // What was confirmed outlives what was only told.
        assertEquals(listOf("kept"), bounded.permissions["fresh"]?.valueOrNull?.map { it.id })
    }

    @Test
    fun serversNeverMixAndARemovedServerCommitsNothing() {
        connect()
        connect("other")
        val ticket = projection.begin(S)
        projection.activeRead(projection.begin("other"), setOf("theirs"))

        assertEquals(Tracked.Unknown, state.running)
        assertEquals(setOf("theirs"), projection.flow("other").value.running.valueOrNull)

        projection.forgetServer(S)
        writes.log.clear()

        // The answer of the removed server is kept nowhere, and its ticket says so to whoever would return it.
        assertFalse(projection.accepts(ticket))
        assertEquals(setOf("mine"), projection.activeRead(ticket, setOf("mine")))
        assertEquals(testSession("a"), projection.sessionRead(ticket, testSession("a")))
        assertEquals(Tracked.Unknown, projection.flow(S).value.running)
        assertTrue(projection.flow(S).value.sessions.isEmpty())
        assertTrue(writes.log.isEmpty())
        assertEquals(setOf("theirs"), projection.flow("other").value.running.valueOrNull)

        // Its stream stopping, as it does when the server goes away, does not bring anything of it back.
        projection.forgetServer("other")
        projection.onStream("other", connected = false)
        projection.markStale("other")
        assertEquals(0, projection.gaps("other"))
        assertFalse(projection.isLive("other"))
        assertEquals(setOf("fresh"), projection.activeRead(projection.begin("other"), setOf("fresh")))
        assertEquals(Tracked.Known(setOf("fresh")), projection.flow("other").value.running)
    }

    @Test
    fun aHoleInASessionsSequenceIsToldAsAHintAndChangesNothing() {
        val holes = mutableListOf<String>()
        projection.onGap = { server, session -> holes += "$server $session" }
        connect()
        projection.activeRead(projection.begin(S), setOf("a"))
        projection.permissionsRead(projection.begin(S), "a", listOf(permission("p1", "a")))
        val before = state

        // The first position seen, a repeat, the next one and another session's say nothing.
        projection.onSequence(S, "a", 4)
        projection.onSequence(S, "a", 4)
        projection.onSequence(S, "a", 5)
        projection.onSequence(S, "b", 9)
        assertTrue(holes.isEmpty())

        projection.onSequence(S, "a", 8)
        // An older one arriving late is no second hole.
        projection.onSequence(S, "a", 7)

        assertEquals(listOf("$S a"), holes)
        assertEquals(1, projection.gaps(S))
        // Nothing is dropped, marked or guessed for it.
        assertEquals(before, state)
        // The event that came with the jump is applied like any other.
        event(ServerEvent.PermissionChanged("a", repliedId = "p1"))
        assertEquals(emptyList(), state.permissions["a"]?.valueOrNull)
    }

    @Test
    fun aReconnectStartsTheSequencesOver() {
        val holes = mutableListOf<String>()
        connect()
        projection.onSequence(S, "a", 4)
        connect()
        projection.onGap = { _, session -> holes += session }

        // What happened while away is read after the connection, not counted as a hole.
        projection.onSequence(S, "a", 20)

        assertTrue(holes.isEmpty())
    }

    @Test
    fun memoryIsBoundedAndWhatIsDroppedReadsAsUnknown() {
        val small = SessionProjection(limits = ProjectionLimits(sessions = 20, requests = 4, directories = 3, tombstones = 4))
        small.onStream(S, connected = true)
        small.activeRead(small.begin(S), setOf("s0"))
        repeat(40) { i -> small.sessionRead(small.begin(S), testSession("s$i")) }
        small.permissionsRead(small.begin(S), "s0", listOf(permission("p", "s0")))
        repeat(10) { i -> small.permissionsRead(small.begin(S), "idle$i", emptyList()) }
        small.shellsRead(small.begin(S), "/busy", listOf(shell("sh", directory = "/busy")))
        repeat(10) { i -> small.shellsRead(small.begin(S), "/dir$i", emptyList()) }
        repeat(10) { i -> small.onEvent(S, ServerEvent.SessionChanged("gone$i", deleted = true)) }

        val bounded = small.flow(S).value
        assertTrue(bounded.sessions.size <= 20)
        // What runs or waits is never dropped to make room.
        assertTrue("s0" in bounded.sessions)
        assertEquals(listOf("p"), bounded.permissions["s0"]?.valueOrNull?.map { it.id })
        assertTrue(bounded.permissions.size <= 4)
        assertTrue(bounded.shells.size <= 3)
        assertEquals(listOf("sh"), bounded.shells["/busy"]?.valueOrNull?.map { it.id })
        assertTrue(bounded.deleted.size <= 4)
        assertNull(bounded.permissions["idle0"])
    }

    @Test
    fun anEndedExecutionAsksToReadTheRequestsItLeftAndAStepProvesAnExecution() {
        val asked = mutableListOf<String>()
        connect()
        projection.onReconcileNeeded = { asked += it }
        read(testSession("a"))
        read(testSession("quiet"))
        projection.activeRead(projection.begin(S), setOf("a", "quiet"))
        projection.permissionsRead(projection.begin(S), "a", listOf(permission("p1", "a")))
        projection.permissionsRead(projection.begin(S), "quiet", emptyList())

        // Nothing was waiting: nothing to read.
        event(ServerEvent.ExecutionEnded("quiet", SessionOutcome.Succeeded, at = 98))
        assertTrue(asked.isEmpty())
        event(ServerEvent.ExecutionEnded("a", SessionOutcome.Failed, at = 99))

        assertEquals(emptySet(), state.running.valueOrNull)
        // Not cleared on a guess: it stays, provisional, until the server is asked.
        assertEquals(Tracked.Known(listOf(permission("p1", "a")), stale = true), state.permissions["a"])
        assertEquals(listOf(S), asked)
        assertEquals(SessionOutcome.Failed, state.sessions.getValue("a").outcome)

        // Its start was missed, but a step only runs inside an execution.
        event(ServerEvent.StepStarted("a", "m1", "plan", io.github.beppe2880.opencodemobile.core.domain.ModelRef("x", "y"), 100))
        assertEquals(setOf("a"), state.running.valueOrNull)
        assertEquals("plan", state.sessions.getValue("a").agent)
    }

    private companion object {
        const val S = "server"
    }
}
