package app.workshopmanager.content

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/** One independently downloadable piece of a file; [load] is told how many requests for it went before. */
class Piece(val offset: Long, val length: Int, val load: suspend (attempt: Int) -> ByteArray)

enum class Block { Loaded, Loading, Waiting }

/**
 * What a stream is doing right now; [ranges] are the parts of the file already here, as fractions,
 * and [window] is each piece from the front of the buffer on.
 */
data class StreamStats(
    val ranges: List<ClosedFloatingPointRange<Float>> = emptyList(),
    val connections: Int = 0,
    val loadedBytes: Long = 0,
    val bytesPerSecond: Long = 0,
    val window: List<Block> = emptyList(),
)

/** While paused, buffering stops once this much of the whole file is ready beyond what was watched. */
private const val PAUSED_AHEAD = 0.2

private const val WINDOW_PIECES = 64

// With this many pieces lost, the line is probably down: wait for one to get through.
private const val MAX_FAILURES = 4

// After a jump, few connections share the line until the first pieces needed to play are there.
private const val URGENT_PIECES = 3
private const val URGENT_PARALLEL = 4

// A piece holding up playback is asked for again once it takes this many times longer than usual.
private const val SLOW_FACTOR = 3
private const val MAX_ATTEMPTS = 3
private const val RECENT_PIECES = 32

/** The requests out for one piece. */
private class Flight(var since: Long) {
    var attempts = 0
    var running = 0
}

/**
 * A file that can be read at any position while it is still being downloaded: pieces are fetched
 * in order from the reading position to the end, or less far while playback is paused. Once every
 * piece has arrived it becomes [target].
 */
