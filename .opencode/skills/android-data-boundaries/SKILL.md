---
name: android-data-boundaries
description: Use when designing or changing opencode-mobile repository interfaces in core:domain, their implementations in core:data, local stores, SharedPreferences schemas, OpenCodeError mapping, domain mapping, or transcript reconciliation with TranscriptReducer.
---

# Android Data Boundaries

Repositories and stores present small, main-safe contracts to ViewModels. They
hide transport, persistence, dispatcher, and generated-model details while
preserving cancellation and actionable failures.

## Repository Contracts

- Use `suspend` for one-shot work and cold `Flow` for streams.
- Return `core:domain` models rather than generated API models, Ktor
  responses, cursors, Android controllers, or mutable storage objects.
- Choose one failure contract per cohesive API: typed result, nullable absence,
  or exception. Do not mix meanings for convenience.
- Distinguish not-found/empty from transport, authorization, validation, and
  unexpected failures.
- Keep public methods main-safe; isolate genuinely blocking file/socket work on
  the appropriate dispatcher.
- Repository interfaces live in `core:domain/Repositories.kt` because features
  depend only on that module; implementations live in `core:data`.
- One-shot calls return `Result<T>` whose failures are `OpenCodeError`.

Load `android-opencode-api` or `android-security` when those systems own the
transport-specific decision.

## Transcript Reconciliation

- The server is the source of truth for messages. Live events update the
  transcript optimistically through the pure `TranscriptReducer`.
- Transcripts are mirrored in a Room cache (`core/data/cache`), keyed by saved server and
  session, storing the server wire JSON (`MessageCodec`) so mapping changes apply to cached
  history. The chat shows `ChatRepository.cachedMessages` first, then `messages` syncs.
- A chat that closes leaves a preview, not its transcript: `RecentChats` (`feature:chat`, one per
  app) remembers the 10 chats opened last, by server and session, each with the rows of its
  newest 8 messages (at most 128 KiB each and 1 MiB together, never image or file content). A
  chat opening again shows them at once when nothing is known to have changed (the session's
  `time.updated`, no staged revert, the same row settings, the reading place among them), while
  the stored transcript is read and the server is asked. Never page or sync from a preview. It
  survives a reconnect but waits for a fresh list to confirm the same version and no undo.
  On cold open, read a bounded tail directly from Room at the matching `time.updated` before
  the full read. No separate disk copy. Transcript events, server removal and memory
  pressure invalidate previews; a chat that is running, has prompts
  waiting or an undo staged leaves none.
- Session lists are cached per saved server in Room (`SessionStore`, `core/data/cache`): each
  session is one row of `session` keyed by server and session, and a list (`session_list`,
  `session_list_entry`) only holds which sessions it has and in which order. Shown first on start
  and server switch, cleared with drafts and transcripts when the server is removed. Projects
  stay in `ListCache` (JSON, `SessionListCodec`).
  - How a list was read travels with it (`ListPage`): the page size asked, whether the server
    ended the list (fewer rows than asked **and** no `cursor.next`, since older servers have no
    cursor), `time.updated` of the last row when the page is in that order, and whether rows did
    not decode (`receivedCount`). A page that is not the whole list and is shorter than the
    stored one's (the widget asks for 30), or that has undecoded rows, only refreshes its
    sessions and keeps the rest: never let a short, filtered or lossy read replace the list. A
    stored session is only inferred gone when it was updated strictly after the page's last row.
  - A session that moved leaves the lists of the folders it is no longer in, and `readList`
    filters by folder and archive again: a stored list never shows another folder's session.
  - Lists of the old format (one JSON document each) are moved by `importLegacy` in one
    transaction, oldest first and never over rows the tables hold; a failed move changes nothing
    and is tried again, and after three failures the documents are dropped.
- The session list follows events instead of reloading (`SessionsViewModel`): a rename, archive or
  move changes its row from the event (`ServerEvent.SessionChange`), a new root session or an ended
  execution reads that one session, subagents are ignored, and each change is written back with
  `SessionRepository.cacheList` (only the rows that changed are written). The whole list is read at start, on every return to the list
  (also when the stream stayed connected), after a reconnect, on a server change, on refresh, on a
  filter or search change, and when a single read fails. Events received while a list is being
  read are applied again after its answer.
- Running work under the rows is scanned per directory (`RunningWorkLoader.load(directories =)`):
  where a `shell.*` event (`ServerEvent.ShellsChanged`) or an ended execution says, every 15 s
  where something works, and every directory once a minute for what no event told. A directory
  that answers 404 backs off (`MissingDirectories`).
