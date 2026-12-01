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
| 0 | Clonado, baseline, licencia | PARTIAL | Repo clonado; `:app:assembleDebug` verde; licencia ReEnd pendiente |
| 1 | Auditoría y matriz de migración | DONE | Auditoría Oc*: 66 archivos, 2.961 refs; ReEnd: 136 archivos |
| 2 | Port KMP `reend-foundation` | DONE | `:core:reend-foundation` compila; 0 imports Android/JVM en commonMain |
| 3 | Port de 194 componentes + ReEnd Lab | PARTIAL | 194/194 catalogados; components+patterns compilan; ReEnd Lab implementado |
| 4 | Shell visual, tema, ajustes, fondos | PARTIAL | `OcTheme` delega en ReEnd; M3 mapeado; tipografía y fondos tácticos |
| 5 | Navegación, motion, command palette | PARTIAL | Rutas CommandDeck/Harness/DesignLab; transiciones pendientes |
| 6 | Expansión API/dominio/repositorios | PARTIAL | 29 APIs generadas; `HarnessAdminRepository`; Plugin/Usage/Experimental |
| 7 | Pantallas nuevas | PARTIAL | Command Deck, Harness Registry, System tab, ReEnd Lab |
| 8 | Migración de pantallas existentes | PARTIAL | Botones, cards, top bar, badges; Connect/Sessions/Chat con nueva paleta |
| 9 | Coreografía de efectos y háptica | PARTIAL | Topografía, partículas, scanlines, clip corners, data stream |
| 10 | A11y, i18n, rendimiento | TODO | Pendiente auditoría final |
| 11 | Docs, versión 2.0, release | PARTIAL | Ledger; docs de diseño pendientes |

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

## Pendientes inmediatos

- [ ] Licencia/atribución de ReEnd y fuentes (Orbitron, JetBrains Mono, Noto Sans SC).
- [ ] Restilizar `OcTextField`, `OcBottomSheet` y composer.
- [ ] Fondo táctico en Connect/Sessions/Chat.
- [ ] Transiciones de página y command palette.
- [ ] A11y, i18n (11 locales), pruebas completas.
- [ ] Feature cards de Tips para 2.0.0.
- [ ] Documentar design system y release.
