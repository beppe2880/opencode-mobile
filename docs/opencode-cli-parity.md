# OpenCode CLI parity — análisis y plan para OpenCode Mobile

> Fecha: 2026-12-01 · Cliente: `Terminus/opencode-mobile` · Servidor de referencia:
> `api/openapi.json` fijado en **2.3.2** · CLI local: **2.3.0** · Última release oficial
> consultada: **2.4.3** (2026-11-29, `anomalyco/opencode`).

## 1. Fuentes y alcance

- `opencode --help` y el help de cada subcomando (CLI 2.3.0 instalado en el entorno).
- `api/openapi.json` del repositorio: **142 paths**, 29 grupos de API.
- Changelog oficial `https://opencode.ai/changelog` y releases de GitHub hasta v2.4.3.
- Código actual del cliente (`android/core/network`, `core/data`, `core/domain`,
  `shared`, `feature/*`).

La paridad se plantea **contra el servidor**, no contra procesos locales. Comandos como
`opencode serve`, `service`, `upgrade`, `uninstall` o `acp` gestionan el proceso o la
instalación local; un cliente remoto no puede (ni debe) ejecutarlos. Se marcan como
**fuera de alcance remoto**.

## 2. Superficie del CLI oficial

| Dominio | Comandos / flags | Qué aporta |
|---|---|---|
| Interfaz | `opencode`, `opencode mini`, `--standalone`, `--server URL` | TUI completa o interfaz mínima; servidor compartido o privado |
| Ejecución | `run`, `--continue`, `--session`, `--fork`, `--worktree`, `--model`, `--agent`, `--format json`, `--file`, `--title`, `--archived`, `--thinking`, `--auto` | Ejecución headless/CI, sesiones nuevas o continuadas, fork, worktree, adjuntos, título, auto-aprobación |
| Sesiones | `session list/delete/export/import` + `--fork`/`--replay` en mini | Ciclo de vida completo, exportación e importación |
| Proveedores/auth | `auth list/login/logout/export/import/switch` | Integraciones, credenciales, cuentas activas, export/import de secretos |
| MCP | `mcp list/add/auth/logout` | Servidores MCP, OAuth, credenciales |
| Plugins | `plugin list/add/check/update/remove` | Instalación, actualización y retirada de plugins |
| Modelos | `models` | Catálogo de modelos |
| Estadísticas | `stats --days/--year/--all/--project/--models/--tools/--cost/--full/--json` | Uso, coste, tokens, fiabilidad de tools |
| Servicio | `service start/restart/status/stop/get/set/unset` | Proceso del servidor local |
| Configuración | `reload`, `debug config`, `debug paths` | Recarga y diagnóstico local |
| Emparejamiento | `pair`, `--remote`, `--url` | QR/links de conexión y túnel |
| Servidor/API | `serve`, `api` | Arranque del servidor y llamadas OpenAPI |
| ACP | `acp`, `--login` | Agent Client Protocol |
| Debug | `debug agents/config/heap-dump/paths` | Diagnóstico del servidor |
| Actualización | `upgrade/update`, `uninstall` | Instalación local |

### Novedades relevantes de 2.3.x–2.4.3

- **Subagentes en background por defecto** (2.3.0): vuelven inmediatamente y reportan al quedar idle.
- **Transcripts más silenciosos** (2.3.0): actividad agrupada en una fila colapsable.
- **Jump to message** en Desktop (2.3.0): buscar prompts dentro de la sesión.
- **Compaction en background** (2.3.1).
- **Shell commands con timeout siguen en background** (2.3.1).
- **Actualización de plugins desde Settings** (2.3.1).
- **Comentarios sobre código seleccionado** en visores de diff/ficheros (2.3.1).
- **Automations en Desktop** (2.4.3): listar, pausar, reanudar y borrar automatizaciones.
- **Temas y contraste WCAG** + fuente OpenMono (2.4.3).
- **Prompt caching GPT-6.2** (2.3.2).

## 3. Superficie de la API (142 paths)

