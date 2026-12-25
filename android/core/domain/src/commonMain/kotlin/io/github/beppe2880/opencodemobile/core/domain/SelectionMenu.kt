package io.github.beppe2880.opencodemobile.core.domain

/** One entry of the menu shown over selected text; [id] is how the settings store it. */
sealed interface SelectionMenuItem {
    val id: String

    companion object {
        fun of(id: String): SelectionMenuItem? = SelectionAction.entries.firstOrNull { it.id == id } ?: AppTextAction.of(id)
    }
}

/** The actions of the app and of the system. */
enum class SelectionAction : SelectionMenuItem {
    Copy,

    /** Quotes the text in the message box; only where there is a chat to ask in. */
    Ask,
    SelectAll,

    /** Not an action: where the three dots are. The entries after it open from them. */
    More,

    /** Opens the setting of this menu. */
    Settings,

    /** The system dictionary (iOS). */
    LookUp,

    /** The system translation (iOS); on Android translators are among the apps. */
    Translate,
    Share,
    Speak,

    /** Every text action of the installed apps (Android) the menu does not name one by one. */
    OtherApps,
    ;

    override val id: String get() = name

    companion object {
        /** Three at hand and the others behind the three dots, with the way to change them first. */
        val defaults: List<SelectionMenuItem> = entries
    }
}

/** The text action of an installed app (Android's `PROCESS_TEXT`): the activity that receives the text. */
data class AppTextAction(val packageName: String, val activity: String) : SelectionMenuItem {
    override val id: String get() = "$packageName/$activity"

    companion object {
        fun of(id: String): AppTextAction? {
            val parts = id.split('/')
            return if (parts.size == 2 && parts.none { it.isBlank() }) AppTextAction(parts[0], parts[1]) else null
        }
    }
}

/**
 * The entries of this menu a device can show, in order: only its [actions], with
 * [SelectionAction.OtherApps] replaced by the installed [apps] not already named.
 */
fun List<SelectionMenuItem>.onDevice(actions: List<SelectionAction>, apps: List<AppTextAction>): List<SelectionMenuItem> = flatMap { item ->
    when (item) {
        SelectionAction.OtherApps -> apps.filter { it !in this }
        is SelectionAction -> listOf(item).filter { it in actions }
        is AppTextAction -> listOf(item).filter { it in apps }
    }
}.distinct()

/** This menu with an entry before the three dots: Android always keeps one in sight. */
fun List<SelectionMenuItem>.withOneAtHand(): List<SelectionMenuItem> =
    if (size > 1 && first() == SelectionAction.More) listOf(this[1], this[0]) + drop(2) else this

/** What of this menu is in sight, and what opens from the three dots. */
fun List<SelectionMenuItem>.atHand(): List<SelectionMenuItem> = withOneAtHand().takeWhile { it != SelectionAction.More }

fun List<SelectionMenuItem>.underMore(): List<SelectionMenuItem> = withOneAtHand().dropWhile { it != SelectionAction.More }.drop(1)

/** This menu without [item]; turning off one of the [apps] names the others, so they stay. */
fun List<SelectionMenuItem>.without(item: SelectionMenuItem, apps: List<AppTextAction>): List<SelectionMenuItem> = naming(item, apps) - item

/** This menu with two entries in each other's place. */
fun List<SelectionMenuItem>.swapped(first: SelectionMenuItem, second: SelectionMenuItem, apps: List<AppTextAction>): List<SelectionMenuItem> =
    naming(first, apps).naming(second, apps).map {
        when (it) {
            first -> second
            second -> first
            else -> it
        }
    }

/** With every one of the [apps] in the place of [SelectionAction.OtherApps] when [item] is only there through it. */
private fun List<SelectionMenuItem>.naming(item: SelectionMenuItem, apps: List<AppTextAction>): List<SelectionMenuItem> =
    if (item !is AppTextAction || item in this) this
    else flatMap { if (it == SelectionAction.OtherApps) apps.filter { app -> app !in this } else listOf(it) }
