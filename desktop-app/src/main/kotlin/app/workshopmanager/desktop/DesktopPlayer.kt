package app.workshopmanager.desktop

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.preview.BufferingIndicator
import app.workshopmanager.ui.preview.Media
import app.workshopmanager.ui.preview.StreamTrack
import kotlinx.coroutines.delay
import java.awt.Cursor
import java.awt.Point
import java.awt.Toolkit
import java.awt.image.BufferedImage

private val speeds = listOf(1f, 1.25f, 1.5f, 2f, 0.5f)

private const val AUTO_HIDE_MS = 3_500L

private val blankCursor by lazy {
    val image = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
    PointerIcon(Toolkit.getDefaultToolkit().createCustomCursor(image, Point(0, 0), Cursor.DEFAULT_CURSOR.toString()))
}

private fun time(seconds: Double): String {
    val total = seconds.toInt()
    val minutes = "%02d:%02d".format(total / 60 % 60, total % 60)
    return if (total >= 3600) "${total / 3600}:$minutes" else minutes
}

/**
 * Plays with mpv; a file still downloading is read through [StreamServer].
 *
 * @param onError replaces the player when the file cannot be played.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopPlayer(
    name: String,
    media: Media,
    video: Boolean,
    fullscreen: Boolean,
    onFullscreen: ((enter: Boolean, landscape: Boolean) -> Unit)?,
    onError: @Composable (String) -> Unit,
) {
    val server = remember(media) {
        (media as? Media.Streaming)?.let { StreamServer(it.file, name.substringAfterLast('.', "mp4").lowercase()) }
    }
    // Throwable: a missing native library is an Error, and must not take the application down.
    val created = remember(media) {
        runCatching { MpvPlayer(server?.url ?: (media as Media.OnDisk).file.absolutePath, video) }
    }
    DisposableEffect(media) {
        onDispose {
            created.getOrNull()?.close()
            server?.close()
        }
    }
    var volume by remember { mutableFloatStateOf(1f) }
    var speed by remember(media) { mutableFloatStateOf(1f) }
    var dragged by remember(media) { mutableStateOf<Float?>(null) }

    val player = created.getOrNull()
    if (player == null) {
        onError(created.exceptionOrNull()?.message ?: t("无法启动播放器"))
        return
    }
    player.error?.let {
        onError(it)
        return
    }

    if (media is Media.Streaming) {
        LaunchedEffect(player) {
            while (true) {
                val position = (player.position * 1000).toLong()
                val duration = player.duration
                media.file.playback(player.paused, if (duration > 0) (player.position / duration).toFloat() else 0f)
                media.stalls.sample(player.loading, position, System.nanoTime() / 1_000_000)
                delay(200)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // In fullscreen the controls lie over the picture and get out of the way; audio has nothing to cover.
        val overlaid = fullscreen && video
        var moved by remember { mutableIntStateOf(0) }
        var pointer by remember { mutableStateOf(Offset.Zero) }
        var idle by remember { mutableStateOf(false) }
        val bar = remember { MutableInteractionSource() }
        val onBar by bar.collectIsHoveredAsState()
        val hidden = overlaid && idle && !player.paused && !onBar && dragged == null
        LaunchedEffect(moved, overlaid, player.paused) {
            idle = false
            delay(AUTO_HIDE_MS)
            idle = true
        }

        val controls: @Composable (Modifier) -> Unit = { modifier ->
            Row(modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ player.togglePause() }) {
                    if (!player.paused) {
                        Icon(Icons.Rounded.Pause, t("暂停"), tint = Color.White)
                    } else {
                        Icon(Icons.Rounded.PlayArrow, t("播放"), tint = Color.White)
                    }
                }
                val duration = player.duration
                val played = dragged ?: if (duration > 0) (player.position / duration).toFloat() else 0f
                val streaming = media as? Media.Streaming
                Box(Modifier.weight(1f), Alignment.Center) {
                    // Drawn underneath; half a thumb in from each end is where the thumb travels.
                    if (streaming != null) StreamTrack(streaming.stats, played, Modifier.padding(horizontal = 2.dp))
                    Slider(
                        value = played,
                        onValueChange = { dragged = it },
                        onValueChangeFinished = {
                            dragged?.let { player.seekTo(it * duration) }
                            dragged = null
                        },
                        colors = if (streaming == null) {
                            SliderDefaults.colors()
                        } else {
                            SliderDefaults.colors(
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent,
                            )
                        },
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text("${time(player.position)} / ${time(duration)}", color = Color.White)
                TextButton({
                    speed = speeds[(speeds.indexOf(speed) + 1) % speeds.size]
                    player.setSpeed(speed)
                }) {
                    Text("${speed}x", color = Color.White)
                }
                IconButton({
                    volume = if (volume > 0f) 0f else 1f
                    player.setVolume(volume)
                }) {
                    val icon =
                        if (volume > 0f) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff
                    Icon(icon, t("静音"), tint = Color.White)
                }
                Slider(
                    value = volume,
                    onValueChange = {
                        volume = it
                        player.setVolume(it)
                    },
                    modifier = Modifier.width(96.dp),
                )
                if (onFullscreen != null) {
                    IconButton({ onFullscreen(!fullscreen, player.aspectRatio > 1f) }) {
                        val icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen
                        Icon(icon, t("全屏"), tint = Color.White)
                    }
                }
            }
        }

        Column(
            Modifier.fillMaxSize().background(Color.Black)
                .onPointerEvent(PointerEventType.Move) {
                    // Compose also reports a move when the layout changes under a still pointer.
                    val position = it.changes.first().position
                    if (position != pointer) {
                        pointer = position
                        moved++
                    }
                }
                .then(if (hidden) Modifier.pointerHoverIcon(blankCursor, true) else Modifier),
        ) {
            // No indication: the default one dims the picture whenever the pointer is over it.
            val click = Modifier.clickable(interactionSource = null, indication = null) { player.togglePause() }
            Box(Modifier.weight(1f).fillMaxWidth().then(click).onSizeChanged(player::resize), Alignment.Center) {
                if (video) {
                    player.frame?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                } else {
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White)
                }
                if (player.loading) {
                    val streaming = media as? Media.Streaming
                    BufferingIndicator(streaming?.stats, streaming?.file?.size ?: 0)
                }
                if (overlaid) {
                    androidx.compose.animation.AnimatedVisibility(
                        !hidden, Modifier.align(Alignment.BottomCenter), fadeIn(), fadeOut(),
                    ) {
                        controls(
                            Modifier.hoverable(bar)
                                // Clicks between the buttons must not reach the picture.
                                .pointerInput(Unit) { detectTapGestures {} }
                                .background(Color.Black.copy(alpha = 0.6f)),
                        )
                    }
                    if (hidden && player.duration > 0) {
                        LinearProgressIndicator(
                            { (player.position / player.duration).toFloat() },
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp),
                            trackColor = Color.White.copy(alpha = 0.2f),
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    }
                }
            }
            if (!overlaid) controls(Modifier)
        }
    }
}
