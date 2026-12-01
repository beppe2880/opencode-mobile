package io.github.beppe2880.opencodemobile.core.domain

/** A stored server credential; [kind] is the union discriminator (`key`, `oauth`, `external`). */
data class CredentialSummary(
    val id: String,
    val integrationId: String?,
    val label: String,
    val active: Boolean,
    val kind: String,
)

/** Credential management as the CLI exposes it under `credential`. */
interface CredentialRepository {
    suspend fun list(): Result<List<CredentialSummary>>
    suspend fun remove(id: String): Result<Unit>
    suspend fun activate(id: String): Result<Unit>
    suspend fun updateLabel(id: String, label: String): Result<Unit>

    /** Stores a key credential for [integrationId]; returns the new credential id. */
    suspend fun createKey(integrationId: String, key: String, label: String? = null): Result<String>
}
