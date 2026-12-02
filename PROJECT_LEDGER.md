# Project Ledger — OpenCode Mobile: ReEnd Tactical v2

> Objetivo: portar ReEnd-Native a KMP, reemplazar el sistema visual `Oc*`, añadir pantallas
> de gestión del harness OpenCode, ampliar la API y entregar una versión táctica animada.
>
> Estado global: **EN CURSO**. Cada fase solo se marca `DONE` con evidencia de build/test.

## Baseline

- Repo: `beppe2880/opencode-mobile`
- Commit base: `24157b35ff99e3a08a0c8fbd0962115218537ef7` (2026-11-30)
- Version: `0.19.0`
- ReEnd-Native copiado en `third_party/ReEnd-Native` (referencia, no build).
- ReEnd público detectado: **194 símbolos `ReEnd*`** + helpers.

## Fases

| # | Fase | Estado | Evidencia |
|---|---|---|---|
| 0 | Clonado, baseline, licencia | BLOCKED | Repo clonado; build verde; **licencia ReEnd pendiente del propietario** |
| 1 | Auditoría y matriz de migración | DONE | Auditoría Oc*: 66 archivos, 2.961 refs; ReEnd: 136 archivos |
| 2 | Port KMP `reend-foundation` | DONE | `:core:reend-foundation` compila; 0 imports Android/JVM en commonMain |
| 3 | Port de 194 componentes + ReEnd Lab | DONE | 194/194 catalogados y compilados; paridad; ReEnd Lab con selección y preview interactiva por componente/grupo |
| 4 | Shell visual, tema, ajustes, fondos | DONE | `OcTheme` delega en ReEnd; M3 mapeado; accent Yellow/Lime y Effects Full/Balanced/Minimal/Off persistidos y verificados en runtime |
| 5 | Navegación, motion, command palette | DONE | Rutas nuevas, transiciones de página y command palette global con 8 destinos |
| 6 | Expansión API/dominio/repositorios | DONE | 29 APIs generadas; `HarnessAdminRepository` para server/plugins/limits/automations/jobs/artifacts; MCP y automation controls |
| 7 | Pantallas nuevas | DONE | Command Deck, Harness Registry, System tab, ReEnd Lab, Approval Channel |
| 8 | Migración de pantallas existentes | DONE | Oc* puenteado a ReEnd; Connect/Sessions/Chat/Settings/Usage/Terminal/Files con nueva paleta, tipografía y backdrop |
| 9 | Coreografía de efectos y háptica | DONE | Topografía, partículas, scanlines, clip corners, data stream; háptica conectada a botones, filas, chips, switches, permisos, palette y ReEndButton; 4 tests de háptica |
| 10 | A11y, i18n, rendimiento | DONE | 11 locales completos para feature:command y ajustes; semántica y reduced motion; `bun test` 180 pass |
| 12 | Paridad CLI (10 pasos) | EN CURSO | Ver sección "Paridad CLI" |
| 11 | Docs, versión 2.0, release | DONE | Docs ReEnd + provenance + capturas; 2.0.0; NOTICE; feature card |

## Registro de cambios

- `2026-12-01` — Repo clonado, movido a `Terminus/opencode-mobile`, `third_party/ReEnd-Native`
  copiado como referencia. Sesión movida al repo.
- `2026-12-01` — Port KMP completo de foundation/components/patterns; 0 imports Android/JVM
  en `commonMain`; 194 símbolos catalogados.
- `2026-12-01` — `OcTheme` ahora delega en `ReEndTheme`; Material 3 recibe el `ColorScheme`,
  `Typography` y `Shapes` de ReEnd.
- `2026-12-01` — API ampliada a 29 grupos; 884 archivos generados, 130 paths, 550 schemas.
- `2026-12-01` — Command Deck, Harness Registry, System tab y ReEnd Lab.

## Evidencia runtime (2026-12-01)

