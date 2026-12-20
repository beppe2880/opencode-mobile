# Cloudflare Access stand-in

`proxy.ts` sits in front of a local OpenCode server and behaves like Cloudflare Access with
service tokens, so the app's Cloudflare Access support can be tested without a Cloudflare account:

- no `CF-Access-Client-Id` / `CF-Access-Client-Secret` headers: `302` to a
  `*.cloudflareaccess.com/cdn-cgi/access/login/...` page, with `CF-RAY` and `Server: cloudflare`;
- wrong token: Cloudflare's `403` HTML page (what strict service token authentication answers);
- right token: forwarded to the server without the token headers, REST, the `/api/event` stream
  and the terminal WebSocket included.

```bash
# Random test token, kept out of the shell history and the logs
mkdir -p /tmp/cf-proxy && umask 077
printf 'CF_TEST_CLIENT_ID=%s.access\nCF_TEST_CLIENT_SECRET=%s\n' \
  "$(od -An -tx1 -N16 /dev/urandom | tr -d ' \n')" "$(od -An -tx1 -N32 /dev/urandom | tr -d ' \n')" > /tmp/cf-proxy/secrets.env

set -a; . /tmp/cf-proxy/secrets.env; set +a
PORT=4357 bun tools/cf-access-proxy/proxy.ts      # UPSTREAM defaults to http://127.0.0.1:4096

adb reverse tcp:4357 tcp:4357                     # the emulator reaches it at http://localhost:4357
opencode pair --url http://localhost:4357         # pairing code for the app
```

In the app, add `http://localhost:4357` with the pairing code: without a token the connect screen
says that Cloudflare Access blocked the request; open Cloudflare Access, type the Client ID and
Client Secret from `secrets.env` (for example with `adb shell input text`) and connect. Settings →
Servers → ⋮ → Cloudflare Access replaces or removes the token of a saved server.
