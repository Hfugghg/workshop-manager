package app.workshopmanager.ui.preview

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import app.workshopmanager.content.StreamingFile
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.player.VideoPlayer
import java.io.File

/** Where the player reads from: a finished file, or one that is still arriving. */
internal sealed interface Media {
    data class OnDisk(val file: File) : Media
    data class Streaming(val file: StreamingFile) : Media
}

/**
 * Sets up video or audio playback with Media3.
 *
 * @param onFullscreen null hides the fullscreen button.
 */
@Composable
@androidx.annotation.OptIn(UnstableApi::class)
internal fun MediaPreview(
    name: String,
    media: Media,
    video: Boolean,
    fullscreen: Boolean = false,
    onFullscreen: ((enter: Boolean, landscape: Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    var error by remember(media) { mutableStateOf<PlaybackException?>(null) }
    var landscape by remember(media) { mutableStateOf(true) }
    val player = remember(media) {
        ExoPlayer.Builder(context).build().apply {
            when (media) {
                is Media.OnDisk -> setMediaItem(MediaItem.fromUri(Uri.fromFile(media.file)))
                is Media.Streaming -> setMediaSource(
                    ProgressiveMediaSource.Factory { StreamDataSource(media.file) }
                        .createMediaSource(MediaItem.fromUri("stream:///${Uri.encode(name)}")),
                )
            }
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = video
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                error = e
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.height > 0) landscape = size.width > size.height
            }
        }
        player.addListener(listener)
        onDispose { player.release() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }

    val failure = error
    when {
        failure == null -> VideoPlayer(
            player, video, fullscreen,
            onFullscreen = onFullscreen?.let { change -> { change(!fullscreen, landscape) } },
        )
        // 2xxx are input errors (network, disk); anything else means the content cannot be played.
        failure.errorCode in 2000..2999 ->
            EmptyState(Icons.Rounded.CloudOff, "加载失败", detail = "请检查网络连接", action = "重试") {
                error = null
                player.prepare()
            }
        else -> UnsupportedPreview(name)
    }
}
