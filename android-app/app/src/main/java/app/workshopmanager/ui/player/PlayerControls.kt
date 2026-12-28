package app.workshopmanager.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import app.workshopmanager.i18n.t

private val SPEEDS = listOf(2f, 1.5f, 1.25f, 1f, 0.75f, 0.5f)

/** Play/pause, progress, time, speed and fullscreen along the bottom edge. */
@Composable
internal fun PlayerControls(
    player: Player,
    state: PlayerState,
    speed: Float,
    onSpeed: (Float) -> Unit,
    fullscreen: Boolean,
    onFullscreen: (() -> Unit)?,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
    loaded: List<ClosedFloatingPointRange<Float>> = emptyList(),
) {
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    var speedMenu by remember { mutableStateOf(false) }
    val duration = state.duration.coerceAtLeast(1)
    val played = scrubbing ?: (state.position.toFloat() / duration)

    Row(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton({
            if (state.playing) player.pause() else player.play()
            onInteraction()
        }) {
            val icon = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
            Icon(icon, if (state.playing) t("暂停") else t("播放"), tint = Color.White)
        }
        SeekBar(
            played,
            state.buffered.toFloat() / duration,
            onScrub = {
                scrubbing = it
                onInteraction()
            },
            onSeek = {
                player.seekTo((it * state.duration).toLong())
                scrubbing = null
                onInteraction()
            },
            Modifier.weight(1f).padding(horizontal = 8.dp),
            loaded,
        )
        Text(
            "${formatTime((played * state.duration).toLong())}/${formatTime(state.duration)}",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
        )
        TextButton({
            speedMenu = true
            onInteraction()
        }) {
            Text(if (speed == 1f) t("倍速") else "${label(speed)}x", color = Color.White)
            DropdownMenu(speedMenu, { speedMenu = false }) {
                SPEEDS.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                "${label(option)}x",
                                color = if (option == speed) MaterialTheme.colorScheme.primary else Color.Unspecified,
                            )
                        },
                        onClick = {
                            onSpeed(option)
                            speedMenu = false
                        },
                    )
                }
            }
        }
        if (onFullscreen != null) {
            IconButton(onFullscreen) {
                val icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen
                Icon(icon, if (fullscreen) t("退出全屏") else t("全屏"), tint = Color.White)
            }
        }
    }
}

private fun label(speed: Float) = speed.toString().removeSuffix(".0")