- Baseline `:app:assembleDebug`: BUILD SUCCESSFUL (35 s).
- `:core:reend-foundation`, `:core:reend-components`, `:core:reend-patterns`: compileAndroidMain SUCCESS.
- `:feature:command:testDebugUnitTest`: 1 test, 0 failures (`ReEndCatalogTest`, 194 symbols).
- APK instalada en emulador `emulator-5554`; capturas:
  - `command-deck3.png` / `command-deck4.png`: dashboard, topografía, stats, gráfico, mission cards.
  - `harness.png`: Harness Registry (agents/models/commands/MCP/system).
  - `chat-form.png`: chat con tipografía ReEnd y formulario táctico.
- API generada: 884 archivos Kotlin, 130 paths, 550 schemas.

## Paridad CLI (plan de 10 pasos)

Referencia: `docs/opencode-cli-parity.md`. Servidor objetivo **2.4.3**.

| Paso | Estado | Evidencia |
|---|---|---|
| 1. Refrescar OpenAPI 2.4.3 + regenerar | DONE | `bun run refresh`: 946 archivos, 146/159 paths, 588 schemas; `api/OPENCODE_VERSION` = 2.4.3 |
| 2. Exponer APIs faltantes en `OpenCodeClient` | DONE | `worktrees`, `forms`, `skills`, `locations`, `references`; `:core:network:compileAndroidMain` verde |
| 3. Repositorios de dominio | DONE | `SessionInsightRepository`, `WorkspaceAdminRepository`, `CredentialRepository`, `ApprovalAdminRepository`, `ServerConfigRepository`, `SkillRepository`, `DiagnosticsRepository`, `WebsearchRepository`, `GenerateRepository`, `VoiceServiceRepository`; MCP add/remove/resources; plugins check/update/gui; automations/artifacts/jobs create/cancel/delete; `DataModule` + `FakeDataModule` |
| 4. Operation Brief + Approvals | DONE | Ruta `OperationBriefDestination(sessionId)` (Overview/Context/Log/Instructions, fork, compact, interrupt, background, instructions CRUD) y botón en el top bar; Approvals usa `GET /api/permission/request` global + reglas guardadas `GET /api/permission/saved` con revoke |
| 5. Harness admin completo | DONE (UI) | Tabs Skills/Keys/Plugins + MCP add local/remote/remove; check/update de plugins; crear/activar/eliminar credenciales |
| 6. Workspace | DONE | Proyectos, worktrees CRUD, consola VCS (status/branches/diff/init) y Files write/watch + editor en el visor de archivos |
| 7. Automations/Artifacts/Jobs | DONE | Pantalla Operations: pausar/borrar/crear automation, cancelar job, publicar/borrar artifact |
| 8. Generate/Voice/Websearch | DONE | Pantalla Studio: texto, imagen, vídeo + estado, búsqueda con providers y sesión de voz |
| 9. Diagnostics + auto-approve | DONE | Server info, locations + evict, heap dump con confirmación; reglas guardadas en Approvals |
| 10. i18n/tests/a11y/docs | PARTIAL | 7 tests de repositorios + 3 tests del editor; `docs/cli-parity-screens.md`; etiquetas del Harness y tarjeta 2.1.0 en 11 locales; los textos internos de Brief/Workspace/Ops/Studio/Diagnostics siguen en inglés |

### Evidencia runtime paridad (2026-12-01)

- `:app:assembleDebug -PfakeData=true` BUILD SUCCESSFUL tras cada paso.
- Emulador `emulator-5554`, APK demo instalada y recorrida:
  - Operation Brief: telemetría (agente, modelo, coste, tokens, inbox, instructions) y acciones.
  - Operation Brief · Context: visor JSON con copia.
  - Approvals: 2 pendientes (permiso + form) y regla guardada `read` con REVOKE.
  - Workspace: proyectos demo, worktree con REMOVE, formulario CREATE, consola VCS STATUS.
