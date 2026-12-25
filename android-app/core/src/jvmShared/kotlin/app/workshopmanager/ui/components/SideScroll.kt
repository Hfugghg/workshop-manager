package app.workshopmanager.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * [horizontalScroll] that also follows a mouse wheel. The wheel is left to the surrounding list once
 * this row cannot move any further.
 */
fun Modifier.sideScroll(): Modifier = composed {
    val state = rememberScrollState()
    pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type != PointerEventType.Scroll) continue
                val change = event.changes.first()
                val delta = change.scrollDelta.y
                val movable = if (delta > 0) state.canScrollForward else delta < 0 && state.canScrollBackward
                if (movable) {
                    state.dispatchRawDelta(delta * 48.dp.toPx())
                    change.consume()
                }
            }
        }
    }.horizontalScroll(state)
}
