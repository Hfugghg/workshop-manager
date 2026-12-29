package app.workshopmanager.ui.preview

import android.net.Uri
import android.os.SystemClock
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.player.VideoPlayer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val STREAM_BUFFER_BYTES = 32 * 1024 * 1024

/** Sets up video or audio playback with Media3. */
@Composable
@androidx.annotation.OptIn(UnstableApi::class)
internal fun AndroidMediaPreview(
    name: String,
    media: Media,
    video: Boolean,
    fullscreen: Boolean,
    onFullscreen: ((enter: Boolean, landscape: Boolean) -> Unit)?,
) {
    val context = LocalContext.current
    var error by remember(media) { mutableStateOf<PlaybackException?>(null) }
    var landscape by remember(media) { mutableStateOf(true) }
    val player = remember(media) {
        val builder = ExoPlayer.Builder(context)
        // A stream already buffers to disk; the default of well over 100 MB more in memory exhausts the heap.
        if (media is Media.Streaming) {
            builder.setLoadControl(
                DefaultLoadControl.Builder()
                    .setTargetBufferBytes(STREAM_BUFFER_BYTES)
                    .setPrioritizeTimeOverSizeThresholds(false)
                    .build(),
            )
        }
        builder.build().apply {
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
    if (media is Media.Streaming) {
        LaunchedEffect(player) {
            while (true) {
                val buffering = player.playbackState == Player.STATE_BUFFERING
                val duration = player.duration
                media.file.playback(
                    paused = !player.playWhenReady,
                    played = if (duration > 0) player.currentPosition.toFloat() / duration else 0f,
                )
                media.stalls.sample(buffering, player.currentPosition, SystemClock.elapsedRealtime())
                delay(200)
            }
        }
    }

    val failure = error
    when {
        failure == null -> VideoPlayer(
            player, video, fullscreen,
            onFullscreen = onFullscreen?.let { change -> { change(!fullscreen, landscape) } },
            stats = (media as? Media.Streaming)?.stats,
            total = (media as? Media.Streaming)?.file?.size ?: 0,
        )
        // 2xxx are input errors (network, disk); anything else means the content cannot be played.
        failure.errorCode in 2000..2999 ->
            EmptyState(Icons.Rounded.CloudOff, t("加载失败"), detail = t("请检查网络连接"), action = t("重试")) {
                error = null
                player.prepare()
            }
        else -> EmptyState(Icons.Rounded.ErrorOutline, failureTitle(failure), detail = failureDetail(failure))
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun failureTitle(error: PlaybackException): String =
    when ((error as? ExoPlaybackException)?.takeIf { it.type == ExoPlaybackException.TYPE_RENDERER }
        ?.rendererFormatSupport) {
        C.FORMAT_EXCEEDS_CAPABILITIES -> t("超出本机解码能力")
        C.FORMAT_UNSUPPORTED_SUBTYPE, C.FORMAT_UNSUPPORTED_TYPE -> t("本机不支持这种编码")
        else -> when (error.errorCode) {
            in 3000..3999 -> t("文件损坏或格式不支持")
            in 4000..4999 -> t("解码器出错")
            else -> t("无法播放")
        }
    }

/** The stream's parameters and Media3's error name, so a failure can be understood and reported. */
@androidx.annotation.OptIn(UnstableApi::class)
private fun failureDetail(error: PlaybackException): String {
    val format = (error as? ExoPlaybackException)?.takeIf { it.type == ExoPlaybackException.TYPE_RENDERER }
        ?.rendererFormat
    val parameters = listOfNotNull(
        format?.takeIf { it.width > 0 && it.height > 0 }?.let { "${it.width}×${it.height}" },
        format?.frameRate?.takeIf { it > 0 }?.let { t("{0} 帧/秒", it.roundToInt()) },
        format?.bitrate?.takeIf { it > 0 }?.let { "%.1f Mbps".format(it / 1_000_000f) },
        format?.sampleMimeType,
    ).joinToString(" · ")
    return listOf(
        parameters,
        t("错误：{0}", error.errorCodeName),
        t("完整文件加载后，可用下方按钮交给其他应用打开"),
    )
        .filter { it.isNotEmpty() }
        .joinToString("\n")
}
