# OpenCode Mobile design system

The app mirrors the OpenCode V2 web UI: dense but calm, neutral greys, hairline borders,
small radii, accent used sparingly. Everything lives in `android/core/ui`
(`io.github.beppe2880.opencodemobile.core.ui`). Feature code uses only these tokens and `Oc*` components;
no hard-coded colors outside `theme/OcColors.kt`.

## Theme entry points

| API | Purpose |
|---|---|
| `OcTheme(darkTheme, openCodeTheme) { }` | Provides `LocalOcColors` and a Material 3 `ColorScheme`, typography and shapes mapped from the tokens. `openCodeTheme` is the id of an OpenCode theme (below); null keeps the app's own colors. |
| `ThemeMode.isDark()` | Resolves `AppSettings.theme` (System / Light / Dark): the requested mode. |
| `isDarkTheme(openCodeTheme, dark)` | Whether the app is actually dark: an OpenCode theme with a single mode keeps it. System bar icons follow this (inside `OcTheme`, `OcTheme.colors.isDark`). |
| `OcTheme.colors` | Full token set (`OcColors`), including state, agent and diff colors, and the markdown, syntax and terminal colors of an OpenCode theme. |
| `OcTheme.markdown` | The markdown colors of the active OpenCode theme, null without one. |
| `OcTheme.mono` | IBM Plex Mono styles for labels inside other text (tool names, paths, URLs): `code`, `codeSmall`, `label`. |
| `OcTheme.code` | The same styles in the code font and size of Settings, for code to read: code blocks, diffs, command output, files. |
| `OcChatText` | Chat text at the chat size of Settings; code inside keeps the code size. |
| `ocTerminalTextStyle()` | Terminal text in the terminal font and size of Settings. |
| `OcSpacing`, `OcRadius` | Spacing and corner scales. |
| `OcTheme.motion` (`OcMotion`) | Springs and fades of small interface changes, per platform; see Motion. |

Material components keep working because the token set is mapped onto `MaterialTheme.colorScheme`
(`primary = bg-accent`, `surface = bg-base`, `background = bg-deep`, `outlineVariant = border-base`,
`error = danger.fg`, ...). Prefer `OcTheme.colors.*` in app code for anything beyond Material defaults.

## Color tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| `bgDeep` | `#FAFAFA` | `#080808` | Window / page background |
| `bgBase` | `#FFFFFF` | `#161616` | Surfaces, top bars, cards, composer |
| `layer01..04` | `#FAFAFA` `#F2F2F2` `#EEEEEE` `#DBDBDB` | `#242424` `#2E2E2E` `#3A3A3A` `#5C5C5C` | Nested surfaces, code blocks, search field, skeletons |
| `bgInverse` / `textInverse` | `#161616` / `#FAFAFA` | `#FFFFFF` / `#161616` | High-contrast buttons (Scan QR, send, Allow once, FAB) |
| `bgAccent` / `onAccent` | `#3B5CF6` / white | `#3B5CF6` / white | Primary actions, switches, focus caret |
| `textBase` / `textMuted` / `textFaint` | `#161616` `#5C5C5C` `#808080` | `#FAFAFA` `#AEAEAE` `#808080` | Text hierarchy |
| `textAccent` | `#3B5CF6` | `#A2BCFF` | Links, "Add server", show more |
| `textCodePath` / `bgCodePath` | `#2C47C8` / `#E2F7FB` | `#C3D4FD` / `#00353F` | Paths, commands, permission resources |
| `borderBase` / `borderMuted` / `borderStrong` | `#0000001A` `#00000014` `#00000033` | `#FFFFFF1A` `#FFFFFF14` `#FFFFFF33` | Hairlines, dividers, outlined controls |
| `borderFocus` | `#7698FD` | `#7698FD` | Focused text fields |
| `iconBase` / `iconMuted` | `#3A3A3A` / `#808080` | `#DBDBDB` / `#808080` | Icons |
| `userBubbleBg` / `userBubbleText` | `#ECF1FE` / `#2C47C8` | `#021945` / `#C3D4FD` | User prompts (info palette, like the web UI) |
| `success` fg/bg/border | `#198B43` `#E7F9EA` `#B8E9C1` | `#6BD586` `#14361D` `#1D783C` | Connected, completed tools, Active badge |
| `warning` fg/bg/border | `#8F6E1E`* `#FEFAEC` `#F7E5B5` | `#F2CF76` `#4B4025` `#AC8833` | Interrupted, reconnecting, permission card |
| `danger` fg/bg/border | `#B82D35` `#FCECEB` `#F2BBB7` | `#F17471` `#461516` `#97252B` | Errors, failed tools, destructive actions |
| `info` fg/bg/border | `#3250DF` `#ECF1FE` `#C3D4FD` | `#7698FD` `#021945` `#2C47C8` | Running dot, informational states |

