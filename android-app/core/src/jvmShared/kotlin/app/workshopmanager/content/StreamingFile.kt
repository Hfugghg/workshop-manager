package app.workshopmanager.content

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap

/** One independently downloadable piece of a file. */
class Piece(val offset: Long, val length: Int, val load: suspend () -> ByteArray)

/**
 * A file that can be read at any position while it is still being downloaded: only the pieces
 * around the reading position are fetched. Once every piece has arrived it becomes [target].
 */
class StreamingFile(
    pieces: List<Piece>,
    val size: Long,
    private val target: File,
) : Closeable {
    private val pieces = pieces.sortedBy { it.offset }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val permits = Semaphore(PARALLEL)
    private val loading = ConcurrentHashMap<Int, Deferred<Unit>>()
    private val loaded = ConcurrentHashMap.newKeySet<Int>()
    private val part: File
    private val lock = Any()
    private var data: RandomAccessFile
    private var closed = false
    private val _complete = MutableStateFlow<File?>(null)

    /** The finished file, once there is one. */
    val complete = _complete.asStateFlow()

    init {
        target.parentFile?.mkdirs()
        part = File.createTempFile("stream", ".part", target.parentFile)
        data = RandomAccessFile(part, "rw")
        data.setLength(size)
    }

    /** Blocks until the bytes at [position] are available; returns -1 at the end of the file. */
    fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
        if (position >= size) return -1
        val index = pieces.binarySearchBy(position) { it.offset }.let { if (it >= 0) it else -it - 2 }
        val current = request(index)
        for (next in index + 1..minOf(index + READ_AHEAD, pieces.lastIndex)) request(next)
        runBlocking { current.await() }
        val piece = pieces[index]
        val count = minOf(length.toLong(), piece.offset + piece.length - position).toInt()
        synchronized(lock) {
            data.seek(position)
            data.readFully(buffer, offset, count)
        }
        return count
    }

    /** Fetches whatever is still missing. */
    suspend fun loadAll() {
        pieces.indices.map(::request).awaitAll()
    }

    private fun request(index: Int): Deferred<Unit> = loading.compute(index) { _, previous ->
        if (previous != null && !(previous.isCompleted && index !in loaded)) return@compute previous
        scope.async {
            permits.withPermit {
                val piece = pieces[index]
                val bytes = piece.load()
                synchronized(lock) {
                    // A piece that arrives after close has nowhere to go.
                    if (closed) return@withPermit
                    data.seek(piece.offset)
                    data.write(bytes)
                    loaded += index
                    if (loaded.size == pieces.size) finish()
                }
            }
        }
    }!!

    /** Windows cannot rename an open file, so it is reopened under its final name. */
    private fun finish() {
        data.close()
        val renamed = part.renameTo(target)
        data = RandomAccessFile(if (renamed) target else part, "r")
        if (renamed) _complete.value = target
    }

    override fun close() {
        scope.cancel()
        synchronized(lock) {
            closed = true
            data.close()
        }
        part.delete()
    }

    private companion object {
        const val PARALLEL = 4
        const val READ_AHEAD = 5
    }
}
