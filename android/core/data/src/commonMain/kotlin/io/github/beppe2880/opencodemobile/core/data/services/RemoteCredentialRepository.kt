package io.github.beppe2880.opencodemobile.core.data.services

import io.github.beppe2880.opencodemobile.api.models.CredentialCreateInput
import io.github.beppe2880.opencodemobile.api.models.CredentialKey
import io.github.beppe2880.opencodemobile.api.models.CredentialUpdateRequest
import io.github.beppe2880.opencodemobile.api.models.CredentialValue
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.CredentialRepository
import io.github.beppe2880.opencodemobile.core.domain.CredentialSummary
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess

internal class RemoteCredentialRepository(
    private val clients: OpenCodeClients,
) : CredentialRepository {

    override suspend fun list(): Result<List<CredentialSummary>> = resultOf {
        awaitBody { clients.active().credentials.credentialList() }.data.map { entry ->
            CredentialSummary(
                id = entry.id.orEmpty(),
                integrationId = entry.integrationID,
                label = entry.label,
                active = entry.active,
                kind = kindOf(entry.`value`),
            )
        }
    }

    override suspend fun remove(id: String): Result<Unit> = resultOf {
        awaitSuccess { clients.active().credentials.credentialRemove(id) }
    }

    override suspend fun activate(id: String): Result<Unit> = resultOf {
        awaitSuccess { clients.active().credentials.credentialActivate(id) }
    }

    override suspend fun updateLabel(id: String, label: String): Result<Unit> = resultOf {
        awaitSuccess {
            clients.active().credentials.credentialUpdate(id, CredentialUpdateRequest(label = label))
        }
    }

    override suspend fun createKey(integrationId: String, key: String, label: String?): Result<String> = resultOf {
        val value = CredentialValue.KeyWrapper(
            CredentialKey(type = CredentialKey.Type.KEY, key = key),
        )
        awaitBody {
            clients.active().credentials.credentialCreate(
                CredentialCreateInput(integrationID = integrationId, `value` = value, label = label),
            )
        }.data.id.orEmpty()
    }

    private fun kindOf(value: CredentialValue): String = when (value) {
        is CredentialValue.KeyWrapper -> "key"
        is CredentialValue.OauthWrapper -> "oauth"
        is CredentialValue.ExternalWrapper -> "external"
    }
}
