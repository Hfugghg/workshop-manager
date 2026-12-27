package app.workshopmanager.content

import app.workshopmanager.download.DownloadManager
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.steam.SteamSession
import app.workshopmanager.workshop.WorkshopApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.io.File

/** Picks where an item's files come from: the downloaded copy if there is one, otherwise Steam. */
class ContentRepository(
    cacheDir: File,
    private val session: SteamSession,
    private val api: WorkshopApi,
    private val downloads: DownloadManager,
    private val threads: () -> Int,
) {
    private val cacheRoot = File(cacheDir, "preview")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The file list of the last item looked at, possibly still loading. */
    private class Remote(val itemId: Long, val revision: Long, val client: Any?, val source: Deferred<ContentSource>)

    private var last: Remote? = null

    private fun localFolder(itemId: Long): File? {
        val task = downloads.tasks.value.find { it.itemId == itemId && it.status == DownloadStatus.Done }
        // The user may have deleted the files from the Download folder; fall back to Steam then.
        return task?.let { downloads.directory(it) }?.takeIf { !it.list().isNullOrEmpty() }
    }

    fun hasLocalCopy(itemId: Long): Boolean = localFolder(itemId) != null

    /** Starts reading the file list ahead of [open]; no file contents are fetched. */
    fun prepare(itemId: Long, revision: Long) {
        if (!hasLocalCopy(itemId)) remote(itemId, revision)
    }

    suspend fun open(itemId: Long, revision: Long): ContentSource =
        withContext(Dispatchers.IO) {
            localFolder(itemId)?.let { LocalSource(it, downloads.folders.isPublic(it)) }
        } ?: remote(itemId, revision).await()

    /** Reuses the last request unless it failed, the item changed or Steam has reconnected since. */
    @Synchronized
    private fun remote(itemId: Long, revision: Long): Deferred<ContentSource> {
        last?.let {
            val same = it.itemId == itemId && it.revision == revision && it.client === session.client
            if (same && !it.source.isCancelled) return it.source
            it.source.cancel()
        }
        val source = scope.async { openRemote(itemId) }
        last = Remote(itemId, revision, session.client, source)
        return source
    }

    private suspend fun openRemote(itemId: Long): ContentSource {
        val ref = api.contentRef(itemId)
        // Keyed by revision, so an updated item never shows stale files.
        val cacheDir = File(cacheRoot, "${itemId}_${ref.manifestId}")
        trimCache(keep = cacheDir)
        cacheDir.mkdirs()
        cacheDir.setLastModified(System.currentTimeMillis())
        return when {
            ref.fileUrl.isNotEmpty() -> {
                val file = ContentFile(ref.fileName.substringAfterLast('/').ifEmpty { "$itemId" }, ref.fileSize)
                WebSource(cacheDir, session.httpClient, ref.fileUrl, file)
            }
            ref.manifestId != 0L -> DepotSource.open(session, ref.appId, ref.manifestId, cacheDir, threads)
            else -> error("这个物品没有可浏览的文件")
        }
    }

    /** Drops the least recently opened items once previews take too much space. */
    private fun trimCache(keep: File) {
        val items = cacheRoot.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        for (dir in items) {
            total += dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            if (total > MAX_CACHE_BYTES && dir != keep) dir.deleteRecursively()
        }
    }

    private companion object {
        const val MAX_CACHE_BYTES = 1L shl 30
    }
}
