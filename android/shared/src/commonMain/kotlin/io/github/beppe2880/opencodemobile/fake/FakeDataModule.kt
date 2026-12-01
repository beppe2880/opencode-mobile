@file:Suppress("ktlint:standard:max-line-length") // sample transcripts and replies

package io.github.beppe2880.opencodemobile.fake

import io.github.beppe2880.opencodemobile.core.data.di.AppScope
import io.github.beppe2880.opencodemobile.core.data.share.MemoryShareStore
import io.github.beppe2880.opencodemobile.core.data.share.StoredShareRepository
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AppUpdate
import io.github.beppe2880.opencodemobile.core.domain.ApprovalAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ConnectTarget
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.CredentialRepository
import io.github.beppe2880.opencodemobile.core.domain.CredentialSummary
import io.github.beppe2880.opencodemobile.core.domain.DailyActivity
import io.github.beppe2880.opencodemobile.core.domain.DiagnosticsRepository
import io.github.beppe2880.opencodemobile.core.domain.DraftRepository
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.FolderListing
import io.github.beppe2880.opencodemobile.core.domain.FolderPreferences
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.FormAnswer
import io.github.beppe2880.opencodemobile.core.domain.GenerateRepository
import io.github.beppe2880.opencodemobile.core.domain.GeneratedFile
import io.github.beppe2880.opencodemobile.core.domain.GeneratedImages
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarChoice
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarState
import io.github.beppe2880.opencodemobile.core.domain.HarnessAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.HarnessArtifact
import io.github.beppe2880.opencodemobile.core.domain.HarnessAutomation
import io.github.beppe2880.opencodemobile.core.domain.HarnessBudget
import io.github.beppe2880.opencodemobile.core.domain.HarnessJob
import io.github.beppe2880.opencodemobile.core.domain.HarnessMeter
import io.github.beppe2880.opencodemobile.core.domain.HarnessPlugin
import io.github.beppe2880.opencodemobile.core.domain.HarnessServerInfo
import io.github.beppe2880.opencodemobile.core.domain.HarnessUsageLimits
import io.github.beppe2880.opencodemobile.core.domain.HeapDump
import io.github.beppe2880.opencodemobile.core.domain.InMemoryMutedSessions
import io.github.beppe2880.opencodemobile.core.domain.InMemoryPinnedSessions
import io.github.beppe2880.opencodemobile.core.domain.InMemoryUnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.IntegrationRepository
import io.github.beppe2880.opencodemobile.core.domain.KeyIntegration
import io.github.beppe2880.opencodemobile.core.domain.McpRepository
import io.github.beppe2880.opencodemobile.core.domain.McpServer
import io.github.beppe2880.opencodemobile.core.domain.McpStatus
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.ModelUsage
import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PendingPermission
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.PinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import io.github.beppe2880.opencodemobile.core.domain.RECENT_FOLDERS
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.SavedPermission
import io.github.beppe2880.opencodemobile.core.domain.ServerConfigRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerDiscovery
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerLocation
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerVoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.ServerVoiceSession
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionExportProgress
import io.github.beppe2880.opencodemobile.core.domain.SessionInsightRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionInstruction
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SkillRepository
import io.github.beppe2880.opencodemobile.core.domain.SkillSummary
import io.github.beppe2880.opencodemobile.core.domain.SpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalInfo
import io.github.beppe2880.opencodemobile.core.domain.TerminalLink
import io.github.beppe2880.opencodemobile.core.domain.TerminalRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalUpdate
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.TranscriptReducer
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.UpdateRepository
import io.github.beppe2880.opencodemobile.core.domain.UsageStats
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.VideoJob
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecorder
import io.github.beppe2880.opencodemobile.core.domain.VoiceServiceRepository
import io.github.beppe2880.opencodemobile.core.domain.WebSearchHit
import io.github.beppe2880.opencodemobile.core.domain.WebSearchProviderOption
import io.github.beppe2880.opencodemobile.core.domain.WebSearchResults
import io.github.beppe2880.opencodemobile.core.domain.WebsearchRepository
import io.github.beppe2880.opencodemobile.core.domain.WhatsNewHistory
import io.github.beppe2880.opencodemobile.core.domain.WhatsNewRepository
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.Worktree
import io.github.beppe2880.opencodemobile.core.network.ConnectLinkParser
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.koin.dsl.module
import org.koin.dsl.onClose
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * In-memory data layer with realistic sample data for UI work on the emulator without a
 * server. Used by the runtime demo in every build; `-PfakeData=true` opens it on launch.
 * Prompts stream a scripted reply through [FakeEvents] so live states can be inspected.
 */
internal fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