\* The web token for light warning text is `#CB9F34`; it fails WCAG AA on `#FEFAEC`
(about 2.3:1), so the app darkens it to `#8F6E1E` (about 4.6:1). Background and border are unchanged.

### Agent colors

`OcTheme.colors.agents.forAgent(name)` maps known agents to the web palette and any other agent to
a stable palette slot.

| Agent | Light | Dark |
|---|---|---|
| build | `#3250DF` | `#C3D4FD` |
| plan | `#C83D8B` | `#F799C6` |
| explore | `#AC8833` | `#F7E5B5` |
| review | `#198B43` | `#B8E9C1` |
| writer | `#623BE2` | `#9E99F7` |

## OpenCode themes

The user can give the whole app the colors of one of the OpenCode terminal app's (TUI) built-in
themes, like `/theme` there. `OpenCodeThemes.all` lists them ("opencode", the TUI default, first,
then alphabetical); `OpenCodeTheme` has the `light` and `dark` `OpenCodeThemeTokens` and a
`preview(dark)` swatch for the picker. No theme (null) keeps the colors above, unchanged.

The colors are generated, never hand-written: `tools/themes` resolves the TUI's theme files (cached
in `tools/themes/assets` at the pinned OpenCode tag) with OpenCode's own `@opencode/theme`
(`migrateV1` for V1 files, `parseThemeDocument`, `resolveThemeDocument` per mode) and writes
`core/ui/.../theme/generated/OpenCodeThemes.kt`. A theme with only one mode has it in both, so it
stays dark (or light) whatever the app mode: `OcColors.isDark`, the Material scheme and the system
bars follow the theme. CI fails when the file is stale (`bun run check` in `tools/themes`); to
update, `bun add @opencode/theme@<version>` (exact version), `bun run refresh`.

`OpenCodeThemeTokens.toOcColors()` (`theme/OpenCodeColors.kt`) maps a theme like the TUI uses it:

