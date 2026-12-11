package io.github.beppe2880.opencodemobile.notifications

import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.FormAnswer
import io.github.beppe2880.opencodemobile.core.domain.FormCondition
import io.github.beppe2880.opencodemobile.core.domain.FormField
import io.github.beppe2880.opencodemobile.core.domain.FormOption
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The behaviour behind the notification receivers: [NotificationActions] sends the reply or
 * answer, updates or reports the notification, and restarts the monitor on success.
 */
class NotificationActionsTest {

    private val chat = ActionFakeChat()
    private val notifier = ActionRecordingNotifier()
    private var monitorStarts = 0

    private fun actions() = NotificationActions(chat, notifier) { monitorStarts++ }

    @Test
    fun `reply sends the prompt, replaces the notification and restarts the monitor`() = runTest {
        actions().reply("ses_1", "Fix login", "Please retry")

        assertEquals(listOf("ses_1" to "Please retry"), chat.prompts)
        assertEquals(listOf("replySent ses_1 Fix login"), notifier.log)
        assertEquals(1, monitorStarts)
    }

    @Test
    fun `reply failure reports it and does not restart the monitor`() = runTest {
        chat.promptResult = Result.failure(IllegalStateException("offline"))

        actions().reply("ses_1", "Fix login", "Please retry")

        assertEquals(listOf("cancelFinished ses_1", "showReplyFailed ses_1"), notifier.log)
        assertEquals(0, monitorStarts)
    }

    @Test
    fun `form answer sends text with preset answers and drops fields hidden by conditions`() = runTest {
        chat.forms = listOf(singleChoiceForm())
        chat.formsResult = Result.success(chat.forms)

        actions().answerForm("ses_1", "frm_1", "lang", "go")

        assertEquals(1, chat.formReplies.size)
        val (session, form, answers) = chat.formReplies.single()
        assertEquals("ses_1", session)
        assertEquals("frm_1", form)
        assertEquals(
            mapOf(
                "hidden" to FormAnswer.Text("preset"),
                "extra" to FormAnswer.Text("keep"),
                "lang" to FormAnswer.Text("go"),
            ),
            answers,
        )
        assertEquals(1, monitorStarts)
    }

    @Test
    fun `form answer still sends the chosen value when the form is gone`() = runTest {
        chat.forms = emptyList()

        actions().answerForm("ses_1", "frm_1", "lang", "1")

        assertEquals(mapOf("lang" to FormAnswer.Text("1")), chat.formReplies.single().third)
        assertEquals(1, monitorStarts)
    }

    @Test
    fun `form answer failure reports it and does not restart the monitor`() = runTest {
        chat.forms = listOf(singleChoiceForm())
        chat.replyFormResult = Result.failure(IllegalStateException("rejected"))

        actions().answerForm("ses_1", "frm_1", "lang", "go")

        assertEquals(listOf("showReplyFailed frm_1"), notifier.log)
        assertEquals(0, monitorStarts)
    }

    @Test
    fun `permission answer sends the decision and restarts the monitor`() = runTest {
        actions().answerPermission("ses_1", "per_1", PermissionDecision.Once)

        assertEquals(listOf(Triple("ses_1", "per_1", PermissionDecision.Once)), chat.permissionReplies)
        assertEquals(1, monitorStarts)
    }

    private fun singleChoiceForm() = Form(
        id = "frm_1",
        sessionId = "ses_1",
        title = "Pick one",
        fields = listOf(
            FormField.Text(
                key = "lang",
                options = listOf(FormOption("python", "Python"), FormOption("go", "Go")),
            ),
            FormField.Text(key = "extra", default = "keep"),
            FormField.Text(
                key = "secret",
                default = "hidden by condition",
                conditions = listOf(FormCondition("lang", true, FormAnswer.Text("python"))),
            ),
        ),
        presetAnswers = mapOf("hidden" to FormAnswer.Text("preset")),
    )
}

private class ActionRecordingNotifier : MonitorNotifier {
    val log = mutableListOf<String>()
    override fun permission(sessionTitle: String, request: PermissionRequest) = Unit
    override fun question(sessionTitle: String, form: Form) = Unit
    override fun cancelAttention(id: String) = Unit
    override fun finished(sessionId: String, title: String, outcome: SessionOutcome) = Unit
    override fun cancelFinished(sessionId: String) { log += "cancelFinished $sessionId" }
    override fun replySent(sessionId: String, sessionTitle: String?) { log += "replySent $sessionId $sessionTitle" }
    override fun showReplyFailed(id: String) { log += "showReplyFailed $id" }
}

private class ActionFakeChat : ChatRepository {
    var promptResult: Result<Unit> = Result.success(Unit)
    var formsResult: Result<List<Form>> = Result.success(emptyList())
    var replyFormResult: Result<Unit> = Result.success(Unit)
    var forms: List<Form> = emptyList()
    val prompts = mutableListOf<Pair<String, String>>()
    val formReplies = mutableListOf<Triple<String, String, Map<String, FormAnswer>>>()
    val permissionReplies = mutableListOf<Triple<String, String, PermissionDecision>>()

    override suspend fun messages(sessionId: String, updatedAt: Long?, running: Boolean?) = Result.success(emptyList<Message>())

    override suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
    ): Result<Unit> {
        prompts += sessionId to text
        return promptResult
    }

    override suspend fun interrupt(sessionId: String) = Result.success(Unit)
    override suspend fun switchAgent(sessionId: String, agent: String) = Result.success(Unit)
    override suspend fun switchModel(sessionId: String, model: ModelRef) = Result.success(Unit)
    override suspend fun permissions(sessionId: String) = Result.success(emptyList<PermissionRequest>())

    override suspend fun replyPermission(
        sessionId: String,
        requestId: String,
        decision: PermissionDecision,
        message: String?,
    ): Result<Unit> {
        permissionReplies += Triple(sessionId, requestId, decision)
        return Result.success(Unit)
    }

    override suspend fun forms(sessionId: String) = formsResult

    override suspend fun replyForm(sessionId: String, formId: String, answers: Map<String, FormAnswer>): Result<Unit> {
        formReplies += Triple(sessionId, formId, answers)
        return replyFormResult
    }
}
