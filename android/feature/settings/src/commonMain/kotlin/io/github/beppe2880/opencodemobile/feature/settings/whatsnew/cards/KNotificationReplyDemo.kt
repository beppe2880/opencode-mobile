package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_finished
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_question
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_question_session
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_reply
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_reply_hint
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_reply_prompt
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_reply_sent
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_reply_session
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private val OPTIONS = listOf("SQLite", "Postgres", "MySQL")

/**
 * A finished session gets its next prompt from Reply on its notification; then a question is
 * answered by tapping one of the options shown as buttons.
 */
@Composable
internal fun NotificationReplyDemo(active: Boolean) {
    val c = OcTheme.colors
    val prompt = stringResource(Res.string.tips_k_notification_reply_prompt)
    var typing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf(true) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        typing = false
        text = ""
        sent = false
        question = true
        finger.hide()
    }) {
        typing = false
        text = ""
        sent = false
        question = false
        finger.hide()
        delay(900)
        finger.show(targets.center("reply") + Offset(60f, 160f))
        finger.moveTo(targets.center("reply"))
        finger.tap()
        typing = true
        finger.hide()
        delay(400)
        fType(prompt) { text = it }
        delay(300)
        finger.show(targets.center("send"))
        finger.tap()
        typing = false
        sent = true
        finger.hide()
        delay(1100)
        question = true
        delay(1300)
        finger.show(targets.center("option") + Offset(60f, 140f))
        finger.moveTo(targets.center("option"))
        finger.tap()
        question = false
        finger.hide()
        delay(2000)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.layer02)) {
        Column(Modifier.fillMaxSize().padding(OcSpacing.sm), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            FNotification(
                "OpenCode",
                stringResource(Res.string.tips_k_notification_reply_session),
                stringResource(if (sent) Res.string.tips_k_notification_reply_sent else Res.string.tips_k_notification_finished),
            ) {
                FVisible(!typing && !sent) {
                    Text(
                        stringResource(Res.string.tips_k_notification_reply),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textAccent,
                        modifier = Modifier.then(targets.target("reply")).padding(top = OcSpacing.xs),
                    )
                }
                FVisible(typing) { ReplyField(text, stringResource(Res.string.tips_k_notification_reply_hint), targets) }
            }
            AnimatedVisibility(
                question,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
            ) {
                FNotification(
                    "OpenCode",
                    stringResource(Res.string.tips_k_notification_question_session),
                    stringResource(Res.string.tips_k_notification_question),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.lg)) {
                        OPTIONS.forEachIndexed { index, option ->
                            Text(
                                option,
                                style = MaterialTheme.typography.labelLarge,
                                color = c.textAccent,
                                modifier = Modifier.then(if (index == 1) targets.target("option") else Modifier).padding(top = OcSpacing.xs),
                            )
                        }
                    }
                }
            }
        }
        finger.Draw()
    }
}

/** The inline reply field of the notification, with its send button. */
@Composable
private fun ReplyField(text: String, hint: String, targets: DemoTargets) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(top = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Text(
            text.ifEmpty { hint },
            style = MaterialTheme.typography.bodySmall,
            color = if (text.isEmpty()) c.textFaint else c.textBase,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(OcRadius.xl))
                .background(c.layer02)
                .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
        )
        Icon(
            Icons.AutoMirrored.Outlined.Send,
            contentDescription = null,
            tint = c.textAccent,
            modifier = Modifier.then(targets.target("send")).size(20.dp),
        )
    }
}
