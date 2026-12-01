package io.github.beppe2880.opencodemobile.core.domain

/** A web search provider the server can route queries through. */
data class WebSearchProviderOption(val id: String, val name: String)

/** One search hit. */
data class WebSearchHit(val title: String?, val url: String?, val snippet: String?)

data class WebSearchResults(val providerId: String?, val hits: List<WebSearchHit>)

interface WebsearchRepository {
    suspend fun providers(directory: String? = null): Result<List<WebSearchProviderOption>>
    suspend fun query(query: String, providerId: String? = null, directory: String? = null): Result<WebSearchResults>
}

/** A generated image or video file reference returned by the server. */
data class GeneratedFile(val id: String, val path: String, val mime: String?)

/** A server-side video job (`running`, `completed` or `error`). */
data class VideoJob(val id: String, val status: String, val path: String?, val error: String?)

data class GeneratedImages(val files: List<GeneratedFile>, val cost: Double?)

/** Server-side generation, the same endpoints behind the CLI's `generate` commands. */
interface GenerateRepository {
    /** [model] is `provider/model`; [aspect] values are `1:1`, `16:9`, `9:16`, `4:3`, `3:4`. */
    suspend fun image(
        model: String,
        prompt: String,
        count: Int? = null,
        aspect: String? = null,
    ): Result<GeneratedImages>

    suspend fun text(prompt: String, model: String? = null): Result<String>

    suspend fun video(model: String, prompt: String, aspect: String? = null, duration: Int? = null): Result<VideoJob>

    suspend fun videoStatus(id: String): Result<VideoJob>
}

/** A speech engine available on the server. */
data class ServerVoiceEngine(
    val model: String,
    val name: String,
    val engine: String,
    val provider: String,
    val transports: List<String>,
    val available: Boolean,
)

/** A negotiated realtime voice session; [transport] is the raw JSON transport descriptor. */
data class ServerVoiceSession(val transport: String)

interface VoiceServiceRepository {
    suspend fun models(): Result<List<ServerVoiceEngine>>
    suspend fun session(model: String?, transport: String): Result<ServerVoiceSession>
}
