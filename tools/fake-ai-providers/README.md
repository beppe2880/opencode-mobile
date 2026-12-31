# Fake AI providers

`server.ts` stands in for OpenRouter, OpenAI and Anthropic for testing the legacy direct-provider
client. Settings → Ask AI now uses the active OpenCode server exclusively. The stand-in
checks each request against the provider's documented
format (structured output, authentication, version) and answers with canned changes.

```bash
bun tools/fake-ai-providers/server.ts                       # PORT defaults to 4358
```

The test API key sent by the client picks the outcome:

| Key | Outcome |
|---|---|
| `test-ok` | Works |
| `test-limit`, `test-credit`, `test-busy` | Rate limit, no credit, overloaded |
| `test-cut`, `test-refuse`, `test-garbage` | Answer cut off, refused, not JSON |
| `test-slow` | Answers after 30 seconds, to try Stop |
| anything else | The key is not accepted |

Words in the request pick the answer: `dark`, `live`, `smaller`, `nothing` (no changes),
`invalid` (unknown, protected and out of range changes), anything else a denser chat.
`SAVE_REQUESTS=<folder>` writes the last body sent to each provider there.