val fakeDataModule = module {
    single(AppScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) } onClose { it?.cancel() }
    single { FakeStore() }
    single<ServerRepository> { FakeServers() }
    single<ServerDiscovery> {
        object : ServerDiscovery {
            override fun discover(): Flow<String> = flow {
                delay(1_500)
                emit("http://192.168.1.42:4096")
            }
        }
    }
    single { FakeEvents() }
    single<EventRepository> { get<FakeEvents>() }
    single<SessionRepository> { FakeSessions(get(), get()) }
    single<SessionInsightRepository> {
        object : SessionInsightRepository {
            private val instructions = mutableMapOf("verbosity" to "\"medium\"")
            override suspend fun context(sessionId: String) = Result.success(
                "{\n  \"messages\": 12,\n  \"tokens\": 47200,\n  \"contextLimit\": 200000\n}",
            )
            override suspend fun log(sessionId: String) = Result.success(
                "[SYS] session loaded\n[TOOL] read completed\n[STATE] running",
            )
            override suspend fun instructions(sessionId: String) = Result.success(
                instructions.map { SessionInstruction(it.key, it.value) },
            )
            override suspend fun putInstruction(sessionId: String, key: String, value: String): Result<Unit> {
                instructions[key] = value
                return Result.success(Unit)
            }
            override suspend fun removeInstruction(sessionId: String, key: String): Result<Unit> {
                instructions.remove(key)
                return Result.success(Unit)
            }
            override suspend fun setEnvironment(sessionId: String, variables: Map<String, String>) = Result.success(Unit)
            override suspend fun importSession(json: String) = Result.success("ses_imported")
        }
    }
    single<ChatRepository> { FakeChat(get(), get(), get(AppScope)) }
    single<CatalogRepository> { FakeCatalog() }
    single<SettingsRepository> { FakeSettings() }
    single<DraftRepository> { FakeDrafts() }
    single<RecentModelRepository> { FakeRecentModels() }
    single<FolderPreferences> { FakeFolderPreferences() }
    // Pins the newest and an old session, so the list shows Pinned above the days, with an unread and a read pin.
    single<PinnedSessionRepository> { InMemoryPinnedSessions(setOf("ses_1", "ses_8")) }
    single<MutedSessionRepository> { InMemoryMutedSessions() }
    single<UnreadSessionRepository> { InMemoryUnreadSessions() }
    // Shares from other apps go to a real server, never to the demo: nothing is ever waiting.
    single<ShareRepository> { StoredShareRepository(MemoryShareStore(), get(AppScope)) }
    single<TerminalRepository> { FakeTerminals() }
    single<UpdateRepository> {
        object : UpdateRepository {
            override suspend fun availableUpdate(installedVersion: String): AppUpdate? = null
            override suspend fun checkNow(installedVersion: String): Result<AppUpdate?> = Result.success(null)
            override suspend fun dismiss(release: AppRelease) = Unit
        }
    }
    // The demo never asks GitHub: the What's New page has no release, the button can still be hidden.
    single<WhatsNewRepository> {
        object : WhatsNewRepository {
            private val state = MutableStateFlow(WhatsNewHistory())
            override val history: StateFlow<WhatsNewHistory> = state.asStateFlow()
            override suspend fun refresh(): Result<List<AppRelease>> = Result.success(emptyList())
            override suspend fun refreshIfDue() = Unit
            override suspend fun markSeen() = Unit
            override suspend fun hide(installedVersion: String) {
                state.value = state.value.copy(hiddenVersion = installedVersion, hiddenInstalledVersion = installedVersion)
            }
        }
    }
    // The demo never shows the banner; the star buttons still answer.
    single<GitHubStarRepository> {
        object : GitHubStarRepository {
            private val current = MutableStateFlow(GitHubStarState())
            override val state: StateFlow<GitHubStarState> = current.asStateFlow()
            override suspend fun recordUse() = Unit
            override suspend fun starred() {
                current.value = GitHubStarState(GitHubStarChoice.Starred)
            }
            override suspend fun dismissBanner() = Unit
        }
    }
    single<McpRepository> {
        object : McpRepository {
            private var servers = listOf(McpServer("demo", McpStatus.Connected))
            override suspend fun list(directory: String) = Result.success(servers)
            override suspend fun setConnected(directory: String, name: String, connected: Boolean): Result<Unit> {
                servers = servers.map { if (it.name == name) it.copy(status = if (connected) McpStatus.Connected else McpStatus.Disabled) else it }
                return Result.success(Unit)
            }
        }
    }
    single<HarnessAdminRepository> {
        object : HarnessAdminRepository {
            private val demoAutomations = mutableListOf(
                HarnessAutomation("auto_1", "Nightly regression sweep", "active", "/demo", 12, nowMillis() + 3_600_000, "success"),
                HarnessAutomation("auto_2", "Review pull requests", "paused", "/demo", 4, null, "skipped"),
            )
            private val demoJobs = mutableListOf(
                HarnessJob("job_1", "ses_2", "shell", "running", "gradle test"),
                HarnessJob("job_2", "ses_6", "subagent", "exited", "review checkout"),
            )
            private val demoArtifacts = mutableListOf(
                HarnessArtifact("art_1", "Checkout mock", "image", "file:///demo/checkout.png", "ses_6"),
                HarnessArtifact("art_2", "Release notes draft", "markdown", "file:///demo/release.md", "ses_1"),
            )

            override suspend fun serverInfo() = Result.success(
                HarnessServerInfo(
                    version = "2.3.2-demo",
                    hostname = "demo.local",
                    urls = listOf("http://localhost:4096"),
                    pid = 4096L,
                    persistentPty = true,
                ),
            )

            override suspend fun plugins(directory: String?) = Result.success(
                listOf(
                    HarnessPlugin("opencode-mobile", "bundled", "loaded", server = true, tui = false, rpc = true, gui = true),
                    HarnessPlugin("reend-tactical", "project", "loaded", server = false, tui = true, rpc = false, gui = true),
                ),
            )

            override suspend fun usageLimits(directory: String?) = Result.success(
                HarnessUsageLimits(
                    workspaceName = "Demo workspace",
                    rolling = HarnessMeter(42.0, false, nowMillis() + 3_600_000),
                    weekly = HarnessMeter(61.0, false, nowMillis() + 86_400_000),
                    monthly = HarnessMeter(28.0, false, nowMillis() + 2_592_000_000),
                    budgets = listOf(HarnessBudget("demo", 100.0, 52.32, listOf("claude-haiku-5-5"))),
                ),
            )

            override suspend fun automations(directory: String?) = Result.success(demoAutomations.toList())

            override suspend fun jobs(sessionId: String?) = Result.success(demoJobs.toList())

            override suspend fun artifacts(sessionId: String?) = Result.success(demoArtifacts.toList())

            override suspend fun setAutomationPaused(id: String, paused: Boolean): Result<Unit> {
                val index = demoAutomations.indexOfFirst { it.id == id }
                if (index >= 0) {
                    demoAutomations[index] = demoAutomations[index].copy(status = if (paused) "paused" else "active")
                }
                return Result.success(Unit)
            }

            override suspend fun deleteAutomation(id: String): Result<Unit> {
                demoAutomations.removeAll { it.id == id }
                return Result.success(Unit)
            }

            override suspend fun createAutomation(
                name: String,
                triggerJson: String,
                actionJson: String,
                sessionId: String?,
                directory: String?,
                expires: String?,
            ): Result<String> {
                val id = "auto_${demoAutomations.size + 1}"
                demoAutomations += HarnessAutomation(id, name, "active", directory ?: "/demo", 0, nowMillis() + 3_600_000, null)
                return Result.success(id)
            }

            override suspend fun cancelJob(id: String): Result<Unit> {
                val index = demoJobs.indexOfFirst { it.id == id }
                if (index >= 0) demoJobs[index] = demoJobs[index].copy(status = "cancelled")
                return Result.success(Unit)
            }

            override suspend fun createArtifact(
                title: String,
                files: Map<String, String>,
                provider: String?,
                sessionId: String?,
            ): Result<String> {
                val id = "art_${demoArtifacts.size + 1}"
                demoArtifacts += HarnessArtifact(id, title, provider ?: "local", "file:///demo/${files.keys.firstOrNull() ?: "index.html"}", sessionId)
                return Result.success(id)
            }

            override suspend fun deleteArtifact(id: String): Result<Unit> {
                demoArtifacts.removeAll { it.id == id }
                return Result.success(Unit)
            }
        }
    }
    // Providers are never connected from the demo: no key integrations to offer.
    single<IntegrationRepository> {
        object : IntegrationRepository {
            override suspend fun listKeys(serverId: String, directory: String) = Result.success(emptyList<KeyIntegration>())
            override suspend fun connectKey(
                serverId: String,
                directory: String,
                integrationId: String,
                key: String,
                answers: Map<String, FormAnswer>,
            ): Result<Unit> =
                Result.failure(OpenCodeError.NotFound("Not available in the demo"))
        }
    }
    single<WorkspaceAdminRepository> {
        object : WorkspaceAdminRepository {
            override suspend fun projects() = Result.success(
                listOf(
                    io.github.beppe2880.opencodemobile.core.domain.Project(
                        id = "proj_opencode",
                        directory = "/home/user/code/opencode-mobile",
                        name = "opencode-mobile",
                        vcs = "git",
                        updatedAt = 1_760_000_000_000L,
                    ),
                    io.github.beppe2880.opencodemobile.core.domain.Project(
                        id = "proj_shop",
                        directory = "/home/user/code/shop",
                        name = "shop",
                        vcs = "git",
                        updatedAt = 1_759_000_000_000L,
                    ),
                ),
            )
            override suspend fun worktrees(projectId: String) = Result.success(
                listOf(Worktree("/home/user/code/opencode-mobile", "checkout")),
            )
            override suspend fun createWorktree(
                projectId: String,
                name: String?,
                branch: String?,
                directory: String?,
                from: String?,
            ) = Result.success(Worktree(directory ?: "/home/user/code/worktree", "checkout"))
            override suspend fun removeWorktree(projectId: String, directory: String) = Result.success(Unit)
            override suspend fun refreshWorktrees(projectId: String) = Result.success(Unit)
            override suspend fun vcsStatus(directory: String) = Result.success("{\n  \"data\": []\n}")
            override suspend fun vcsBranches(directory: String, search: String?) = Result.success("{\n  \"data\": [\"main\"]\n}")
            override suspend fun vcsDiff(directory: String, mode: String, base: String?) = Result.success("{\n  \"data\": []\n}")
            override suspend fun vcsInit(directory: String) = Result.success(Unit)
            override suspend fun vcsBase(directory: String) = Result.success("{\n  \"data\": null\n}")
        }
    }
    single<ApprovalAdminRepository> {
        object : ApprovalAdminRepository {
            override suspend fun pending(directory: String?) = Result.success(
                listOf(
                    PendingPermission(
                        "ses_demo_1",
                        PermissionRequest(
                            "req_demo",
                            "ses_demo_1",
                            "bash",
                            listOf("rm -rf build"),
                            "Remove the build folder",
                            true,
                        ),
                    ),
                ),
            )
            override suspend fun saved(projectId: String?) = Result.success(
                listOf(SavedPermission("perm_1", projectId, "read", "/home/user/code/app/**", 1_760_000_000_000L)),
            )
            override suspend fun removeSaved(id: String) = Result.success(Unit)
            override suspend fun updateSaved(id: String, action: String?, resource: String?) = Result.success(Unit)
        }
    }
    single<CredentialRepository> {
        object : CredentialRepository {
            override suspend fun list() = Result.success(
                listOf(
                    CredentialSummary("cred_1", "openrouter", "OpenRouter", true, "key"),
                    CredentialSummary("cred_2", "anthropic", "Anthropic", false, "oauth"),
                ),
            )
            override suspend fun remove(id: String) = Result.success(Unit)
            override suspend fun activate(id: String) = Result.success(Unit)
            override suspend fun updateLabel(id: String, label: String) = Result.success(Unit)
            override suspend fun createKey(integrationId: String, key: String, label: String?) = Result.success("cred_new")
        }
    }
    single<ServerConfigRepository> {
        object : ServerConfigRepository {
            override suspend fun modelConfig(directory: String?) = Result.success(
                """
                [
                  {
                    "type": "provider",
                    "info": { "model": "openrouter/anthropic/claude-sonnet-4" }
                  }
                ]
                """.trimIndent(),
            )
        }
    }
    single<SkillRepository> {
        object : SkillRepository {
            override suspend fun list(directory: String?) = Result.success(
                listOf(
                    SkillSummary("skill_1", "commit", "/skills/commit/SKILL.md", "Write a commit", true, "# Commit"),
                ),
            )
        }
    }
    single<DiagnosticsRepository> {
        object : DiagnosticsRepository {
            override suspend fun heapDump(directory: String?) =
                Result.success(HeapDump("/tmp/heap.hprof", 4242, 128_000_000, 256_000_000))
            override suspend fun locations() = Result.success(listOf(ServerLocation("/home/user/code/app", 7)))
            override suspend fun evictLocation(directory: String?) = Result.success(Unit)
        }
    }
    single<WebsearchRepository> {
        object : WebsearchRepository {
            override suspend fun providers(directory: String?) =
                Result.success(listOf(WebSearchProviderOption("exa", "Exa")))
            override suspend fun query(query: String, providerId: String?, directory: String?) = Result.success(
                WebSearchResults("exa", listOf(WebSearchHit("OpenCode docs", "https://opencode.ai/docs", "Client and server reference"))),
            )
        }
    }
    single<GenerateRepository> {
        object : GenerateRepository {
            override suspend fun image(model: String, prompt: String, count: Int?, aspect: String?) = Result.success(
                GeneratedImages(listOf(GeneratedFile("img_1", "data:image/png;base64,AAAA", "image/png")), 0.02),
            )
            override suspend fun text(prompt: String, model: String?) = Result.success("Generated reply")
            override suspend fun video(model: String, prompt: String, aspect: String?, duration: Int?) =
                Result.success(VideoJob("vid_1", "running", null, null))
            override suspend fun videoStatus(id: String) =
                Result.success(VideoJob(id, "completed", "blob_1", null))
        }
    }
    single<VoiceServiceRepository> {
        object : VoiceServiceRepository {
            override suspend fun models() = Result.success(
                listOf(ServerVoiceEngine("gpt-realtime", "OpenAI Realtime", "realtime", "openai", listOf("websocket"), true)),
            )
            override suspend fun session(model: String?, transport: String) = Result.success(ServerVoiceSession("{}"))
        }
    }
    single<FileRepository> {
        object : FileRepository {
            private val edited = mutableMapOf<String, String>()

            override suspend fun read(directory: String, path: String): Result<FileContent> {
                val text = edited[path]
                    ?: "// Demo file: $path\n\nfun main() = println(\"Hello from the demo\")\n"
                return Result.success(FileContent.Text(text, text.encodeToByteArray().size.toLong(), false))
            }

            override suspend fun write(directory: String, path: String, text: String): Result<Unit> {
                edited[path] = text
                return Result.success(Unit)
            }
        }
    }
    single<VcsRepository> {
        object : VcsRepository {
            override suspend fun branch(directory: String) = Result.success(VcsBranch("main", "main"))
            override suspend fun changedFiles(directory: String) = Result.success(FakeSamples.diffs(directory).map { it.path })
            override suspend fun workingChanges(directory: String) = Result.success(FakeSamples.diffs(directory))
        }
    }
    // Voice input never reaches a provider in the demo.
    single<VoiceRecorder> { FakeVoiceRecorder() }
    single<SpeechToTextRepository> { FakeSpeechToText() }
}

