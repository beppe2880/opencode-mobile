package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.AiMessage
import io.github.beppe2880.opencodemobile.core.domain.AiModel
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AiRequest
import io.github.beppe2880.opencodemobile.core.domain.AiRole
import io.github.beppe2880.opencodemobile.core.domain.AssistantError
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The request formats and answers follow the providers' documentation of December 2026. */
class AssistantClientTest {

    private val server = MockWebServer().apply { start() }
    private val client = AssistantClient({ server.url("/${it.name}/v1").toString() })
    private val schema = """{"type":"object"}"""
    private val request = AiRequest("rules", listOf(AiMessage(AiRole.User, "a"), AiMessage(AiRole.Assistant, "{}"), AiMessage(AiRole.User, "b")), schema)

    @After
    fun tearDown() = server.shutdown()

    private fun answer(body: String, code: Int = 200, vararg headers: Pair<String, String>) = server.enqueue(
        MockResponse().setResponseCode(code).setBody(body).apply { headers.forEach { setHeader(it.first, it.second) } },
    )

    private fun ask(provider: AiProvider) = runBlocking { runCatching { client.ask(provider, "sk-secret", "some/model", request) } }
    private fun sent(): Pair<okhttp3.mockwebserver.RecordedRequest, JsonObject> =
        server.takeRequest().let { it to Json.parseToJsonElement(it.body.readUtf8()).jsonObject }

    private fun JsonObject.at(vararg path: String) = path.dropLast(1).fold(this) { json, key -> json.getValue(key).jsonObject }.getValue(path.last())

    @Test
    fun `OpenRouter gets chat completions routed to providers with structured outputs`() {
        answer("""{"choices":[{"finish_reason":"stop","message":{"content":"{\"a\":1}"}}]}""")
        assertEquals("""{"a":1}""", ask(AiProvider.OpenRouter).getOrThrow())
        val (http, body) = sent()
        assertEquals("/OpenRouter/v1/chat/completions", http.path)
        assertEquals("Bearer sk-secret", http.getHeader("Authorization"))
        assertEquals("json_schema", body.at("response_format", "type").jsonPrimitive.content)
        assertEquals(schema, body.at("response_format", "json_schema", "schema").toString())
        assertEquals("true", body.at("response_format", "json_schema", "strict").toString())
        assertEquals("true", body.at("provider", "require_parameters").toString())
        assertEquals(listOf("system", "user", "assistant", "user"), body.at("messages").jsonArray.map { it.jsonObject.at("role").jsonPrimitive.content })
    }

    @Test
    fun `OpenAI gets a response that is not stored`() {
        answer(
            """{"status":"completed","error":null,"output":[{"type":"reasoning","summary":[]},
            {"type":"message","content":[{"type":"output_text","text":"{\"a\":1}"}]}]}""",
        )
        assertEquals("""{"a":1}""", ask(AiProvider.OpenAI).getOrThrow())
        val (http, body) = sent()
        assertEquals("/OpenAI/v1/responses", http.path)
        assertEquals("Bearer sk-secret", http.getHeader("Authorization"))
        assertEquals("false", body.at("store").toString())
        assertEquals("rules", body.at("instructions").jsonPrimitive.content)
        assertEquals("json_schema", body.at("text", "format", "type").jsonPrimitive.content)
        assertEquals(schema, body.at("text", "format", "schema").toString())
        assertEquals(3, body.at("input").jsonArray.size)
    }

    @Test
    fun `Anthropic gets a message with an output format`() {
        answer("""{"stop_reason":"end_turn","content":[{"type":"thinking","thinking":""},{"type":"text","text":"{\"a\":1}"}]}""")
        assertEquals("""{"a":1}""", ask(AiProvider.Anthropic).getOrThrow())
        val (http, body) = sent()
        assertEquals("/Anthropic/v1/messages", http.path)
        assertEquals("Bearer sk-secret", http.getHeader("Authorization"))
        assertNull(http.getHeader("x-api-key"))
        assertEquals("2026-10-21", http.getHeader("anthropic-version"))
        assertEquals("rules", body.at("system").jsonPrimitive.content)
        assertEquals(schema, body.at("output_config", "format", "schema").toString())
        // Removed in this API version: any request with one is refused.
        assertFalse(listOf("temperature", "top_p", "top_k").any { it in body })
    }

    @Test
    fun `refusals and cut answers are told apart`() {
        fun check(provider: AiProvider, body: String, refused: Boolean) {
            answer(body)
            val error = ask(provider).exceptionOrNull()
            assertTrue("$provider $body $error", if (refused) error is AssistantError.Refused else error is AssistantError.Unusable)
        }
        check(AiProvider.OpenRouter, """{"choices":[{"finish_reason":"stop","message":{"content":null,"refusal":"no"}}]}""", true)
        check(AiProvider.OpenRouter, """{"choices":[{"finish_reason":"length","message":{"content":"{"}}]}""", false)
        check(AiProvider.OpenRouter, """{"choices":[]}""", false)
        check(AiProvider.OpenAI, """{"status":"completed","output":[{"type":"message","content":[{"type":"refusal","refusal":"no"}]}]}""", true)
        check(AiProvider.OpenAI, """{"status":"incomplete","incomplete_details":{"reason":"max_output_tokens"},"output":[]}""", false)
        check(AiProvider.Anthropic, """{"stop_reason":"refusal","content":[]}""", true)
        check(AiProvider.Anthropic, """{"stop_reason":"max_tokens","content":[{"type":"text","text":"{"}]}""", false)
        check(AiProvider.Anthropic, """{"stop_reason":"schema_enforcement_failed","content":[{"type":"text","text":"x"}]}""", false)
        check(AiProvider.Anthropic, "<html>", false)
    }

