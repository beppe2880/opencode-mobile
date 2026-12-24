package io.github.beppe2880.opencodemobile.feature.files.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.core.domain.FileReader

/** How far a player got with its file. */
enum class PlayerStatus {
    Loading,
    Ready,

    /** The device has no decoder for the format, or the file is damaged. */
    Unplayable,

    /** The file could not be read: the server is unreachable, or the file is gone. */
    ReadFailed,
}

/** Where a file was being played, kept when its player is rebuilt: after a rotation or a lost connection. */
internal class PlayerPosition(var millis: Long = 0, var playing: Boolean = true) {
    companion object {
        val Saver = listSaver<PlayerPosition, Any>(
            save = { listOf(it.millis, it.playing) },
            restore = { PlayerPosition(it[0] as Long, it[1] as Boolean) },
        )
    }
}

/**
 * The system player for a video or an audio file ([audioOnly]), with its own controls, reading
 * [reader] in pieces as it plays, from [position]. It takes the audio focus while playing, pauses
 * when the app goes to the background and stops when it leaves the composition. [onFullscreen] asks
 * for the whole window; it is not called where the system player has a full screen of its own.
 */
@Composable
internal expect fun MediaPlayerView(
    reader: FileReader,
    name: String,
    audioOnly: Boolean,
    position: PlayerPosition,
    fullscreen: Boolean,
    onFullscreen: (Boolean) -> Unit,
    onStatus: (PlayerStatus) -> Unit,
    modifier: Modifier = Modifier,
)

/** Bytes asked for at once: few requests on a slow network, little memory. */
internal const val PLAYER_CHUNK_BYTES = 1024 * 1024
