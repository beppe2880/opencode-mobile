// A stand-in for OpenRouter, OpenAI and Anthropic, to test "Ask AI" without an account or a key.
// It checks each request against the provider's documented format and answers with canned changes.
const port = Number(process.env.PORT ?? 4358)

type Json = Record<string, any>

const COMPACT = [
  { setting: "ChatTextSize", value: "90", reason: "More of each answer fits on the screen." },
  { setting: "ToolMediaSize", value: "Small", reason: "Screenshots take less room." },
  { setting: "ShowCost", value: "false", reason: "One less line under each answer." },
]

/** The answer for the last request: words in it pick the case. */
function proposal(words: string): Json {
  if (/unknown|invalid/i.test(words)) {
    return {
      summary: "Some of these cannot be applied.",
      changes: [
        { setting: "ShowCost", value: "false", reason: "Hides the price of each turn." },
        { setting: "Turbo", value: "true", reason: "Does not exist." },
        { setting: "AppLock", value: "false", reason: "Never allowed." },
        { setting: "ChatTextSize", value: "9000", reason: "Far too big." },
      ],
    }
  }
  if (/nothing/i.test(words)) return { summary: "The settings cannot do that.", changes: [] }
  if (/dark/i.test(words)) return { summary: "A dark app with the Dracula colors.", changes: [
    { setting: "Theme", value: "Dark", reason: "Dark at any time of the day." },
    { setting: "OpenCodeTheme", value: "dracula", reason: "The colors you know from the terminal." },
  ] }
  if (/live/i.test(words)) return { summary: "Reads and commands open while they run.", changes: [
    { setting: "LiveReads", value: "true", reason: "Files being read open by themselves." },
    { setting: "LiveInterval", value: "300", reason: "Command output refreshes faster." },
  ] }
  if (/smaller/i.test(words)) return { summary: "The same, with smaller text.", changes: [{ ...COMPACT[0], value: "80" }, ...COMPACT.slice(1)] }
  return { summary: "A denser chat.", changes: COMPACT }
}

const reply = (status: number, body: unknown, headers: Record<string, string> = {}) => Response.json(body, { status, headers })

/** Failures picked by the API key: `test-ok` works, the others fail as the provider would. */
function failure(provider: string, key: string): Response | undefined {
  const error = (status: number, type: string, code: string, message: string, headers = {}) =>
    reply(status, provider === "Anthropic"
      ? { type: "error", error: { type, message, details: { error_code: code } } }
      : { error: { message, type, code: provider === "OpenRouter" ? status : code } }, headers)
  switch (key) {
    case "test-ok": case "test-cut": case "test-refuse": case "test-garbage": case "test-slow": return
    case "test-limit": return error(429, "rate_limit_error", "rate_limit_exceeded", "Slow down", { "Retry-After": "20" })
    case "test-credit": return provider === "Anthropic" ? error(402, "billing_error", "", "No credit") : provider === "OpenRouter"
      ? error(402, "payment_required", "", "Insufficient credits") : error(429, "insufficient_quota", "credit_balance_exhausted", "No credit")
    case "test-busy": return error(503, "overloaded_error", "", "Overloaded")
    default: return error(401, "authentication_error", "invalid_api_key", `Incorrect API key provided: ${key}`)
  }
}

/** Why the provider would refuse this body with a 400; undefined when it is fine. */
function problem(provider: string, body: Json, request: Request): string | undefined {
  const format = provider === "OpenRouter" ? body.response_format?.json_schema : provider === "OpenAI" ? body.text?.format : body.output_config?.format
  if (!format?.schema) return "missing output schema"
  if (provider !== "Anthropic" && format.strict !== true) return "schema is not strict"
  const check = (s: Json): string | undefined => {
    if (s.type === "object") {
      if (s.additionalProperties !== false) return "additionalProperties must be false"
      if (Object.keys(s.properties).sort().join() !== [...s.required].sort().join()) return "all fields must be required"
      return Object.values(s.properties as Json).map(check).find(Boolean)
    }
    return s.type === "array" ? check(s.items) : undefined
  }
  if (provider === "OpenRouter" && body.provider?.require_parameters !== true) return "not limited to providers with structured outputs"
  if (provider === "OpenAI" && body.store !== false) return "the response would be stored"
  if (provider === "Anthropic") {
    if (request.headers.get("anthropic-version") !== "2026-10-21") return "anthropic-version"
    if (!body.max_tokens) return "max_tokens: Field required"
    if (["temperature", "top_p", "top_k"].some(key => key in body)) return "sampling parameters were removed"
  }
  return check(format.schema)
}

