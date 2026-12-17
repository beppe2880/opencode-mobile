package io.github.beppe2880.opencodemobile.core.network.mapping

import io.github.beppe2880.opencodemobile.api.models.PromptAgentAttachment
import io.github.beppe2880.opencodemobile.api.models.PromptInputFileAttachment
import io.github.beppe2880.opencodemobile.api.models.PromptInputSkillAttachment
import io.github.beppe2880.opencodemobile.api.models.PromptMention
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptReference

/**
 * Wire attachments for a prompt with [text]. A mentioned file keeps the position of its
 * `@path` in the text (dropped when the user deleted the mention after picking it).
 */
fun List<PromptAttachment>.toApi(text: String): List<PromptInputFileAttachment>? = mapNotNull { attachment ->
    val mention = attachment.mention?.let { token ->
        val start = text.indexOf(token).takeIf { it >= 0 } ?: return@mapNotNull null
        PromptMention(start = start.toDouble(), end = (start + token.length).toDouble(), text = token)
    }
    PromptInputFileAttachment(
        uri = attachment.uri,
        name = attachment.name,
        description = attachment.caption?.takeIf { it.isNotBlank() },
        mention = mention,
    )
}.takeIf { it.isNotEmpty() }

/** Agent references of a prompt with [text]; one whose mention was deleted is dropped. */
fun List<PromptReference>.agentsToApi(text: String): List<PromptAgentAttachment>? =
    filterIsInstance<PromptReference.Agent>()
        .mapNotNull { agent -> text.mentionOf(agent.mention)?.let { PromptAgentAttachment(name = agent.name, mention = it) } }
        .distinctBy { it.name }
        .takeIf { it.isNotEmpty() }

/** Skill references of a prompt with [text]; one whose mention was deleted is dropped. */
fun List<PromptReference>.skillsToApi(text: String): List<PromptInputSkillAttachment>? =
    filterIsInstance<PromptReference.Skill>()
        .mapNotNull { skill -> text.mentionOf(skill.mention)?.let { PromptInputSkillAttachment(id = skill.id, mention = it) } }
        .distinctBy { it.id }
        .takeIf { it.isNotEmpty() }

private fun String.mentionOf(token: String): PromptMention? {
    val start = indexOf(token).takeIf { it >= 0 } ?: return null
    return PromptMention(start = start.toDouble(), end = (start + token.length).toDouble(), text = token)
}
