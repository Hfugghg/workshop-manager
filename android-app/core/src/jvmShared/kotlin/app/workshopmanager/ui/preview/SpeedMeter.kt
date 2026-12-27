package app.workshopmanager.ui.preview

/** Speed is averaged over this long, since pieces arrive whole and in bursts. */
private const val SPEED_WINDOW_MS = 3_000L

/** Turns a running byte count into bytes per second; [sample] is called a few times a second. */
class SpeedMeter {
    private val samples = ArrayDeque<Pair<Long, Long>>()

    fun sample(now: Long, bytes: Long): Long {
        samples.addLast(now to bytes)
        while (samples.size > 2 && now - samples.first().first > SPEED_WINDOW_MS) samples.removeFirst()
        val (since, before) = samples.first()
        return if (now > since) (bytes - before) * 1000 / (now - since) else 0
    }
}
