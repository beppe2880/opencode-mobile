package io.github.beppe2880.opencodemobile.feature.files.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import io.github.beppe2880.opencodemobile.core.domain.FileReader

@OptIn(UnstableApi::class)
@Composable
internal actual fun MediaPlayerView(
    reader: FileReader,
    name: String,
    audioOnly: Boolean,
    position: PlayerPosition,
    fullscreen: Boolean,
    onFullscreen: (Boolean) -> Unit,
    onStatus: (PlayerStatus) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val currentOnStatus by rememberUpdatedState(onStatus)
    val currentOnFullscreen by rememberUpdatedState(onFullscreen)
    var landscape by remember { mutableStateOf(false) }
    val player = remember(reader) {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(if (audioOnly) C.AUDIO_CONTENT_TYPE_MUSIC else C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) currentOnStatus(PlayerStatus.Ready)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                landscape = videoSize.width > videoSize.height
            }

            override fun onPlayerError(error: PlaybackException) = currentOnStatus(statusOf(error))
        }
        player.addListener(listener)
        currentOnStatus(PlayerStatus.Loading)
        val item = MediaItem.Builder().setUri(Uri.fromParts("reader", name, null)).build()
        player.setMediaSource(ProgressiveMediaSource.Factory(ReaderDataSource.Factory(reader)).createMediaSource(item), position.millis)
        player.playWhenReady = position.playing
        player.prepare()
        onDispose {
            position.keep(player)
            player.removeListener(listener)
            player.release()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        // Leaving the app pauses; a rotation goes on playing.
        if (context.activity()?.isChangingConfigurations != true) player.pause()
        position.keep(player)
    }
    FullscreenWindow(fullscreen, landscape)
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setShowPreviousButton(false)
                setShowNextButton(false)
                setShutterBackgroundColor(Color.TRANSPARENT)
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                if (audioOnly) {
                    // Nothing to watch: the controls stay.
                    controllerShowTimeoutMs = 0
                    controllerHideOnTouch = false
                } else {
                    setFullscreenButtonClickListener { currentOnFullscreen(it) }
                }
            }
        },
        update = { view ->
            view.player = player
            view.keepScreenOn = !audioOnly
            if (audioOnly) view.showController() else view.setFullscreenButtonState(fullscreen)
        },
        onRelease = { it.player = null },
        modifier = modifier,
    )
}

private fun PlayerPosition.keep(player: Player) {
    millis = player.currentPosition
    playing = player.playWhenReady
}

/** Hides the system bars while [fullscreen], turning the phone for a [landscape] video. */
@Composable
private fun FullscreenWindow(fullscreen: Boolean, landscape: Boolean) {
    val view = LocalView.current
    val activity = LocalContext.current.activity() ?: return
    DisposableEffect(fullscreen) {
        val bars = WindowCompat.getInsetsController(activity.window, view)
        if (fullscreen) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { if (fullscreen) bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
    LaunchedEffect(fullscreen, landscape) {
        if (fullscreen && landscape) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    DisposableEffect(fullscreen) {
        onDispose {
            if (fullscreen && !activity.isChangingConfigurations) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** Errors of reading (2xxx) are about the server; the others about the file or this device. */
internal fun statusOf(error: PlaybackException): PlayerStatus = when (error.errorCode) {
    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE -> PlayerStatus.Unplayable
    in 2000..2999 -> PlayerStatus.ReadFailed
    else -> PlayerStatus.Unplayable
}
