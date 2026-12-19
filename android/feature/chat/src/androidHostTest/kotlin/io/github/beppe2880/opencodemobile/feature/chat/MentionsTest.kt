package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.Skill
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MentionsTest {

    private fun agent(name: String, description: String? = null) = Agent(name, name, description, AgentMode.Subagent, false, null)

    private fun session(id: String, title: String, updatedAt: Long) =
        Session(id, null, "p", title, "/repo", null, null, 0.0, TokenUsage(), null, 0, updatedAt, null)

    @Test
    fun `whole names beat prefixes, word starts, substrings and letters in order`() {
        val exact = MentionRanking.score("review", "review")!!
        val prefix = MentionRanking.score("rev", "review")!!
        val word = MentionRanking.score("rev", "code-review")!!
        val camel = MentionRanking.score("rev", "codeReview")!!
        val inside = MentionRanking.score("vie", "review")!!
        val letters = MentionRanking.score("rvw", "review")!!
        assertTrue(exact > prefix && prefix > word && word > inside && inside > letters)
        assertTrue(camel > inside)
        assertNull(MentionRanking.score("xyz", "review"))
        assertEquals(0, MentionRanking.score("", "anything"))
    }

    @Test
    fun `kinds are ordered by their best match and each is ranked`() {
        val ranked = MentionRanking.rank(
            query = "docs",
            filter = null,
            files = listOf("src/DocsScreen.kt", "docs/README.md"),
            agents = listOf(agent("docs"), agent("explore", "Reads docs and code")),
            skills = listOf(Skill("s1", "pdf")),
            sessions = listOf(session("ses_1", "Update the docs", 1)),
            recent = emptyList(),
        )
        assertEquals(
            listOf("agent:docs", "agent:explore", "file:src/DocsScreen.kt", "file:docs/README.md", "session:ses_1"),
            ranked.map { it.key },
        )
    }

    @Test
    fun `without a query recent choices come first and are not repeated`() {
        val ranked = MentionRanking.rank(
            query = "",
            filter = null,
            files = listOf("a.kt", "b.kt"),
            agents = listOf(agent("explore")),
            skills = emptyList(),
            sessions = listOf(session("old", "Old", 1), session("new", "New", 9)),
            recent = listOf("session:old", "file:gone/x.kt", "agent:missing"),
        )
        assertEquals(
            listOf("session:old", "file:gone/x.kt", "file:a.kt", "file:b.kt", "agent:explore", "session:new"),
            ranked.map { it.key },
        )
        assertEquals(listOf(true, true, false, false, false, false), ranked.map { it.recent })
    }

    @Test
    fun `recent choices rank higher and a filter shows only its kind with a larger limit`() {
        val agents = (1..40).map { agent("helper$it") }
        val ranked = MentionRanking.rank("helper", MentionKind.Agent, listOf("helper.kt"), agents, emptyList(), emptyList(), listOf("agent:helper33"))
        assertEquals(MentionRanking.FILTERED_LIMIT, ranked.size)
        assertEquals("agent:helper33", ranked.first().key)
        assertTrue(ranked.all { it is Suggestion.Agent })

        val all = MentionRanking.rank("helper", null, emptyList(), agents, emptyList(), emptyList(), emptyList())
        assertEquals(MentionRanking.GROUP_LIMIT, all.size)
    }

    @Test
    fun `sessions are added as their title and ID, agents and skills only when refused`() {
        val references = listOf(
            PromptReference.Session("ses_1", "Fix login", "@Fix login"),
            PromptReference.Agent("explore", "@explore"),
            PromptReference.Skill("skill_pdf", "pdf", "@pdf"),
        )
        assertEquals(
            "ask\n\n${ReferenceText.HEADER}\n- session \"Fix login\" (ses_1)",
            ReferenceText.append("ask", references, native = true),
        )
        assertEquals(
            "${ReferenceText.HEADER}\n- session \"Fix login\" (ses_1)\n- agent \"explore\"\n- skill \"pdf\" (skill_pdf)",
            ReferenceText.block(references, native = false),
        )
        assertEquals(references.drop(1), ReferenceText.nativeOnly(references, native = true))
        assertEquals("ask", ReferenceText.append("ask", references.drop(1), native = true))
    }

    @Test
    fun `a session mention is its title on one line and shortened`() {
        assertEquals("@Fix the login bug", sessionMention("  Fix the\nlogin   bug "))
        assertEquals(41, sessionMention("x".repeat(80)).length)
    }

    @Test
    fun `picking a reference replaces the mention being typed`() {
        assertEquals("ask @explore ", Completions.replaceMention("ask @exp", "@explore"))
        assertNull(Completions.replaceMention("no mention", "@explore"))
    }
}
