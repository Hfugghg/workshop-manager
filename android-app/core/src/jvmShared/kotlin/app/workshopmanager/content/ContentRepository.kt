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
    private val cell: () -> Int,
) {
    private val cacheRoot = File(cacheDir, "preview")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The file list of the last item looked at, possibly still loading. */
    private class Remote(
        val itemId: Long,
        val revision: Long,
        val client: Any?,
        val cell: Int,
        val source: Deferred<ContentSource>,
    )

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

    /** Reuses the last request unless it failed, the item or region changed or Steam has reconnected since. */
    @Synchronized
    private fun remote(itemId: Long, revision: Long): Deferred<ContentSource> {
        val region = cell()
        last?.let {
            val same = it.itemId == itemId && it.revision == revision && it.client === session.client &&
                it.cell == region
            if (same) return it.source
            it.source.cancel()
        }
        val source = scope.async { openRemote(itemId, region) }
        val entry = Remote(itemId, revision, session.client, region, source)
        last = entry
        // A failed request must not be reused, or "retry" would keep returning the same error.
        source.invokeOnCompletion { cause ->
            if (cause != null) synchronized(this) { if (last === entry) last = null }
        }
        return source
    }

    private suspend fun openRemote(itemId: Long, region: Int): ContentSource {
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
            ref.manifestId != 0L -> DepotSource.open(session, ref.appId, ref.manifestId, cacheDir, threads, region)
            else -> error("这个物品没有可浏览的文件")
        }
    }

    /** Drops the least recently opened items once previews take too much space. */
    private fun trimCache(keep: File) {
        val now = System.currentTimeMillis()
        val items = cacheRoot.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        for (dir in items) {
            val files = dir.walkTopDown().filter { it.isFile }.toList()
            for (file in files) {
                // A live .part is sparse: its logical length is the whole file, most of it not on disk.
                if (file.name.endsWith(".part")) {
                    if (now - file.lastModified() > STALE_PART_MS) file.delete()
                    continue
                }
                total += file.length()
            }
            // There is no close hook tying a directory to its source, so a directory opened recently
            // or still holding a .part may be in use by a preview; leaving it alone is the cheaper error.
            val inUse = dir == keep || now - dir.lastModified() < RECENT_MS ||
                files.any { it.name.endsWith(".part") && it.exists() }
            if (total > MAX_CACHE_BYTES && !inUse) dir.deleteRecursively()
        }
    }

    private companion object {
        const val MAX_CACHE_BYTES = 1L shl 30
        const val RECENT_MS = 10 * 60 * 1000L
        const val STALE_PART_MS = 24 * 60 * 60 * 1000L
    }
}
