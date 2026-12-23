package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.AiMessage
import io.github.beppe2880.opencodemobile.core.domain.AiModel
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AiRequest
import io.github.beppe2880.opencodemobile.core.domain.AiRole
import io.github.beppe2880.opencodemobile.core.domain.AssistantError
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** The API roots of the providers; tests and debug builds can point them at a stand-in. */
fun interface AssistantEndpoints {
    fun baseUrl(provider: AiProvider): String

    companion object {
        val Official = AssistantEndpoints {
            when (it) {
                AiProvider.OpenRouter -> "https://openrouter.ai/api/v1"
                AiProvider.OpenAI -> "https://api.openai.com/v1"
                AiProvider.Anthropic -> "https://api.anthropic.com/v1"
            }
        }
    }
}

/**
 * One question to a model of the user's provider, answered in a given JSON format:
 * - OpenRouter: `POST /chat/completions` with `response_format` (`json_schema`, strict), only
 *   routed to providers that support it;
 * - OpenAI: `POST /responses` with `text.format`, not stored;
 * - Anthropic: `POST /messages` with `output_config.format`.
 *
 * It has its own HTTP client, like [SpeechToTextClient]: nothing of the OpenCode connections
 * reaches a provider. It never follows redirects, so a key only goes to the provider's own
 * address. Keys, requests and answers are never logged.
 */
