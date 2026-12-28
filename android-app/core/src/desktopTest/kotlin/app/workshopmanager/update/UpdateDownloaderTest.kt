package app.workshopmanager.update

import app.workshopmanager.steam.HttpClients
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateDownloaderTest {
    private val data = ByteArray(2 * 1024 * 1024 + 123) { (it * 31 + 7).toByte() }
    private val digest = MessageDigest.getInstance("SHA-256").digest(data)
        .joinToString("") { "%02x".format(it) }

    private class Stats {
        val requests = AtomicInteger()
        val inFlight = AtomicInteger()
        val maxInFlight = AtomicInteger()
    }

    private fun startServer(
        ignoreRange: Boolean = false,
        wrongContentRange: Boolean = false,
        stats: Stats = Stats(),
    ): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newFixedThreadPool(8)
        server.createContext("/asset") { exchange ->
            try {
                val range = exchange.requestHeaders.getFirst("Range")
                if (ignoreRange || range == null) {
                    stats.requests.incrementAndGet()
                    exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                    exchange.sendResponseHeaders(200, data.size.toLong())
                    exchange.responseBody.use { it.write(data) }
                } else {
                    val match = Regex("""bytes=(\d+)-(\d+)""").find(range)
                    val start = match?.groupValues?.get(1)?.toLong() ?: 0L
                    val requestedEnd = match?.groupValues?.get(2)?.toLong() ?: (data.size - 1).toLong()
                    val end = minOf(requestedEnd, (data.size - 1).toLong())
                    val length = (end - start + 1).toInt()
                    stats.requests.incrementAndGet()
                    val current = stats.inFlight.incrementAndGet()
                    stats.maxInFlight.updateAndGet { maxOf(it, current) }
                    try {
                        // Hold each response briefly so parallel requests overlap.
                        Thread.sleep(10)
                        val declaredStart = if (wrongContentRange && length > 1) start + 1 else start
                        val declaredEnd = if (wrongContentRange && length > 1) end + 1 else end
                        exchange.responseHeaders.add("Content-Range", "bytes $declaredStart-$declaredEnd/${data.size}")
                        exchange.sendResponseHeaders(206, length.toLong())
                        exchange.responseBody.use { it.write(data, start.toInt(), length) }
                    } finally {
                        stats.inFlight.decrementAndGet()
                    }
                }
            } catch (_: Throwable) {
                // The client closes connections when a download fails or is cancelled.
                runCatching { exchange.close() }
            }
        }
        server.start()
        return server
    }

    private fun update(url: String) = AppUpdate(
        "0.2.0",
        "Workshop Manager 0.2.0",
        "",
        assetUrl = url,
        assetName = "WorkshopManager-0.2.0.apk",
        assetSha256 = digest,
    )

    @Test
    fun downloadsInParallelRangesUsingThreadCount() = runBlocking {
        val stats = Stats()
        val server = startServer(stats = stats)
        val cache = Files.createTempDirectory("wm-update-download").toFile()
        try {
            val url = "http://127.0.0.1:${server.address.port}/asset"
            val downloader = UpdateDownloader({ HttpClients.create("") }, cache)
            val reportedTotal = AtomicLong(-1)
            val file = downloader.download(update(url), threads = 4) { _, total, _ -> reportedTotal.set(total) }
            assertEquals(File(cache, "updates/0.2.0/WorkshopManager-0.2.0.apk"), file)
            assertContentEquals(data, file.readBytes())
            assertEquals(data.size.toLong(), reportedTotal.get())
            assertTrue(stats.requests.get() >= 5, "expected probe plus several chunks, got ${stats.requests.get()}")
            assertTrue(stats.maxInFlight.get() >= 2, "expected parallel requests, got ${stats.maxInFlight.get()}")
        } finally {
            server.stop(0)
            cache.deleteRecursively()
        }
    }

    @Test
    fun streamsOnOneConnectionWhenRangesAreIgnored() = runBlocking {
        val stats = Stats()
        val server = startServer(ignoreRange = true, stats = stats)
        val cache = Files.createTempDirectory("wm-update-download").toFile()
        try {
            val url = "http://127.0.0.1:${server.address.port}/asset"
            val downloader = UpdateDownloader({ HttpClients.create("") }, cache)
            val file = downloader.download(update(url), threads = 4) { _, _, _ -> }
            assertContentEquals(data, file.readBytes())
            assertEquals(1, stats.requests.get())
        } finally {
            server.stop(0)
            cache.deleteRecursively()
        }
    }

    @Test
    fun failedRequestLeavesNoPartialFile() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/missing") { exchange ->
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }
        server.start()
        val cache = Files.createTempDirectory("wm-update-download").toFile()
        try {
            val url = "http://127.0.0.1:${server.address.port}/missing"
            val downloader = UpdateDownloader({ HttpClients.create("") }, cache)
            val update = update(url)
            assertFailsWith<IllegalStateException> { downloader.download(update, threads = 4) { _, _, _ -> } }
            val target = downloader.target(update)
            assertFalse(target.exists())
            assertTrue(target.parentFile.listFiles().orEmpty().isEmpty())
        } finally {
            server.stop(0)
            cache.deleteRecursively()
        }
    }

    @Test
    fun rejectsAnAssetWithTheWrongDigestForBothResponseModes() = runBlocking {
        for (ignoreRange in listOf(false, true)) {
            val server = startServer(ignoreRange = ignoreRange)
            try {
                assertRejected(server) { it.copy(assetSha256 = "00".repeat(32)) }
            } finally {
                server.stop(0)
            }
        }
    }

    @Test
    fun rejectsAnAssetWithoutDigestBeforeRequestingIt() = runBlocking {
        val stats = Stats()
        val server = startServer(stats = stats)
        try {
            assertRejected(server) { it.copy(assetSha256 = null) }
            assertEquals(0, stats.requests.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun rejectsIncorrectContentRangesEvenWhenTheBytesMatch() = runBlocking {
        val server = startServer(wrongContentRange = true)
        try {
            assertRejected(server)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun cancellationClosesAStalledResponseAndRemovesThePartialFile() = runBlocking {
        val bodyStarted = CompletableDeferred<Unit>()
        val releaseServer = CountDownLatch(1)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/asset") { exchange ->
            try {
                exchange.sendResponseHeaders(200, data.size.toLong())
                exchange.responseBody.write(data[0].toInt())
                exchange.responseBody.flush()
                bodyStarted.complete(Unit)
                releaseServer.await()
            } finally {
                exchange.close()
            }
        }
        server.start()
        val cache = Files.createTempDirectory("wm-update-download").toFile()
        try {
            val downloader = UpdateDownloader({ HttpClients.create("") }, cache)
            val release = update("http://127.0.0.1:${server.address.port}/asset")
            val download = launch { downloader.download(release, threads = 4) { _, _, _ -> } }
            withTimeout(5_000) {
                bodyStarted.await()
                download.cancelAndJoin()
            }
            assertTrue(downloader.target(release).parentFile.listFiles().orEmpty().isEmpty())
        } finally {
            releaseServer.countDown()
            server.stop(0)
            cache.deleteRecursively()
        }
    }

    private suspend fun assertRejected(server: HttpServer, edit: (AppUpdate) -> AppUpdate = { it }) {
        val cache = Files.createTempDirectory("wm-update-download").toFile()
        try {
            val downloader = UpdateDownloader({ HttpClients.create("") }, cache)
            val release = edit(update("http://127.0.0.1:${server.address.port}/asset"))
            assertFailsWith<IllegalStateException> {
                downloader.download(release, threads = 4) { _, _, _ -> }
            }
            val target = downloader.target(release)
            assertFalse(target.exists())
            assertTrue(target.parentFile.listFiles().orEmpty().isEmpty())
        } finally {
            cache.deleteRecursively()
        }
    }
}