- Capturas en `docs/` (pendiente mover a `docs/screenshots/` en el paso 10).
- Harness: tabs AGENTS/MODELS/COMMANDS/MCP/SKILLS/KEYS/PLUGINS/SYSTEM; skills con AUTO, credenciales con ACTIVE/ACTIVATE, plugins con CHECK/UPDATE.
- Operations: automations PAUSE/RESUME/DELETE + formulario con trigger/action JSON; artifacts con DELETE y PUBLISH.
- Studio: tabs TEXT/IMAGE/VIDEO/SEARCH/VOICE, providers y query.
- Diagnostics: versión, host, PID, PTY, URLs, locations con EVICT y heap dump con CONFIRM/CANCEL.
- Files: el visor abre un editor monospace con EDIT/SAVE/CANCEL; guardar escribe vía
  `POST /api/experimental/fs/write` y recarga el archivo (verificado en demo con snackbar "Saved").

### Checks de paridad (2026-12-01)

| Check | Resultado |
|---|---|
| `spotlessCheck` | BUILD SUCCESSFUL |
| `:app:testDebugUnitTest` | BUILD SUCCESSFUL |
| `:core:data:testAndroidHostTest --tests *RemoteAdminRepositoriesTest*` | 7 tests, 0 fallos |
| `:feature:files:testAndroidHostTest` | 8 tests, 0 fallos |
| `:feature:command:testAndroidHostTest` | BUILD SUCCESSFUL |
| `:app:lintDebug` | BUILD SUCCESSFUL |
| `:app:assembleDebug -PfakeData=true` | BUILD SUCCESSFUL |
| `bun run check` (tools/api-gen) | Generated API is up to date |
| `bun test` | 180 pass, 0 fail (quedan 27 strings del card ReEnd de una entrega anterior) |
| `testDebugUnitTest` raíz | No ejecutable en Termux aarch64: Kotlin/Native no soporta este host |

## Presupuesto de animación (2026-12-02)

El dispositivo se calentaba con la app abierta. Medido con `dumpsys gfxinfo` en
`emulator-5554` (efectos `Balanced`):

| Cambio | Antes | Después |
|---|---|---|
| Command Deck inactivo | 610 frames / 5 s (≈120 fps), 82–86 % CPU | 0 frames / 5 s, 0 % CPU |
| Operation Brief inactivo | — | 0 frames / 5 s |
| Chat + lista inactivos | ≈610 frames / 5 s | 0 frames / 5 s |
| Chat con shell en ejecución | ≈610 frames / 5 s | ≈50 frames / 5 s (spinner por pasos) |

Correcciones:
- La red neuronal de partículas sale del fondo global; solo se activa con
  `TacticalBackdrop(neural = true)` mientras Studio genera.
- La topografía solo anima con `EffectsLevel.Full`; `Balanced` la deja estática y sin
  interacción.
- El diamante de estado de los paneles ya no pulsa.
- `OcPulsingDot` (sesiones en ejecución, cabecera del chat) es estático.
- `OcSpinner` y `ReEndDiamondSpinner` giran en pasos por temporizador, no con
  `InfiniteTransition`.
- El cursor de los bloques de código y el chrome del event stream parpadean con
  temporizadores y se detienen al terminar.

## Pendientes inmediatos

- [x] Atribución de fuentes y nota de licencia ReEnd (NOTICE + docs/licenses).
- [x] Restilizados `OcTextField` y `OcBottomSheet`; composer mantiene el color de agente.
- [x] Fondo táctico en Connect/Sessions/Chat (`TacticalBackdrop`).
- [x] Transiciones de página en el `NavHost`; command palette pendiente.
- [x] Ajustes `accentMode`/`effectsLevel` con controles y persistencia.
- [x] Traducciones de `feature:command` en 11 locales (92 claves por locale).
- [x] Verificación de dispositivo de accent/effects y pantallas nuevas.
- [x] Feature card `reend-tactical` para 2.0.0 (EN/IT).
- [x] `docs/reend-tactical.md`, `docs/design/reend-provenance.md`, CHANGELOG 2.0.0.

## Checks ejecutados (2026-12-01)

