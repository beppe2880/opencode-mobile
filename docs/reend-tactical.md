# ReEnd Tactical design system

OpenCode Mobile 2.x uses **ReEnd** as its single design system. Iteration 2 ("field-bloom",
endfield-ui v2) retunes the system and rebuilds every screen on it. ReEnd is not a skin on
top of the old OpenCode tokens: it is the source of the palette, type scale, shapes, surfaces,
motion, backgrounds, HUD, data visualisation and component behaviour.

## Iteration 2 variant card

```text
Variante: field-bloom (yellow / neutral / standard / contours / compact / full)
Main visual: OPENCODE solid + hollow wordmark (Connect); real session/agent boards (Deck)
Page types: Connect exhibition, Deck console, everything else reading
```

- Single accent **#FFFA00** (lime `#B8FF3D` alternative in Settings), fill only, ink text on
  top; in the light theme it is **never** a line or text colour — the "current position" line
  is the `trace` token (ink in light, accent in dark).
- Paper `#F4F4F2` / panel `#FFFFFF` / ink `#161616`; dark `#191919` / `#222222` / `#EDEDED`.
  Dark is a complete theme, not an inversion; both follow the system with an in-app override.
- Red is reserved for delete/revoke. Alerts, waiting states and errors are signal-filled
  yellow flags (`ReEndNotice`). No rounded corners, no soft shadows, no decorative gradients.
- Radius 0; cut corners mean "pressable" (tags 7, buttons 8, sheets 26, frames 52).
- **Saira** variable (wdth axis) for labels/fields/wordmark: 125% upper-case eyebrows,
  112% tabular figures; Inter for reading; JetBrains Mono only for code. Orbitron stays
  bundled but unused.
- One ground per screen: faint ink contours (9%) — content prose never sits over them;
  glow, scanlines and particles only signal live state (e.g. Studio generation), never
  decorate.

The original design system (Android-only, `com.selios.reend`) is kept at
`third_party/ReEnd-Native` for provenance and was ported to Kotlin Multiplatform in:

| Module | Responsibility |
|---|---|
| `android/core/reend-platform` | `expect`/`actual` clipboard, haptics, back handling and blur capability |
| `android/core/reend-foundation` | tokens, colours, typography (Saira variable), shapes, motion, backgrounds, particles, effects, content helpers |
| `android/core/reend-components` | 210 public `ReEnd*` symbols (core, data, feedback, inputs, navigation, overlays, signature, field) |
| `android/core/reend-patterns` | navigation, sidebars, FAB dock, page layouts, marketing patterns |

`android/core/ui` is the app layer: it bridges ReEnd into the historical `Oc*` surface, provides
`TacticalBackdrop`, and hosts app-specific components.

## Theme entry points

- `ReEndTheme(darkTheme, accentMode, reduceMotion, highContrast)` provides `ReEndTheme.colors`,
  `ReEndTheme.typography`, `ReEndTheme.shapes`, `ReEndTheme.reduceMotion` and
  `ReEndTheme.highContrast`.
- `ReEndColors` is the palette: dark/light, yellow or lime accent, semantic states, chart and
  syntax colours.
- `ReEndMaterial.kt` maps the palette and type scale onto Material 3 so `Scaffold`, `Surface`,
  text fields, sliders and dialogs cannot fall back to default purple.
- `OcTheme` is now a compatibility bridge: it wraps `ReEndTheme`, publishes `OcColors` derived
  from ReEnd, and keeps OpenCode terminal themes only for syntax, markdown, diff and ANSI colours.

## Visual language

- **Topographic contours** (`ReEndTopographicBackground`, `Modifier.reEndTopographic`) with
  optional pointer proximity.
- **Radial glow and diagonal engineering lines** (`reEndRadialGlow`, `reEndDiagonalLines`).
- **Corner brackets** (`ReEndCornerBrackets`, `reEndCornerBrackets`).
- **HUD** (`ReEndHudOverlay`): scanlines, noise, crosshair, coordinates, clock, corner brackets.
- **Particles** (`ReEndParticleField`): low-alpha diamonds with optional links.
- **Tactical surfaces**: `ReEndTacticalPanel`, `ReEndHoloCard`, `ReEndMissionCard`,
  `ReEndCoordinateTag`, `ReEndTacticalBadge`, `ReEndStatusBar`.
- **Motion**: 25 legacy keyframes in `ReEndMotionSpecs` plus the field-bloom set in
  `ReEndFieldMotion`: snap/mech/ease curves, tri-strip sweep 600, wordmark drive 620,
  row press trace+6 dp shift 200 snap, button wipe 100/280 mech, sheet 360/240,
  dialog 280/180, toast 280/2000/160, done pass 600, tab move 280, stagger 38/45/100,
  count-up settle 600. Every finite animation respects `reduceMotion`; loops only for
  unknown-progress loading and the live feed cursor.
- **Shapes**: sharp 0–4 dp radii plus `ReEndClipCornerShape`, `ReEndCutCornerShape` and
  `ReEndDiamondShape`.

## Typography

| Role | Family | Use |
|---|---|---|
| Display / headings | **Orbitron** 600–900 | screen titles, section labels, stat values, mission IDs |
| Body | **Inter** 300–700 | prose, forms, descriptions |
| Data / code | **JetBrains Mono** 400–700 | coordinates, chips, commands, logs, tables |
| CJK | **Noto Sans SC** | Chinese content |

Android loads the families from `androidMain/res/font`; iOS currently falls back to platform
families (documented limitation in `ReEndFonts.ios.kt`).

## Spacing and shape

`ReEndSpace` (4…128 dp), `ReEndRadius` (0/2/4 dp), `ReEndIcon`, `ReEndType`, `ReEndOpacity`,
`ReEndDuration`, `ReEndZ`, `ReEndBreakpoint`, `ReEndLayout`.

