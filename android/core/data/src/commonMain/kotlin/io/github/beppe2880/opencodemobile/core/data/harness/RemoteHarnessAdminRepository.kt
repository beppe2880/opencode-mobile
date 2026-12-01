package io.github.beppe2880.opencodemobile.core.data.harness

import io.github.beppe2880.opencodemobile.api.models.JobInfo
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.HarnessAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.HarnessArtifact
import io.github.beppe2880.opencodemobile.core.domain.HarnessAutomation
import io.github.beppe2880.opencodemobile.core.domain.HarnessBudget
import io.github.beppe2880.opencodemobile.core.domain.HarnessJob
import io.github.beppe2880.opencodemobile.core.domain.HarnessMeter
import io.github.beppe2880.opencodemobile.core.domain.HarnessPlugin
import io.github.beppe2880.opencodemobile.core.domain.HarnessServerInfo
import io.github.beppe2880.opencodemobile.core.domain.HarnessUsageLimits
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess

internal class RemoteHarnessAdminRepository(
    private val clients: OpenCodeClients,
) : HarnessAdminRepository {

    override suspend fun serverInfo(): Result<HarnessServerInfo> = resultOf {
        val info = awaitBody { clients.active().server.serverInfo() }
        HarnessServerInfo(
            version = info.version,
            hostname = info.hostname,
            urls = info.urls,
            pid = info.pid,
            persistentPty = info.capabilities?.persistentPty,
        )
    }

    override suspend fun plugins(directory: String?): Result<List<HarnessPlugin>> = resultOf {
        awaitBody { clients.active().plugins.pluginList(locationDirectory = directory) }.data.map { plugin ->
            HarnessPlugin(
                id = plugin.id ?: plugin.source.toString(),
                source = plugin.source.toString(),
                state = plugin.state.toString(),
                server = plugin.features.server,
                tui = plugin.features.tui,
                rpc = plugin.features.rpc,
                gui = plugin.features.gui,
            )
        }
    }

    override suspend fun usageLimits(directory: String?): Result<HarnessUsageLimits?> = resultOf {
        val response = awaitBody { clients.active().usage.experimentalUsageLimits(locationDirectory = directory) }
        val info = response.data ?: return@resultOf null
        HarnessUsageLimits(
            workspaceName = info.workspace.name,
            rolling = info.go?.rolling?.let { HarnessMeter(it.percent, it.limited, it.resetsAt.toLong()) },
            weekly = info.go?.weekly?.let { HarnessMeter(it.percent, it.limited, it.resetsAt.toLong()) },
            monthly = info.go?.monthly?.let { HarnessMeter(it.percent, it.limited, it.resetsAt.toLong()) },
            budgets = info.budgets.map { budget ->
                HarnessBudget(
                    id = budget.id,
                    limitUsd = budget.limit,
                    spentUsd = budget.spent,
                    models = budget.models.map { it.name },
                )
            },
        )
    }

    override suspend fun automations(directory: String?): Result<List<HarnessAutomation>> = resultOf {
        awaitBody { clients.active().experimental.experimentalAutomationList(directory = directory) }
            .data.map { automation ->
                HarnessAutomation(
                    id = automation.id,
                    name = automation.name,
                    status = automation.status.value,
                    directory = automation.directory,
                    runCount = automation.runCount,
                    nextDueAt = automation.nextDueAt?.toLong(),
                    lastOutcome = automation.lastOutcome?.value,
                )
            }
    }

    override suspend fun jobs(sessionId: String?): Result<List<HarnessJob>> = resultOf {
        awaitBody { clients.active().experimental.experimentalJobList(sessionID = sessionId) }
            .data.mapNotNull { job ->
                when (job) {
                    is JobInfo.ShellWrapper -> HarnessJob(
                        id = job.value.id,
                        sessionId = job.value.sessionID,
                        kind = job.value.kind.value,
                        status = job.value.status.value,
                        title = job.value.title ?: job.value.command,
                    )
                    is JobInfo.SubagentWrapper -> HarnessJob(
                        id = job.value.id,
                        sessionId = job.value.sessionID,
                        kind = job.value.kind.value,
                        status = job.value.status.value,
                        title = job.value.title ?: job.value.description,
                    )
                    is JobInfo.ImageWrapper -> HarnessJob(
                        id = job.value.id,
                        sessionId = job.value.sessionID,
                        kind = job.value.kind.value,
                        status = job.value.status.value,
                        title = job.value.title ?: job.value.model,
                    )
                    is JobInfo.CodemodeWrapper -> HarnessJob(
                        id = job.value.id,
                        sessionId = job.value.sessionID,
                        kind = job.value.kind.value,
                        status = job.value.status.value,
                        title = job.value.title,
                    )
                }
            }
    }

    override suspend fun artifacts(sessionId: String?): Result<List<HarnessArtifact>> = resultOf {
        awaitBody { clients.active().experimental.experimentalArtifactsList(sessionID = sessionId) }
            .data.map { artifact ->
                HarnessArtifact(
                    id = artifact.id,
                    title = artifact.title,
                    provider = artifact.provider,
                    url = artifact.url,
                    sessionId = artifact.sessionID,
                )
            }
    }

    override suspend fun setAutomationPaused(id: String, paused: Boolean): Result<Unit> = resultOf {
        val api = clients.active().experimental
        awaitSuccess { if (paused) api.experimentalAutomationPause(id) else api.experimentalAutomationResume(id) }
    }
}
