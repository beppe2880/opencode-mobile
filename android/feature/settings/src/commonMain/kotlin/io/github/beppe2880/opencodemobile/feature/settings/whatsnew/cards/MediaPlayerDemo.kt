package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_screen
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private enum class PlayerStage { Media, Player, Fullscreen }

private val recording = Brush.linearGradient(listOf(Color(0xFF30475E), Color(0xFF8EC5FC)))
private val otherRecording = Brush.linearGradient(listOf(Color(0xFFF6D365), Color(0xFFFDA085)))

/** A screen recording among the media of a chat, tapped: it plays in the app, then fills the screen. */
@Composable
internal fun MediaPlayerDemo(active: Boolean) {
    var stage by remember { mutableStateOf(PlayerStage.Player) }
    var played by remember { mutableFloatStateOf(0.4f) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    suspend fun play(until: Float) {
        while (played < until) {
            delay(50)
            played += 0.006f
        }
    }
    DemoLoop(active, finalFrame = {
        stage = PlayerStage.Player
        played = 0.4f
        finger.hide()
    }) {
        stage = PlayerStage.Media
        played = 0f
        delay(1200)
        finger.show(targets.center("video") + Offset(0f, 120f))
        finger.moveTo(targets.center("video"))
        finger.tap()
        stage = PlayerStage.Player
        play(until = 0.25f)
        finger.moveTo(targets.center("fullscreen"))
        finger.tap()
        stage = PlayerStage.Fullscreen
        finger.hide()
        play(until = 0.6f)
    }
    Box(Modifier.fillMaxSize().then(targets.root())) {
        AnimatedContent(stage, transitionSpec = { fadeIn() togetherWith fadeOut() }) { shown ->
            Column(Modifier.fillMaxSize().background(OcTheme.colors.bgBase)) {
                when (shown) {
                    PlayerStage.Media -> {
                        DemoTopBar(stringResource(Res.string.tips_media_screen))
                        Row(Modifier.fillMaxWidth().padding(OcSpacing.md), horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                            RecordingTile(recording, "checkout.mp4", Modifier.weight(1f).then(targets.target("video")))
                            RecordingTile(otherRecording, "login.mp4", Modifier.weight(1f))
                        }
                    }
                    PlayerStage.Player -> {
                        DemoTopBar("checkout.mp4", subtitle = "24 MB")
                        DemoPlayer(played, targets, Modifier.weight(1f))
                    }
                    PlayerStage.Fullscreen -> DemoPlayer(played, targets, Modifier.weight(1f), fullscreen = true)
                }
            }
        }
        finger.Draw()
    }
}

@Composable
private fun RecordingTile(picture: Brush, name: String, modifier: Modifier) {
    Box(modifier.aspectRatio(1.4f).clip(RoundedCornerShape(OcRadius.md)).background(picture), contentAlignment = Alignment.Center) {
        Icon(Icons.Outlined.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
        Text(name, Modifier.align(Alignment.BottomStart).padding(OcSpacing.sm), style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun DemoPlayer(played: Float, targets: DemoTargets, modifier: Modifier, fullscreen: Boolean = false) {
    Box(modifier.fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
        Box(if (fullscreen) Modifier.fillMaxSize().background(recording) else Modifier.fillMaxWidth(0.8f).aspectRatio(16f / 9f, true).background(recording))
        Icon(Icons.Outlined.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f))) {
                Box(Modifier.fillMaxWidth(played.coerceIn(0f, 1f)).fillMaxHeight().background(Color.White))
            }
            Icon(Icons.Outlined.Fullscreen, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp).then(targets.target("fullscreen")))
        }
    }
}