class StreamingFile(
    pieces: List<Piece>,
    val size: Long,
    private val target: File,
    private val parallel: Int = 4,
    private val patience: Long = 2000,
) : Closeable {
    private val pieces = pieces.sortedBy { it.offset }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val part: File
    private val lock = Any()
    private var data: RandomAccessFile

    // Guarded by lock.
    private val loaded = HashSet<Int>()
    private val inFlight = HashMap<Int, Flight>()
    private val durations = ArrayDeque<Long>()
    private val failed = HashMap<Int, Throwable>()
    private var head = -1
    private var urgent = false
    private var everything = false
    private var closed = false
    private var paused = false
    private var played = 0f
    private var loadedBytes = 0L

    /** Bumped whenever a waiting reader has something to look at. */
    private val changes = MutableStateFlow(0)
    private val _complete = MutableStateFlow<File?>(null)
    private val _error = MutableStateFlow<String?>(null)
    private val _fraction = MutableStateFlow(0f)

    /** The finished file, once there is one. */
    val complete = _complete.asStateFlow()

    /** Why the whole file could not be saved after it arrived; reset with each new file. */
    val error = _error.asStateFlow()

    /** How much of the file has arrived. */
    val fraction = _fraction.asStateFlow()

    init {
        target.parentFile?.mkdirs()
        part = File.createTempFile("stream", ".part", target.parentFile)
        data = RandomAccessFile(part, "rw")
        data.setLength(size)
        scope.launch {
            while (true) {
                delay(minOf(patience / 2, 500))
                synchronized(lock) { retrySlow() }
            }
        }
    }

    /** Blocks until the bytes at [position] are available; returns -1 at the end of the file. */
    fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
        if (position >= size) return -1
        val index = pieceAt(position)
        synchronized(lock) {
            val jumped = head < 0 || index < head || index > head + 1
            if (jumped && index !in loaded) urgent = true
            head = index
            failed.remove(index)
            fill()
        }
        runBlocking {
            await {
                failed[index]?.let { throw it }
                index in loaded
            }
        }
        val piece = pieces[index]
        val count = minOf(length.toLong(), piece.offset + piece.length - position).toInt()
        synchronized(lock) {
            data.seek(position)
            data.readFully(buffer, offset, count)
        }
        return count
    }

    /** Fetches whatever is still missing, still serving the reading position first. */
    suspend fun loadAll() {
        synchronized(lock) {
            failed.clear()
            everything = true
            fill()
        }
        await {
            failed.values.firstOrNull()?.let {
                everything = false
                throw it
            }
            loaded.size == pieces.size
        }
    }

    /** Tells the stream what the player is doing; [played] is how far into the file it is, 0 to 1. */
    fun playback(paused: Boolean, played: Float) = synchronized(lock) {
        this.paused = paused
        this.played = played.coerceIn(0f, 1f)
        fill()
    }

    fun stats(): StreamStats = synchronized(lock) {
        val ranges = mutableListOf<ClosedFloatingPointRange<Float>>()
        var previous = -2
        for (index in loaded.sorted()) {
            val piece = pieces[index]
            val end = (piece.offset + piece.length).toFloat() / size
            val start = if (index == previous + 1) ranges.removeAt(ranges.lastIndex).start
            else piece.offset.toFloat() / size
            ranges += start..end
            previous = index
        }
        val front = front(head)
        val window = (front until minOf(front + WINDOW_PIECES, pieces.size)).map {
            when (it) {
                in loaded -> Block.Loaded
                in inFlight -> Block.Loading
                else -> Block.Waiting
            }
        }
        StreamStats(ranges, inFlight.size, loadedBytes, window = window)
    }

    /** The first piece from [index] on that has not arrived. Call with [lock] held. */
    private fun front(index: Int): Int {
        var front = index.coerceAtLeast(0)
        while (front < pieces.size && front in loaded) front++
        return front
    }

    private fun pieceAt(position: Long) =
        pieces.binarySearchBy(position) { it.offset }.let { if (it >= 0) it else -it - 2 }

    /** Whether a paused player already has plenty to go on with. Call with [lock] held. */
    private fun rested(): Boolean {
        if (!paused) return false
        val position = (played * size).toLong()
        val front = front(pieceAt(position))
        val buffered = if (front < pieces.size) pieces[front].offset else size
        return buffered - position >= size * PAUSED_AHEAD
    }

    /** Starts as many downloads as there is room for. Call with [lock] held. */
    private fun fill() {
        if (closed) return
        if (head >= 0) {
            if ((head until minOf(head + URGENT_PIECES, pieces.size)).all { it in loaded }) urgent = false
            // The piece being waited for never queues behind the others.
            if (wants(head)) start(head)
        }
        val limit = if (urgent) minOf(parallel, URGENT_PARALLEL) else parallel
        while (inFlight.size < limit) start(next() ?: return)
    }

    private fun wants(index: Int) = index !in loaded && index !in inFlight && index !in failed

    /** The first missing piece after the reading position, then anything left if all of it is wanted. */
    private fun next(): Int? {
        if (head >= 0 && failed.size < MAX_FAILURES && !rested()) {
            (head until pieces.size).firstOrNull(::wants)?.let { return it }
        }
        return if (everything) pieces.indices.firstOrNull(::wants) else null
    }

    private fun start(index: Int) {
        val flight = inFlight.getOrPut(index) { Flight(now()) }
        val attempt = flight.attempts++
        flight.running++
        flight.since = now()
        scope.launch {
            val piece = pieces[index]
            val began = now()
            try {
                val bytes = piece.load(attempt)
                synchronized(lock) {
                    // Nowhere to go after close, and nothing to do if another request got here first.
                    if (closed || index in loaded) return@launch
                    data.seek(piece.offset)
                    data.write(bytes)
                    loaded += index
                    durations.addLast(now() - began)
                    if (durations.size > RECENT_PIECES) durations.removeFirst()
                    // Lost pieces get another chance now that one has got through.
                    if (!everything) failed.clear()
                    loadedBytes += bytes.size
                    _fraction.value = loadedBytes.toFloat() / size
                    if (loaded.size == pieces.size) finish()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Only the last request still out can give the piece up.
                synchronized(lock) { if (flight.running == 1 && index !in loaded) failed[index] = e }
            } finally {
                synchronized(lock) {
                    flight.running--
                    if (index in loaded || flight.running == 0) inFlight.remove(index)
                    fill()
                }
                changes.update { it + 1 }
            }
        }
    }

    /**
     * Sends a second request for a piece near the reading position that is taking far longer than
     * the others did; whichever answer comes first is used. Call with [lock] held.
     */
    private fun retrySlow() {
        if (closed || head < 0) return
        val usual = durations.sorted().getOrElse(durations.size / 2) { 0 }
        val limit = maxOf(patience, usual * SLOW_FACTOR)
        (head until pieces.size).asSequence().filter { it !in loaded }.take(URGENT_PIECES).forEach { index ->
            val flight = inFlight[index] ?: return@forEach
            if (flight.attempts < MAX_ATTEMPTS && now() - flight.since >= limit) start(index)
        }
    }

    private fun now() = System.nanoTime() / 1_000_000

    /** Suspends until [done], which runs with [lock] held and may throw to give up. */
    private suspend fun await(done: () -> Boolean) {
        changes.first {
            synchronized(lock) {
                if (closed) throw IOException("closed")
                done()
            }
        }
    }

    /** Windows cannot rename an open file, so it is reopened under its final name. */
    private fun finish() {
        try {
            data.close()
            val renamed = part.renameTo(target)
            data = RandomAccessFile(if (renamed) target else part, "r")
            if (renamed) _complete.value = target else failFinish(null)
        } catch (e: Throwable) {
            failFinish(e)
        }
    }

    /**
     * The piece's index is already in [loaded], so start()'s catch would drop a failed [finish];
     * say why saving failed instead. The .part file is left alone until [close].
     */
    private fun failFinish(error: Throwable?) {
        error?.printStackTrace()
        _error.value = error?.message?.takeIf { it.isNotBlank() } ?: "finish failed"
    }

    override fun close() {
        synchronized(lock) {
            closed = true
            data.close()
        }
        scope.cancel()
        changes.update { it + 1 }
        part.delete()
    }
}
