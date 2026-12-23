package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.appliesTo
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.customize.availableOn
import io.github.beppe2880.opencodemobile.feature.settings.customize.parent
import io.github.beppe2880.opencodemobile.feature.settings.customize.visibleAreas

/*
 * From what a model answered to what the app applies. Nothing here knows where the answer came
 * from (a provider's API or a chat): a [ProposalDraft] is untrusted text, [validated] keeps only
 * the changes this app, build and device allow, and only [applyTo] changes settings, once the
 * user accepted.
 */

/** A change as the model wrote it, unchecked. */
data class DraftChange(val setting: String, val value: String, val reason: String)

/** An answer as the model wrote it, unchecked. */
data class ProposalDraft(val summary: String, val changes: List<DraftChange>)

/** What this device and build offer, besides the settings themselves. */
@Immutable
data class SettingsDevice(
    val screen: ScreenCapabilities,
    /** Session notifications exist on this platform. */
    val notifications: Boolean,
    /** The system lets the app post them. */
    val notificationsAllowed: Boolean,
    /** A store updates this build, which then has no update notice to choose. */
    val updatedByStore: Boolean,
)

/** A checked change. [value] is an allowed id of [option] (see [SettingAccess.Editable]). */
@Immutable
data class ProposedChange(
    val option: SettingOption,
    val value: String,
    /** The model's words; null for a change the app added. */
    val reason: String?,
    /** The change that needs this one: the app added it, or the model forgot to say so. */
    val neededBy: SettingOption? = null,
    val accepted: Boolean = true,
)

enum class DiscardReason {
    /** No setting has this name. */
    Unknown,

    /** Security, credentials, permissions: never changed from here. */
    Protected,

    /** The setting does not exist on this device or in this build, or needs one that cannot be changed from here. */
    Unavailable,

    /** Not one of the values the setting can take. */
    InvalidValue,

    /** It already has this value. */
    Unchanged,

    /** Another change of the same proposal turns off what it needs. */
    Conflict,
}

/** A change left out, with the setting and value as the model wrote them, cut to a readable length. */
@Immutable
data class DiscardedChange(val option: SettingOption?, val setting: String, val value: String, val reason: DiscardReason)

@Immutable
data class SettingsProposal(val summary: String, val changes: List<ProposedChange>, val discarded: List<DiscardedChange> = emptyList()) {
    val accepted: List<ProposedChange> get() = changes.filter { it.accepted }
}

private const val MAX_TEXT = 400
private const val MAX_NAME = 60

/** One line of plain text, however long or formatted the model made it. */
private fun String.tidy(max: Int): String {
    val line = map { if (it.isWhitespace() || it.isISOControl()) ' ' else it }.joinToString("").trim().replace(Regex(" {2,}"), " ")
    return if (line.length > max) line.take(max - 1).trimEnd() + "…" else line
}

private fun SettingsDevice.notificationsOn(settings: AppSettings) = settings.notifications && notificationsAllowed

/** The option exists on this device and in this build, whatever its parents are set to. */
private fun SettingsDevice.has(option: SettingOption): Boolean =
    option.area in visibleAreas(notifications, screen) && option.availableOn(screen) &&
        !(updatedByStore && (option == SettingOption.UpdateNotice || option == SettingOption.UpdateInterval))

/** The value of a parent that brings the options under it back. */
private val SettingOption.enablingValue: String
    get() = when (this) {
        SettingOption.SwipeChats -> ChatSwipe.SessionDrawer.name
        SettingOption.HeaderLine -> ChatHeaderLine.FolderBranchFiles.name
        SettingOption.UnfoldedLayout -> UnfoldedLayout.SideBySide.name
        SettingOption.UpdateNotice -> UpdateNoticeStyle.Banner.name
        else -> true.toString()
    }

/** The parents of the option, the farthest first. */
private val SettingOption.parents: List<SettingOption> get() = generateSequence(parent) { it.parent }.toList().asReversed()

/**
 * The parents to change, with their value, for [option] to have an effect with [settings]; empty
 * when it already has one, null when a parent it needs is out of reach.
 */
internal fun enabling(option: SettingOption, settings: AppSettings, device: SettingsDevice): List<Pair<SettingOption, String>>? {
    val needed = mutableListOf<Pair<SettingOption, String>>()
    var current = settings
    val chain = option.parents + option
    chain.zipWithNext().forEach { (parent, child) ->
        if (child.appliesTo(current, device.notificationsOn(current))) return@forEach
        current = parent.editable?.takeIf { device.has(parent) }?.write?.invoke(current, parent.enablingValue) ?: return null
        needed += parent to parent.enablingValue
    }
    return needed.takeIf { option.appliesTo(current, device.notificationsOn(current)) }
}

