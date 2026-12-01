package io.github.beppe2880.opencodemobile.core.domain

/** Server identity and capabilities, as returned by `GET /api/info`. */
data class HarnessServerInfo(
    val version: String,
    val hostname: String?,
    val urls: List<String>,
    val pid: Long,
    val persistentPty: Boolean?,
)

/** One plugin loaded by the OpenCode server. */
data class HarnessPlugin(
    val id: String,
    val source: String,
    val state: String,
    val server: Boolean?,
    val tui: Boolean?,
    val rpc: Boolean?,
    val gui: Boolean?,
)

/** A usage meter (rolling, weekly or monthly). */
data class HarnessMeter(
    val percent: Double,
    val limited: Boolean,
    val resetsAt: Long,
)

/** A budget line from the usage limits endpoint. */
data class HarnessBudget(
    val id: String,
    val limitUsd: Double,
    val spentUsd: Double,
    val models: List<String>,
)

/** Account and workspace usage limits, when the server exposes them. */
data class HarnessUsageLimits(
    val workspaceName: String?,
    val rolling: HarnessMeter?,
    val weekly: HarnessMeter?,
    val monthly: HarnessMeter?,
    val budgets: List<HarnessBudget>,
)

data class HarnessAutomation(
    val id: String,
    val name: String,
    val status: String,
    val directory: String,
    val runCount: Long,
    val nextDueAt: Long?,
    val lastOutcome: String?,
)

data class HarnessJob(
    val id: String,
    val sessionId: String,
    val kind: String,
    val status: String,
    val title: String?,
)

data class HarnessArtifact(
    val id: String,
    val title: String,
    val provider: String,
    val url: String,
    val sessionId: String?,
)

/** A plugin's GUI bundle, as served to a sandboxed WebView. */
data class PluginGui(val code: String, val revision: String, val options: Map<String, String>)

/** Management surface for the server, plugins, limits, automations, jobs and artifacts. */
interface HarnessAdminRepository {
    suspend fun serverInfo(): Result<HarnessServerInfo>
    suspend fun plugins(directory: String? = null): Result<List<HarnessPlugin>>
    suspend fun usageLimits(directory: String? = null): Result<HarnessUsageLimits?>
    suspend fun automations(directory: String? = null): Result<List<HarnessAutomation>>
    suspend fun jobs(sessionId: String? = null): Result<List<HarnessJob>>
    suspend fun artifacts(sessionId: String? = null): Result<List<HarnessArtifact>>
    suspend fun setAutomationPaused(id: String, paused: Boolean): Result<Unit>

    /** Checks the given plugin targets (or every plugin) for updates. */
    suspend fun checkPlugins(directory: String? = null, target: String? = null): Result<List<HarnessPlugin>> =
        Result.success(emptyList())

    /** Updates the given plugin targets. */
    suspend fun updatePlugins(directory: String? = null, targets: List<String>): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Plugin updates are not available"))

    suspend fun pluginGui(directory: String?, id: String): Result<PluginGui> =
        Result.failure(OpenCodeError.NotFound("Plugin GUI is not available"))

    /** Creates an automation from raw trigger/action JSON documents; returns its id. */
    suspend fun createAutomation(
        name: String,
        triggerJson: String,
        actionJson: String,
        sessionId: String? = null,
        directory: String? = null,
        expires: String? = null,
    ): Result<String> = Result.failure(OpenCodeError.NotFound("Automation editing is not available"))

    suspend fun deleteAutomation(id: String): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Automation editing is not available"))

    /** Stops a running job (video, codemode or background subagent). */
    suspend fun cancelJob(id: String): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Job cancellation is not available"))

    suspend fun createArtifact(
        title: String,
        files: Map<String, String>,
        provider: String? = null,
        sessionId: String? = null,
    ): Result<String> = Result.failure(OpenCodeError.NotFound("Artifact editing is not available"))

    suspend fun deleteArtifact(id: String): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Artifact editing is not available"))
}
