package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.asString
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.customize.descriptionRes
import io.github.beppe2880.opencodemobile.feature.settings.customize.group
import io.github.beppe2880.opencodemobile.feature.settings.customize.parent
import io.github.beppe2880.opencodemobile.feature.settings.customize.searchKeywords
import io.github.beppe2880.opencodemobile.feature.settings.customize.titleRes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/*
 * What a model is told and how it answers, the same for every provider and later for a chat. The
 * list of settings is generated from [SettingOption] and [access]: only what [offeredOptions]
 * lets through is ever written here, so excluded settings and their values never leave the device.
 */

/** The settings this device has now, one per line: id, name, what it does, allowed values and current one. */
suspend fun settingsCatalog(settings: AppSettings, device: SettingsDevice, text: suspend (UiText) -> String = { it.asString() }): String {
    val offered = offeredOptions(settings, device)
    return offered.map { option ->
        val access = option.editable ?: return@map null
        buildJsonObject {
            put("setting", option.name)
            put("section", (listOf(option.area.name) + listOfNotNull(option.group.title?.let { text(UiText.Resource(it)) })).joinToString(", "))
            put("name", text(UiText.Resource(option.titleRes)))
            put("description", text(UiText.Resource(option.descriptionRes)))
            if (option.searchKeywords.isNotEmpty()) put("keywords", option.searchKeywords.joinToString(", "))
            when (val values = access.values) {
                is SettingValues.OneOf -> putJsonObject("values") {
                    values.ids.forEach { id -> put(id, access.label(id).map { text(it) }.joinToString(", ")) }
                }
                is SettingValues.Range -> put(
                    "values",
                    "whole number of ${values.unit} from ${values.min} to ${values.max} in steps of ${values.step}" +
                        values.extra.joinToString("") { ", or $it" },
                )
                is SettingValues.Several -> put("values", "any of ${values.ids.joinToString(",")} separated by commas, in order, or $NONE")
            }
            put("current", access.read(settings))
            option.parent?.takeIf { it in offered }?.let { put("needs", it.name) }
        }.toString()
    }.filterNotNull().joinToString("\n")
}

/** The task and the [catalog]; the user's words are never part of it. */
fun assistantInstructions(catalog: String): String = "$TASK\n\nRules:\n$RULES\n\nSettings, one per line:\n$catalog"

/** The language of the fenced block an agent answers with; the chat draws it as a card. */
const val SETTINGS_FENCE = "opencode-mobile-settings"

/** [assistantInstructions] for an agent of OpenCode, whose answer is text in a chat rather than JSON alone. */
fun agentInstructions(catalog: String): String = """
$TASK

This is about the phone app only, not about the project in this folder. Do not use tools, and do not read or change files: everything you need is here.

How to answer, every time you propose changes: one short sentence, then a single fenced code block with the language `$SETTINGS_FENCE` holding this JSON:

```$SETTINGS_FENCE
{"summary": "...", "changes": [{"setting": "<id>", "value": "<value>", "reason": "..."}]}
```

The app turns that block into a card with a preview. You cannot change the settings yourself, so never say that they are changed.

Rules:
$RULES

Settings, one per line:
$catalog
""".trim()

private val TASK = """
You change the settings of OpenCode Mobile, a phone app to chat with coding agents. The user says how they want the app; you propose changes to its settings. The app shows them to the user, who accepts or rejects each one.
""".trim()

private val RULES = """
- Only use the settings listed below, by their "setting" id, with one of their "values" as a string. For values with names, answer with the id, not the name.
- Propose the few changes that do what was asked, and nothing else. Leave out settings that already have the right value.
- When a setting "needs" another one that is off, propose both.
- When the user asks for an adjustment, answer with the complete new list of changes, starting again from the "current" values.
- If the settings cannot do what was asked, answer with no changes and say so in the summary.
- "summary" is one short sentence. "reason" says in a few plain words what the user will notice. Write both in the language of the user's request, without ids or formatting.
""".trim()

