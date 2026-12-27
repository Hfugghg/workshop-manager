package app.workshopmanager.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Progress with the buffered range behind it.
 *
 * @param onScrub fraction under the finger while dragging.
 * @param onSeek fraction chosen by tapping or by lifting after a drag.
 */
@Composable
internal fun SeekBar(
    played: Float,
    buffered: Float,
    onScrub: (Float) -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    loaded: List<ClosedFloatingPointRange<Float>> = emptyList(),
) {
    val accent = MaterialTheme.colorScheme.primary
    val scrub by rememberUpdatedState(onScrub)
    val seek by rememberUpdatedState(onSeek)
    Canvas(
        modifier.height(32.dp)
            .pointerInput(Unit) { detectTapGestures { seek((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                var fraction = 0f
                detectHorizontalDragGestures(
                    onDragEnd = { seek(fraction) },
                    onDragCancel = { seek(fraction) },
                ) { change, _ ->
                    fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    scrub(fraction)
                }
            },
    ) {
        val y = size.height / 2
        fun line(to: Float, color: Color) =
            drawLine(color, Offset(0f, y), Offset(size.width * to, y), 3.dp.toPx(), StrokeCap.Round)
        line(1f, Color.White.copy(alpha = 0.25f))
        line(buffered.coerceIn(0f, 1f), Color.White.copy(alpha = 0.45f))
        // Square ends, so that neighbouring gaps stay visible.
        loaded.forEach {
            drawLine(
                Color.White.copy(alpha = 0.7f),
                Offset(size.width * it.start, y),
                Offset(size.width * it.endInclusive.coerceAtMost(1f), y),
                3.dp.toPx(),
            )
        }
        line(played.coerceIn(0f, 1f), accent)
        drawCircle(accent, 7.dp.toPx(), Offset(size.width * played.coerceIn(0f, 1f), y))
    }
}