/** The settings the assistant is told about and may change now, in the order Settings declares them. */
fun offeredOptions(settings: AppSettings, device: SettingsDevice): List<SettingOption> =
    SettingOption.entries.filter { it.editable != null && device.has(it) && enabling(it, settings, device) != null }

/** The settings with [changes] made, parents before the options under them. */
private fun AppSettings.with(changes: Collection<Pair<SettingOption, String>>): AppSettings =
    changes.sortedBy { it.first.ordinal }.fold(this) { settings, (option, value) -> option.editable?.write?.invoke(settings, value) ?: settings }

/**
 * The part of the draft that can be applied to [settings] on this [device]. Everything else is
 * kept apart with its reason, never applied. A change whose parent is off brings the parent along.
 */
fun ProposalDraft.validated(settings: AppSettings, device: SettingsDevice): SettingsProposal {
    val discarded = mutableListOf<DiscardedChange>()
    val offered = offeredOptions(settings, device).toSet()
    val valid = LinkedHashMap<SettingOption, ProposedChange>()
    fun discard(change: DraftChange, option: SettingOption?, reason: DiscardReason) {
        discarded += DiscardedChange(option, change.setting.tidy(MAX_NAME), change.value.tidy(MAX_NAME), reason)
    }

    // The last word on a setting counts.
    val last = changes.associateBy { it.setting.trim() }
    last.forEach { (name, change) ->
        val option = SettingOption.entries.firstOrNull { it.name == name }
        val access = option?.editable
        when {
            option == null -> discard(change, null, DiscardReason.Unknown)
            access == null -> discard(change, option, DiscardReason.Protected)
            option !in offered -> discard(change, option, DiscardReason.Unavailable)
            access.write(settings, change.value.trim()) == null -> discard(change, option, DiscardReason.InvalidValue)
            else -> valid[option] = ProposedChange(option, change.value.trim(), change.reason.tidy(MAX_TEXT))
        }
    }

    // Read in order, as they are applied: the size of code after the size of all text is a change, even back to the size it has.
    var running = settings
    valid.keys.sortedBy { it.ordinal }.forEach { option ->
        val change = valid.getValue(option)
        val access = option.editable ?: return@forEach
        if (access.read(running) == change.value) {
            valid -= option
            discard(DraftChange(option.name, change.value, ""), option, DiscardReason.Unchanged)
        } else {
            running = access.write(running, change.value) ?: running
        }
    }

    // What the changes need: a parent that is off joins them, unless the proposal itself turns it off.
    valid.keys.toList().forEach { option ->
        val outcome = settings.with(valid.values.map { it.option to it.value })
        val needed = enabling(option, outcome, device)
        if (needed == null || needed.any { (parent, _) -> parent in valid }) {
            val change = valid.remove(option) ?: return@forEach
            discard(DraftChange(option.name, change.value, ""), option, if (needed == null) DiscardReason.Unavailable else DiscardReason.Conflict)
        } else {
            needed.forEach { (parent, value) -> valid[parent] = ProposedChange(parent, value, reason = null, neededBy = option) }
        }
    }
    return SettingsProposal(summary.tidy(MAX_TEXT), valid.values.sortedBy { it.option.ordinal }, discarded)
}

/** The settings with the accepted changes, and only those. */
fun SettingsProposal.applyTo(settings: AppSettings): AppSettings = settings.with(accepted.map { it.option to it.value })

/**
 * Accepts or rejects one change, keeping the rest coherent: accepting it accepts the parents it
 * needs, rejecting it rejects the changes that would have no effect without it.
 */
fun SettingsProposal.toggled(option: SettingOption, accepted: Boolean, settings: AppSettings, device: SettingsDevice): SettingsProposal {
    val parents = if (accepted) option.parents.toSet() else emptySet()
    var next = copy(changes = changes.map { if (it.option == option || it.option in parents) it.copy(accepted = accepted) else it })
    if (accepted) return next
    while (true) {
        val outcome = next.applyTo(settings)
        val idle = next.accepted.filterNot { it.option.appliesTo(outcome, device.notificationsOn(outcome)) }.map { it.option }.toSet()
        if (idle.isEmpty()) return next
        next = next.copy(changes = next.changes.map { if (it.option in idle) it.copy(accepted = false) else it })
    }
}

fun SettingsProposal.toggledAll(accepted: Boolean): SettingsProposal = copy(changes = changes.map { it.copy(accepted = accepted) })

/** What was applied and the settings before it, to go back. */
@Immutable
data class AppliedChanges(val options: List<SettingOption>, val before: AppSettings)

/** Every setting of [applied] exactly as it was before; what changed since elsewhere stays. */
fun AppSettings.undoing(applied: AppliedChanges): AppSettings =
    applied.options.fold(this) { settings, option -> option.editable?.restore?.invoke(settings, applied.before) ?: settings }