private const val LATENCY = 350L

internal class FakeStore {
    private val now = nowMillis()
    private val shift = now - SampleData.NOW
    val sessions = MutableStateFlow(SampleData.sessions.map { it.copy(createdAt = it.createdAt + shift, updatedAt = it.updatedAt + shift) })
    val transcripts = mutableMapOf<String, List<Message>>()
    val permissions = mutableMapOf<String, List<PermissionRequest>>()
    val running = mutableSetOf(DotfilesDemo.SESSION, "ses_6")
    val inbox = mutableMapOf(
        "ses_6" to listOf(
            QueuedPrompt("in_1", "Then add a test for expired coupons", PromptDelivery.Queue, now - 60_000),
            QueuedPrompt("in_2", "And mention coupons in the README", PromptDelivery.Queue, now - 30_000),
        ),
    )
    val forms = mutableMapOf("ses_3" to listOf(FakeSamples.checkoutForm))

    init {
        val base = SampleData.transcript.map { shiftMessage(it, shift) }
        sessions.value.forEach { transcripts[it.id] = base }
        permissions["ses_6"] = listOf(SampleData.permission.copy(sessionId = "ses_6"))
        transcripts[DotfilesDemo.SESSION] = DotfilesDemo.transcript()
        sessions.value = sessions.value.map { if (it.id == DotfilesDemo.SESSION) it.copy(model = SampleData.sonnet) else it }
        permissions[DotfilesDemo.SESSION] = listOf(DotfilesDemo.backupPermission)
    }