| Grupo | Paths | Capacidades principales |
|---|---:|---|
| `session` | 44 | CRUD, fork, move, prompt, command, shell, compact, revert, context, diff, inbox, log, instructions, forms, permissions, environment, view, stats, export/import, wait, interrupt, background, generate |
| `experimental` | 16 | automations CRUD/pause/resume, artifacts CRUD/view, jobs, blobs, media |
| `integration` | 12 | listar, key/external/OAuth/command, estado/cancelación/completado |
| `persistentPty` | 11 | terminal de sesión y PTY persistente con snapshot/connect |
| `mcp` | 8 | listar/añadir/borrar/conectar/desconectar, resources, client MCP |
| `permission` | 8 | pendientes, guardados, crear/listar/responder |
| `pty` | 7 | CRUD de PTY y token/WebSocket |
| `filesystem` | 6 | read/list/find/write/watch/unwatch |
| `generate` | 6 | texto, imagen, vídeo, decisiones |
| `vcs` | 6 | init, info, base, status, branch, diff |
| `shell` | 5 | listar/ejecutar/leer/eliminar/output |
| `credential` | 5 | CRUD + activar |
| `worktree` | 4 | listar/crear/borrar/refresh |
| `plugin` | 4 | listar, GUI bundle, check, update |
| `config` | 3 | config, shells, PATCH experimental |
| `debug` | 3 | heap dump, locations, evict |
| `server` | 3 | info, pair, redeem |
| `provider` | 2 | listar/detalle |
| `model` | 2 | listar/default |
| `project` | 2 | listar/actualizar |
| `voice` | 2 | modelos, sesión |
| `websearch` | 2 | providers, search |
| `agent` | 2 | listar/detalle |
| `form` | 1 | formularios pendientes |
| `command` | 1 | comandos |
| `skill` | 1 | skills |
| `reference` | 1 | referencias |
| `rpc` | 1 | RPC de plugins |
| `event` | 1 | SSE |
| `migration` | 1 | migración V1 |

## 4. Estado actual del cliente

### 4.1 Cobertura real

| Área | Estado | Evidencia / límite |
|---|---|---|
| Sesiones: listar, crear, borrar, renombrar, fork, archivar, activas | ✅ | `RemoteSessionRepository`, `SessionsScreen` |
| Chat: streaming, steering, queue, adjuntos, agente/modelo/razonamiento | ✅ | `ChatViewModel`, `ChatScreen`, `Composer` |
| Permisos y formularios en chat | ✅ | `PermissionCard`, `FormCard`, `ApprovalsScreen` |
| Diff de sesión y cambios | 🟡 | `ChangesSheet`, `DiffView`; falta consola VCS completa |
| Ficheros | 🟡 | lectura, listado y búsqueda; falta escritura/watch |
| Terminal | 🟡 | PTY interactivo; falta PTY persistente y terminal de sesión |
| Usage | 🟡 | 1/7/30 días, coste/tokens/modelos; faltan project/year/all/tools/JSON |
| MCP | 🟡 | listar/conectar/desconectar; faltan add/remove/auth/logout/resources |
| Plugins | 🟡 | listar; faltan add/remove/check/update/GUI |
| Skills / commands | 🟡 | comandos en composer; falta biblioteca y skills |
| Credenciales / integraciones | 🟡 | conexión de provider; falta hub completo, export/import/switch |
| Config | 🟡 | solo modelo global; falta config completa/shells/reload/PATCH |
| Server info / pairing | ✅ | `HarnessAdminRepository`, `ConnectScreen` |
| Automations | 🟡 | listar/pausar/reanudar; faltan crear/borrar/detalle |
| Artifacts | 🟡 | listar; faltan crear/actualizar/borrar/view |
| Jobs | 🟡 | listar; falta detalle/filtros |
| Usage limits | ✅ | Harness → System |
| Debug | ❌ | sin pantalla |
| Websearch / voice / generate | ❌ | cliente generado, sin UI/repositorio |
| Worktrees / VCS | ❌/🟡 | API generada sin pantalla; VCS solo cabecera |
| Persistent PTY | ❌ | API generada sin UI |
| Auto-approve / `--auto` | ❌ | no hay política de aprobación automática |
| Export/import de sesión | 🟡 | export sí; import no |
| ACP / service / upgrade / uninstall | ⛔ | procesos locales, fuera de alcance remoto |

### 4.2 APIs generadas pero no expuestas por `OpenCodeClient`

`FormApi`, `SkillApi`, `LocationApi`, `ReferenceApi`, `WorktreeApi` (y `EventApi`, que se
sustituye por el lector SSE propio). Hay que añadirlas para que los repositorios puedan
usarlas sin acoplarse a `core:api`.

## 5. Gaps priorizados

### P0 — paridad básica de operación

1. **Operation Brief**: pantalla de sesión con stats, contexto, log, diff, inbox,
   instructions, environment, forms, permissions, revert, export/import.
