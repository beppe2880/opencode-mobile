package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The text a Question row shows next to its title: the answers given, else the questions. */
class QuestionToolTest {

    private val color = """{"header":"Pick a color","question":"Which color should I write into a.txt?","options":""" +
        """[{"label":"Red","description":"Write 'red' into a.txt"},{"label":"Blue","description":"Write 'blue' into a.txt"}]}"""
    private val size = """{"question":"Which size?","header":"Size","options":[{"label":"Small","description":"S"}],"multiple":true}"""

    private fun shown(
        input: String,
        answers: String? = null,
        status: ToolStatus = ToolStatus.Completed,
        error: String? = null,
    ): String? {
        val metadata = answers?.let { mapOf("answers" to it, "truncated" to "false") }.orEmpty()
        val tool = Part.Tool("c1", "question", status, input, error = error, metadata = metadata)
        val message = Message.Assistant("a1", 1, "build", ModelRef("m", "p"), listOf(tool))
        return searchTexts(message, showReasoning = true, directory = "/work")
            .firstOrNull { it.first.field == SearchField.ToolArgument }?.second
    }

    @Test
    fun theAnswerIsShownOnceGiven() {
        assertEquals("Blue", shown("""{"questions":[$color]}""", """[["Blue"]]"""))
    }

    @Test
    fun theQuestionIsShownWhileItWaits() {
        assertEquals("Which color should I write into a.txt?", shown("""{"questions":[$color]}""", status = ToolStatus.Running))
        assertEquals("Which color should I write into a.txt? · Which size?", shown("""{"questions":[$color,$size]}""", status = ToolStatus.Running))
    }

    @Test
    fun aDismissedQuestionShowsTheQuestion() {
        val dismissed = "The user dismissed this question"
        assertEquals("Which size?", shown("""{"questions":[$size]}""", status = ToolStatus.Error, error = dismissed))
    }

    @Test
    fun severalChoicesAndSeveralQuestionsAreAllShown() {
        assertEquals("Blue · Small, Large", shown("""{"questions":[$color,$size]}""", """[["Blue"],["Small","Large"]]"""))
        // A question left without an answer adds nothing; with none answered the questions show.
        assertEquals("Small", shown("""{"questions":[$color,$size]}""", """[[],["Small"]]"""))
        assertEquals("Which size?", shown("""{"questions":[$size]}""", "[[]]"))
    }

    @Test
    fun aTypedAnswerIsShownOnOneLineAsWritten() {
        assertEquals(
            """Use "teal", [not] blue, C:\tmp then stop""",
            shown("""{"questions":[$color]}""", """[["Use \"teal\", [not] blue, C:\\tmp\nthen stop"]]"""),
        )
    }

    @Test
    fun partialInputShowsWhatArrived() {
        assertNull(shown("""{"questions":[{"header":"Pick""", status = ToolStatus.Streaming))
        assertEquals("Which co", shown("""{"questions":[{"header":"Pick a color","question":"Which co""", status = ToolStatus.Streaming))
    }

    @Test
    fun anOptionNamedLikeAFieldIsNotAQuestion() {
        val input = """{"questions":[{"question":"Which key?","options":[{"label":"question","description":"Say \"question\": \"x\""}]}]}"""
        assertEquals("Which key?", shown(input, status = ToolStatus.Running))
    }
}
