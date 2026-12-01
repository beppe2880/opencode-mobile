# CLI parity screens

Implementation notes for the screens added to close the gap with the OpenCode CLI/API
contract pinned in `api/openapi.json` (2.4.3). The capability matrix lives in
`docs/opencode-cli-parity.md`; this file records what the app actually calls.

## Routes

| Destination | Screen | Key endpoints |
|---|---|---|
| `OperationBriefDestination(sessionId)` | Operation Brief | `GET /api/session/{id}/context`, `/experimental/session/{id}/log`, `/experimental/session/{id}/instructions/entries`, `PUT`/`DELETE` entries, `PUT /environment`, `POST /experimental/session/import`, fork, compact, interrupt, background |
| `WorkspaceDestination` | Projects, worktrees, VCS | `GET /api/project`, `GET/POST/DELETE /api/worktree`, `POST /api/worktree/refresh`, `GET /api/vcs/status`, `/branch`, `/diff`, `/base`, `POST /api/vcs/init` |
| `OpsDestination` | Automations, jobs, artifacts | `GET/POST /api/experimental/automation`, pause/resume/delete, `GET /api/experimental/job`, `POST /api/experimental/job/{id}/cancel`, `GET/POST/DELETE /api/experimental/artifacts` |
| `StudioDestination` | Generate, search, voice | `POST /api/experimental/generate/{text,image,video}`, `GET .../video/{id}`, `GET/POST /api/websearch`, `GET /api/experimental/voice/models`, `POST /api/experimental/voice/session` |
| `DiagnosticsDestination` | Server health | `GET /api/info`, `GET /api/debug/location`, `DELETE /api/debug/location`, `POST /api/debug/heapdump` |
| `ApprovalsDestination` | Approval channel | `GET /api/permission/request`, `GET /api/permission/saved`, `DELETE /api/permission/saved/{id}`, session reply |

## Behaviour

- **Operation Brief** reads context and log as documents and shows them in the ReEnd code
  block. Instruction values are JSON: `high` is sent as `"high"`.
- **Approvals** uses the server-wide request list instead of polling every session, so
  requests from sessions outside the first page are still visible. Saved rules can be
  revoked inline; `ALWAYS` on a request creates one server-side.
- **Workspace** keeps one selected project; worktree creation needs a name, a branch, or a
  directory, otherwise the server decides.
- **Operations** creates automations from raw trigger/action JSON, the same shape the CLI
  accepts, and only offers cancellation for jobs still `running`.
- **Studio** negotiates a websocket voice transport (`{"type":"websocket"}`); the returned
  transport descriptor is displayed rather than opened, because audio transport lands with
  the realtime voice work.
- **Diagnostics** always asks for confirmation before a heap dump; the location eviction is
  a single tap.

## Capability probing

Experimental endpoints (automations, artifacts, generate, voice, websearch) may be absent
or disabled on older servers or without experimental config. The repositories return
`Result` failures and the screens keep the panels empty with an inline error instead of
crashing. Screens are reachable from Command Deck, so the navigation itself never fails.

## Verification

Runtime evidence on `emulator-5554` with the demo build is in
`docs/screenshots/parity/`: operation brief and context, approvals with saved rules,
workspace and VCS, operations, studio search, diagnostics with heap dump confirmation and
the file editor after a save.

## Pending

- Artifact viewer (blobs/media rendering); writing and watching files is implemented.
- Auto-approve policy editor beyond saved rules (allowlist by tool/project).
- Translation batch for the new screens (currently English-only tactical labels).
- Tips & new features cards for the next release.
