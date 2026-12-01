package io.github.beppe2880.opencodemobile.core.domain

/** A stored "always allow" rule: when [action] matches [resource], the server auto-approves. */
data class SavedPermission(
    val id: String,
    val projectId: String?,
    val action: String,
    val resource: String,
    val createdAt: Long,
)

/** Server-wide permission inbox and the saved-rule store, as used by the CLI's approvals flow. */
interface ApprovalAdminRepository {
    /** Every pending request on the server, across sessions. */
    suspend fun pending(directory: String? = null): Result<List<PendingPermission>>

    suspend fun saved(projectId: String? = null): Result<List<SavedPermission>>
    suspend fun removeSaved(id: String): Result<Unit>
    suspend fun updateSaved(id: String, action: String?, resource: String?): Result<Unit>
}

/** A pending request plus the session title when the caller had it. */
data class PendingPermission(
    val sessionId: String,
    val request: PermissionRequest,
)