2. **Harness admin completo**: MCP add/remove/auth/logout/resources; plugins
   add/remove/check/update/GUI; skills; commands; credentials; integrations;
   config reload.
3. **Approvals Center global**: permisos pendientes + formularios + permisos guardados.
4. **VCS + worktrees**: status, branches, diff, init, base, worktree CRUD.
5. **Stats avanzadas**: project/year/all, tools, coste, JSON/export.
6. **Auto-approve policies**: once/always/reject, reglas por tool/proyecto, modo `auto`.
7. **Files write/watch + artifacts viewer**.

### P1 — paridad avanzada

8. **Persistent PTY / session terminal**.
9. **Jobs detail** y Automations CRUD.
10. **Artifacts CRUD/view**.
11. **Generate**: texto/imagen/vídeo + blobs/media.
12. **Websearch** y **voice models**.
13. **Diagnostics**: loaded locations, heap dump, migration status, event inspector.
14. **Plugin GUI bundle** (sandbox WebView).
15. **Client MCP** (si se quiere exponer herramientas del dispositivo al servidor).

### P2 — fuera de alcance remoto

- `serve`, `service`, `upgrade`, `uninstall`, `acp`, `debug paths`, `--standalone`.
- Keybinds/TUI-only.

## 6. Plan de implementación

### Fase 1 — Actualizar contrato y cliente

- `tools/api-gen`: refrescar `api/openapi.json` contra un servidor **v2.4.3**, actualizar
  `api/OPENCODE_VERSION` y `@opencode/schema`.
- Regenerar `android/core/api`; añadir los tags/áreas que falten.
- Exponer en `OpenCodeClient`: `forms`, `skills`, `locations`, `references`, `worktrees`.
- Añadir modelos de dominio y repositorios:
  - `SessionInsightRepository`
  - `WorktreeRepository`
  - `VcsAdminRepository`
  - `SkillRepository`
  - `PluginAdminRepository`
  - `CredentialRepository`
  - `ConfigAdminRepository`
  - `AutomationAdminRepository`
  - `ArtifactAdminRepository`
  - `JobRepository`
  - `DiagnosticsRepository`
  - `GenerateRepository`
  - `VoiceModelsRepository`
  - `WebSearchRepository`
- Tests de mapeo con fixtures y `bun run check`.

### Fase 2 — Operation Brief

Ruta `SessionBriefDestination(sessionId)` con tabs:

- **Overview**: agente, modelo, directorio, rama, coste, tokens, contexto, idle/viewed.
- **Context**: `/context`, compact, token budget.
- **Timeline/Log**: `/experimental/session/{id}/log`, eventos.
- **Changes**: `/diff`, `/vcs/diff`, revert stage/commit/clear.
- **Inbox**: prompts en cola, editar/cancelar/steer.
- **Instructions**: entries CRUD.
- **Permissions/Forms**: pendientes, guardados, responder.
- **Environment**: `PUT /environment`.
- **Danger**: fork, interrupt, background, delete, export/import.

Componentes: `ReEndTacticalPanel`, `ReEndTabs`, `ReEndTimeline`, `ReEndCommandOutput`,
`ReEndTable`, `ReEndStatusBar`, `TacticalDiffViewer`.

### Fase 3 — Harness admin

Rutas:

- `HarnessMcpDestination`: add/remove/connect/disconnect/auth/logout, resources.
- `HarnessPluginsDestination`: add/check/update/remove, GUI bundle sandbox.
- `HarnessSkillsDestination`, `HarnessCommandsDestination`.
- `HarnessCredentialsDestination`: list/create/update/delete/activate.
- `HarnessIntegrationsDestination`: key/external/OAuth/command, attempts.
- `HarnessConfigDestination`: config, shells, reload, PATCH experimental con confirmación.

Reglas: secretos enmascarados, sin logs, OAuth en navegador externo, acciones destructivas con
confirmación y capability flags.

### Fase 4 — Workspace

Rutas:

- `ProjectsDestination` + project detail/patch.
- `WorktreesDestination` (list/create/remove/refresh).
- `VcsConsoleDestination` (status/branch/diff/init/base).
- `FilesDestination` con list/find/read/write/watch y breadcrumbs.
- `ArtifactsDestination` + viewer de blobs/media.

### Fase 5 — Stats, jobs y automatizaciones

- `UsageScreen` ampliada: 1/7/30/90, project, year, all, tools, cost, JSON export.
- `AutomationsDestination`: list/create/edit/delete/pause/resume, trigger/action.
- `JobsDestination`: filtros por kind/status/session, detail, cancel si el servidor lo expone.
- `ArtifactsDestination`: providers, create/update/delete/view.