- What the app knows about the sessions of a server is one shared, in-memory projection
  (`SessionStateRepository` in `core:domain`, `SessionProjection` in `core/data/state`): sessions,
  running sessions, pending permissions and forms, background commands per directory, and what runs
  under each session derived from them. The event stream folds every event into it before any
  screen sees it, and the repositories commit every answer and write to it. The list, the chats,
  the notification monitor and the widget observe it, so a zero learned by one shows in the others
  at once. It opens no connection and reads nothing on a timer.
  - Values are `Tracked`: `Unknown` (never read), `Known` and `Known(stale)`. Only a known value
    may change what a screen shows; an empty known value is a confirmed zero. A value is confirmed
    by an answer asked after everything last became provisional (stream connected or dropped,
    app back in the foreground, server paired again), also while the stream is down. Screens dim
    stale values only after they stayed so for 2 s on screen, so a return to the app never flashes.
  - A repository pins a request to its server and connection (`OpenCodeClients.activeCall()` or
    `callTo(serverId)`, a `ServerCall` with a `generation` that counts address/secret changes
    without holding them), takes a `ReadTicket` before sending and commits the answer with it:
    what an event or a write changed after the ticket survives the answer, an answer older than
    one already committed is dropped, and an answer for a server that was removed or paired again
    meanwhile is neither committed nor returned (`connectionChanged()`). Show what the commit
    returns, not the raw answer, and after several awaits prefer what the shared state holds now.
  - A change told of a session that was never read (rename, move, archive) is kept for the answer
    on its way; so is a command that starts while its folder is listed for the first time.
  - A 404 on a session is that answer, not a deletion: the session leaves memory, but only a
    confirmed delete (its event, a successful DELETE) is told as deleted and removed from the
    stored lists.
  - Equivalent reads made together share one request (`SingleFlight`, keyed by server,
    generation and what is read), joined only while nothing changed what they read. It keeps
    nothing after the answer.
  - `SharedSessionState` reconciles after every return to the foreground (also with a live
    stream), a (re)connect and an execution that ended with requests pending: one coalesced pass
    reads only what is still stale, through `SessionReads`, which name their server.
  - An event that says all that changed (`PermissionChanged.complete`, `FormsChanged.complete`)
    needs no read while the list it changed is known and confirmed; unknown, stale or an
    incomplete event still read.
  - `durable.seq` travels with each payload in stream order (`StreamItem`, also for event types
    the client skips) and is only a hint: a hole reads that session again, rate limited. The
    server replays nothing and not every version sends every durable event, so never drop,
    reorder or skip a refresh because of it.
  - Persistence goes through `SessionWriter`: changes of a session coalesce, are written after a
    quiet moment or a deadline, deletions and renames at once and deletions first, and everything
    waiting is flushed when the app leaves the foreground. What a write stores is resolved from
    the shared state when its turn comes, so neither a list read earlier nor a change that waited
    stores an older row. A cancelled or refused write gives back what it did not store; a store
    that keeps failing is retried a few times, then only with the next write. Cost and tokens
    never cause a write.
- Newest first: the cache holds the newest part of a transcript (at most 1000 entries) plus
  `olderCursor` (server cursor to the history before it; null when complete or trimmed).
  `messages` syncs the newest part; `olderMessages` loads one older page (200) and the chat
  calls it until null, prepending to what is shown. Past the cap, pages are shown but not
  stored, and the cursor to the rest is kept in memory by `RemoteChatRepository`.
- List endpoints decode item by item (`TolerantPages`): unknown message or part variants are
  skipped, never failing the whole page; paging compares the server's raw item count.
- Sync is incremental: the anchor is the newest entry such that it and everything older
  are settled (`MessageCodec.isSettled`: no running step, shell or compaction). Pages are
  fetched newest-first (first page 50) until the anchor; everything after it is replaced.
  Without a usable anchor (none cached, not found, undecodable cache) the cache restarts
  from the newest page of 50.
- The sessions list reads ahead the chats on screen (`ReadAhead`, at most 10, 2 at a time, once per
  `time.updated`): `ChatRepository.readAhead` syncs the stored transcript, so a chat that changed
  opens with its newest messages and asks for none. It only sends GETs of messages, so it never marks
  a chat as viewed; it runs only while the list is on screen with a list the server answered, and
  stops for rows that scroll away. A chat never read gets one page of 20; one more than a page of 200
  behind, or with over 4 MiB stored, is left to the chat itself.
- The cache keeps the 50 most recently synced sessions per server and is cleared when a
  server is removed. Schema changes add a Room `Migration` (schemas exported to
  `core/data/schemas`, tested from a database built with the previous schema in
  `CacheDatabaseUpgradeTest`) so updates keep history; versions without a migration fall
  back to a destructive one. `CacheDatabaseHolder` replaces a file that cannot be opened or
  validated, and the Room caches never throw: an unreadable session or list is dropped and
  fetched again.
- A return to the foreground never uses a connection from before it (`SseEventRepository`): streams
  start again, also one kept for the notifications, and pooled connections are left behind
  (`evictAll` on OkHttp, a new NSURLSession on Darwin, whose `flush` keeps using them). A connection that died while the phone slept gives no
  sign of it: each request on it waits 30 s, the stream 45 s. A list that still fails while the
  stream is connected is asked again by itself, up to 5 times.