    private fun shiftMessage(message: Message, shift: Long): Message = when (message) {
        is Message.User -> message.copy(createdAt = message.createdAt + shift)
        is Message.Assistant -> message.copy(
            createdAt = message.createdAt + shift,
            completedAt = message.completedAt?.plus(shift),
            streamedAt = message.streamedAt?.plus(shift),
        )
        is Message.Notice -> message.copy(createdAt = message.createdAt + shift)
        is Message.Shell -> message.copy(createdAt = message.createdAt + shift)
        is Message.Idle -> message.copy(createdAt = message.createdAt + shift)
        is Message.Synthetic -> message.copy(createdAt = message.createdAt + shift)
    }
}

internal class FakeServers : ServerRepository {
    private val _servers = MutableStateFlow(SampleData.servers)
    override val servers: StateFlow<List<ServerProfile>> = _servers.asStateFlow()

    // Starts signed in to the first sample server; "Add server" still opens the connect flow.
    private val _activeServer = MutableStateFlow(SampleData.servers.firstOrNull())
    override val activeServer: StateFlow<ServerProfile?> = _activeServer.asStateFlow()

    override suspend fun probe(baseUrl: String, password: String?): Result<ServerInfo> {
        delay(LATENCY)
        return when {
            "unreachable" in baseUrl -> Result.failure(OpenCodeError.Unreachable("refused"))
            password == null -> Result.failure(OpenCodeError.Unauthorized())
            else -> Result.success(ServerInfo("2.0.27", listOf(baseUrl)))
        }
    }

