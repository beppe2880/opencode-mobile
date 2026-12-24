package io.github.beppe2880.opencodemobile.core.domain

import kotlin.math.roundToInt

/**
 * The kinds of text with a size of their own, each relative to the system text size. [range] is
 * what its setting offers: narrower for the interface, whose rows and bars have little room.
 */
enum class TextRole(val range: ClosedFloatingPointRange<Float>) {
    /** Prompts and answers, with the tool rows between them. */
    Chat(0.7f..1.5f),

    /** Code blocks, inline code, diffs, command output and the file viewer. */
    Code(0.7f..1.5f),
    Terminal(0.7f..1.5f),

    /** Everything else: lists, headers, settings, chips and the message box. */
    Interface(0.85f..1.3f),
    ;

    /** How many sizes the setting offers, a step apart. */
    val choices: Int get() = ((range.endInclusive - range.start) * STEPS_PER_UNIT).roundToInt() + 1

    /** [scale] as a size the setting offers: on a step of 5%, within [range]. */
    fun scale(scale: Float): Float = ((if (scale.isNaN()) 1f else scale).coerceIn(range) * STEPS_PER_UNIT).roundToInt() / STEPS_PER_UNIT

    private companion object {
        const val STEPS_PER_UNIT = 20f
    }
}

/** A monospace font for code or the terminal. */
enum class MonoFont { PlexMono, JetBrainsMono, System }

fun AppSettings.textScale(role: TextRole): Float = when (role) {
    TextRole.Chat -> chatTextScale
    TextRole.Code -> codeTextScale
    TextRole.Terminal -> terminalTextScale
    TextRole.Interface -> interfaceTextScale
}

fun AppSettings.withTextScale(role: TextRole, scale: Float): AppSettings {
    val size = role.scale(scale)
    return when (role) {
        TextRole.Chat -> copy(chatTextScale = size)
        TextRole.Code -> copy(codeTextScale = size)
        TextRole.Terminal -> copy(terminalTextScale = size)
        TextRole.Interface -> copy(interfaceTextScale = size)
    }
}

/** Every kind of text at the same [scale]: the quick text size setting. */
fun AppSettings.withTextScale(scale: Float): AppSettings = TextRole.entries.fold(this) { settings, role -> settings.withTextScale(role, scale) }

/** The size shared by every kind of text; null when they differ. */
val AppSettings.commonTextScale: Float? get() = TextRole.entries.map(::textScale).distinct().singleOrNull()

/** Default sizes and fonts for every kind of text. */
fun AppSettings.resetText(): AppSettings = AppSettings().let {
    withTextScale(1f).copy(codeFont = it.codeFont, terminalFont = it.terminalFont, terminalFontFile = null)
}

/** Whether a text size or font was changed. */
val AppSettings.textCustomized: Boolean get() = this != resetText()