- Reload messages after `ServerEvent.Connected` (reconnect), step end, execution
  end and structural changes, then `TranscriptReducer.merge` keeps queued prompts
  and the live assistant message that the server has not persisted yet.
- System instructions are dropped in mapping. `idle` and `synthetic` messages are kept
  as `Message.Idle`/`Message.Synthetic`: they are not rendered but define turns.
- A turn is one server execution, as in the OpenCode TUI: from the first user or
  synthetic message after the previous idle up to the next idle. Prompts steered or
  queued while running belong to it. Footer duration, tok/s and cost are computed over
  the whole execution; sessions without idle markers fall back to one turn per prompt.
- Live `session.execution.*` events insert the same idle message the server stores
  (event id with `evt_` replaced by `msg_`), so live and reloaded turns agree.
- Revert follows the TUI: `revert.stage(messageId)` hides that message and everything
  after it (cut in `ChatViewModel.visibleMessages`, not in the cache) and returns its text
  to the composer; `revert.clear` restores; the next prompt first calls `revert.commit`.
  `session.revert.*` events map to `ServerEvent.RevertChanged`.

## Prompt Input

- Attachments are `PromptAttachment` URIs: uploads are `data:` URIs read by
  `AttachmentReader` (bounded to 10 MB, photos downscaled to 2048 px JPEG); `@` mentions
  are `file://<session directory>/<path>` with the mention text. The mention position is
  computed from the final prompt text in `PromptMapping`; deleted mentions are dropped.
- `/name args` runs `session.command` when `name` is a server command; `/undo` and
  `/redo` are handled locally; anything else is sent as a plain prompt.
- Forms (agent questions) come from `session.form.list` and `form.*` events. Hidden
  fields become `Form.presetAnswers`; replies include presets plus answers of visible
  fields (`Form.reply`), with `when` conditions evaluated in the domain.

## Local Stores

- Settings and drafts use multiplatform-settings `Settings` (`SettingsStore`,
  `DraftsStore` qualifiers): `SharedPreferencesSettings` over the existing `settings` and
  `drafts` files on Android, `NSUserDefaultsSettings` suites on iOS. Saved servers use
  `ServerStore` (EncryptedSharedPreferences / Keychain). Keep file names, keys and JSON
  schemas unchanged: they are read by upgrading installs.
- Room is Room KMP: DAOs are `suspend`, the database has `@ConstructedBy` with the
  generated `expect object`, Android keeps the framework SQLite database
  `message-cache.db`, iOS uses `BundledSQLiteDriver` in Caches. Catch
  `androidx.sqlite.SQLiteException`. Do not adopt Room 3 during unrelated work.

- Treat preference/file keys and serialized payloads as a persisted schema.
- Define defaults, missing/corrupt-value behavior, version/migration needs, and
  whether each value may be backed up.
- Store the minimum necessary data. Private drafts, auth material, transcripts,
  and temporary files require explicit retention and cleanup policy.
- Do not expose mutable SharedPreferences or serializer state to feature code.
- Writes that must be durable before the next operation must not rely on an
  asynchronous persistence call without acknowledging that contract.

## Files And Cache

- The models of each folder are saved per server (`ListCache`, keys `models:<directory>`, 20 folders,
  `ModelListCodec`: names, ids and capabilities, never provider settings or keys).
  `CatalogRepository.models` is the server's answer (memory for 5 minutes) and writes what it got,
  unless empty; `savedModels` only reads the device. Show the saved ones while `models` is read, but
  start no chat with a model only they list. Cleared on server removal.

- The file browser's folder listings are saved per server, session directory and folder
  (`FolderListingCache`, Room table `folder_listing` only, no memory copy; 200 per server,
  listings over 5000 entries not kept). `FileRepository.list` writes what the
  server answered (only while `isCurrent`); `savedList` reads it. The browser shows the saved
  listing while it asks, keeps it with an offline label when the server is unreachable
  (`OpenCodeError.Unreachable`), and drops it for any other error. `filesystem.changed`
  (`ServerEvent.FileChanged`) only reports files a client watches, so it reloads a folder when
  a watched file is added or removed there but is never the only refresh. Cleared on server removal.

- Name the owner of every cache/temp file and when it is deleted.
- Prefer bounded streaming over reading an untrusted content URI fully into
  memory.
- Validate scheme, MIME type, display name, declared/actual size, and required
  seekability before expensive work.
- Close cursors, streams, HTTP responses, and file descriptors on every path.
- Never log authorization headers, private file contents, prompts or raw
  server response bodies.

## Mapping And Errors

- Keep protocol-to-domain mapping near the data source/repository.
- Unknown generated enum members need a deliberate fallback or typed failure.
- User messages are localized at the UI boundary; repositories retain typed
  meaning and diagnostic causes without exposing secrets.
- Broad catches around suspend calls rethrow `CancellationException`.

## Testing

Test mapping, corrupt local data, missing values, migration/default behavior,
blocking dispatcher boundaries, cancellation, oversized/malformed files, cache
cleanup, and every typed error branch relevant to consumers.