    override suspend fun pair(baseUrl: String, code: String, name: String?): Result<ServerProfile> {
        delay(LATENCY)
        if (code.equals("bad", ignoreCase = true)) return Result.failure(OpenCodeError.PairingFailed("expired"))
        return Result.success(save(baseUrl, CredentialKind.PairingToken, name))
    }

    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?): Result<ServerProfile> {
        delay(LATENCY)
        if (password == "wrong") return Result.failure(OpenCodeError.Unauthorized())
        return Result.success(save(baseUrl, CredentialKind.Password, name))
    }

    private fun save(baseUrl: String, kind: CredentialKind, name: String?): ServerProfile {
        val existing = _servers.value.firstOrNull { it.baseUrl == baseUrl }
        val profile = existing ?: ServerProfile(
            id = "srv-${nowMillis()}",
            name = name ?: baseUrl.substringAfter("://").substringBefore(':'),
            baseUrl = baseUrl,
            secret = "x",
            credential = kind,
            addedAt = nowMillis(),
        )
        if (existing == null) _servers.value = listOf(profile) + _servers.value
        _activeServer.value = profile
        return profile
    }

    override suspend fun activate(serverId: String) {
        _activeServer.value = _servers.value.firstOrNull { it.id == serverId }
    }

    override suspend fun rename(serverId: String, name: String) {
        _servers.value = _servers.value.map { if (it.id == serverId) it.copy(name = name) else it }
        if (_activeServer.value?.id == serverId) _activeServer.value = _servers.value.first { it.id == serverId }
    }

    override suspend fun remove(serverId: String) {
        _servers.value = _servers.value.filterNot { it.id == serverId }
        if (_activeServer.value?.id == serverId) _activeServer.value = null
    }

    override fun parseConnectTarget(raw: String): ConnectTarget? = ConnectLinkParser.parse(raw)
}

internal class FakeEvents : EventRepository {
    override val connection: StateFlow<ConnectionState> = MutableStateFlow(ConnectionState.Connected)
    private val flow = MutableSharedFlow<ServerEvent>(extraBufferCapacity = 256)
    override val events: Flow<ServerEvent> = flow.onSubscription { emit(ServerEvent.Connected) }
    suspend fun emit(event: ServerEvent) = flow.emit(event)
}

internal class FakeSessions(private val store: FakeStore, private val events: FakeEvents) : SessionRepository {
    override suspend fun list(search: String?, directory: String?, limit: Int, archived: Boolean?): Result<List<Session>> {
        delay(LATENCY)
        return Result.success(
            store.sessions.value
                .filter { search == null || it.title.contains(search, ignoreCase = true) }
                .filter { directory == null || it.directory == directory }
                .sortedByDescending { it.updatedAt }
                .take(limit),
        )
    }

    override suspend fun active(): Result<Set<String>> = Result.success(store.running.toSet())

    override suspend fun markViewed(sessionId: String, idleAt: Long): Result<Unit> {
        store.sessions.value = store.sessions.value.map {
            if (it.id == sessionId) it.copy(viewedAt = idleAt) else it
        }
        events.emit(ServerEvent.Viewed(sessionId, idleAt))
        return Result.success(Unit)
    }

