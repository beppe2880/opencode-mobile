// Starts the payload like the companion (/system/bin/sh start.sh, stdin held open), runs focused checks
// and stops it by closing stdin. Run on the device by device-run.sh with the payload's own Bun.
// Prints one line per check. The password is never printed. Prompts go to a scripted local model on
// loopback, so no account or network is involved: it asks for one write tool call, then answers "done".
import { randomBytes } from "node:crypto"
import { readFileSync } from "node:fs"

const workspace = process.cwd()
const log = `${process.env.HOME}/../service.log`
const password = randomBytes(24).toString("base64url")
const edited = { path: "edited-by-model.txt", content: "written through the write tool\n" }

function stream(chunks) {
  const body = chunks.map((chunk) => `data: ${JSON.stringify(chunk)}\n\n`).join("") + "data: [DONE]\n\n"
  return new Response(body, { headers: { "content-type": "text/event-stream" } })
}
const modelRequests = []
const usage = { choices: [], usage: { prompt_tokens: 10, completion_tokens: 1, total_tokens: 11 } }
const model = Bun.serve({
  hostname: "127.0.0.1",
  port: 0,
  async fetch(request) {
    modelRequests.push(new URL(request.url).pathname)
    if (new URL(request.url).pathname !== "/v1/chat/completions") return new Response("not found", { status: 404 })
    const { messages } = await request.json()
    if (messages.some((message) => message.role === "tool"))
      return stream([{ choices: [{ delta: { role: "assistant", content: "done" }, finish_reason: "stop" }] }, usage])
    const call = { index: 0, id: "call_smoke", type: "function", function: { name: "write", arguments: "" } }
    return stream([
      { choices: [{ delta: { role: "assistant", tool_calls: [call] }, finish_reason: null }] },
      { choices: [{ delta: { tool_calls: [{ index: 0, function: { arguments: JSON.stringify(edited) } }] } }] },
      { choices: [{ delta: {}, finish_reason: "tool_calls" }] },
      usage,
    ])
  },
})
const config = {
  update: "disable",
  model: "smoke/scripted",
  providers: {
    smoke: {
      name: "Smoke",
      package: "aisdk:@ai-sdk/openai-compatible",
      settings: { apiKey: "unused", baseURL: `http://127.0.0.1:${model.port}/v1` },
      models: {
        scripted: {
          name: "Scripted",
          capabilities: { tools: true, input: ["text"], output: ["text"] },
          cost: { input: 0, output: 0 },
          limit: { context: 100_000, output: 10_000 },
        },
      },
    },
  },
}

const started = performance.now()
const service = Bun.spawn(["/system/bin/sh", `${process.env.RUNTIME_ASSETS}/start.sh`], {
  cwd: workspace,
  env: { ...process.env, OPENCODE_PASSWORD: password, OPENCODE_CONFIG_CONTENT: JSON.stringify(config) },
  stdin: "pipe",
  stdout: "pipe",
  stderr: Bun.file(log),
})
const lines = service.stdout.pipeThrough(new TextDecoderStream()).getReader()
let first = ""
const deadline = setTimeout(() => service.kill(), 120_000)
while (!first.includes("\n")) {
  const { value, done } = await lines.read()
  if (done) break
  first += value
}
clearTimeout(deadline)
first = first.split("\n")[0]
console.log(`first stdout line: ${first}`)
console.log(`startup: ${Math.round(performance.now() - started)} ms`)
const url = (() => {
  try {
    return JSON.parse(first).url
  } catch {}
})()
if (!url?.startsWith("http://127.0.0.1:")) {
  console.log("FAIL service did not report a loopback URL; log tail:")
  console.log(readFileSync(log, "utf8").split("\n").slice(-40).join("\n"))
  process.exit(1)
}
const auth = { Authorization: `Basic ${btoa(`opencode:${password}`)}` }
const location = `location[directory]=${encodeURIComponent(workspace)}`
let failures = 0

async function check(name, run) {
  const started = performance.now()
  try {
    const detail = await run()
    console.log(`PASS ${name} (${Math.round(performance.now() - started)} ms)${detail ? ` ${detail}` : ""}`)
  } catch (error) {
    failures++
    console.log(`FAIL ${name}: ${String(error?.message ?? error).slice(0, 300)}`)
  }
}

async function call(method, path, body, headers = auth) {
  const response = await fetch(new URL(path, url), {
    method,
    headers: { ...headers, ...(body === undefined ? {} : { "Content-Type": "application/json" }) },
    body: body === undefined ? undefined : JSON.stringify(body),
    signal: AbortSignal.timeout(60_000),
  })
  const text = await response.text()
  return { status: response.status, json: text ? JSON.parse(text) : undefined, text }
}

function expect(result, status) {
  if (result.status !== status) throw new Error(`HTTP ${result.status}: ${result.text.slice(0, 200)}`)
  return result.json
}

await check("rejects missing credentials", async () => void expect(await call("GET", "/api/info", undefined, {}), 401))
await check("info", async () => JSON.stringify(expect(await call("GET", "/api/info"), 200)).slice(0, 160))

await check("event stream", async () => {
  const response = await fetch(new URL("/api/event", url), { headers: auth, signal: AbortSignal.timeout(15_000) })
  if (response.status !== 200) throw new Error(`HTTP ${response.status}`)
  const reader = response.body.getReader()
  const { value } = await reader.read()
  await reader.cancel()
  return JSON.stringify(new TextDecoder().decode(value).slice(0, 80))
})

let session
await check("create session", async () => {
  session = expect(await call("POST", "/api/session", { title: "runtime smoke", location: { directory: workspace } }), 200).data
  return session.id
})
await check("list sessions", async () => {
  const list = expect(await call("GET", "/api/session"), 200)
  return `${JSON.stringify(list).length} bytes`
})

