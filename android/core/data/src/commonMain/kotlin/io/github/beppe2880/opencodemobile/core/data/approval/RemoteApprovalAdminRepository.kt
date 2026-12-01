package io.github.beppe2880.opencodemobile.core.data.approval

import io.github.beppe2880.opencodemobile.api.models.PermissionSavedUpdateRequest
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.ApprovalAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.PendingPermission
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.SavedPermission
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess

internal class RemoteApprovalAdminRepository(
    private val clients: OpenCodeClients,
) : ApprovalAdminRepository {

    override suspend fun pending(directory: String?): Result<List<PendingPermission>> = resultOf {
        awaitBody { clients.active().permissions.permissionRequestList(locationDirectory = directory) }
            .data.map { request ->
                PendingPermission(
                    sessionId = request.sessionID,
                    request = PermissionRequest(
                        id = request.id,
                        sessionId = request.sessionID,
                        action = request.action,
                        resources = request.resources,
                        message = request.message,
                        canSave = !request.save.isNullOrEmpty(),
                    ),
                )
            }
    }

    override suspend fun saved(projectId: String?): Result<List<SavedPermission>> = resultOf {
        awaitBody { clients.active().permissions.permissionSavedList(projectID = projectId) }.data.map { saved ->
            SavedPermission(
                id = saved.id.orEmpty(),
                projectId = saved.projectID,
                action = saved.action.orEmpty(),
                resource = saved.resource.orEmpty(),
                createdAt = saved.time.created.toLong(),
            )
        }
    }

    override suspend fun removeSaved(id: String): Result<Unit> = resultOf {
        awaitSuccess { clients.active().permissions.permissionSavedRemove(id) }
    }

    override suspend fun updateSaved(id: String, action: String?, resource: String?): Result<Unit> = resultOf {
        awaitSuccess {
            clients.active().permissions.permissionSavedUpdate(
                id,
                PermissionSavedUpdateRequest(action = action, resource = resource),
            )
        }
    }
}
