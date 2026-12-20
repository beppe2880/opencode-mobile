package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewQueueTest {

    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L
    private val zone = TimeZone.UTC

    private fun session(id: String, updatedAt: Long, idleAt: Long? = null, viewedAt: Long? = null): Session =
        SampleData.sessions.first().copy(id = id, title = "Title $id", directory = "/p/$id", updatedAt = updatedAt, idleAt = idleAt, viewedAt = viewedAt)

    private val unread = session("unread", now - hour, idleAt = now - hour)
    private val olderUnread = session("older-unread", now - 5 * hour, idleAt = now - 5 * hour)
    private val read = session("read", now - 2 * hour, idleAt = now - 2 * hour, viewedAt = now - 2 * hour)
    private val asking = session("asking", now - 4 * hour)
    private val question = session("question", now - 3 * hour)
    private val waiting = mapOf("asking" to SessionWaiting.Permission, "question" to SessionWaiting.Answer)
    private val all = listOf(read, olderUnread, question, unread, asking)

    private fun attention(
        sessions: List<Session> = all,
        unreadSetting: UnreadSessions = UnreadSessions.DotAndGroup,
        manualUnread: Set<String> = emptySet(),
        waitingFor: Map<String, SessionWaiting> = waiting,
    ) = attentionSessions(sessions, now, zone, SessionFilters(), waitingFor, unreadSetting, manualUnread)

    @Test
    fun permissionsComeFirstThenQuestionsThenUnreadTurnsNewestFirst() {
        assertEquals(
            listOf(
                "asking" to AttentionReason.Permission,
                "question" to AttentionReason.Answer,
                "unread" to AttentionReason.Unread,
                "older-unread" to AttentionReason.Unread,
            ),
            attention().map { (session, reason) -> session.id to reason },
        )
    }

    @Test
    fun aSessionMarkedUnreadHereCountsAndUnreadStateOffLeavesOnlyRequests() {
        assertEquals(listOf("asking", "question", "unread", "read", "older-unread"), attention(manualUnread = setOf("read")).map { it.first.id })
        assertEquals(listOf("asking", "question"), attention(unreadSetting = UnreadSessions.Off).map { it.first.id })
    }

    @Test
    fun theGroupsKeepTheOpenedSessionAfterItIsRead() {
        val groups = attentionGroups(all, now, zone, SessionFilters(), waiting, UnreadSessions.DotAndGroup, emptySet(), kept = setOf("read"))
        assertEquals(
            listOf(DayBucket.Waiting to listOf("asking", "question"), DayBucket.Unread to listOf("unread", "read", "older-unread")),
            groups.map { group -> group.bucket to group.sessions.map { it.id } },
        )
        assertTrue(attentionGroups(listOf(read), now, zone, SessionFilters(), emptyMap(), UnreadSessions.DotAndGroup, emptySet()).isEmpty())
    }

    @Test
    fun theReviewDecidesUndoesAndFollowsWhatNeedsTheUser() {
        var review = ReviewState.start(attention())
        assertEquals("asking", review.current)
        assertEquals(4, review.remaining)

        review = review.decide("asking", ReviewAction.Later).decide("question", ReviewAction.Opened)
        assertEquals("unread", review.current)
        assertEquals("older-unread", review.next)
        // Only the current cards can be decided once.
        assertEquals(review, review.decide("asking", ReviewAction.Read))

        val (back, step) = review.undo()!!
        assertEquals(ReviewStep("question", ReviewAction.Opened), step)
        assertEquals("question", back.current)

        // The question was answered elsewhere and a new session needs the user; the opened card stays decided.
        val newcomer = session("new", now, idleAt = now)
        val needs = attention(sessions = all + newcomer, waitingFor = mapOf("asking" to SessionWaiting.Permission))
        val synced = review.synced(needs, emptyMap())
        assertEquals(listOf("asking", "question", "unread", "older-unread", "new"), synced.queue)
        assertEquals(listOf("unread", "older-unread", "new"), synced.pending)
        assertEquals(AttentionReason.Unread, synced.reasons["new"])

        val answered = back.synced(needs, emptyMap())
        assertEquals(listOf("asking", "unread", "older-unread", "new"), answered.queue)
    }

    @Test
    fun reviewingAgainTakesTheCardsLeftForLater() {
        val done = ReviewState.start(attention())
            .decide("asking", ReviewAction.Later)
            .decide("question", ReviewAction.Opened)
            .decide("unread", ReviewAction.Read)
            .decide("older-unread", ReviewAction.Later)
        assertTrue(done.done)
        assertEquals(2, done.count(ReviewAction.Later))
        assertEquals(listOf("asking", "older-unread"), done.again(attention()).queue)
    }

    @Test
    fun theLastExchangeIsTheLastPromptAndTheTextAnsweredAfterIt() {
        val model = ModelRef("m", "p")
        val messages = listOf(
            Message.User("u1", 1, "First"),
            Message.Assistant("a1", 2, "build", model, listOf(Part.Text(0, "Old answer"))),
            Message.User("u2", 3, "  Fix the test  "),
            Message.Assistant("a2", 4, "build", model, listOf(Part.Text(0, "Looking"), Part.Text(1, " "))),
            Message.Assistant("a3", 5, "build", model, listOf(Part.Text(0, "Fixed it."))),
        )
        assertEquals("Fix the test" to "Fixed it.", lastExchange(messages))
        assertEquals("Fix the test" to null, lastExchange(messages.take(3)))
        assertNull(lastExchange(emptyList()).first)
    }
}
