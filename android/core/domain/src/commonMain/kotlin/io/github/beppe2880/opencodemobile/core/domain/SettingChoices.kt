package io.github.beppe2880.opencodemobile.core.domain

/*
 * The values of settings that are neither a switch nor about how the app looks: where a screen
 * starts from, how many things a list shows and how long something waits.
 */

/** How a picked image is prepared for upload: as chosen in Settings at first, changed from its full-screen preview. */
enum class ImageQuality { Original, Optimized, Compressed }

/** Calendar days of the usage statistics, today included. */
enum class UsagePeriod(val days: Int) { Today(1), Week(7), Month(30) }

/** The kinds of the media gallery of a chat; [All] has no [type]. */
enum class MediaFilter(val type: SessionMediaType?) {
    All(null),
    Images(SessionMediaType.Image),
    Videos(SessionMediaType.Video),
    Audio(SessionMediaType.Audio),
    Documents(SessionMediaType.Document),
    Links(SessionMediaType.Link),
}

/** How far back the session list goes when it opens. */
enum class SessionDates { AnyTime, Today, Last7Days, Last30Days }

/** How long the choices that follow "Hide all" on the sources of a reply stay in their place. */
enum class SourcesOfferTime(private val ms: kotlin.Long?) {
    /** Shorter the more often they were left unused, until they no longer show. */
    Automatic(null),
    Never(0),
    Short(2_000),
    Normal(5_000),
    Long(10_000),
    ;

    /** Milliseconds, after the choices were left unused [ignored] times; 0 shows nothing. */
    fun millis(ignored: Int): kotlin.Long = ms ?: when {
        ignored < 10 -> 5_000
        ignored < 15 -> 3_000
        ignored < 20 -> 2_000
        else -> 0
    }
}

/** Lines of a diff before "Show more". */
val DIFF_LINE_CHOICES = listOf(20, 60, 150, 400)
val PROJECT_CARD_CHOICES = listOf(3, 5, 10, 20)

/** Seconds an archived session or a discarded recording can be brought back. */
val UNDO_SECONDS_CHOICES = listOf(3, 5, 10, 20)

/** How long the handle of the transcript stays once the scroll ends, in milliseconds. */
val FAST_SCROLL_HIDE_CHOICES = listOf(500L, 1_500L, 3_000L, 5_000L)

/** Minutes. A recording is kept in memory, and the longest still fits what the providers accept. */
val VOICE_MINUTE_CHOICES = listOf(1, 2, 5, 10)

/** Recent models, and recent folders. */
val RECENT_COUNT_CHOICES = listOf(3, 5, 10, 20)
val WIDGET_SESSION_CHOICES = listOf(4, 8, 12, 20)

/** Hours between two checks for a newer version. */
val UPDATE_HOUR_CHOICES = listOf(1, 3, 12, 24)
