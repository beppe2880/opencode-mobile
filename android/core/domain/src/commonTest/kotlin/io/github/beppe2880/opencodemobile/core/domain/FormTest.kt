package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FormTest {

    private val options = listOf(FormOption("a", "A"), FormOption("b", "B"))

    @Test
    fun aQuestionWithOnlyOptionalFieldsNeedsAnAnswer() {
        val form = Form("f1", "s1", "Pick one", listOf(FormField.Text("choice", options = options)))

        assertFalse(form.isComplete(emptyMap()))
        assertFalse(form.isComplete(mapOf("choice" to FormAnswer.Text(" "))))
        assertTrue(form.isComplete(mapOf("choice" to FormAnswer.Text("a"))))
    }

    @Test
    fun anEmptyMultiSelectIsNotAnAnswer() {
        val form = Form("f1", "s1", "Pick some", listOf(FormField.MultiSelect("picks", options = options)))

        assertFalse(form.isComplete(mapOf("picks" to FormAnswer.Choices(emptyList()))))
        assertTrue(form.isComplete(mapOf("picks" to FormAnswer.Choices(listOf("b")))))
    }

    @Test
    fun aDefaultCountsAsAnAnswer() {
        val form = Form("f1", "s1", "Run tests?", listOf(FormField.Toggle("tests", default = true)))

        assertTrue(form.isComplete(form.initialAnswers()))
    }

    @Test
    fun presetsAndHiddenFieldsDoNotCountAsAnAnswer() {
        val form = Form(
            id = "f1",
            sessionId = "s1",
            title = "Why?",
            fields = listOf(
                FormField.Text("choice", options = options),
                FormField.Text("why", conditions = listOf(FormCondition("choice", equals = true, value = FormAnswer.Text("b")))),
            ),
            presetAnswers = mapOf("source" to FormAnswer.Text("mobile")),
        )

        assertFalse(form.isComplete(form.presetAnswers + ("why" to FormAnswer.Text("hidden"))))
    }

    @Test
    fun requiredFieldsStillNeedTheirOwnAnswer() {
        val form = Form(
            id = "f1",
            sessionId = "s1",
            title = "Two questions",
            fields = listOf(FormField.Text("name", required = true), FormField.Text("note")),
        )

        assertFalse(form.isComplete(mapOf("note" to FormAnswer.Text("hi"))))
        assertTrue(form.isComplete(mapOf("name" to FormAnswer.Text("x"))))
    }

    @Test
    fun aFormWithOnlyALinkCanBeSent() {
        val form = Form("f1", "s1", "Sign in", listOf(FormField.External("link", url = "https://example.com")))

        assertTrue(form.isComplete(emptyMap()))
    }
}
