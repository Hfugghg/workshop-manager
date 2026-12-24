package app.workshopmanager.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import java.util.Locale

/** The parts of a [Player] the controls show, refreshed a few times a second. */
internal class PlayerState {
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var buffered by mutableLongStateOf(0L)
    var playing by mutableStateOf(false)
    var buffering by mutableStateOf(true)
}

@Composable
internal fun rememberPlayerState(player: Player): PlayerState {
    val state = remember(player) { PlayerState() }
    LaunchedEffect(player) {
        while (true) {
            state.position = player.currentPosition
            state.duration = player.duration.coerceAtLeast(0)
            state.buffered = player.bufferedPosition
            state.playing = player.playWhenReady
            state.buffering = player.playbackState == Player.STATE_BUFFERING
            delay(200)
        }
    }
    return state
}

internal fun formatTime(millis: Long): String {
    val seconds = millis.coerceAtLeast(0) / 1000
    return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
}