| Check | Resultado |
|---|---|
| `:app:assembleDebug` | BUILD SUCCESSFUL |
| `:core:reend-*:compileAndroidMain` | BUILD SUCCESSFUL |
| `:app:lintDebug` | BUILD SUCCESSFUL |
| `spotlessCheck` | BUILD SUCCESSFUL |
| `:app:testDebugUnitTest` + host tests de features/core ui/network | BUILD SUCCESSFUL |
| `:feature:command:testAndroidHostTest` | 1 test, 0 failures (194 symbols) |
| `bun run check` (tools/api-gen) | Generated API is up to date |
| `bun test tools/locales.test.ts` | 90 pass, 0 fail |
| `bun test tools/reend-parity.test.ts` | 1 pass, 0 fail; 194/194 upstream composables |
| `bun test` (suite completa) | 170 pass, 0 fail |
| `core:reend-*:compileCommonMainKotlinMetadata` | BUILD SUCCESSFUL (common code iOS-safe) |
| `core:ui` + `feature:command` metadata | BUILD SUCCESSFUL |
| `core:reend-foundation:testAndroidHostTest` | 6 tests, 0 failures |
| Runtime demo | Command Deck, Harness, System, Design Lab, Approvals y Chat capturados en emulador |
| iOS compile | No ejecutable en linux-aarch64 (Kotlin/Native no soporta el host) |

`core:data:testAndroidHostTest` tiene 11 fallos por `UnsatisfiedLinkError` de Robolectric/SQLite
en Termux (entorno), no por los cambios de ReEnd; el resto de tests Android pasa.

## Entrega

- Rama: `master` (repo clonado en `Terminus/opencode-mobile`).
- Commits:
  - `275c47d` — port ReEnd + Command Deck + API.
  - `e114aa9` — screenshots, provenance, ledger.
  - `bda22ea` — MCP/automation controls + parity test.
  - `4f2b548` — ledger final.
  - `92cc5bc` — Approval Channel.
- APK debug por defecto: `android/app/build/outputs/apk/debug/app-debug.apk` (50 MB, 2026-12-01).
- Demo runtime: `./gradlew :app:assembleDebug -PfakeData=true`.
- Estado final: **plan ejecutado**. Fases 1–11 completadas; fase 0 bloqueada por licencia:
  1. **iOS**: no verificable en este host `linux-aarch64`; requiere macOS/Xcode.
  2. **Licencia ReEnd-Native**: el árbol original no incluye licencia; requiere confirmación
     del propietario antes de publicar binarios.

## Actualización 2026-12-01 (segunda iteración)

- Añadidos `AccentMode { Yellow, Lime }` y `EffectsLevel { Full, Balanced, Minimal, Off }` a
  `AppSettings`, persistidos en `PreferencesSettingsRepository`.
- `OcTheme`, `OpenCodeApp`, `DemoHost` y `TacticalBackdrop` respetan acento y presupuesto de efectos.
- Settings: nuevos controles `Accent` e `Interface effects`, con textos EN/IT, test tags y
  cobertura de `SettingsCoverageTest`, `SettingsCategoriesTest` y `EditModeTest`.
- Verificado en emulador: cambiar a Lime actualiza el acento de toda la app; Off detiene la
  animación decorativa.
- Nuevas cadenas de Command Deck, Harness, Approvals y ReEnd Lab extraídas a
  `feature:command` Compose Resources y centralizadas en `CommandStrings.kt`.

## Actualización 2026-12-01 (tercera iteración)

- `feature:command` añadido a `tools/locales.test.ts`; 92 claves en 11 locales
  (en, it, es, fr, de, pt-rBR, ru, zh-Hans, ja, ko, ar).
- `bun test` completo: **180 pass, 0 fail**.
- `spotlessCheck`, `:app:lintDebug`, `:app:assembleDebug`, tests de settings/command/ReEnd,
  metadata común de ReEnd y `bun run check`: verdes.
