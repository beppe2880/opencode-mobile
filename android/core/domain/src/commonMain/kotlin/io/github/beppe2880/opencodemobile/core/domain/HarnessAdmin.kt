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

/** Management surface for the server, plugins, limits, automations, jobs and artifacts. */
interface HarnessAdminRepository {
    suspend fun serverInfo(): Result<HarnessServerInfo>
    suspend fun plugins(directory: String? = null): Result<List<HarnessPlugin>>
    suspend fun usageLimits(directory: String? = null): Result<HarnessUsageLimits?>
    suspend fun automations(directory: String? = null): Result<List<HarnessAutomation>>
    suspend fun jobs(sessionId: String? = null): Result<List<HarnessJob>>
    suspend fun artifacts(sessionId: String? = null): Result<List<HarnessArtifact>>
    suspend fun setAutomationPaused(id: String, paused: Boolean): Result<Unit>
}