## Component inventory

The contract is `android/feature/command/.../designlab/ReEndCatalog.kt`: **210 public ReEnd
symbols**, generated from the upstream source. `ReEndCatalogTest` fails if the catalogue gains a
component without an entry. The ReEnd Lab screen (`DesignLabScreen`) renders live signature
components and the full grouped catalogue.

Groups: foundation/theme, core, content, controls, data/charts, feedback, gesture, inputs,
navigation, overlays, signature, utility, patterns and platform.

## Screens

| Screen | Route | ReEnd surface |
|---|---|---|
| Navigation shell | tabs + rail | 4-cell bar (Sessions/Deck/Approvals/Settings) sliding signal block 280 ms mech; rail ≥ 600 dp; bar owns the navigation-bar inset |
| Connect | `ConnectDestination` | 展示页: two columns ≥ 900 dp — fields/wordmark/marker/intro/entries left, cut frame + topographic + hatch shadow + ink plate right; manual board; saved servers as numbered record rows; ticker |
| Sessions | `SessionsDestination` | 阅读页: single fused `ReEndPageHeader` (server state as fields, no second title) + tri-strip, `//` search, wrapping filters, eyebrow group headers with counts, record rows, real ledger margin (unread/running/pinned/synced) on wide pages, split detail preserved |
| Chat | `ChatDestination` | 详情 sheet + docked composer; `// YOU` / `// PROMPT`, log-record tool rows, live HUD (context/commands/tokens), real telemetry margin ≥ 1100 dp |
| Command Deck | `CommandDeckDestination` | 控制台: dark command bar, `// DECK`, count-up stat boards, boards | segmented dial (real session/agent segments) | boards ≥ 992 dp with leader lines, 3:2 feed/ledger work board, stacked below |
| Approvals | `ApprovalsDestination` | fused header + real All/Permissions/Forms filter strip + per-request boards (ALLOW sole primary) + auto-approve rules board |
| Settings | `SettingsDestination` | 阅读页 de tres columnas: side index (Servers/Usage/Appearance/…) + 640 sheet + real margin ledger; medium = chip index + ledger below; boards for servers/usage/about |
| Usage / Tips / Changelog | settings routes | Usage: 3:2 chart/models work boards, stat boards, ink period segments; Tips: reading page with version boards + record rows (carousel as density); Changelog: date-ledger day boards |
| Harness/Ops/Studio/Diagnostics/Workspace/Brief | command routes | fused headers, underline tabs, 3:2 work boards, two-column form ledgers |
| Harness/Ops/Studio/Diagnostics/Workspace/Brief | command routes | ReEnd tables/lists/description lists; no debug tables; JetBrains Mono only for raw data |
| Terminal / Files | `TerminalDestination` / `FileDestination` | outer frame only; the xterm WebView and syntax highlighting keep their colours |
| ReEnd Lab | `DesignLabDestination` | signature previews and 210-symbol catalogue |

## Effects budget

`TacticalBackdrop` uses only the topographic layer and a scrim. The particle network is not a
background: it is opt-in (`neural = true`) for short-lived moments such as a generation in
progress, where it communicates that the model is working. Screens that merely sit open draw
no frames.

- Contours animate only with `EffectsLevel.Full`; the default `Balanced` keeps them static and
  disables pointer interaction, so an idle screen costs nothing.
- The backdrop never runs an animation clock in `Balanced`, `Minimal` or `Off`.
- Loading feedback (spinners, pulsing dots, status diamonds, stream cursors) advances in
  discrete steps on timers instead of `rememberInfiniteTransition`. An indeterminate spinner
  or a pulsing dot used to repaint the whole window at the display rate while visible.
- `ReEndTheme.reduceMotion` still freezes every remaining loop.

Layers, in order:

1. background contours and scrim;
2. neural particle field (only during live work);
3. radial glow / diagonal lines (where used);
4. scanlines / HUD;
5. content.

## Accessibility

- Decorative HUD layers are excluded from semantics.
- Interactive controls keep stable test tags and 48 dp targets.
- State is never conveyed by colour alone: `ReEndTacticalBadge` and `ReEndStatusBar` expose
  labels and state descriptions.
- `reduceMotion` freezes loops and snaps finite transitions.
- High contrast is available through `ReEndTheme(highContrast = true)`.

## Localization

New screens currently use English strings in code pending the 11-locale pass. Existing screens
continue to use their Compose resources. The localization gate is
`bun test tools/locales.test.ts`.


## Runtime screenshots (demo data)

| Command Deck | Harness Registry |
|---|---|
| ![Command Deck](screenshots/reend-command-deck.png) | ![Harness Registry](screenshots/reend-harness.png) |

| System telemetry | ReEnd Lab |
|---|---|
| ![System](screenshots/reend-system.png) | ![ReEnd Lab](screenshots/reend-lab.png) |

| Approval Channel | Chat with tactical form |
|---|---|
| ![Approvals](screenshots/reend-approvals.png) | ![Chat](screenshots/reend-chat.png) |

| Accent: Lime | Effects: Off |
|---|---|
| ![Lime accent](screenshots/reend-settings-accent.png) | ![Effects off](screenshots/reend-settings-effects.png) |

| Command palette | Session diamonds |
|---|---|
| ![Command palette](screenshots/reend-palette.png) | ![Session diamonds](screenshots/reend-session-dots.png) |

| ReEnd Lab: select a component | Live component preview |
|---|---|
| ![ReEnd Lab catalogue](screenshots/reend-lab.png) | ![ReEnd Lab detail](screenshots/reend-lab-detail.png) |