    @Test
    fun `failures are typed`() {
        fun fail(code: Int, body: String = "{}", vararg headers: Pair<String, String>): Throwable? {
            answer(body, code, *headers)
            return ask(AiProvider.OpenAI).exceptionOrNull()
        }
        assertTrue(fail(401) is AssistantError.Unauthorized)
        assertTrue(fail(402) is AssistantError.NoCredit)
        assertTrue(fail(429, """{"error":{"code":"credit_balance_exhausted","type":"insufficient_quota"}}""") is AssistantError.NoCredit)
        assertTrue(fail(429, """{"error":{"type":"rate_limit_error","details":{"error_code":"enforced_spend_limit_reached"}}}""") is AssistantError.NoCredit)
        assertTrue(fail(403, """{"error":{"code":403,"metadata":{"limit_source":"openrouter_key_limit"}}}""") is AssistantError.NoCredit)
        assertEquals("not here", (fail(403, """{"error":{"message":"not here"}}""") as AssistantError.Forbidden).detail)
        assertEquals(12, (fail(429, "{}", "Retry-After" to "12") as AssistantError.RateLimited).retryAfterSeconds)
        assertNull((fail(429) as AssistantError.RateLimited).retryAfterSeconds)
        assertTrue(fail(404) is AssistantError.ModelUnavailable)
        assertTrue(fail(400, """{"error":{"code":"model_not_found"}}""") is AssistantError.ModelUnavailable)
        assertTrue(fail(504) is AssistantError.Timeout)
        listOf(500, 503, 529).forEach { assertTrue(fail(it) is AssistantError.Busy) }
        // The key never shows, even when the provider repeats it.
        assertEquals("Bad … key", (fail(400, """{"error":{"message":"Bad sk-secret\n key"}}""") as AssistantError.Provider).detail)
    }

    @Test
    fun `an OpenRouter failure inside a successful answer counts`() {
        answer("""{"error":{"code":429,"message":"slow"}}""")
        assertTrue(ask(AiProvider.OpenRouter).exceptionOrNull() is AssistantError.RateLimited)
        answer("""{"choices":[{"finish_reason":"error","error":{"code":502,"message":"down"},"message":{"content":"{"}}]}""")
        assertTrue(ask(AiProvider.OpenRouter).exceptionOrNull() is AssistantError.Busy)
    }

    @Test
    fun `redirects are not followed and no connection is a network error`() {
        answer("", 302, "Location" to server.url("/elsewhere").toString())
        assertTrue(ask(AiProvider.OpenAI).exceptionOrNull() is AssistantError.Provider)
        assertEquals(1, server.requestCount)
        val closed = AssistantClient({ "http://127.0.0.1:1/v1" })
        assertTrue(runBlocking { runCatching { closed.models(AiProvider.OpenAI, "k") } }.exceptionOrNull() is AssistantError.Network)
    }

    @Test
    fun `models that cannot answer in a format are left out`() = runBlocking {
        answer(
            """{"data":[{"id":"a/new","name":"New","architecture":{"output_modalities":["text"]},"top_provider":{"max_completion_tokens":null}},
            {"id":"a/image","name":"I","architecture":{"output_modalities":["image"]}},
            {"id":"a/tiny","name":"T","top_provider":{"max_completion_tokens":4096}}]}""",
        )
        assertEquals(listOf(AiModel("a/new", "New")), client.models(AiProvider.OpenRouter, null))
        server.takeRequest().let {
            assertEquals("/OpenRouter/v1/models?supported_parameters=structured_outputs", it.path)
            assertNull(it.getHeader("Authorization"))
        }
        answer("""{"data":[{"id":"gpt-x"},{"id":"text-embedding-9"},{"id":"gpt-x-realtime"}]}""")
        assertEquals(listOf(AiModel("gpt-x", "gpt-x")), client.models(AiProvider.OpenAI, "k"))
        answer(
            """{"data":[{"id":"c-1","display_name":"C 1","capabilities":{"structured_outputs":{"supported":true}}},
            {"id":"c-0","display_name":"C 0","capabilities":{"structured_outputs":{"supported":false}}},{"id":"c-2","display_name":"C 2","capabilities":null}]}""",
        )
        assertEquals(listOf(AiModel("c-1", "C 1"), AiModel("c-2", "C 2")), client.models(AiProvider.Anthropic, "k"))
    }

    @Test
    fun `keys only go to the providers over HTTPS`() {
        AiProvider.entries.forEach { assertTrue(AssistantEndpoints.Official.baseUrl(it).startsWith("https://")) }
    }
}
