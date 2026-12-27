package app.workshopmanager.ui.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

private const val REPEAT_WINDOW_MS = 60_000L
private const val REPEAT_COUNT = 3
private const val LONG_STALL_MS = 12_000L

/** Buffering this far from where playback last ran is a seek, not the network falling behind. */
private const val SEEK_MS = 2_000L

/** Decides from the player's state whether the network is too slow to stream what is playing. */
class StallMonitor {
    var slow by mutableStateOf(false)
        private set

    private var dismissed = false
    private var playedTo: Long? = null
    private var stalledSince: Long? = null
    private val stalls = ArrayDeque<Long>()

    /** Call a few times a second; [position] and [now] are in milliseconds. */
    fun sample(buffering: Boolean, position: Long, now: Long) {
        if (!buffering) {
            stalledSince = null
            playedTo = position
            return
        }
        val since = stalledSince
        if (since == null) {
            stalledSince = now
            val played = playedTo ?: return
            if (abs(position - played) >= SEEK_MS) return
            stalls.addLast(now)
            while (now - stalls.first() > REPEAT_WINDOW_MS) stalls.removeFirst()
            if (stalls.size >= REPEAT_COUNT) slow = !dismissed
        } else if (now - since >= LONG_STALL_MS) {
            slow = !dismissed
        }
    }

    fun dismiss() {
        dismissed = true
        slow = false
    }
}
