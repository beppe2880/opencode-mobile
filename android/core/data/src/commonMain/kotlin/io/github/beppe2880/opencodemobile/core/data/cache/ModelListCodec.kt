package io.github.beppe2880.opencodemobile.core.data.cache

import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Persisted JSON schema of the enabled models of a folder, in the server's order. Only what the
 * picker shows is named here: provider settings, headers and API keys must never be added.
 */
internal object ModelListCodec {

    @Serializable
    private data class StoredModel(
        val id: String,
        val providerId: String,
        val providerName: String,
        val name: String,
        val family: String? = null,
        val contextLimit: Long = 0,
        val images: Boolean = false,
        val variants: List<String> = emptyList(),
        val releasedAt: Long = 0,
        val status: String = "",
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(StoredModel.serializer())

    fun encode(models: List<ModelInfo>): String = json.encodeToString(
        serializer,
        models.map {
            StoredModel(
                id = it.ref.id,
                providerId = it.providerId,
                providerName = it.providerName,
                name = it.name,
                family = it.family,
                contextLimit = it.contextLimit,
                images = it.supportsImages,
                variants = it.variants,
                releasedAt = it.releasedAt,
                status = it.status,
            )
        },
    )

    /** Null when [raw] is not a stored list. */
    fun decode(raw: String): List<ModelInfo>? = try {
        json.decodeFromString(serializer, raw).map {
            ModelInfo(
                ref = ModelRef(it.id, it.providerId),
                name = it.name,
                providerId = it.providerId,
                family = it.family,
                contextLimit = it.contextLimit,
                supportsImages = it.images,
                variants = it.variants,
                releasedAt = it.releasedAt,
                enabled = true,
                status = it.status,
                providerName = it.providerName,
            )
        }
    } catch (_: IllegalArgumentException) {
        null
    }
}
