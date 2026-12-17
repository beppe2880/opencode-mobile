package io.github.beppe2880.opencodemobile.core.domain

/** A skill the server can load into a prompt (`GET /api/skill`). */
data class Skill(val id: String, val name: String, val description: String? = null)

/**
 * Something a prompt names with `@`, other than a file (files are [PromptAttachment]s).
 * [mention] is its text inside the prompt; a reference whose mention was deleted is not sent.
 */
sealed interface PromptReference {
    val mention: String

    /** Sent as the server's agent reference: the prompt asks for this agent's help. */
    data class Agent(val name: String, override val mention: String) : PromptReference

    /** Sent as the server's skill reference: the server adds the skill's instructions. */
    data class Skill(val id: String, val name: String, override val mention: String) : PromptReference

    /**
     * Another session of the same server and folder. The server has no reference for sessions:
     * the chat writes its title and ID into the prompt text, never its messages, and repositories
     * ignore it.
     */
    data class Session(val id: String, val title: String, override val mention: String) : PromptReference
}