/** The format of the answer. Plain enough for the strict modes of every provider: all fields required, no unions. */
fun answerSchema(options: List<SettingOption>): String = buildJsonObject {
    put("type", "object")
    putJsonObject("properties") {
        putJsonObject("summary") { put("type", "string") }
        putJsonObject("changes") {
            put("type", "array")
            putJsonObject("items") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("setting") {
                        put("type", "string")
                        put("enum", JsonArray(options.map { JsonPrimitive(it.name) }))
                    }
                    putJsonObject("value") { put("type", "string") }
                    putJsonObject("reason") { put("type", "string") }
                }
                putJsonArray("required") { listOf("setting", "value", "reason").forEach { add(JsonPrimitive(it)) } }
                put("additionalProperties", false)
            }
        }
    }
    putJsonArray("required") { listOf("summary", "changes").forEach { add(JsonPrimitive(it)) } }
    put("additionalProperties", false)
}.toString()

/** Longest list read from an answer: more is not a proposal anyone reviews. */
private const val MAX_CHANGES = 100

/** The proposal in [answer]; null when it is not one. Entries without a setting or a value are skipped. */
fun parseDraft(answer: String): ProposalDraft? {
    // Models without a strict mode may still wrap the JSON in a code fence.
    val body = answer.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    val json = try {
        Json.parseToJsonElement(body) as? JsonObject
    } catch (_: IllegalArgumentException) {
        null
    } ?: return null
    val changes = json["changes"] as? JsonArray ?: return null
    return ProposalDraft(
        summary = json["summary"].word().orEmpty(),
        changes = changes.take(MAX_CHANGES).mapNotNull { item ->
            val change = item as? JsonObject ?: return@mapNotNull null
            DraftChange(change["setting"].word() ?: return@mapNotNull null, change["value"].word() ?: return@mapNotNull null, change["reason"].word().orEmpty())
        },
    )
}

/**
 * What can be read of an answer still being written: the summary and the changes that are
 * complete, in the order they were written. Ends the text at its last complete change, so it is
 * read exactly like the whole answer will be.
 */
fun parsePartialDraft(answer: String): ProposalDraft {
    val list = Regex("\"changes\"\\s*:\\s*\\[").find(answer)
    val head = answer.substring(0, list?.range?.first ?: answer.length)
    val summary = Regex("\"summary\"\\s*:\\s*(\"(?:[^\"\\\\]|\\\\.)*\")").find(head)?.groupValues?.get(1) ?: "\"\""
    var complete = -1
    if (list != null) {
        var depth = 0
        var quoted = false
        var escaped = false
        for (i in list.range.last + 1 until answer.length) {
            val ch = answer[i]
            when {
                escaped -> escaped = false
                quoted -> if (ch == '\\') escaped = true else if (ch == '"') quoted = false
                ch == '"' -> quoted = true
                ch == '{' -> depth++
                ch == '}' -> if (--depth == 0) complete = i
                ch == ']' && depth == 0 -> break
            }
        }
    }
    val changes = if (list == null || complete < 0) "" else answer.substring(list.range.last + 1, complete + 1)
    return parseDraft("{\"summary\":$summary,\"changes\":[$changes]}") ?: ProposalDraft("", emptyList())
}

/** Also numbers and booleans: a `true` that is not a string means the same. */
private fun JsonElement?.word(): String? = (this as? JsonPrimitive)?.content

/** The checked proposal as the model would have written it: what it answered before, for an adjustment. */
fun SettingsProposal.asAnswer(): String = buildJsonObject {
    put("summary", summary)
    putJsonArray("changes") {
        changes.forEach {
            addJsonObject {
                put("setting", it.option.name)
                put("value", it.value)
                put("reason", it.reason.orEmpty())
            }
        }
    }
}.toString()

/** An adjustment in the user's words, with the changes they turned down so far. */
fun SettingsProposal.adjustment(words: String): String {
    val rejected = changes.filterNot { it.accepted }
    return if (rejected.isEmpty()) words else words + "\n\n(Changes I rejected: " + rejected.joinToString(", ") { it.option.name } + ")"
}
