package app.workshopmanager.ui.player

import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import app.workshopmanager.R
import app.workshopmanager.content.StreamStats
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.preview.BufferingIndicator
import kotlinx.coroutines.delay

private const val AUTO_HIDE_MS = 3_500L

/** The picture with our own gestures and controls on top. */
@Composable
internal fun VideoPlayer(
    player: Player,
    video: Boolean,
    fullscreen: Boolean,
    onFullscreen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    stats: StreamStats? = null,
    total: Long = 0,
) {
    val state = rememberPlayerState(player)
    val levels = rememberDeviceLevels()
    var controls by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var hint by remember { mutableStateOf<Hint?>(null) }
    var speed by remember(player) { mutableFloatStateOf(1f) }
    var locked by remember { mutableStateOf(false) }
    // The lock is only offered in fullscreen, so leaving it must not stay locked.
    if (!fullscreen) locked = false

    // Audio has nothing to look at, so its controls stay.
    LaunchedEffect(controls, state.playing, interaction) {
        if (controls && state.playing && video) {
            delay(AUTO_HIDE_MS)
            controls = false
        }
    }

    Box(modifier.fillMaxSize().background(if (video) Color.Black else Color.Transparent), Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                val parent = FrameLayout(ctx)
                LayoutInflater.from(ctx).inflate(R.layout.player_view, parent, false) as PlayerView
            },
            modifier = Modifier.fillMaxSize(),
            update = {
                it.player = player
                it.keepScreenOn = state.playing
            },
        )
        Box(
            Modifier.fillMaxSize().playerGestures(
                player, levels, speed, enabled = !locked,
                onTap = { controls = !controls },
                onHint = { hint = it },
            )
        )
        if (state.buffering) BufferingIndicator(stats, total)
        hint?.let { GestureHint(it, Modifier.align(Alignment.TopCenter).padding(top = 32.dp)) }

        if (fullscreen) {
            AnimatedVisibility(controls, Modifier.align(Alignment.CenterStart), fadeIn(), fadeOut()) {
                IconButton(
                    {
                        locked = !locked
                        interaction++
                    },
                    Modifier.padding(start = 24.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
                ) {
                    val icon = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen
                    Icon(icon, if (locked) t("解锁") else t("锁定"), tint = Color.White)
                }
            }
        }
        AnimatedVisibility(controls && !locked, Modifier.align(Alignment.BottomCenter), fadeIn(), fadeOut()) {
            PlayerControls(
                player, state, speed,
                onSpeed = {
                    speed = it
                    player.setPlaybackSpeed(it)
                    interaction++
                },
                fullscreen, onFullscreen,
                onInteraction = { interaction++ },
                loaded = stats?.ranges.orEmpty(),
            )
        }
        if (!controls && state.duration > 0) {
            LinearProgressIndicator(
                { state.position.toFloat() / state.duration },
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp),
                trackColor = Color.White.copy(alpha = 0.2f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun GestureHint(hint: Hint, modifier: Modifier) {
    val (icon, text) = when (hint) {
        Hint.Boost -> Icons.Rounded.FastForward to t("{0} 倍速播放中", BOOST_SPEED.toInt())
        is Hint.Seek -> null to "${formatTime(hint.target)} / ${formatTime(hint.duration)}"
        is Hint.Brightness -> Icons.Rounded.BrightnessMedium to "${(hint.level * 100).toInt()}%"
        is Hint.Volume -> Icons.AutoMirrored.Rounded.VolumeUp to "${(hint.level * 100).toInt()}%"
    }
    Row(
        modifier.background(Color.Black.copy(alpha = 0.65f), CircleShape).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall)
    }
}
