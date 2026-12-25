package app.workshopmanager.desktop

import app.workshopmanager.content.StreamingFile
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.Closeable
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Serves a file that is still downloading to the media player, which can only be given a file or an
 * address. Bound to the loopback interface, under a path other programs cannot guess.
 */
internal class StreamServer(private val file: StreamingFile, extension: String) : Closeable {
    private val path = "/${UUID.randomUUID()}.$extension"
    private val executor = Executors.newCachedThreadPool { Thread(it, "stream-server").apply { isDaemon = true } }
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0).apply {
        createContext(path, ::serve)
        executor = this@StreamServer.executor
        start()
    }

    val url = "http://127.0.0.1:${server.address.port}$path"

    private fun serve(exchange: HttpExchange) {
        exchange.use {
            val range = exchange.requestHeaders.getFirst("Range")?.let { parseRange(it, file.size) }
            val start = range?.first ?: 0
            val end = range?.last ?: (file.size - 1)
            exchange.responseHeaders.add("Accept-Ranges", "bytes")
            if (start >= file.size || end < start) {
                exchange.responseHeaders.add("Content-Range", "bytes */${file.size}")
                exchange.sendResponseHeaders(416, -1)
                return
            }
            if (range != null) exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${file.size}")
            val status = if (range != null) 206 else 200
            if (exchange.requestMethod == "HEAD") {
                exchange.responseHeaders.add("Content-Length", "${end - start + 1}")
                exchange.sendResponseHeaders(status, -1)
                return
            }
            exchange.sendResponseHeaders(status, end - start + 1)
            val buffer = ByteArray(64 * 1024)
            var position = start
            // Ends with an exception when the player drops the connection to seek, or the file is closed.
            runCatching {
                while (position <= end) {
                    val length = minOf(buffer.size.toLong(), end - position + 1).toInt()
                    val count = file.read(position, buffer, 0, length)
                    if (count < 0) break
                    exchange.responseBody.write(buffer, 0, count)
                    position += count
                }
            }
        }
    }

    override fun close() {
        server.stop(0)
        executor.shutdownNow()
    }
}

/** The bytes asked for by a single-range `Range` header; null if it is to be ignored. */
internal fun parseRange(header: String, size: Long): LongRange? {
    val match = Regex("""bytes=(\d*)-(\d*)""").matchEntire(header.trim()) ?: return null
    val (from, to) = match.destructured
    if (from.isEmpty()) {
        val suffix = to.toLongOrNull() ?: return null
        return maxOf(0, size - suffix)..size - 1
    }
    val start = from.toLongOrNull() ?: return null
    return start..minOf(to.toLongOrNull() ?: (size - 1), size - 1)
}
