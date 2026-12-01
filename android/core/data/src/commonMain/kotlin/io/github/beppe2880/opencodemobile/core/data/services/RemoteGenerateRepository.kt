package io.github.beppe2880.opencodemobile.core.data.services

import io.github.beppe2880.opencodemobile.api.models.ExperimentalGenerateTextRequest
import io.github.beppe2880.opencodemobile.api.models.GenerateImageOutput
import io.github.beppe2880.opencodemobile.api.models.GenerateImageRequest
import io.github.beppe2880.opencodemobile.api.models.GenerateImageResolution
import io.github.beppe2880.opencodemobile.api.models.GenerateVideoAspect
import io.github.beppe2880.opencodemobile.api.models.GenerateVideoJob
import io.github.beppe2880.opencodemobile.api.models.GenerateVideoRequest
import io.github.beppe2880.opencodemobile.api.models.ModelRef
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.GenerateRepository
import io.github.beppe2880.opencodemobile.core.domain.GeneratedFile
import io.github.beppe2880.opencodemobile.core.domain.GeneratedImages
import io.github.beppe2880.opencodemobile.core.domain.VideoJob
import io.github.beppe2880.opencodemobile.core.network.awaitBody

internal class RemoteGenerateRepository(
    private val clients: OpenCodeClients,
) : GenerateRepository {

    override suspend fun image(model: String, prompt: String, count: Int?, aspect: String?): Result<GeneratedImages> = resultOf {
        val result = awaitBody {
            clients.active().generate.experimentalGenerateImage(
                GenerateImageRequest(
                    model = model.toApi(),
                    prompt = prompt,
                    n = count?.toLong(),
                    aspect = aspect,
                    resolution = GenerateImageResolution.StringValue("standard"),
                ),
            )
        }.data
        GeneratedImages(
            files = result.images.map { it.toDomain() },
            cost = result.cost,
        )
    }

    override suspend fun text(prompt: String, model: String?): Result<String> = resultOf {
        awaitBody {
            clients.active().generate.experimentalGenerateText(
                ExperimentalGenerateTextRequest(prompt = prompt, model = model?.toApi()),
            )
        }.data.text.orEmpty()
    }

    override suspend fun video(model: String, prompt: String, aspect: String?, duration: Int?): Result<VideoJob> = resultOf {
        val running = awaitBody {
            clients.active().generate.experimentalGenerateVideoCreate(
                GenerateVideoRequest(
                    model = model.toApi(),
                    prompt = prompt,
                    aspect = aspect?.let { GenerateVideoAspect.StringValue(it) },
                    duration = duration?.toLong(),
                ),
            )
        }.data
        VideoJob(id = running.id, status = running.status.value, path = null, error = null)
    }

    override suspend fun videoStatus(id: String): Result<VideoJob> = resultOf {
        awaitBody { clients.active().generate.experimentalGenerateVideoGet(id) }.data.toDomain()
    }

    private fun String.toApi(): ModelRef = ModelRef(
        providerID = substringBefore('/', missingDelimiterValue = "").ifEmpty { null },
        id = substringAfter('/', missingDelimiterValue = this),
    )

    private fun GenerateImageOutput.toDomain(): GeneratedFile = GeneratedFile(
        id = name ?: `data`.take(24),
        path = `data`,
        mime = mime,
    )

    private fun GenerateVideoJob.toDomain(): VideoJob = when (this) {
        is GenerateVideoJob.RunningWrapper -> VideoJob(value.id, value.status.value, path = null, error = null)
        is GenerateVideoJob.CompletedWrapper -> VideoJob(
            id = value.id,
            status = value.status.value,
            path = value.blobs.firstOrNull()?.id,
            error = null,
        )
        is GenerateVideoJob.ErrorWrapper -> VideoJob(
            id = value.id,
            status = value.status.value,
            path = null,
            error = value.error,
        )
    }
}