### Fase 6 — Voz, generación y búsqueda

- `VoiceModelsDestination`, sesión de voz del servidor.
- `GenerateDestination`: texto/imagen/vídeo con estado, blobs y artefactos.
- `WebSearchDestination`: providers y búsqueda.

### Fase 7 — Diagnostics

- Server info, location, config sources, loaded locations, heap dump (confirmación),
  migration status, inspector SSE, logs.
- Modo desarrollador oculto.

### Fase 8 — Interacción avanzada

- Auto-approve policy: `once`, `always`, `reject`, allowlist por tool/proyecto.
- Session title/archived at creation, `--thinking`, `--auto`, fork-on-continue.
- Jump to prompt (buscar prompts y saltar en el transcript).
- Comment on selected code en diff/files.
- Plugin update from Settings.
- Export/import de sesión.
- Background subagents UI (running sheet + jobs).

### Fase 9 — Calidad

- 11 locales por pantalla nueva.
- Tests de ViewModel/mappers, Compose UI y Maestro.
- Accesibilidad: estados, labels, targets, reduced motion.
- Rendimiento en listas largas y SSE.
- Documentar matriz de capacidades y endpoints.

## 7. Matriz de aceptación

| Capacidad CLI | Pantalla | API | Criterio |
|---|---|---|---|
| `run` prompt/agent/model/attachments | Chat | session/prompt, command, shell | enviar, steer, queue, adjuntos, razonamiento |
| `run --fork/--title/--archived` | New session/Chat | session create/fork/update | fork, título, archivada |
| `run --auto` | Settings/Chat | permission reply + política local | modo auto con allowlist |
| `session export/import` | Operation Brief | export/import | descargar JSON, importar |
| `session stats/context/log/inbox/instructions` | Operation Brief | endpoints de sesión | datos visibles y acciones |
| `auth list/login/export/import/switch` | Harness/Credentials | integration/credential | CRUD y OAuth |
| `mcp add/auth/logout` | Harness/MCP | mcp | add/remove/connect/auth/logout |
| `plugin add/check/update/remove` | Harness/Plugins | plugin | ciclo completo |
| `models` | Harness/Models | model | catálogo |
| `stats --json` | Usage | stats/limits | filtros y export |
| `worktree` | Workspace | worktree | CRUD |
| `vcs status/branch/diff/init` | VCS Console | vcs | consola |
| `debug heap-dump/locations` | Diagnostics | debug | acciones con confirmación |
| `generate/voice/websearch` | Generate/Voice/Search | generate/voice/websearch | flujos completos |
| `automation/artifacts/jobs` | Automations/Artifacts/Jobs | experimental | CRUD/list/detail |

## 8. Riesgos y decisiones

- **Contrato desfasado**: 2.3.2 en el repo frente a 2.4.3 oficial. Refrescar antes de
  implementar para no generar dos veces.
- **Experimental**: automations/artifacts/jobs/generate/voice pueden cambiar. Capability
  probing y feature flags; ocultar si 404.
- **Seguridad**: credenciales, OAuth, export/import de secretos, plugin GUI/HTML,
  escritura de ficheros, config PATCH y heap dump requieren confirmación/redacción.
- **Alcance**: `serve/service/upgrade/uninstall/acp` no son paridad remota; se documentan
  como fuera de alcance.
- **UX móvil**: no replicar la TUI; usar Operation Brief, Harness Registry y Command Deck
  con las mismas capacidades, no los mismos formularios.

## 9. Estado de implementación (2026-12-01)

Los pasos 1–9 del orden recomendado están implementados; el detalle por pantalla y endpoint
está en `docs/cli-parity-screens.md` y el seguimiento de evidencias en `PROJECT_LEDGER.md`.
Pendiente: visor de artefactos, política de auto-aprobación ampliada, traducción de los
textos internos de las pantallas nuevas y tarjetas de Tips para cada release.

## 10. Orden recomendado

1. Refrescar OpenAPI a 2.4.3 y exponer APIs faltantes.
2. Operation Brief + Approvals + Stats.
3. Harness admin (MCP, plugins, skills, credentials, integrations, config).
4. VCS/Worktrees/Files write.
5. Automations/Artifacts/Jobs.
6. Generate/Voice/Websearch.
7. Diagnostics y auto-approve.
8. i18n, tests, a11y y documentación.
