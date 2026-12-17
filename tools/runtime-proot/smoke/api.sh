#!/usr/bin/env bash
# Exercises a running runtime-proot service without prompting a model: info, session
# create/delete, shell with file edit + Git + ripgrep, file search, VCS status and PTY.
# Environment: SMOKE_URL (host-reachable base URL), SMOKE_PASSWORD, SMOKE_WORKSPACE (guest
# path of the workspace). Prints one result line per check; never prints the password.
set -euo pipefail
: "${SMOKE_URL:?}" "${SMOKE_PASSWORD:?}" "${SMOKE_WORKSPACE:?}"
command -v jq >/dev/null || { echo "missing jq" >&2; exit 1; }

failures=0
loc="location%5Bdirectory%5D=$(jq -rn --arg v "$SMOKE_WORKSPACE" '$v | @uri')"

api() {
  local method=$1 path=$2
  shift 2
  local body
  body=$(curl -sS --max-time 60 -u "opencode:$SMOKE_PASSWORD" -X "$method" \
    -H 'Content-Type: application/json' -w '\n%{http_code}' "$@" "$SMOKE_URL$path") || return 1
  local code=${body##*$'\n'}
  body=${body%$'\n'*}
  if [[ $code != 2* ]]; then
    [[ ${SMOKE_DEBUG:-0} == 1 ]] && echo "debug: $method ${path%%\?*} -> $code ${body:0:400}" >&2
    return 1
  fi
  [[ ${SMOKE_DEBUG:-0} == 1 ]] && echo "debug: $method ${path%%\?*} -> $code ${body:0:400}" >&2
  printf '%s' "$body"
}

check() {
  local name=$1 ok=$2 detail=$3
  if [[ $ok == true ]]; then
    printf 'PASS %-14s %s\n' "$name" "$detail"
  else
    printf 'FAIL %-14s %s\n' "$name" "$detail"
    failures=$((failures + 1))
  fi
}

ms() { date +%s%3N; }

t=$(ms)
info=$(api GET /api/info || echo '{}')
check info "$(jq 'has("version") or (keys | length > 0)' <<<"$info")" "$(jq -c '{version}' <<<"$info") $(($(ms) - t))ms"

unauth=$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "$SMOKE_URL/api/info" || true)
check auth-required "$([[ $unauth == 401 ]] && echo true || echo false)" "unauthenticated status $unauth"

# Keep an event stream open while the checks run; it must deliver at least one event.
curl -sN --max-time 15 -u "opencode:$SMOKE_PASSWORD" "$SMOKE_URL/api/event" >"${TMPDIR:-/tmp}/457-events.$$" 2>/dev/null &
events_pid=$!

t=$(ms)
session=$(api POST /api/session -d "$(jq -n --arg d "$SMOKE_WORKSPACE" '{location: {directory: $d}, title: "runtime-proot smoke"}')" || echo '{}')
session_id=$(jq -r '.data.id // empty' <<<"$session")
check session-create "$([[ -n $session_id ]] && echo true || echo false)" "$(($(ms) - t))ms"

script='set -e
rm -rf .git note.txt
printf "hello\n" > note.txt
git init -q
git add note.txt
git -c user.email=smoke@example.invalid -c user.name=smoke commit -qm init
sed -i s/hello/edited/ note.txt
echo "status: $(git status --short)"
echo "rg: $(rg -n edited note.txt)"
echo "uname: $(uname -sm)"
echo "bash: $BASH_VERSION"'
t=$(ms)
shell=$(api POST "/api/shell?$loc" -d "$(jq -n --arg c "$script" --arg d "$SMOKE_WORKSPACE" '{command: $c, cwd: $d, timeout: 60000}')" || echo '{}')
shell_id=$(jq -r '.data.id // empty' <<<"$shell")
output=""
if [[ -n $shell_id ]]; then
  for _ in $(seq 1 60); do
    state=$(api GET "/api/shell/$shell_id?$loc" || echo '{}')
    [[ $(jq -r '.data.status // empty' <<<"$state") =~ ^(running|pending)$ ]] || break
    sleep 0.5
  done
  output=$(api GET "/api/shell/$shell_id/output?$loc" || echo '{}')
fi
text=$(jq -r '[.. | strings] | join("")' <<<"$output" 2>/dev/null || true)
check shell "$([[ $text == *"status:  M note.txt"* ]] && echo true || echo false)" "$(($(ms) - t))ms"
check file-edit "$([[ $text == *"rg: 1:edited"* ]] && echo true || echo false)" "sed edit seen by git and ripgrep"
printf '     %s\n' "$(grep -E '^(uname|bash):' <<<"$text" | tr '\n' ' ')"

t=$(ms)
found=$(api GET "/api/fs/find?$loc&query=note" || echo '[]')
check find "$(jq 'tostring | contains("note.txt")' <<<"$found")" "$(($(ms) - t))ms"

# The location was resolved before `git init`; reload it so the server sees the repository.
api POST "/api/location/reload?$loc" >/dev/null || true
t=$(ms)
vcs=$(api GET "/api/vcs/status?$loc" || echo '{}')
check vcs-status "$(jq 'tostring | contains("note.txt")' <<<"$vcs")" "$(($(ms) - t))ms"

t=$(ms)
pty=$(api POST "/api/pty?$loc" -d "$(jq -n --arg d "$SMOKE_WORKSPACE" '{command: "/bin/bash", cwd: $d, title: "smoke"}')" || echo '{}')
pty_id=$(jq -r '.data.id // empty' <<<"$pty")
pty_state=""
if [[ -n $pty_id ]]; then
  pty_state=$(api GET "/api/pty/$pty_id?$loc" | jq -r '.data.status // empty' || true)
  if command -v websocat >/dev/null; then
    # Type into the terminal and expect the evaluated result, not the echoed input.
    auth=$(printf 'opencode:%s' "$SMOKE_PASSWORD" | base64 -w0)
    pty_out=$( (printf 'echo PTY_OK_$((6*7))\n'; sleep 3) |
      timeout 5 websocat -t --header="Authorization: Basic $auth" \
        "${SMOKE_URL/http/ws}/api/pty/$pty_id/connect?$loc" 2>"${TMPDIR:-/tmp}/457-ws.$$" | tr -d "\\0" || true)
    [[ ${SMOKE_DEBUG:-0} == 1 ]] && head -c 400 "${TMPDIR:-/tmp}/457-ws.$$" >&2
    rm -f "${TMPDIR:-/tmp}/457-ws.$$"
    [[ ${SMOKE_DEBUG:-0} == 1 ]] && echo "debug: pty output: $(printf %s "$pty_out" | tr -cd "[:print:]\n" | head -c 600)" >&2
    check pty-io "$([[ $pty_out == *PTY_OK_42* ]] && echo true || echo false)" "bash over WebSocket"
  fi
  api DELETE "/api/pty/$pty_id?$loc" >/dev/null || true
fi
check pty "$([[ -n $pty_id && $pty_state != exited ]] && echo true || echo false)" "status=${pty_state:-none} $(($(ms) - t))ms"

if [[ -n $session_id ]]; then
  api DELETE "/api/session/$session_id" >/dev/null && deleted=true || deleted=false
  check session-delete "$deleted" ""
fi

kill "$events_pid" 2>/dev/null || true
wait "$events_pid" 2>/dev/null || true
events=$(grep -c '^data:' "${TMPDIR:-/tmp}/457-events.$$" || true)
rm -f "${TMPDIR:-/tmp}/457-events.$$"
check event-stream "$([[ $events -gt 0 ]] && echo true || echo false)" "$events events"

exit $((failures > 0))