const MODELS: Record<string, Json[]> = {
  OpenRouter: [
    { id: "sample/fast", name: "Sample: Fast", architecture: { output_modalities: ["text"] }, top_provider: { max_completion_tokens: 64000 } },
    { id: "sample/smart", name: "Sample: Smart", architecture: { output_modalities: ["text"] }, top_provider: { max_completion_tokens: null } },
    { id: "sample/painter", name: "Sample: Painter", architecture: { output_modalities: ["image"] } },
  ],
  OpenAI: ["sample-large", "sample-small", "sample-embedding", "sample-realtime"].map(id => ({ id, object: "model", owned_by: "sample" })),
  Anthropic: [
    { type: "model", id: "sample-opus", display_name: "Sample Opus", capabilities: { structured_outputs: { supported: true } } },
    { type: "model", id: "sample-old", display_name: "Sample Old", capabilities: { structured_outputs: { supported: false } } },
  ],
}
const PATHS: Record<string, string> = { OpenRouter: "/chat/completions", OpenAI: "/responses", Anthropic: "/messages" }

Bun.serve({
  port,
  idleTimeout: 60,
  async fetch(request) {
    const [, provider, ...rest] = new URL(request.url).pathname.split("/")
    const path = "/" + rest.join("/")
    if (!(provider in PATHS)) return reply(404, { error: { message: "Not found" } })
    const key = request.headers.get("Authorization")?.replace("Bearer ", "") ?? ""
    const publicList = provider === "OpenRouter" && path === "/models"
    const failed = publicList ? undefined : failure(provider, key)
    // Never the key: what was asked and how it went.
    console.log(`${provider} ${request.method} ${path} ${failed?.status ?? 200}`)
    if (failed) return failed
    if (path === "/models") return reply(200, { object: "list", data: MODELS[provider], has_more: false })
    if (path !== PATHS[provider]) return reply(404, { error: { message: "Not found" } })

    const body = (await request.json()) as Json
    const wrong = problem(provider, body, request)
    if (wrong) {
      console.log(`  refused: ${wrong}`)
      return reply(400, { error: { type: "invalid_request_error", message: wrong } })
    }
    if (process.env.SAVE_REQUESTS) await Bun.write(`${process.env.SAVE_REQUESTS}/${provider}.json`, JSON.stringify(body, null, 2))
    await Bun.sleep(key === "test-slow" ? 30_000 : 900)
    const messages: Json[] = body.messages ?? body.input
    const answer = key === "test-garbage" ? "Sure, happy to help!" : JSON.stringify(proposal(messages.at(-1)!.content))
    const cut = key === "test-cut", refuse = key === "test-refuse"
    if (provider === "OpenRouter") {
      return reply(200, { choices: [{ finish_reason: cut ? "length" : "stop", message: { role: "assistant", content: refuse ? null : answer, refusal: refuse ? "No" : null } }] })
    }
    if (provider === "OpenAI") {
      return reply(200, {
        status: cut ? "incomplete" : "completed",
        error: null,
        incomplete_details: cut ? { reason: "max_output_tokens" } : null,
        output: [{ type: "reasoning", summary: [] }, { type: "message", role: "assistant", content: [refuse ? { type: "refusal", refusal: "No" } : { type: "output_text", text: answer }] }],
      })
    }
    return reply(200, {
      type: "message",
      stop_reason: cut ? "max_tokens" : refuse ? "refusal" : "end_turn",
      content: refuse ? [] : [{ type: "thinking", thinking: "", signature: "" }, { type: "text", text: answer }],
    })
  },
})
console.log(`Fake AI providers on http://localhost:${port}/{OpenRouter,OpenAI,Anthropic}`)
