@file:OptIn(ExperimentalForeignApi::class)

package io.github.beppe2880.opencodemobile.feature.files.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitViewController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.currentTime
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.rate
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.resourceLoader
import platform.AVFoundation.seekToTime
import platform.AVKit.AVPlayerViewController
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSURL
import platform.darwin.dispatch_get_main_queue
import kotlin.time.Duration.Companion.milliseconds

/** AVKit's player brings its own full screen, so [fullscreen] and [onFullscreen] are not used. */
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
    val currentOnStatus by rememberUpdatedState(onStatus)
    val playback = remember(reader) { Playback(reader, name, position) }
    DisposableEffect(playback) {
        playback.start()
        onDispose { playback.stop() }
    }
    LaunchedEffect(playback) {
        var last: PlayerStatus? = null
        while (true) {
            val status = playback.status()
            if (status != last) currentOnStatus(status)
            last = status
            delay(STATUS_INTERVAL)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playback.player.pause() }
    UIKitViewController(
        factory = { playback.controller },
        modifier = modifier,
        properties = UIKitInteropProperties(
            // Touches and VoiceOver go straight to AVKit's own controls.
            interactionMode = UIKitInteropInteractionMode.NonCooperative,
            isNativeAccessibilityEnabled = true,
        ),
    )
}

/** The player of one file with its audio session; the asset keeps its loader only weakly. */
private class Playback(reader: FileReader, name: String, private val position: PlayerPosition) {
    private val loader = ReaderResourceLoader(reader, name)
    private val asset = AVURLAsset(uRL = NSURL(string = "ocm-reader://file"), options = null).apply {
        resourceLoader.setDelegate(loader, queue = dispatch_get_main_queue())
    }
    private val item = AVPlayerItem(asset = asset)
    val player = AVPlayer(playerItem = item)
    val controller = AVPlayerViewController().apply {
        player = this@Playback.player
        allowsPictureInPicturePlayback = false
    }

    fun status(): PlayerStatus = when (item.status) {
        AVPlayerItemStatusReadyToPlay -> PlayerStatus.Ready
        AVPlayerItemStatusFailed -> if (loader.readFailed) PlayerStatus.ReadFailed else PlayerStatus.Unplayable
        else -> PlayerStatus.Loading
    }

    fun start() {
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, null)
        session.setActive(true, null)
        if (position.millis > 0) player.seekToTime(CMTimeMake(position.millis, MILLIS_PER_SECOND))
        if (position.playing) player.play()
    }

    fun stop() {
        val seconds = CMTimeGetSeconds(player.currentTime())
        if (seconds.isFinite()) position.millis = (seconds * MILLIS_PER_SECOND).toLong()
        position.playing = player.rate > 0
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
        loader.close()
        // Lets the music of another app go on.
        AVAudioSession.sharedInstance().setActive(false, AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, null)
    }
}

private const val MILLIS_PER_SECOND = 1000
private val STATUS_INTERVAL = 200.milliseconds
