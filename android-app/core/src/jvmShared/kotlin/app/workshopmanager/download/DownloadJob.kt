package app.workshopmanager.download

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.depotdownloader.DepotDownloader
import `in`.dragonbra.javasteam.depotdownloader.IDownloadListener
import `in`.dragonbra.javasteam.depotdownloader.data.DownloadItem
import `in`.dragonbra.javasteam.depotdownloader.data.PubFileItem
import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.steamclient.SteamClient
import java.io.File
import java.util.concurrent.CancellationException

/** One cancellable Workshop item download with the forked JavaSteam depotdownloader. */
class DownloadJob(
    private val appId: Int,
    private val itemId: Long,
    private val outDir: File,
    private val onVerifying: (Boolean) -> Unit,
    private val threads: Int,
    private val cell: Int,
    private val onProgress: (fraction: Float, bytes: Long, bytesPerSecond: Long) -> Unit,
) : IDownloadListener {
    @Volatile private var downloader: DepotDownloader? = null
    @Volatile var cancelled = false
        private set
    @Volatile private var failure: Throwable? = null
    private var started = 0L
    private var lastEmit = 0L
    @Volatile private var lastBytes = 0L
    @Volatile private var lastSpeed = 0L

    /** Number of files matched against the manifest, or null if the item has no manifest. */
    var verifiedFiles: Int? = null
        private set

    /** Number of files written, set by [run]. */
    var fileCount = 0
        private set

    /** Blocks until downloaded and verified; returns the size in bytes or throws. */
    fun run(client: SteamClient, licenses: List<License>): Long {
        download(client, licenses)
        var result = verify()
        if (result != null && result.mismatched.isNotEmpty()) {
            ContentVerifier.forgetInstalled(outDir)
            download(client, licenses)
            result = verify()
        }
        val broken = result?.mismatched.orEmpty()
        check(broken.isEmpty()) { t("校验失败：{0} 个文件与清单不一致（{1}）", broken.size, broken.first()) }
        verifiedFiles = result?.checked

        val files = outDir.walkTopDown().onEnter { it.name != ".DepotDownloader" }
            .filter { it.isFile }.toList()
        fileCount = files.size
        // An empty manifest leaves nothing to show; files that exist but are all 0 bytes are still valid.
        check(verifiedFiles != 0 && fileCount > 0) { t("没有下载到任何文件") }
        return files.sumOf { it.length() }
    }

    private fun verify(): ContentVerifier.Result? {
        onVerifying(true)
        try {
            return ContentVerifier.verify(outDir) { if (cancelled) throw CancellationException() }
        } finally {
            onVerifying(false)
        }
    }

    private fun download(client: SteamClient, licenses: List<License>) {
        started = System.currentTimeMillis()
        failure = null
        try {
            DepotDownloader(client, licenses, false, false, threads, 8, 1, cellId = cell.takeIf { it > 0 }).use { dd ->
                downloader = dd
                if (cancelled) throw CancellationException()
                dd.addListener(this)
                WorkshopPatch.ensureFileTypesSupported()
                dd.add(PubFileItem(appId, itemId, false, outDir.absolutePath, false, false))
                dd.finishAdding()
                dd.awaitCompletion()
            }
        } catch (t: Throwable) {
            throw failure ?: t
        } finally {
            downloader = null
        }
    }

    fun cancel() {
        cancelled = true
        // awaitCompletion() only returns once the future is settled; closing the downloader does not do that.
        downloader?.getCompletion()?.cancel(false)
    }

    override fun onDownloadFailed(item: DownloadItem, error: Throwable) {
        failure = error
        // The library never settles the future after a failure, so do it here.
        downloader?.getCompletion()?.completeExceptionally(error)
    }

    // The last chunk of each file is reported here instead of onChunkCompleted.
    override fun onFileCompleted(depotId: Int, fileName: String, depotPercentComplete: Float) {
        onProgress(depotPercentComplete, lastBytes, lastSpeed)
    }

    override fun onChunkCompleted(
        depotId: Int,
        depotPercentComplete: Float,
        compressedBytes: Long,
        uncompressedBytes: Long,
    ) {
        val now = System.currentTimeMillis()
        if (now - lastEmit < 200 && depotPercentComplete < 1f) return
        lastEmit = now
        lastBytes = uncompressedBytes
        lastSpeed = compressedBytes * 1000 / (now - started).coerceAtLeast(1)
        onProgress(depotPercentComplete, lastBytes, lastSpeed)
    }
}
