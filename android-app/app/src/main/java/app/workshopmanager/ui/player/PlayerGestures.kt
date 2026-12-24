package app.workshopmanager.ui.player

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.media3.common.Player
import kotlin.math.abs

internal const val BOOST_SPEED = 3f

/** Dragging across the whole width covers at most this much of a long video. */
private const val MAX_DRAG_SPAN_MS = 180_000L

/** What a gesture in progress is doing, for the on-screen hint. */
internal sealed interface Hint {
    data object Boost : Hint
    data class Seek(val target: Long, val duration: Long) : Hint
    data class Brightness(val level: Float) : Hint
    data class Volume(val level: Float) : Hint
}

private enum class Axis { Seek, Brightness, Volume }

/**
 * Tap shows the controls, double tap plays or pauses, holding plays at [BOOST_SPEED], a horizontal
 * drag seeks, and a vertical drag sets brightness (left half) or volume (right half).
 */
@Composable
internal fun Modifier.playerGestures(
    player: Player,
    levels: DeviceLevels,
    speed: Float,
    enabled: Boolean,
    onTap: () -> Unit,
    onHint: (Hint?) -> Unit,
): Modifier {
    val currentSpeed by rememberUpdatedState(speed)
    val tap by rememberUpdatedState(onTap)
    val hint by rememberUpdatedState(onHint)
    var boosting by remember(player) { mutableStateOf(false) }
    if (!enabled) return pointerInput(Unit) { detectTapGestures(onTap = { tap() }) }

    return pointerInput(player) {
        detectTapGestures(
            onTap = { tap() },
            onDoubleTap = { if (player.playWhenReady) player.pause() else player.play() },
            onLongPress = {
                if (player.playWhenReady) {
                    boosting = true
                    player.setPlaybackSpeed(BOOST_SPEED)
                    hint(Hint.Boost)
                }
            },
            onPress = {
                tryAwaitRelease()
                if (boosting) {
                    boosting = false
                    player.setPlaybackSpeed(currentSpeed)
                    hint(null)
                }
            },
        )
    }.pointerInput(player) {
        var axis: Axis? = null
        var startX = 0f
        var travelledX = 0f
        var travelledY = 0f
        var startPosition = 0L
        var level = 0f
        var target: Long? = null
        detectDragGestures(
            onDragStart = {
                axis = null
                startX = it.x
                travelledX = 0f
                travelledY = 0f
                target = null
                startPosition = player.currentPosition
            },
            onDragEnd = {
                // Seek once on release, so a drag does not request every position it passes.
                target?.let(player::seekTo)
                hint(null)
            },
            onDragCancel = { hint(null) },
        ) { change, amount ->
            if (boosting) return@detectDragGestures
            change.consume()
            travelledX += amount.x
            travelledY += amount.y
            val locked = axis ?: when {
                abs(travelledX) > abs(travelledY) -> Axis.Seek
                startX < size.width / 2 -> Axis.Brightness.also { level = levels.brightness }
                else -> Axis.Volume.also { level = levels.volume }
            }.also { axis = it }
            when (locked) {
                Axis.Seek -> {
                    val duration = player.duration.coerceAtLeast(0)
                    val span = minOf(duration, MAX_DRAG_SPAN_MS)
                    val to = (startPosition + (travelledX / size.width * span).toLong()).coerceIn(0, duration)
                    target = to
                    hint(Hint.Seek(to, duration))
                }
                Axis.Brightness -> {
                    level = (level - amount.y / size.height * 1.5f).coerceIn(0f, 1f)
                    levels.brightness = level
                    hint(Hint.Brightness(level))
                }
                Axis.Volume -> {
                    level = (level - amount.y / size.height * 1.5f).coerceIn(0f, 1f)
                    levels.volume = level
                    hint(Hint.Volume(level))
                }
            }
        }
    }
}