| `OcColors` | OpenCode token |
|---|---|
| `bgDeep`, `bgBase`, `textInverse` | `background.base` |
| `layer01`, `bgCodePath`, `userBubbleBg` | `background.raised.base` (panels; the TUI's user message) |
| `layer02`, `borderMuted` | `background.raised.high` (menus) |
| `layer03` | `background.raised.max` |
| `layer04` | halfway between `background.raised.max` and `text.muted` |
| `textBase`, `bgInverse`, `iconBase`, `userBubbleText` | `text.base` |
| `textMuted`, `iconMuted` / `textFaint` | `text.muted` / `text.faint` |
| `bgAccent`, `textAccent`, `borderFocus` | `hue.interactive[200]` (the TUI's primary) |
| `onAccent` | `text.action.primary.focused` (text of a selected item on the primary color) |
| `textCodePath` | `markdown.code` |
| `borderBase` / `borderStrong` | `border.base` / `scrollbar.base` |
| `success`, `warning`, `danger`, `info` | fg `text.feedback.{success,warning,error,info}.base`; bg the fg at 15% over `background.base`, border at 45% |
| `agents` build, plan, explore, review, writer | `categorical[0..4][200]`, repeats removed, wrapping around |
| `scrim` | unchanged (the app's light or dark scrim) |
| `diff` | `diff.text.added/removed` (markers), `diff.text.hunkHeader`, `diff.background.*`, `diff.lineNumber.*`; code `text.base`, hunk rows `background.raised.high` |
| `markdown` | every `markdown.*` token (`OcMarkdownPalette`) |
| `syntax` | `syntax.*`; the highlighter's `code` = variable, `literal` = number, `metadata` = type, `mark` = operator (it has no function category) |
| `ansi` (`terminalAnsi`) | red, green, yellow, blue, purple (magenta), cyan at step 200, bright at 100; a missing hue falls back to `text.feedback.*` (yellow first to orange), blue to interactive, purple to accent. Black / white from the neutral hue: dark themes 900 / 200 (bright 500 / 100), light themes 100 / 400 (bright 300 / 500). The terminal background and text are `bgDeep` / `textBase`. |

Without a theme `diff` holds the colors the diff always had (state colors, `layer01`/`layer02`,
`textFaint` numbers) and `markdown`, `syntax` and `ansi` are null.

## Typography

- UI: **Inter** (regular 400, medium 500, semibold 600), bundled in `core/ui/res/font`.
- Code, tool names, paths, URLs: **IBM Plex Mono** via `OcTheme.mono`.
- Terminal: the chosen font (IBM Plex Mono, JetBrains Mono, the system one or an imported `.ttf` /
  `.otf`), then the symbols of **Nerd Fonts**, once downloaded, for the icons and powerline glyphs it does
  not have, fitted to its character cell by `SymbolsFont` (version, checksum and licenses in
  `docs/licenses/NerdFonts.md`).
- Body is 14sp (`bodyMedium`) to match the web density; `bodySmall` 12sp for metadata,
  `labelSmall` 11sp for footers and badges, `titleSmall` 14sp/medium for top bars and section titles.
- All sizes are `sp` and follow the system text size: the Android font scale, and Dynamic Type on
  iOS (0.8 to 1.8). The chat text size of the settings multiplies it in the transcript.
- Layouts sit side by side up to font scale 1.3, the interface size of the settings included; above it `isLargeText()` is true and rows of
  buttons or labels that would be cut stack instead (session rows, permission buttons, segments).

## Spacing and shape

| `OcSpacing` | `xxs` 2 | `xs` 4 | `sm` 8 | `md` 12 | `lg` 16 | `xl` 24 | `xxl` 32 | `xxxl` 48 | `gutter` 16 | `contentMaxWidth` 760 |
|---|---|---|---|---|---|---|---|---|---|---|

| `OcRadius` | `xs` 4 | `sm` 6 | `md` 8 | `lg` 10 | `xl` 14 | `sheet` 16 |
|---|---|---|---|---|---|---|

Cards use `lg` radius with a 1dp `borderBase` hairline and no elevation; only what floats
(the composer, the capsules above it, the FAB) has a subtle shadow of 2 to 6dp. Touch targets are at least 48dp (icon buttons, rows) even when the visual
control is smaller (chips 32dp, round send button 36dp inside a 48dp target).

## Motion

Rows that expand, fades and size changes take their animation from `OcTheme.motion`, never from
the Compose defaults (`AnimatedVisibility` without `enter`/`exit`, `animateContentSize()`):

- `expand()` / `collapse()` for rows and cards, `fadeIn` / `fadeOut`, `popIn()` / `popOut()` for
  floating buttons, `sizeSpec` for `animateContentSize`, `placementSpec` for list items,
  `settleSpec` for what a finger let go, `page()` for pages replaced in place.
- Android keeps the Compose defaults. iOS uses stiffer springs, and screens slide with the
  curves of `NavTransitions.ios.kt`, tuned on frame by frame measurements of UIKit.
- With Reduce Motion on iOS `reduced` is true: sizes and positions change at once, new content
  only fades in and screens cross-fade. Gestures still follow the finger.

## Components (`core/ui/components`)

| Component | Notes |
|---|---|
| `OcButton(variant = Primary/Secondary/Ghost/Danger/Inverse, loading, leadingIcon, compact)` | 44dp (36dp compact), `md` radius, inline spinner while loading. |
| `OcIconButton`, `OcRoundIconButton` | 48dp targets; round variant for send/stop/jump-to-latest. |
| `OcTextField`, `OcPasswordField`, `OcSearchField` | Outlined, token colors, `mono` option for URLs/codes/paths; error text replaces supporting text. |
| `OcCard`, `OcDivider`, `OcSectionHeader`, `OcListRow`, `OcSwitchRow` | Hairline surfaces and settings-style rows. |
| `OcChip`, `OcSegmentedControl`, `OcAgentChips` | Filters, selectors (agent dot color), theme / auth method switchers (`Role.Tab`). A chip that is one choice of a group sets `choiceRole` (`Role.RadioButton` for a value, `Role.Tab` for a filter) so screen readers announce the selected one. |
| `OcBadge` | Small state pill (Failed, Interrupted, Active). |
| `OcProjectAvatar` | The project's icon from the server (`ProjectIcon`: PNG, JPEG, WebP, ICO or SVG), else its initial on a tile, in OpenCode's avatar color when one was chosen. 20dp and `xs` corners everywhere; an undrawable icon falls back to the initial, and a see-through logo as dark or light as the page gets a contrasting tile. Decorative: the name is always next to it. |
| `OcSiteIcon` | The icon of the site a link belongs to: bundled (`files/site_icons`), else from `LocalLinkInfo`, else a globe that it replaces with a fade in the same room. A see-through mark as dark or light as the page gets a contrasting tile. Decorative: the site is named next to it. |
| `OcProjectChip` | Selectable project (`Role.Tab`): avatar, name, optional status dot; the project cards of the session list. |
| `OcPulsingDot`, `OcStatusDot`, `OcSpinner`, `OcSkeleton` | Running / connection indicators and loading placeholders. |
| `OcEmptyState`, `OcErrorState` | Centered icon + title + message + action (retry). |
| `OcConfirmDialog`, `OcTextInputDialog`, `OcInfoDialog` | Destructive confirmations, rename flows and acknowledged messages. |
| `OcBottomSheet` | Modal sheet with token colors, starts below the status bar. |
| `OcSheetHeader` | Sheet title (`titleMedium`, 16sp, medium) with heading semantics. The parent supplies the gutter so it can also sit beside a counter or a refresh button. |
| `OcActionSheet`, `OcActionRow` | Short, scrollable lists of actions. Rows wrap up to two lines, with a 56dp minimum height. Use `destructive` for a destructive action. |
| `OcDropdownMenu`, `OcMenuItem`, `OcMenuSection` | Anchored popup, 48dp minimum items and labelled groups. The popup exposes test tags and the items apply theme colors for normal, disabled and destructive actions. |
| `OcModelPicker` | Searchable model list grouped by provider with a "Recently used" section; with a `providerMark` slot rows show the mark and the short name. |
| `OcModelName`, `OcProviderInitial` | Short model name with its variant in the muted color (the variant ellipsizes first); initial of a provider without a logo. Short names come from `shortModelName` (`core/ui/text/ModelText.kt`). |
| `OcTopBar` | 56dp bar with optional back button, title accessory (status dot), subtitle or custom subtitle content, and actions; owns the status bar inset. |
| `DiffLineRow`, `UnifiedDiff` (`core/ui/diff`) | One line of a unified diff with its numbers, marker and tint, and the patch parser; shared by the Changes sheet, tool rows and the file viewer. Very long lines are cut before they are measured. |
| `OcLogo` | Canvas-drawn OpenCode-style mark. |
| `OcMarkdown` + `MarkdownCache` | mikepenz renderer with highlighted code fences (language header + copy button); parse cache keyed by item so only the streaming part re-parses. With an OpenCode theme the markdown takes its `markdown` tokens (`OcColors.markdown`) like the TUI: text, headings bold (h1 underlined), bold and italic text, inline code, link text underlined, quotes italic with their text and bar colored, bullets and numbers of lists, code block text, rules and table lines; styles nested in a quote keep their colors. Code is highlighted with the theme's `syntax` tokens. Without a theme it renders uncolored, with Atom One code. |
| `OcSelectionContainer` (`core/ui/selection`) | Selectable text with the menu chosen in Settings; use it instead of `SelectionContainer`. "Ask" shows only under a `LocalAskAboutSelection`. |
| `Modifier.exposeTestTags()` | Applies `testTagsAsResourceId` inside popups, dialogs and sheets (separate composition roots). |

### Menus and sheets

- Use `OcDropdownMenu` for an anchored popup. Pass the stable tag on each `OcMenuItem`
  through `modifier`. Keep selection, dismissal, callbacks and localized labels in the feature.
- Use `OcActionSheet` for a short list such as message actions. `OcActionRow` owns its
  horizontal gutter. Give any preview or warning between rows its own `OcSpacing.gutter`.
- Use `OcBottomSheet` and `OcSheetHeader` for forms, grids and lazy lists that manage their
  own scrolling. Apply the gutter once. In an already padded column, use
  `OcSectionHeader(..., inset = false)` for a subsection.
- Omit hints that repeat an action. Keep relevant state, warnings and disabled reasons visible.
  Use `textMuted` for small instructions on `bgBase`.

### Text helpers

Text helpers live in `core/ui/text`: `UiText` (localizable text for State), `Throwable.toUiText()`
(one message per `OpenCodeError` type), `formatDuration`, `formatCost`, `formatTokens`, `relativeTime`.

## Screen patterns

- **Connect**: hero, "Found on this network" card (LAN scan of port 4096, spinner then a
  refresh button), inverse "Scan QR code" + outlined "Paste link", pairing hint card with
  `opencode pair`, manual form (URL, Pairing code | Password, Test connection, Connect),
  saved servers. Camera permission has a rationale screen and a settings fallback.
- **Sessions**: top bar with server name and connection dot, project filter chip, search field,
  Today / Yesterday / This week / Older groups, avatar + title + directory + relative time,
  pulsing dot while running, Failed / Interrupted badges, swipe-to-delete, long-press actions sheet,
  inverse "New session" FAB, skeleton / empty / error states.
- **Chat**: user prompts as accent-tinted bubbles on the right; assistant markdown full width;
  "Thought for Xs" disclosure; "Used N Read, Shell" tool group expanding to per-tool rows (icon,
  mono name, primary argument, time, status) with truncated output, where the time counts up while the
  tool runs (`ToolDuration.kt`); notices between hairlines; turn footer
  "Build · Model · 3s · $0.002" with copy; "Working…" row while running; permission card pinned above
  the composer; composer with agent, model, send / stop and Steer / Queue choice while the agent runs.
- **Sources of a reply** (`ReplySourcesUi.kt`): under a finished reply, one line of small tiles (site
  icon and site, two lines of title) that scrolls sideways up to the edges of the screen. While the
  reply is written its room is kept free from the first link on (`sourcesRoom`), so the text does not
  move when the tiles come; icons in the text keep their room the same way. "Hide all" is replaced by
  an offer that leaves by itself.
- **Message box** (`ComposerMotion.kt`, `ComposerRail.kt`): one object that floats over the
  transcript, which scrolls under it and fades into the page. Its place between *writing* (keyboard
  open: margins of 2% of the width, 20dp corners, text on its own row) and *reading* (keyboard closed:
  6%, detached just above the navigation bar) follows the keyboard inset itself, read only while
  laying out and drawing. While reading, an empty box is one line (52dp: attach, the text centered and
  naming the model, microphone or Stop; the outline has the agent's color) or two rows, as
  *Message box while reading* says; text, attachments or a recording always bring the rows back.
  Corners stay concentric: the send button goes from a rounded square to a circle with the box. What
  runs and the arrows float right above it on the same margins, only while they have something to
  say; the queue is a tray that comes out from under the box. With reduced motion it changes in one step.
- **Settings**: List or Preview (segmented control at the top, remembered), "Customize in the
  demo" (Android) and a search field for every category and option. Both styles share the
  categories of `SettingsArea` (Servers, Appearance, Chat, Live activity, Message box, Voice
  input, Sessions, Sharing on Android, Notifications where supported, Terminal, Updates, About and
  reset); `SettingsCategories.kt` lists each option in exactly one of them. List: one row per
  category with its icon and current values in one line, opening a page of grouped options where
  dependent ones are indented under their parent and hidden until it allows them; a search result
  opens its page scrolled to the option (or the parent that brings it back), briefly highlighted.
  From 600dp the categories stay on the left with the open one on the right. Preview: cards of the
  categories that have a preview, with a live miniature (`OcThumbnail`), then servers, usage,
  reset and versions.
- **Developer mode**: a switch at the bottom of Settings, off by default. Off, Settings lists only
  `ESSENTIAL_OPTIONS` (`DeveloperMode.kt`) and hides the style choice and the demo; a new option is
  advanced until it is added there. Every category with advanced options starts with the same
  switch as a typed prompt (`DeveloperModeStrip`): a tap opens them all inside it, one row per group
  that opens in turn, and another tap hides them. In the Preview style they stay with their part,
  marked with a line on their side. Hidden options keep their values and their
  effect, and the switch says how many were changed. Search finds them with a "Developer mode" badge
  and asks to turn it on before opening them. A category with changed options has "Reset this section".
- **Setting group**: a live preview drawn by the real components of each screen from sample data
  (`ChatPreview`, `SessionsPreview`, `TerminalPreview`, ... handed to Settings by `:shared`), every
  part wrapped in `OcCustomizable` (dashed outline, pencil on its corner outside the content, solid
  when selected; marks can be hidden and stay hidden), and the options of each part below. On
  phones in portrait the preview takes about 40% of the height and shrinks to a strip while the
  options scroll; tapping a part scrolls to its options, scrolling the options selects the part
  being read and scrolls the preview to it. Wide or landscape windows put them side by side.
  On narrow windows a divider between preview and options can be dragged or set to Hide, Small,
  Half or Large, and stays where it was left. `SettingsCoverageTest` fails when an `AppSettings`
  property has no option.
- **Ask AI** (`feature/settings/.../assistant`): the request as a prompt bubble, then the proposal: a
  live preview of the focused change with Before / After, drawn in the theme and text sizes it
  would have, and one row per change (section, name, current → new value, reason, checkbox).
  Discard and Apply stay at the bottom, the proposal is adjusted in the chat; after applying, Undo.
  The message box that asks is the chat's own (`AskComposer` draws `BottomArea`: attachments,
  commands, voice, agent and model), handed over by `:shared`; only the requests to take after,
  fading in its placeholder, are different.
  Changes left out are folded under the list with their reason. The review (`ProposalReview.kt`)
  only knows `SettingsProposal`, so a proposal from elsewhere looks and works the same. It opens
  from Settings and from the "Personalize with your AI" button above the session list. A
  request starts a real chat on the active server: the agent answers with a fenced `opencode-mobile-settings` block,
  which `LocalFenceContent` draws as a card whose button opens the same review.
- **Live demo edit mode**: the offline demo on the user's real settings. Real composables mark
  their parts with `Modifier.editable(part, LocalEditMode.current)` (no-op outside it); a bottom
  bar switches Edit and Use and has Done; a tapped part's options dock above the bar, pushing
  the screen up so the part scrolls into view above them.
- **Adaptive**: at >= 840dp width Sessions and Chat are shown side by side; single-pane content
  is limited to 760dp and centered.

## Accessibility and testing

- Every interactive control has a stable `testTag` (`connect_scan_button`, `sessions_new_button`,
  `session_row_<id>`, `chat_composer_field`, `chat_send_button`, `chat_stop_button`,
  `chat_agent_selector`, `chat_model_selector`, `permission_allow_once_button`, `settings_theme_dark`, ...);
  the activity root and every popup expose them as resource IDs.
- Headings use `semantics { heading() }`; running rows expose a state description; session rows
  offer rename/delete as custom accessibility actions; probe results and permission cards are
  polite live regions.
- Strings are in `res/values` (English) and `res/values-it` (Italian) per module.

Screenshots of the app (taken with sample data) are in `docs/screenshots/`.