await check("find file", async () => {
  await Bun.write(`${workspace}/smoke-needle.txt`, "needle\n")
  const found = expect(await call("GET", `/api/fs/find?query=smoke-needle&${location}`), 200)
  if (!JSON.stringify(found.data).includes("smoke-needle")) throw new Error(JSON.stringify(found).slice(0, 200))
  return `${found.data.length} entries`
})

for (const tool of ["rg", "git", "opencode-pty"]) {
  const file = `${process.env.XDG_CACHE_HOME}/opencode-runtime/bin/${tool}`
  // The persistent terminal daemon is optional: without it the service spawns shell commands directly.
  if (tool === "opencode-pty" && !(await Bun.file(file).exists())) {
    console.log("SKIP opencode-pty is not in the payload")
    continue
  }
  await check(`${tool} runs under this UID`, async () => {
    if (!(await Bun.file(file).exists())) throw new Error("not in payload")
    const run = Bun.spawnSync([file, "--version"], { stderr: "pipe" })
    if (run.signalCode || run.exitCode !== 0) throw new Error(`exit ${run.exitCode} signal ${run.signalCode}`)
    return JSON.stringify(run.stdout.toString().split("\n")[0])
  })
}

await check("vcs init", async () => {
  const result = await call("POST", `/api/vcs/init?${location}`)
  if (result.status !== 204) throw new Error(`HTTP ${result.status}: ${result.text.slice(0, 200)}`)
})
await check("vcs status", async () => JSON.stringify(expect(await call("GET", `/api/vcs/status?${location}`), 200)).slice(0, 160))

async function shell(command, marker) {
  if (!session) throw new Error("no session")
  expect(await call("POST", `/api/session/${session.id}/shell`, { command }), 204)
  let messages
  for (let attempt = 0; attempt < 80; attempt++) {
    messages = expect(await call("GET", `/api/session/${session.id}/message`), 200)
    if (JSON.stringify(messages).includes(marker)) return `output contains ${marker}`
    await Bun.sleep(250)
  }
  const last = messages.data.find((message) => message.type === "shell")
  throw new Error(`${marker} did not appear; last shell: ${JSON.stringify(last).slice(-300)}`)
}

await check("shell command", () => shell("echo smoke-$((6*7)); id -u; uname -m", "smoke-42"))

await check("prompt edits a file through the model", async () => {
  if (!session) throw new Error("no session")
  const result = await call("POST", `/api/session/${session.id}/prompt`, { text: "Create the smoke file." })
  if (result.status >= 300) throw new Error(`HTTP ${result.status}: ${result.text.slice(0, 200)}`)
  const read = () => {
    try {
      return readFileSync(`${workspace}/${edited.path}`, "utf8")
    } catch {}
  }
  let messages = ""
  for (let attempt = 0; attempt < 120; attempt++) {
    messages = JSON.stringify(expect(await call("GET", `/api/session/${session.id}/message`), 200))
    if (read() === edited.content && messages.includes('"text":"done"'))
      return `write tool ran, final answer streamed (${modelRequests.length} model requests)`
    await Bun.sleep(250)
  }
  throw new Error(`file: ${JSON.stringify(read())}; model requests: ${modelRequests.length}`)
})

await check("git commit from the shell", () =>
  shell(
    "git add -A && git -c user.name=smoke -c user.email=smoke@localhost commit -qm smoke && echo commits-$(git rev-list --count HEAD)",
    "commits-1",
  ),
)
await check("vcs status after edit", async () => {
  await Bun.write(`${workspace}/${edited.path}`, "changed\n")
  const status = JSON.stringify(expect(await call("GET", `/api/vcs/status?${location}`), 200))
  if (!status.includes(edited.path)) throw new Error(status.slice(0, 200))
  return status.slice(0, 160)
})

await check("terminal", async () => {
  const result = await call("POST", `/api/pty?${location}`, {})
  if (result.status >= 300) throw new Error(`HTTP ${result.status}: ${result.text.slice(0, 200)}`)
  const id = result.json.data.id
  const socket = new WebSocket(`${url.replace("http", "ws")}/api/pty/${id}/connect?${location}`, { headers: auth })
  let output = ""
  return await new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      socket.close()
      reject(new Error(`no echo from the terminal; got ${JSON.stringify(output.slice(-200))}`))
    }, 15_000)
    socket.onopen = () => socket.send("echo pty-$((6*7))\r")
    socket.onerror = () => reject(new Error("websocket error"))
    socket.onmessage = (event) => {
      output += typeof event.data === "string" ? event.data : new TextDecoder().decode(event.data)
      if (!output.includes("pty-42\r\n") && !output.includes("pty-42\n")) return
      clearTimeout(timer)
      socket.close()
      resolve("interactive shell echoed pty-42")
    }
  })
})

model.stop(true)
const status = readFileSync(`/proc/${service.pid}/status`, "utf8")
console.log(`service ${status.match(/VmRSS:.*/)?.[0]} ${status.match(/VmHWM:.*/)?.[0]}`)

await check("stops when stdin closes", async () => {
  service.stdin.end()
  const code = await Promise.race([service.exited, Bun.sleep(15_000).then(() => "timeout")])
  if (code === "timeout") {
    service.kill()
    throw new Error("still running 15 s after stdin closed")
  }
  return `exit ${code}`
})

await check("password absent from service output", async () => {
  if (readFileSync(log, "utf8").includes(password) || first.includes(password)) throw new Error("password leaked")
})

console.log(failures ? `SMOKE ${failures} FAILED` : "SMOKE OK")
process.exit(failures ? 1 : 0)