    override suspend fun get(sessionId: String): Result<Session> =
        store.sessions.value.firstOrNull { it.id == sessionId }?.let { Result.success(it) }
            ?: Result.failure(OpenCodeError.NotFound("session"))

    override suspend fun create(directory: String, agent: String?, model: ModelRef?): Result<Session> {
        delay(LATENCY)
        val now = nowMillis()
        val session = Session(
            id = "ses_$now", parentId = null, projectId = "p", title = "New session",
            directory = directory, agent = agent ?: "build", model = model ?: SampleData.haiku,
            cost = 0.0, tokens = TokenUsage(), outcome = null, createdAt = now, updatedAt = now, archivedAt = null,
        )
        store.sessions.value = listOf(session) + store.sessions.value
        store.transcripts[session.id] = emptyList()
        return Result.success(session)
    }

    override suspend fun rename(sessionId: String, title: String): Result<Unit> {
        delay(LATENCY)
        store.sessions.value = store.sessions.value.map { if (it.id == sessionId) it.copy(title = title) else it }
        events.emit(ServerEvent.SessionChanged(sessionId))
        return Result.success(Unit)
    }

    override suspend fun delete(sessionId: String): Result<Unit> {
        delay(LATENCY)
        store.sessions.value = store.sessions.value.filterNot { it.id == sessionId }
        return Result.success(Unit)
    }

    override suspend fun setArchived(sessionId: String, archived: Boolean): Result<Unit> {
        delay(LATENCY)
        val now = nowMillis()
        store.sessions.value = store.sessions.value.map {
            if (it.id == sessionId) it.copy(archivedAt = if (archived) now else null) else it
        }
        return Result.success(Unit)
    }

    override suspend fun fork(sessionId: String, beforeMessageId: String?): Result<Session> {
        delay(LATENCY)
        val original = store.sessions.value.firstOrNull { it.id == sessionId }
            ?: return Result.failure(OpenCodeError.NotFound("session"))
        val now = nowMillis()
        val fork = original.copy(id = "ses_$now", title = "${original.title} (fork #1)", createdAt = now, updatedAt = now)
        val history = store.transcripts[sessionId].orEmpty()
        store.sessions.value = listOf(fork) + store.sessions.value
        store.transcripts[fork.id] = beforeMessageId?.let { id -> history.takeWhile { it.id != id } } ?: history
        return Result.success(fork)
    }

    override suspend fun export(
        sessionId: String,
        onProgress: suspend (SessionExportProgress) -> Unit,
    ): Result<List<Message>> =
        store.transcripts[sessionId]?.let { Result.success(it) } ?: Result.failure(OpenCodeError.NotFound("session"))

    override suspend fun exportJson(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit): Result<String> =
        Result.failure(OpenCodeError.NotFound("Native export requires a server"))

    override suspend fun projects(): Result<List<Project>> = Result.success(SampleData.projects)

    override suspend fun usage(from: Long, to: Long, timeZone: String): Result<UsageStats> {
        delay(LATENCY)
        val zone = TimeZone.of(timeZone)
        val first = Instant.fromEpochMilliseconds(from).toLocalDateTime(zone).date
        val last = Instant.fromEpochMilliseconds(to).toLocalDateTime(zone).date
        // Counted back from today, so today always has activity.
        val pattern = longArrayOf(184, 47, 158, 312, 96, 241, 0, 205, 266, 131)
        val days = generateSequence(first) { it.plus(1, DateTimeUnit.DAY) }.takeWhile { it <= last }.toList()
        val activity = days.mapIndexed { i, day -> DailyActivity(day.toString(), pattern[(days.size - 1 - i) % pattern.size]) }
        val steps = activity.sumOf { it.steps }
        fun tokens(share: Double) = TokenUsage(
            input = (steps * 310 * share).toLong(),
            output = (steps * 1_150 * share).toLong(),
            reasoning = (steps * 240 * share).toLong(),
            cacheRead = (steps * 41_000 * share).toLong(),
            cacheWrite = (steps * 2_600 * share).toLong(),
        )
        val models = listOf(
            ModelUsage(SampleData.sonnet, (steps * 0.62).toLong(), steps * 0.031, tokens(0.62)),
            ModelUsage(SampleData.gpt, (steps * 0.27).toLong(), steps * 0.018, tokens(0.27)),
            ModelUsage(SampleData.haiku, steps - (steps * 0.62).toLong() - (steps * 0.27).toLong(), steps * 0.0014, tokens(0.11)),
        )
        return Result.success(
            UsageStats(
                sessions = (steps / 38).coerceAtLeast(if (steps > 0) 1 else 0),
                subagents = steps / 120,
                prompts = steps / 9,
                steps = steps,
                cost = models.sumOf { it.cost },
                tokens = tokens(1.0),
                activeDays = activity.count { it.steps > 0 }.toLong(),
                streak = activity.takeLastWhile { it.steps > 0 }.size.toLong(),
                activity = activity,
                models = models,
            ),
        )
    }
}

internal class FakeChat(private val store: FakeStore, private val events: FakeEvents, private val scope: CoroutineScope) : ChatRepository {
    private val demo = DotfilesDemo(store, events, scope)

    override suspend fun messages(sessionId: String): Result<List<Message>> {
        delay(LATENCY)
        return Result.success(store.transcripts[sessionId].orEmpty())
    }