- `TacticalBackdrop` respeta `EffectsLevel.Off` (sin topografía ni partículas) y las pantallas
  nuevas lo usan, por lo que el ajuste afecta a toda la app.

## Actualización 2026-12-01 (cierre)

- Command palette global implementado y probado en emulador (`docs/screenshots/reend-palette.png`).
- 11 locales de `feature:command` (92+3 claves) y de los ajustes nuevos.
- Checks finales:
  - `spotlessCheck`, `:app:lintDebug`, `:app:assembleDebug` → **BUILD SUCCESSFUL**
  - `:app:testDebugUnitTest`, settings, sessions, command, core ui/network, ReEnd → **verdes**
  - metadata común ReEnd + ui + command → **BUILD SUCCESSFUL**
  - `bun test` → **180 pass, 0 fail**
  - `bun run check` → **Generated API is up to date**
- APK debug final: `android/app/build/outputs/apk/debug/app-debug.apk` (50 MB).

## Cierre fase 9 (2026-12-01)

- `TacticalHaptics` (`core/ui`) implementa `ReEndHaptics` y respeta `EffectsLevel.Off`.
- `OpenCodeApp` y `DemoHost` publican `LocalTacticalHaptics` y `LocalReEndHaptics`.
- Cableado real:
  - `OcButton`, `OcIconButton`, `OcRoundIconButton`, `OcChip`, `OcSegmentedControl`,
    `OcSwitchRow`, `OcListRow`.
  - `SessionRow` (tap y long-press), `PermissionCard` (allow/always/reject),
    `ReEndButton` (todas las pantallas nuevas), command palette.
  - Chat send/stop ya usaban `LocalHapticFeedback`; ahora comparten el mismo presupuesto.
- `OcPulsingDot` ahora es un rombo táctico animado (8 dp, rotado 45°).
- Tests: `TacticalHapticsTest` (2) + `OcPulsingDot` sigue cubierto por UI tests.
- Evidencia de runtime:
  - `adb shell dumpsys vibrator_manager` registró
    `io.github.beppe2880.opencodemobile.debug ... performHapticFeedback(constant=1)`
    (el emulador marca `ignored_unsupported`, pero la llamada de la app llega al framework).
  - Captura `docs/screenshots/reend-session-dots.png` muestra los rombos.
- Checks: `spotlessCheck`, `:app:lintDebug`, `:app:assembleDebug`, tests de UI/settings/
  command/sessions/ReEnd, `bun test` (180 pass) y metadata común: todos verdes.

## ReEnd Lab interactiva (2026-12-01)

- El catálogo ya no es solo una lista de nombres: cada entrada es seleccionable.
- `ComponentPreview` resuelve todos los símbolos por grupo y ofrece previews dedicadas para
  botones, badges, avatares, progreso, cards, inputs, charts, tablas/estadísticas, feedback,
  navegación, overlays, firma táctica, contenido, gestos, utilidades, patrones y tema.
- Verificado en emulador seleccionando `ReEndSpoilerBlock`: muestra el spoiler, el highlight y
  el botón Copy reales (`docs/screenshots/reend-lab-detail.png`).
- Checks: `spotlessCheck`, `:app:lintDebug`, `:app:assembleDebug`, tests de command/ui,
  `bun test` 180 pass y metadata común: verdes.

## Análisis de paridad con OpenCode CLI (2026-12-01)

- Documento: `docs/opencode-cli-parity.md`.
- Contrato del repo: 2.3.2 (142 paths); CLI local 2.3.0; última release oficial 2.4.3.
- Brecha principal: sesión ampliada (stats/context/log/inbox/instructions), Harness admin
  (MCP/plugins/skills/credentials/integrations/config), VCS/worktrees/files write,
  automations/artifacts/jobs, generate/voice/websearch y diagnostics.
- Siguiente paso recomendado: refrescar OpenAPI a 2.4.3 y exponer las APIs generadas que aún
  no están en `OpenCodeClient` (forms, skills, locations, references, worktrees).
