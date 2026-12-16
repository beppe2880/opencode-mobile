package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Why a session needs the user, in the order the queue shows them. */
enum class AttentionReason { Permission, Answer, Unread }

/**
 * What [session] needs from the user: a pending permission or question of a running session (read
 * or not), else an unread turn; null when nothing. Unread state does not count while [unread] is off.
 */
internal fun attentionReason(
    session: Session,
    waiting: Map<String, SessionWaiting>,
    unread: UnreadSessions,
    manualUnread: Set<String>,
): AttentionReason? = when (waiting[session.id]) {
    SessionWaiting.Permission -> AttentionReason.Permission
    SessionWaiting.Answer -> AttentionReason.Answer
    null -> AttentionReason.Unread.takeIf { unread != UnreadSessions.Off && (session.isUnread || session.id in manualUnread) }
}

/**
 * The sessions of [sessions] that need the user and pass [filters]: permission requests first, then
 * questions, then unread turns, most recently updated first within each.
 */
internal fun attentionSessions(
    sessions: List<Session>,
    now: Long,
    zone: TimeZone,
    filters: SessionFilters,
    waiting: Map<String, SessionWaiting>,
    unread: UnreadSessions,
    manualUnread: Set<String>,
): List<Pair<Session, AttentionReason>> {
    val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date
    return sessions
        .asSequence()
        .distinctBy { it.id }
        .filter { filters.matches(it, today, zone, manualUnread) }
        .mapNotNull { session -> attentionReason(session, waiting, unread, manualUnread)?.let { session to it } }
        .sortedWith(compareBy<Pair<Session, AttentionReason>> { it.second }.thenByDescending { it.first.updatedAt })
        .toList()
}

/**
 * The groups of the Needs attention view: [DayBucket.Waiting] (permissions before questions), then
 * [DayBucket.Unread]. A session of [kept] stays in the list while it no longer needs the user: the
 * chat the user just opened beside the list does not vanish from under the finger.
 */
internal fun attentionGroups(
    sessions: List<Session>,
    now: Long,
    zone: TimeZone,
    filters: SessionFilters,
    waiting: Map<String, SessionWaiting>,
    unread: UnreadSessions,
    manualUnread: Set<String>,
    kept: Set<String> = emptySet(),
): List<SessionGroup> {
    val attention = attentionSessions(sessions, now, zone, filters, waiting, unread, manualUnread)
    val listed = attention.mapTo(HashSet()) { it.first.id }
    val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date
    val stay = sessions.filter { it.id in kept && it.id !in listed && filters.matches(it, today, zone, manualUnread) }
    val waitingRows = attention.filter { it.second != AttentionReason.Unread }.map { it.first }
    val unreadRows = (attention.filter { it.second == AttentionReason.Unread }.map { it.first } + stay)
        .distinctBy { it.id }
        .sortedByDescending { it.updatedAt }
    return listOfNotNull(
        SessionGroup(DayBucket.Waiting, waitingRows).takeIf { waitingRows.isNotEmpty() },
        SessionGroup(DayBucket.Unread, unreadRows).takeIf { unreadRows.isNotEmpty() },
    )
}

/** What the user did with a card of the review. */
enum class ReviewAction { Read, Later, Opened }

@Immutable
data class ReviewStep(val sessionId: String, val action: ReviewAction)

/** What a review card shows beyond the row: the last exchange and the request waiting for the user. */
@Immutable
data class ReviewDetail(
    val loading: Boolean = true,
    /** The user's last message. */
    val prompt: String? = null,
    /** The text of the agent's last answer. */
    val reply: String? = null,
    /** The first pending permission request, of the session or of a subagent under it. */
    val permission: PermissionRequest? = null,
    /** The first pending question. */
    val question: Form? = null,
    /** How many requests and questions wait in all. */
    val requests: Int = 0,
)

/**
 * The quick review: one card at a time from [queue], the sessions that needed the user when it
 * started, with those that came to need it since added at the end. [steps] are what was done, in
 * order, so the last one can be undone. Sessions not decided yet leave the queue once they no longer
 * need the user (answered or read elsewhere).
 */
