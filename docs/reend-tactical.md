# ReEnd Tactical design system

OpenCode Mobile 2.x uses **ReEnd** as its single design system. ReEnd is not a skin on top of the
old OpenCode tokens: it is the source of the palette, type scale, shapes, surfaces, motion,
backgrounds, HUD, data visualisation and component behaviour.

The original design system (Android-only, `com.selios.reend`) is kept at
`third_party/ReEnd-Native` for provenance and was ported to Kotlin Multiplatform in:

| Module | Responsibility |
|---|---|
| `android/core/reend-platform` | `expect`/`actual` clipboard, haptics, back handling and blur capability |
| `android/core/reend-foundation` | tokens, colours, typography, shapes, motion, backgrounds, particles, effects, content helpers |
| `android/core/reend-components` | 194 public `ReEnd*` symbols (core, data, feedback, inputs, navigation, overlays, signature) |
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
- **Motion**: 25 keyframes in `ReEndMotionSpecs` (fade, slide, glitch, scan, diamond spin,
  particle drift, frequency bars, count-up). Every finite animation respects `reduceMotion`.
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

The contract is `android/feature/command/.../designlab/ReEndCatalog.kt`: **194 public ReEnd
symbols**, generated from the upstream source. `ReEndCatalogTest` fails if the catalogue gains a
component without an entry. The ReEnd Lab screen (`DesignLabScreen`) renders live signature
components and the full grouped catalogue.

Groups: foundation/theme, core, content, controls, data/charts, feedback, gesture, inputs,
navigation, overlays, signature, utility, patterns and platform.

## Screens

| Screen | Route | APIs | ReEnd surface |
|---|---|---|---|
| Command Deck | `CommandDeckDestination` | sessions, active, usage, events | HUD header, topographic backdrop, stat cards, area chart, mission cards, data stream |
| Harness Registry | `HarnessDestination` | agents, models, commands, MCP, plugins, limits, automations, jobs, artifacts | tab rail, holo cards, tactical panels, system telemetry |
| ReEnd Lab | `DesignLabDestination` | local | signature previews and 194-symbol catalogue |
| Ops / Sessions | `SessionsDestination` | sessions | tactical top bar, mission rows, topographic backdrop |
| Chat | `ChatDestination` | transcript, permissions, forms | tactical top bar, clip-corner forms, ReEnd typography |
| Usage | `UsageDestination` | usage stats | existing usage screen, ReEnd palette/type |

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
