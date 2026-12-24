package io.github.beppe2880.opencodemobile.feature.files.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner

/** The player on black in both themes, as the system players draw their controls in white. */
@Composable
internal fun PlayerPane(
    reader: FileReader,
    name: String,
    audioOnly: Boolean,
    status: PlayerStatus,
    position: PlayerPosition,
    fullscreen: Boolean,
    onFullscreen: (Boolean) -> Unit,
    onStatus: (PlayerStatus) -> Unit,
    bottomPadding: Dp,
) {
    Box(Modifier.fillMaxSize().background(Color.Black).padding(bottom = if (fullscreen) 0.dp else bottomPadding).testTag("file_player")) {
        MediaPlayerView(reader, name, audioOnly, position, fullscreen, onFullscreen, onStatus, Modifier.fillMaxSize())
        if (audioOnly) {
            Icon(
                Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.align(BiasAlignment(0f, -0.5f)).size(96.dp),
            )
        }
        if (status == PlayerStatus.Loading) OcSpinner(Modifier.align(Alignment.Center).testTag("file_player_loading"), size = 28.dp)
    }
}