class AssistantClient(
    private val endpoints: AssistantEndpoints = AssistantEndpoints.Official,
    private val http: HttpClient = defaultClient(),
) {

    /** The models that can answer in a JSON format, in the provider's order. */
    suspend fun models(provider: AiProvider, apiKey: String?): List<AiModel> {
        val json = call(apiKey) {
            http.get(endpoints.baseUrl(provider) + "/models") {
                authorize(provider, apiKey)
                when (provider) {
                    AiProvider.OpenRouter -> parameter("supported_parameters", "structured_outputs")
                    AiProvider.Anthropic -> parameter("limit", 1000)
                    AiProvider.OpenAI -> Unit
                }
            }
        }
        val data = json["data"] as? JsonArray ?: throw AssistantError.Unusable()
        return data.mapNotNull { (it as? JsonObject)?.let { model -> parseModel(provider, model) } }.distinctBy { it.id }
    }

    /** The JSON text of the answer. */
    suspend fun ask(provider: AiProvider, apiKey: String, model: String, request: AiRequest): String {
        val path = when (provider) {
            AiProvider.OpenRouter -> "/chat/completions"
            AiProvider.OpenAI -> "/responses"
            AiProvider.Anthropic -> "/messages"
        }
        val json = call(apiKey) {
            http.post(endpoints.baseUrl(provider) + path) {
                authorize(provider, apiKey)
                setBody(TextContent(body(provider, model, request).toString(), ContentType.Application.Json))
            }
        }
        return when (provider) {
            AiProvider.OpenRouter -> openRouterAnswer(json, apiKey)
            AiProvider.OpenAI -> openAiAnswer(json, apiKey)
            AiProvider.Anthropic -> anthropicAnswer(json)
        }
    }

    private fun HttpRequestBuilder.authorize(provider: AiProvider, apiKey: String?) {
        apiKey?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        header(HttpHeaders.Accept, "application/json")
        if (provider == AiProvider.Anthropic) header("anthropic-version", ANTHROPIC_VERSION)
    }

    private suspend fun call(apiKey: String?, block: suspend () -> HttpResponse): JsonObject {
        val response: HttpResponse
        val text: String
        try {
            response = block()
            text = response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Only the kind of failure: messages may hold addresses or headers.
            logWarning(TAG, "Assistant request failed: ${e::class.simpleName}")
            throw when (e) {
                is HttpRequestTimeoutException, is SocketTimeoutException, is ConnectTimeoutException -> AssistantError.Timeout(e)
                else -> AssistantError.Network(e)
            }
        }
        val json = parse(text)
        if (!response.status.isSuccess()) {
            throw errorFor(response.status.value, json, response.headers[HttpHeaders.RetryAfter]?.trim()?.toIntOrNull(), apiKey)
        }
        return json ?: throw AssistantError.Unusable()
    }

    companion object {
        private const val TAG = "Assistant"
        private const val ANTHROPIC_VERSION = "2026-10-21"

        /** Room for the thinking of the model too, which counts as output. */
        const val MAX_OUTPUT_TOKENS = 16_000
        private const val DETAIL_MAX = 200
        private const val SCHEMA_NAME = "settings_changes"

        fun body(provider: AiProvider, model: String, request: AiRequest): JsonObject {
            val schema = Json.parseToJsonElement(request.schema)
            return buildJsonObject {
                put("model", model)
                when (provider) {
                    AiProvider.OpenRouter -> {
                        put("max_tokens", MAX_OUTPUT_TOKENS)
                        putMessages("messages", request.messages, request.instructions)
                        putJsonObject("response_format") {
                            put("type", "json_schema")
                            putJsonObject("json_schema") {
                                put("name", SCHEMA_NAME)
                                put("strict", true)
                                put("schema", schema)
                            }
                        }
                        putJsonObject("provider") { put("require_parameters", true) }
                    }
                    AiProvider.OpenAI -> {
                        put("max_output_tokens", MAX_OUTPUT_TOKENS)
                        put("store", false)
                        put("instructions", request.instructions)
                        putMessages("input", request.messages)
                        putJsonObject("text") {
                            putJsonObject("format") {
                                put("type", "json_schema")
                                put("name", SCHEMA_NAME)
                                put("strict", true)
                                put("schema", schema)
                            }
                        }
                    }
                    AiProvider.Anthropic -> {
                        put("max_tokens", MAX_OUTPUT_TOKENS)
                        put("system", request.instructions)
                        putMessages("messages", request.messages)
                        putJsonObject("output_config") {
                            putJsonObject("format") {
                                put("type", "json_schema")
                                put("schema", schema)
                            }
                        }
                    }
                }
            }
        }

        private fun kotlinx.serialization.json.JsonObjectBuilder.putMessages(key: String, messages: List<AiMessage>, system: String? = null) {
            putJsonArray(key) {
                system?.let {
                    addJsonObject {
                        put("role", "system")
                        put("content", it)
                    }
                }
                messages.forEach { message ->
                    addJsonObject {
                        put("role", if (message.role == AiRole.User) "user" else "assistant")
                        put("content", message.text)
                    }
                }
            }
        }

        /** Null for a model that cannot answer in a JSON format, as far as the list says. */
        private fun parseModel(provider: AiProvider, model: JsonObject): AiModel? {
            val id = model["id"].text() ?: return null
            return when (provider) {
                AiProvider.OpenRouter -> {
                    val outputs = (model["architecture"].obj()?.get("output_modalities") as? JsonArray)?.mapNotNull { it.text() }
                    val limit = (model["top_provider"].obj()?.get("max_completion_tokens") as? JsonPrimitive)?.intOrNull
                    if ((outputs != null && "text" !in outputs) || (limit != null && limit < MAX_OUTPUT_TOKENS)) return null
                    AiModel(id, model["name"].text() ?: id)
                }
                // The list has every kind of model and says nothing about what each can do.
                AiProvider.OpenAI -> AiModel(id, id).takeIf { OPENAI_OTHER_KINDS.none { kind -> kind in id } }
                AiProvider.Anthropic -> {
                    val structured = model["capabilities"].obj()?.get("structured_outputs").obj()?.get("supported") as? JsonPrimitive
                    AiModel(id, model["display_name"].text() ?: id).takeIf { structured?.booleanOrNull != false }
                }
            }
        }

        /** Parts of the ids of OpenAI models that do not write text. One left in fails with the provider's message. */
        private val OPENAI_OTHER_KINDS =
            listOf("embedding", "tts", "whisper", "transcribe", "dall-e", "image", "audio", "realtime", "moderation", "sora", "live")

        private fun openRouterAnswer(json: JsonObject, apiKey: String): String {
            // A failure while generating comes with status 200, at the top level or on the choice.
            val choice = (json["choices"] as? JsonArray)?.firstOrNull().obj()
            val failed = if (json["error"].obj() != null) json else choice?.takeIf { it["error"].obj() != null }
            if (failed != null) throw errorFor((failed["error"].obj()?.get("code") as? JsonPrimitive)?.intOrNull ?: 502, failed, null, apiKey)
            val message = choice?.get("message").obj() ?: throw AssistantError.Unusable()
            if (message["refusal"].text() != null || choice?.get("finish_reason").text() == "content_filter") throw AssistantError.Refused()
            if (choice?.get("finish_reason").text() == "length") throw AssistantError.Unusable()
            return message["content"].text()?.takeIf { it.isNotBlank() } ?: throw AssistantError.Unusable()
        }

        private fun openAiAnswer(json: JsonObject, apiKey: String): String {
            if (json["error"].obj() != null) throw errorFor(500, json, null, apiKey)
            val parts = (json["output"] as? JsonArray).orEmpty().mapNotNull { it.obj() }.filter { it["type"].text() == "message" }
                .flatMap { (it["content"] as? JsonArray).orEmpty() }.mapNotNull { it.obj() }
            val filtered = json["incomplete_details"].obj()?.get("reason").text() == "content_filter"
            if (filtered || parts.any { it["type"].text() == "refusal" }) throw AssistantError.Refused()
            if (json["status"].text() != "completed") throw AssistantError.Unusable()
            return parts.lastOrNull { it["type"].text() == "output_text" }?.get("text").text()?.takeIf { it.isNotBlank() } ?: throw AssistantError.Unusable()
        }

        private fun anthropicAnswer(json: JsonObject): String {
            when (json["stop_reason"].text()) {
                "end_turn" -> Unit
                "refusal" -> throw AssistantError.Refused()
                else -> throw AssistantError.Unusable()
            }
            // Thinking blocks may come first.
            return (json["content"] as? JsonArray).orEmpty().mapNotNull { it.obj() }.lastOrNull { it["type"].text() == "text" }
                ?.get("text").text()?.takeIf { it.isNotBlank() } ?: throw AssistantError.Unusable()
        }

        /** The typed failure of an error answer; codes tell apart the causes that share a status. */
        fun errorFor(status: Int, json: JsonObject?, retryAfter: Int?, apiKey: String?): AssistantError {
            val error = json?.get("error").obj()
            val code = error?.get("code").text() ?: error?.get("details").obj()?.get("error_code").text()
            val limit = error?.get("metadata").obj()?.get("limit_source").text()
            val spent = code in SPENT_CODES || error?.get("type").text() == "insufficient_quota"
            val detail = error?.get("message").text()?.redacted(apiKey)
            return when {
                status == 401 -> AssistantError.Unauthorized()
                status == 402 || (status == 429 && spent) || (status == 403 && limit in SPENT_LIMITS) -> AssistantError.NoCredit()
                status == 403 -> AssistantError.Forbidden(detail)
                status == 404 || code == "model_not_found" -> AssistantError.ModelUnavailable()
                status == 429 -> AssistantError.RateLimited(retryAfter)
                status == 408 || status == 504 -> AssistantError.Timeout()
                status >= 500 -> AssistantError.Busy()
                else -> AssistantError.Provider(status, detail)
            }
        }

        private val SPENT_CODES = setOf(
            "credit_balance_exhausted",
            "insufficient_quota",
            "organization_spend_limit_exceeded",
            "project_spend_limit_exceeded",
            "api_key_spend_limit_exceeded",
            "organization_usage_limit_exceeded",
            "enforced_spend_limit_reached",
        )
        private val SPENT_LIMITS = setOf("openrouter_guardrail_budget", "openrouter_workspace_budget", "openrouter_key_limit")

        /** The provider's message in one short line, without the key should it repeat it. */
        private fun String.redacted(apiKey: String?): String? {
            val clean = (if (apiKey.isNullOrEmpty()) this else replace(apiKey, "…")).replace(Regex("\\s+"), " ").trim()
            return clean.takeIf { it.isNotEmpty() }?.let { if (it.length > DETAIL_MAX) it.take(DETAIL_MAX) + "…" else it }
        }

        private fun parse(text: String): JsonObject? = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        }

        private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
        private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

        private fun defaultClient(): HttpClient = HttpClient {
            expectSuccess = false
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                // Reasoning models answer in one piece after a while.
                socketTimeoutMillis = 180_000
                requestTimeoutMillis = 180_000
            }
        }
    }
}