    override suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
    ): Result<Unit> {
        delay(150)
        val now = nowMillis()
        if (delivery == PromptDelivery.Queue && sessionId in store.running) {
            store.inbox[sessionId] = store.inbox[sessionId].orEmpty() + QueuedPrompt("in_$now", text, delivery, now)
            events.emit(ServerEvent.InboxEnqueued(sessionId, "in_$now", text, now))
            return Result.success(Unit)
        }
        val uploads = attachments.count { it.mention == null }
        store.transcripts[sessionId] = store.transcripts[sessionId].orEmpty() + Message.User("u_$now", now, text, uploads)
        scope.launch { simulateReply(sessionId, text) }
        return Result.success(Unit)
    }

    private suspend fun simulateReply(sessionId: String, prompt: String) {
        val id = "a_${nowMillis()}"
        val session = store.sessions.value.firstOrNull { it.id == sessionId }
        val agent = session?.agent ?: "build"
        val model = session?.model ?: SampleData.haiku
        val emitted = mutableListOf<ServerEvent.SessionScoped>()
        suspend fun send(event: ServerEvent.SessionScoped) {
            emitted += event
            events.emit(event)
        }
        store.running += sessionId
        events.emit(ServerEvent.ExecutionStarted(sessionId))
        val start = nowMillis()
        send(ServerEvent.StepStarted(sessionId, id, agent, model, start))
        send(ServerEvent.ReasoningStarted(sessionId, id, 0, start))
        "Let me look at the project before answering.".chunked(6).forEach {
            delay(60)
            send(ServerEvent.ReasoningDelta(sessionId, id, 0, it))
        }
        send(ServerEvent.ReasoningEnded(sessionId, id, 0, "", nowMillis()))
        send(ServerEvent.ToolInputStarted(sessionId, id, "c_$id", "read", nowMillis()))
        send(ServerEvent.ToolCalled(sessionId, id, "c_$id", """{"filePath":"${session?.directory}/README.md"}"""))
        delay(700)
        send(ServerEvent.ToolSucceeded(sessionId, id, "c_$id", "1: # Project\n2: Sample readme", emptyMap(), nowMillis()))
        val answer = "You asked: **${prompt.take(60)}**.\n\nThis is the demo, so this reply is scripted and nothing left your phone. Connected to your OpenCode server, the agent would answer here while it reads and edits your project, with `inline code` and code blocks like this one:\n\n```kotlin\nfun main() = println(\"hello\")\n```\n\nTo try it for real, tap **Exit demo** and connect your server."
        send(ServerEvent.TextStarted(sessionId, id, 1))
        answer.chunked(8).forEach {
            delay(45)
            send(ServerEvent.TextDelta(sessionId, id, 1, it))
        }
        send(ServerEvent.TextEnded(sessionId, id, 1, answer))
        val end = nowMillis()
        send(ServerEvent.StepEnded(sessionId, id, "stop", 0.0042, TokenUsage(input = 1200, output = 180), end))
        val final = emitted.fold(store.transcripts[sessionId].orEmpty()) { acc, e -> TranscriptReducer.reduce(acc, e) }
        store.transcripts[sessionId] = final
        store.running -= sessionId
        events.emit(ServerEvent.ExecutionEnded(sessionId, SessionOutcome.Succeeded))
    }

    override suspend fun interrupt(sessionId: String): Result<Unit> {
        store.running -= sessionId
        events.emit(ServerEvent.ExecutionEnded(sessionId, SessionOutcome.Interrupted))
        return Result.success(Unit)
    }

    override suspend fun switchAgent(sessionId: String, agent: String): Result<Unit> {
        store.sessions.value = store.sessions.value.map { if (it.id == sessionId) it.copy(agent = agent) else it }
        return Result.success(Unit)
    }

    override suspend fun switchModel(sessionId: String, model: ModelRef): Result<Unit> {
        store.sessions.value = store.sessions.value.map { if (it.id == sessionId) it.copy(model = model) else it }
        return Result.success(Unit)
    }

    override suspend fun shell(sessionId: String, command: String): Result<Unit> {
        delay(600)
        val now = nowMillis()
        val output = FakeSamples.shellOutput(command)
        store.transcripts[sessionId] = store.transcripts[sessionId].orEmpty() +
            Message.Shell("sh_$now", now, command, "completed", output, "0")
        events.emit(ServerEvent.TranscriptChanged(sessionId, "shell"))
        return Result.success(Unit)
    }

    override suspend fun inbox(sessionId: String): Result<List<QueuedPrompt>> =
        Result.success(store.inbox[sessionId].orEmpty())

    override suspend fun cancelQueued(sessionId: String, inboxId: String): Result<Unit> {
        delay(150)
        store.inbox[sessionId] = store.inbox[sessionId].orEmpty().filterNot { it.id == inboxId }
        events.emit(ServerEvent.InboxCancelled(sessionId, inboxId))
        return Result.success(Unit)
    }

    override suspend fun steerQueued(sessionId: String, inboxId: String): Result<Unit> {
        delay(150)
        val prompt = store.inbox[sessionId].orEmpty().firstOrNull { it.id == inboxId } ?: return Result.success(Unit)
        store.inbox[sessionId] = store.inbox[sessionId].orEmpty().filterNot { it.id == inboxId }
        events.emit(ServerEvent.InboxDelivered(sessionId, inboxId))
        return prompt(sessionId, prompt.text, PromptDelivery.Steer, emptyList())
    }

    override suspend fun forms(sessionId: String): Result<List<Form>> = Result.success(store.forms[sessionId].orEmpty())

    override suspend fun replyForm(sessionId: String, formId: String, answers: Map<String, FormAnswer>): Result<Unit> {
        delay(LATENCY)
        if (demo.onForm(formId, answers)) return Result.success(Unit)
        store.forms[sessionId] = store.forms[sessionId].orEmpty().filterNot { it.id == formId }
        events.emit(ServerEvent.FormsChanged(sessionId))
        return Result.success(Unit)
    }

    override suspend fun cancelForm(sessionId: String, formId: String): Result<Unit> = replyForm(sessionId, formId, mapOf("ls" to FormAnswer.Text("eza")))

    override suspend fun changes(sessionId: String, scope: ChangesScope): Result<List<FileDiff>> {
        delay(LATENCY)
        val directory = store.sessions.value.firstOrNull { it.id == sessionId }?.directory.orEmpty()
        val diffs = FakeSamples.diffs(directory)
        return Result.success(if (scope == ChangesScope.LastTurn) diffs.take(2) else diffs)
    }

    override suspend fun permissions(sessionId: String): Result<List<PermissionRequest>> =
        Result.success(store.permissions[sessionId].orEmpty())

    override suspend fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision, message: String?): Result<Unit> {
        delay(LATENCY)
        if (demo.onPermission(requestId, decision)) return Result.success(Unit)
        store.permissions[sessionId] = store.permissions[sessionId].orEmpty().filterNot { it.id == requestId }
        return Result.success(Unit)
    }
}