@Immutable
data class ReviewState(
    val queue: List<String> = emptyList(),
    val steps: List<ReviewStep> = emptyList(),
    val sessions: Map<String, Session> = emptyMap(),
    val reasons: Map<String, AttentionReason> = emptyMap(),
    val details: Map<String, ReviewDetail> = emptyMap(),
) {
    private val decided: Set<String> get() = steps.mapTo(HashSet()) { it.sessionId }

    /** The cards still to review, in order. */
    val pending: List<String> get() = decided.let { done -> queue.filter { it !in done } }

    val current: String? get() = pending.firstOrNull()

    /** The card under the current one. */
    val next: String? get() = pending.getOrNull(1)
    val remaining: Int get() = pending.size
    val done: Boolean get() = pending.isEmpty()
    val canUndo: Boolean get() = steps.isNotEmpty()

    fun count(action: ReviewAction): Int = steps.count { it.action == action }

    /** Cards reviewed so far out of all the cards of this review. */
    val progress: Float get() = if (queue.isEmpty()) 1f else steps.size.toFloat() / queue.size

    /** Records [action] for the current card. */
    fun decide(sessionId: String, action: ReviewAction): ReviewState =
        if (sessionId !in pending) this else copy(steps = steps + ReviewStep(sessionId, action))

    /** Takes the last step back; its card is the current one again. */
    fun undo(): Pair<ReviewState, ReviewStep>? {
        val last = steps.lastOrNull() ?: return null
        return copy(steps = steps.dropLast(1)) to last
    }

    /**
     * Follows what needs the user now ([attention], in queue order): undecided cards that no longer
     * need it leave, new ones join at the end, and every card shows its session as last known.
     */
    fun synced(attention: List<Pair<Session, AttentionReason>>, known: Map<String, Session>): ReviewState {
        val needs = attention.associate { (session, reason) -> session.id to reason }
        val fresh = attention.associate { (session, _) -> session.id to session }
        val done = decided
        val kept = queue.filter { it in done || it in needs }
        val queued = kept.toSet()
        val next = kept + attention.map { it.first.id }.filter { it !in queued }
        val sessions = next.mapNotNull { id -> (fresh[id] ?: known[id] ?: sessions[id])?.let { id to it } }.toMap()
        return copy(
            queue = next.filter { it in sessions },
            sessions = sessions,
            reasons = reasons.filterKeys { it in sessions } + needs.filterKeys { it in sessions },
            details = details.filterKeys { it in sessions },
        )
    }

    /** A new review of the cards left for later that still need the user; of everything that does when none is left. */
    fun again(attention: List<Pair<Session, AttentionReason>>): ReviewState {
        val later = steps.filter { it.action == ReviewAction.Later }.mapTo(HashSet()) { it.sessionId }
        return start(attention.filter { it.first.id in later }.ifEmpty { attention })
    }

    companion object {
        fun start(attention: List<Pair<Session, AttentionReason>>): ReviewState = ReviewState(
            queue = attention.map { it.first.id },
            sessions = attention.associate { it.first.id to it.first },
            reasons = attention.associate { it.first.id to it.second },
        )
    }
}

/**
 * The last exchange of [messages] (oldest first): the user's last message and the text the agent
 * answered after it; either is null when there is none.
 */
internal fun lastExchange(messages: List<Message>): Pair<String?, String?> {
    val lastUser = messages.indexOfLast { it is Message.User }
    val prompt = (messages.getOrNull(lastUser) as? Message.User)?.text?.trim()?.takeIf { it.isNotEmpty() }
    val reply = messages.drop(lastUser + 1)
        .filterIsInstance<Message.Assistant>()
        .flatMap { message -> message.parts.filterIsInstance<Part.Text>().map { it.text.trim() } }
        .filter { it.isNotEmpty() }
        .lastOrNull()
    return prompt?.take(MAX_PREVIEW_CHARS) to reply?.take(MAX_PREVIEW_CHARS)
}

private const val MAX_PREVIEW_CHARS = 1_200
