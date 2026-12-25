package app.workshopmanager.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.workshopmanager.ui.preview.Media
import io.github.kdroidfilter.composemediaplayer.InitialPlayerState
import io.github.kdroidfilter.composemediaplayer.VideoPlayerError
import io.github.kdroidfilter.composemediaplayer.VideoPlayerSurface
import io.github.kdroidfilter.composemediaplayer.rememberVideoPlayerState

private val speeds = listOf(1f, 1.25f, 1.5f, 2f, 0.5f)

/**
 * Plays with the system's decoders; a file still downloading is read through [StreamServer].
 *
 * @param onError replaces the player when the system cannot play the file.
 */
@Composable
internal fun DesktopPlayer(
    name: String,
    media: Media,
    video: Boolean,
    fullscreen: Boolean,
    onFullscreen: ((enter: Boolean, landscape: Boolean) -> Unit)?,
    onError: @Composable (String) -> Unit,
) {
    val state = rememberVideoPlayerState()
    val server = remember(media) {
        (media as? Media.Streaming)?.let { StreamServer(it.file, name.substringAfterLast('.', "mp4").lowercase()) }
    }
    DisposableEffect(media) {
        state.loop = true
        val source = server?.url ?: (media as Media.OnDisk).file.absolutePath
        state.openUri(source, if (video) InitialPlayerState.PLAY else InitialPlayerState.PAUSE)
        onDispose {
            state.stop()
            server?.close()
        }
    }
    var volume by remember { mutableFloatStateOf(1f) }

    state.error?.let { error ->
        val message = when (error) {
            is VideoPlayerError.CodecError -> error.message
            is VideoPlayerError.NetworkError -> error.message
            is VideoPlayerError.SourceError -> error.message
            is VideoPlayerError.UnknownError -> error.message
        }
        onError(message)
        return
    }

    fun toggle() = if (state.isPlaying) state.pause() else state.play()

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        // No indication: the default one dims the picture whenever the pointer is over it.
        val click = Modifier.clickable(interactionSource = null, indication = null) { toggle() }
        Box(Modifier.weight(1f).fillMaxWidth().then(click), Alignment.Center) {
            if (video) {
                VideoPlayerSurface(state, Modifier.fillMaxSize(), ContentScale.Fit)
            } else {
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White)
            }
            if (state.isLoading) CircularProgressIndicator()
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ toggle() }) {
                if (state.isPlaying) {
                    Icon(Icons.Rounded.Pause, "暂停", tint = Color.White)
                } else {
                    Icon(Icons.Rounded.PlayArrow, "播放", tint = Color.White)
                }
            }
            Slider(
                value = state.sliderPos,
                onValueChange = {
                    state.userDragging = true
                    state.sliderPos = it
                },
                onValueChangeFinished = {
                    state.userDragging = false
                    state.seekTo(state.sliderPos)
                },
                valueRange = 0f..1000f,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Text("${state.positionText} / ${state.durationText}", color = Color.White)
            TextButton({
                state.playbackSpeed = speeds[(speeds.indexOf(state.playbackSpeed) + 1) % speeds.size]
            }) {
                Text("${state.playbackSpeed}x", color = Color.White)
            }
            IconButton({
                volume = if (volume > 0f) 0f else 1f
                state.volume = volume
            }) {
                val icon = if (volume > 0f) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff
                Icon(icon, "静音", tint = Color.White)
            }
            Slider(
                value = volume,
                onValueChange = {
                    volume = it
                    state.volume = it
                },
                modifier = Modifier.width(96.dp),
            )
            if (onFullscreen != null) {
                IconButton({ onFullscreen(!fullscreen, state.aspectRatio > 1f) }) {
                    val icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen
                    Icon(icon, "全屏", tint = Color.White)
                }
            }
        }
    }
}
