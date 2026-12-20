// A local stand-in for Cloudflare Access in front of an OpenCode server, to test service tokens
// without Cloudflare. Requests without the two service token headers get a 302 to an Access login
// page; a wrong token gets Cloudflare's 403 page. Everything else is forwarded to the server with
// the token headers removed, the event stream and the terminal WebSocket included.
//
//   CF_TEST_CLIENT_ID=... CF_TEST_CLIENT_SECRET=... bun tools/cf-access-proxy/proxy.ts
//
// PORT (default 4097) is where the proxy listens, UPSTREAM (default http://127.0.0.1:4096) the
// server. The token values are never printed.

const CLIENT_ID = "cf-access-client-id"
const CLIENT_SECRET = "cf-access-client-secret"

const expectedId = process.env.CF_TEST_CLIENT_ID
const expectedSecret = process.env.CF_TEST_CLIENT_SECRET
if (!expectedId || !expectedSecret) {
  console.error("Set CF_TEST_CLIENT_ID and CF_TEST_CLIENT_SECRET")
  process.exit(1)
}
const port = Number(process.env.PORT ?? 4097)
const upstream = new URL(process.env.UPSTREAM ?? "http://127.0.0.1:4096")
const upstreamWs = upstream.origin.replace(/^http/, "ws")

/** Headers Cloudflare puts on every answer of its edge. */
function edgeHeaders(extra: Record<string, string> = {}): Headers {
  return new Headers({ server: "cloudflare", "cf-ray": `${crypto.randomUUID().slice(0, 16)}-MXP`, ...extra })
}

/** Cloudflare Access: null lets the request through, otherwise the refusal to send back. */
function access(req: Request): Response | null {
  const id = req.headers.get(CLIENT_ID)
  const secret = req.headers.get(CLIENT_SECRET)
  if (id === null && secret === null) {
    const host = new URL(req.url).host
    const login = `https://test-team.cloudflareaccess.com/cdn-cgi/access/login/${host}?kid=test&redirect_url=%2F`
    return new Response(null, { status: 302, headers: edgeHeaders({ location: login }) })
  }
  if (id !== expectedId || secret !== expectedSecret) {
    return new Response("<!DOCTYPE html><title>Forbidden</title><h1>Forbidden</h1><p>You don't have permission to view this.</p>", {
      status: 403,
      headers: edgeHeaders({ "content-type": "text/html; charset=UTF-8" }),
    })
  }
  return null
}

type Socket = { target: string; authorization: string | null; upstream?: WebSocket; pending: (string | Buffer)[] }

let requests = 0
let refused = 0

const server = Bun.serve<Socket, never>({
  port,
  // The event stream stays open for hours with a heartbeat every 15 s.
  idleTimeout: 0,
  async fetch(req, srv) {
    requests++
    const refusal = access(req)
    const url = new URL(req.url)
    if (refusal) {
      refused++
      // Pairing paths carry a one-time code.
      console.log(`${refusal.status} ${req.method} ${url.pathname.replace(/\/auth\/connect\/.*/, "/auth/connect/…")}`)
      return refusal
    }
    if (req.headers.get("upgrade")?.toLowerCase() === "websocket") {
      const data: Socket = { target: upstreamWs + url.pathname + url.search, authorization: req.headers.get("authorization"), pending: [] }
      if (srv.upgrade(req, { data })) return undefined
      return new Response("WebSocket upgrade failed", { status: 400 })
    }
    const headers = new Headers(req.headers)
    for (const name of [CLIENT_ID, CLIENT_SECRET, "host"]) headers.delete(name)
    const answer = await fetch(upstream.origin + url.pathname + url.search, {
      method: req.method,
      headers,
      body: req.body,
      redirect: "manual",
    })
    // fetch already decoded the body.
    const out = new Headers(answer.headers)
    out.delete("content-encoding")
    out.delete("content-length")
    return new Response(answer.body, { status: answer.status, headers: out })
  },
  websocket: {
    open(ws) {
      const data = ws.data
      const up = new WebSocket(data.target, { headers: data.authorization ? { authorization: data.authorization } : {} } as any)
      up.binaryType = "arraybuffer"
      data.upstream = up
      up.onopen = () => {
        for (const message of data.pending) up.send(message)
        data.pending = []
      }
      up.onmessage = (event) => ws.send(typeof event.data === "string" ? event.data : new Uint8Array(event.data as ArrayBuffer))
      up.onclose = (event) => (event.code === 1005 || event.code === 1006 ? ws.close() : ws.close(event.code, event.reason))
      up.onerror = () => ws.close()
    },
    message(ws, message) {
      const up = ws.data.upstream
      if (up?.readyState === WebSocket.OPEN) up.send(message)
      else ws.data.pending.push(message)
    },
    close(ws) {
      ws.data.upstream?.close()
    },
  },
})

console.log(`Cloudflare Access stand-in on http://localhost:${server.port} -> ${upstream.origin}`)
process.on("SIGINT", () => {
  console.log(`${requests} requests, ${refused} refused`)
  process.exit(0)
})
