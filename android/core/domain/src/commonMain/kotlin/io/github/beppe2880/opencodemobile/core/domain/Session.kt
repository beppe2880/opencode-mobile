package io.github.beppe2880.opencodemobile.core.domain

/** [variant] is the reasoning level (`low`, `high`, …); null means the model's default. */
data class ModelRef(
    val id: String,
    val providerId: String,
    val variant: String? = null,
) {
    /** Identifies the model regardless of [variant]. */
    val key: String get() = "$providerId/$id"
}

/** Models of the most recently updated sessions, newest first, one entry per model. */
fun List<Session>.recentModels(limit: Int = RECENT_MODELS): List<ModelRef> =
    sortedByDescending { it.updatedAt }.mapNotNull { it.model }.distinctBy { it.key }.take(limit)

/** Models kept; [AppSettings.recentModels] says how many are shown. */
const val RECENT_MODELS = 20

/**
 * The model a new chat starts with when none was picked, in OpenCode Desktop's order: the
 * agent's configured model, the global [configured] one, then the most recently used model;
 * each only when it is [available]. Null lets the server choose its own fallback.
 */
fun newChatModel(agent: Agent?, configured: ModelRef?, available: List<ModelInfo>, recent: List<ModelRef>): ModelRef? {
    val keys = available.mapTo(HashSet()) { it.ref.key }
    return (listOfNotNull(agent?.model, configured) + recent).firstOrNull { it.key in keys }
}

/** The agent a new chat starts with when none was picked: `build`, else the first one. */
fun List<Agent>.newChatAgent(): Agent? = firstOrNull { it.id == "build" } ?: firstOrNull()

data class TokenUsage(
    val input: Long = 0,
    val output: Long = 0,
    val reasoning: Long = 0,
    val cacheRead: Long = 0,
    val cacheWrite: Long = 0,
) {
    val total: Long get() = input + output + reasoning + cacheRead + cacheWrite

    operator fun plus(other: TokenUsage) = TokenUsage(
        input + other.input,
        output + other.output,
        reasoning + other.reasoning,
        cacheRead + other.cacheRead,
        cacheWrite + other.cacheWrite,
    )
}

/** Activity and spending of every session in a time range, as the server counts them. */
data class UsageStats(
    val sessions: Long,
    val subagents: Long,
    val prompts: Long,
    val steps: Long,
    val cost: Double,
    val tokens: TokenUsage,
    val activeDays: Long,
    val streak: Long,
    /** Steps per local day (`yyyy-MM-dd`), oldest first. */
    val activity: List<DailyActivity>,
    /** One entry per model (variants merged), most expensive first. */
    val models: List<ModelUsage>,
)

data class DailyActivity(val date: String, val steps: Long)

data class ModelUsage(val model: ModelRef, val steps: Long, val cost: Double, val tokens: TokenUsage)

enum class SessionOutcome { Succeeded, Failed, Interrupted }

data class Session(
    val id: String,
    val parentId: String?,
    val projectId: String,
    val title: String,
    val directory: String,
    val agent: String?,
    val model: ModelRef?,
    val cost: Double,
    val tokens: TokenUsage,
    val outcome: SessionOutcome?,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long?,
    /** When the latest turn ended (the server's idle watermark); null before the first turn ends. */
    val idleAt: Long? = null,
    /** The idle watermark a client last reported as viewed; null when no client ever viewed it. */
    val viewedAt: Long? = null,
    /** First message of a staged revert: it and everything after are hidden until committed or cleared. */
    val revertMessageId: String? = null,
) {
    /**
     * The latest turn ended after the idle transition any client last viewed, or no client viewed
     * one: the row shows an unread dot. A session without an idle (never finished, or running its
     * first turn) is read. Like the desktop app, it is the root session that carries this state.
     */
    val isUnread: Boolean
        get() = idleAt != null && (viewedAt == null || idleAt > viewedAt)

    /** Last path segment of the working directory, used as a compact project label. */
    val directoryName: String
        get() = directory.trimEnd('/').substringAfterLast('/').ifEmpty { "/" }
}

data class Project(
    val id: String,
    val directory: String,
    val name: String?,
    val vcs: String?,
    val updatedAt: Long,
    val icon: ProjectIcon? = null,
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() }
            ?: directory.trimEnd('/').substringAfterLast('/').ifEmpty { "/" }
}

/** How the server pictures a project: an [image] as a `data:` URL, and the [color] chosen for its initial. */
data class ProjectIcon(val image: String? = null, val color: String? = null) {
    companion object {
        /**
         * The icon chosen by the user ([override]) or else the one the server found ([url]). Only images
         * that come with the answer count: nothing is downloaded, and beyond [MAX_LENGTH] they are left out.
         */
        fun of(url: String?, override: String?, color: String?): ProjectIcon? {
            val image = (override?.takeIf { it.isNotBlank() } ?: url)
                ?.takeIf { it.length <= MAX_LENGTH && it.startsWith("data:image/", ignoreCase = true) }
            val tint = color?.takeIf { it.isNotBlank() }
            return if (image == null && tint == null) null else ProjectIcon(image, tint)
        }

        /** Twice what OpenCode allows for the icons it finds. */
        const val MAX_LENGTH = 128 * 1024
    }
}

data class Agent(
    val id: String,
    val name: String,
    val description: String?,
    val mode: AgentMode,
    val hidden: Boolean,
    val color: String?,
    /** The model configured for this agent on the server; null uses the session's or the default one. */
    val model: ModelRef? = null,
)

enum class AgentMode { Primary, Subagent, All }

data class ModelInfo(
    val ref: ModelRef,
    val name: String,
    val providerId: String,
    val family: String?,
    val contextLimit: Long,
    val supportsImages: Boolean,
    val variants: List<String>,
    val releasedAt: Long,
    val enabled: Boolean,
    val status: String,
    /** Display name of the provider, e.g. "Anthropic"; falls back to [providerId]. */
    val providerName: String = providerId,
)
