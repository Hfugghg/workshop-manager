package app.workshopmanager.update

import app.workshopmanager.content.safeFileName
import app.workshopmanager.i18n.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

/** Tries per chunk before the whole download is given up. */
private const val MAX_ATTEMPTS = 3

/**
 * Downloads a release asset into the app's cache in parallel byte ranges. The number of connections
 * follows the download thread setting, the same one Workshop item downloads use.
 */
class UpdateDownloader(
    private val client: () -> OkHttpClient,
    private val cacheDir: File,
    private val userAgent: String = "WorkshopManager",
) {
    /** Where [update] is saved: `updates/<version>/<asset name>` inside the cache. */
    fun target(update: AppUpdate): File {
        val fromUrl = update.assetUrl?.substringBefore('?')?.substringAfterLast('/')
        val name = safeFileName(update.assetName ?: fromUrl?.takeIf { it.isNotBlank() } ?: "update")
        return File(cacheDir, "updates/${update.version}/$name")
    }

    /**
     * Blocks until the whole package is on disk; returns the saved file. If the server ignores range
     * requests the file is streamed on one connection instead.
     */
    suspend fun download(
        update: AppUpdate,
        threads: Int,
        onProgress: (received: Long, total: Long, bytesPerSecond: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val url = update.assetUrl ?: error(t("下载失败：{0}", "no package for this platform"))
        val target = target(update)
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, target.name + ".part")
        part.delete()
        val http = client()
        val workers = threads.coerceIn(1, 32)
        val started = System.currentTimeMillis()
        val received = AtomicLong(0)
        val progressLock = Any()
        var total = -1L
        var lastEmit = 0L
        var lastSpeed = 0L

        fun report(force: Boolean = false) {
            synchronized(progressLock) {
                val now = System.currentTimeMillis()
                if (!force && now - lastEmit < 200) return
                lastEmit = now
                val done = received.get()
                lastSpeed = if (now > started) done * 1000 / (now - started) else 0
                onProgress(done, total, lastSpeed)
            }
        }

        fun receive(bytes: Int) {
            received.addAndGet(bytes.toLong())
            report()
        }

        var complete = false
        try {
            val probe = http.newCall(request(url, "bytes=0-0"))
            val cancellation = coroutineContext[Job]?.invokeOnCompletion { if (it != null) probe.cancel() }
            try {
                probe.execute().use { response ->
                    when {
                        response.code == 206 -> {
                            total = parseTotal(response.header("Content-Range"))
                        }
                        // Range was ignored: this response already carries the whole file.
                        response.code == 200 -> {
                            val length = response.body.contentLength()
                            if (length > 0) total = length
                            RandomAccessFile(part, "rw").use { output ->
                                output.setLength(0)
                                response.body.byteStream().use { input ->
                                    val buffer = ByteArray(64 * 1024)
                                    while (true) {
                                        coroutineContext.ensureActive()
                                        val read = input.read(buffer)
                                        if (read < 0) break
                                        output.write(buffer, 0, read)
                                        receive(read)
                                    }
                                }
                            }
                            if (total < 0) total = received.get()
                            moveIntoPlace(part, target)
                            complete = true
                            report(force = true)
                            return@withContext target
                        }
                        else -> error(t("下载失败：HTTP {0}", response.code))
                    }
                }
            } finally {
                cancellation?.dispose()
            }

            if (total < 0) error(t("下载失败：{0}", "Content-Range"))
            val free = target.parentFile?.usableSpace
            if (total > 0 && free != null && free in 1 until total) {
                error(t("存储空间不足，请清理后重试"))
            }
            if (total == 0L) {
                part.writeBytes(ByteArray(0))
            } else {
                downloadRanges(http, url, part, total, workers) { receive(it) }
            }
            check(received.get() == total) { t("下载失败：{0}", "size mismatch") }
            moveIntoPlace(part, target)
            complete = true
            report(force = true)
            target
        } finally {
            if (!complete) part.delete()
        }
    }

    private suspend fun downloadRanges(
        http: OkHttpClient,
        url: String,
        part: File,
        total: Long,
        threads: Int,
        onBytes: (Int) -> Unit,
    ) {
        RandomAccessFile(part, "rw").use { it.setLength(total) }
        // Enough chunks for every worker to stay busy, but not so small that requests dominate.
        val chunkSize = (total / (threads * 4L)).coerceIn(256L * 1024, 4L * 1024 * 1024).coerceAtMost(total)
        val chunks = (total + chunkSize - 1) / chunkSize
        val workers = minOf(threads.toLong(), chunks).toInt().coerceAtLeast(1)
        val cursor = AtomicLong(0)
        FileChannel.open(part.toPath(), StandardOpenOption.WRITE).use { channel ->
            coroutineScope {
                repeat(workers) {
                    launch {
                        while (true) {
                            val start = cursor.getAndAdd(chunkSize)
                            if (start >= total) break
                            val end = minOf(start + chunkSize, total) - 1
                            fetchRange(http, url, start, end, channel, onBytes)
                        }
                    }
                }
            }
        }
    }

    private suspend fun fetchRange(
        http: OkHttpClient,
        url: String,
        start: Long,
        end: Long,
        channel: FileChannel,
        onBytes: (Int) -> Unit,
    ) {
        var attempt = 0
        while (true) {
            coroutineContext.ensureActive()
            val call = http.newCall(request(url, "bytes=$start-$end"))
            val cancellation = coroutineContext[Job]?.invokeOnCompletion { if (it != null) call.cancel() }
            var counted = 0
            try {
                call.execute().use { response ->
                    if (response.code != 206) error(t("下载失败：HTTP {0}", response.code))
                    val input = response.body.byteStream()
                    var position = start
                    var remaining = end - start + 1
                    val buffer = ByteArray(64 * 1024)
                    while (remaining > 0) {
                        coroutineContext.ensureActive()
                        val want = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = input.read(buffer, 0, want)
                        if (read < 0) error(t("下载失败：{0}", "connection closed"))
                        var offset = 0
                        while (offset < read) {
                            val written = channel.write(ByteBuffer.wrap(buffer, offset, read - offset), position)
                            if (written <= 0) error(t("下载失败：{0}", "write failed"))
                            position += written
                            offset += written
                        }
                        remaining -= read
                        onBytes(read)
                        counted += read
                    }
                    check(remaining == 0L) { t("下载失败：{0}", "range incomplete") }
                    return
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                coroutineContext.ensureActive()
                // The retry starts this range over, so do not count its bytes twice.
                if (counted > 0) onBytes(-counted)
                attempt++
                if (attempt >= MAX_ATTEMPTS) throw e
                delay(500L * attempt)
            } finally {
                cancellation?.dispose()
            }
        }
    }

    private fun request(url: String, range: String): Request = Request.Builder()
        .url(url)
        .header("User-Agent", userAgent)
        .header("Accept", "application/octet-stream")
        // Byte offsets only line up with the file if the response is not compressed.
        .header("Accept-Encoding", "identity")
        .header("Range", range)
        .build()

    private fun parseTotal(header: String?): Long =
        header?.substringAfterLast('/', "")?.trim()?.toLongOrNull() ?: -1L

    private fun moveIntoPlace(part: File, target: File) {
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
    }
}
