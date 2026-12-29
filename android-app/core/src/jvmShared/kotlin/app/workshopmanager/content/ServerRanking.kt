package app.workshopmanager.content

// Every so often a request goes to a slower server, so that one that has recovered gets noticed.
private const val EXPLORE_EVERY = 8

/** Orders download servers by the speed they have actually delivered. */
internal class ServerRanking<T>(private val servers: List<T>) {
    private val speeds = HashMap<T, Double>()
    private var picks = 0

    /** The servers to try for the next request, best first. */
    @Synchronized
    fun order(): List<T> {
        val pick = picks++
        val (untried, tried) = servers.partition { it !in speeds }
        // Spread the first requests over the servers not measured yet instead of piling onto one.
        if (untried.isNotEmpty()) {
            return List(untried.size) { untried[(pick + it) % untried.size] } + tried.sortedByDescending(speeds::get)
        }
        val ranked = tried.sortedByDescending(speeds::get)
        if (ranked.size < 2 || pick % EXPLORE_EVERY != 0) return ranked
        val other = ranked[1 + pick / EXPLORE_EVERY % (ranked.size - 1)]
        return listOf(other) + (ranked - other)
    }

    @Synchronized
    fun record(server: T, bytesPerSecond: Double) {
        speeds[server] = speeds[server]?.let { it * 0.7 + bytesPerSecond * 0.3 } ?: bytesPerSecond
    }

    fun failed(server: T) = record(server, 0.0)

    @Synchronized
    fun speed(server: T): Double? = speeds[server]
}