internal class FakeCatalog : CatalogRepository {
    override suspend fun agents(directory: String?): Result<List<Agent>> = Result.success(SampleData.agents)
    override suspend fun models(directory: String?): Result<List<ModelInfo>> = Result.success(SampleData.models)
    override suspend fun configuredModel(directory: String?): Result<ModelRef?> = Result.success(SampleData.sonnet)
    override suspend fun listFolders(path: String?): Result<FolderListing> {
        val directory = (path ?: "/home/dev").trimEnd('/').ifEmpty { "/" }
        val folders = when (directory) {
            "/" -> listOf("home")
            "/home" -> listOf("dev")
            "/home/dev" -> listOf("Documents", "projects", ".config")
            "/home/dev/projects" -> listOf("opencode-mobile", "scratch", "website")
            else -> emptyList()
        }
        val parent = if (directory == "/") null else directory.substringBeforeLast('/').ifEmpty { "/" }
        return Result.success(FolderListing(directory, parent, folders))
    }
}

internal class FakeDrafts : DraftRepository {
    private val drafts = mutableMapOf<String, String>()
    override fun load(sessionId: String): String = drafts[sessionId].orEmpty()
    override fun save(sessionId: String, text: String) {
        if (text.isBlank()) drafts -= sessionId else drafts[sessionId] = text
    }
}

internal class FakeRecentModels : RecentModelRepository {
    private var models = emptyList<ModelRef>()
    override fun recent(): List<ModelRef> = models
    override fun used(model: ModelRef) {
        models = (listOf(model) + models).distinctBy { it.key }
    }
}

internal class FakeFolderPreferences : FolderPreferences {
    private val hidden = mutableMapOf<String, Set<String>>()
    private val recent = mutableMapOf<String, List<String>>()
    override fun hiddenDirectories(serverId: String): Set<String> = hidden[serverId].orEmpty()
    override fun setDirectoryHidden(serverId: String, directory: String, hidden: Boolean) {
        val current = hiddenDirectories(serverId)
        this.hidden[serverId] = if (hidden) current + directory else current - directory
    }
    override fun recentFolders(serverId: String): List<String> = recent[serverId].orEmpty()
    override fun folderPicked(serverId: String, path: String) {
        recent[serverId] = (listOf(path) + recentFolders(serverId)).distinct().take(RECENT_FOLDERS)
    }
}

internal class FakeSettings : SettingsRepository {
    // Sample data is for screenshots and UI work: skip the notification explanation.
    private val _settings = MutableStateFlow(AppSettings(notificationsIntroShown = true))
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        _settings.value = transform(_settings.value)
    }
}

/** A terminal that echoes what is typed, like a shell without commands. */
internal class FakeTerminals : TerminalRepository {
    override suspend fun open(directory: String) = Result.success(TerminalInfo(id = "pty_fake", title = "Terminal 1", running = true, created = true))

    override suspend fun resize(directory: String, terminalId: String, columns: Int, rows: Int) = Result.success(Unit)

    override suspend fun close(directory: String, terminalId: String) = Result.success(Unit)

    override fun attach(directory: String, terminalId: String, input: Flow<ByteArray>, visible: Flow<Boolean>): Flow<TerminalUpdate> = flow {
        if (visible.firstOrNull { it } != true) return@flow
        emit(TerminalUpdate.Link(TerminalLink.Connected))
        emit(TerminalUpdate.Output("Demo terminal: input is echoed, commands are not executed.\r\n\u001b[32m~/${directory.substringAfterLast('/')}\u001b[0m $ "))
        input.collect { bytes -> emit(TerminalUpdate.Output(bytes.decodeToString().replace("\r", "\r\n$ "))) }
    }
}
