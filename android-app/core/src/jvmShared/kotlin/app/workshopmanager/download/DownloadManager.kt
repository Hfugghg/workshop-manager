package app.workshopmanager.download

import app.workshopmanager.data.Settings
import app.workshopmanager.i18n.t
import app.workshopmanager.platform.AppPlatform
import app.workshopmanager.steam.SteamSession
import app.workshopmanager.workshop.WorkshopItem
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** Whether writing failed because the existing files may not be overwritten, as after an Android reinstall. */
internal fun isAccessError(error: Throwable): Boolean {
    val text = generateSequence(error) { it.cause }.take(8).joinToString { it.toString() }
    if ("ENOSPC" in text) return false
    return listOf("EACCES", "EPERM", "EEXIST", "Permission denied", "Operation not permitted").any { it in text }
}

/** A short, actionable sentence for the task row; the raw exception only ever goes to the log. */
private fun failureText(error: Throwable): String {
    val text = generateSequence(error) { it.cause }.take(8).joinToString { it.toString() }
    val lower = text.lowercase()
    return when {
        "ENOSPC" in text -> t("存储空间不足，请清理后重试")
        listOf("EROFS", "EACCES", "permission denied", "access denied").any { it in text || it in lower } ->
            t("没有写入权限，请检查存储或更换下载目录")
        "404" in text || "not found" in lower -> t("作者删除或隐藏了它")
        "timeout" in lower || "timed out" in lower -> t("请检查网络连接")
        else -> {
            val cause = error.cause ?: error
            t("下载失败：{0}", cause.message ?: cause.javaClass.simpleName)
        }
    }
}

/** A persisted, serial download queue; finished tasks double as the local library. */
class DownloadManager(
    private val platform: AppPlatform,
    private val session: SteamSession,
    private val settings: StateFlow<Settings>,
) {
    private val store = DownloadStore(File(platform.dataDir, "downloads.json"), session.log::add)
    val folders = platform.downloadFolders
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, error ->
            // A failed coroutine must never stop the queue silently or crash the process.
            session.log.add("下载队列异常：$error")
        },
    )
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val network = platform.network

    private val _tasks = MutableStateFlow(store.load())
    val tasks = _tasks.asStateFlow()

    /** True while the "Wi-Fi only" preference is holding the queue back. */
    val waitingForWifi = combine(settings, network) { s, n -> s.wifiOnly && !n.wifi }
        .stateIn(scope, SharingStarted.Eagerly, settings.value.wifiOnly && !network.value.wifi)

    @Volatile private var running: Pair<Long, DownloadJob>? = null

    /** What the running task becomes when its job is stopped. */
    @Volatile private var stopStatus = DownloadStatus.Cancelled

    init {
        scope.launch {
            while (true) {
                if (_tasks.value.none { it.status == DownloadStatus.Queued }) {
                    wake.receive()
                } else {
                    combine(session.state, network, waitingForWifi) { s, n, waiting ->
                        s.online && session.licenses != null && n.connected && !waiting
                    }.first { it }
                    runNext()
                }
            }
        }
        scope.launch {
            waitingForWifi.collect { if (it) stopRunning(DownloadStatus.Queued) }
        }
    }

    /** Keeps the app running while there is queued work; must be called while the app is visible. */
    fun startService() {
        if (_tasks.value.any { it.active }) platform.keepDownloadsAlive()
    }

    fun directory(task: DownloadTask): File = folders.of(task)

    /** @return false when an equivalent task is already waiting or running. */
    @Synchronized
    fun enqueue(item: WorkshopItem, appId: Int): Boolean {
        val existing = _tasks.value.find { it.itemId == item.id }
        if (existing?.active == true) return false
        val task = DownloadTask(
            item.id, appId, item.title, item.previewUrl, item.fileSize, item.timeUpdated, DownloadStatus.Queued,
            folder = existing?.folder,
        )
        _tasks.update { list -> list.filterNot { it.itemId == item.id } + task }
        persist()
        wake.trySend(Unit)
        startService()
        return true
    }

    /** Queues a paused, failed or cancelled task again; files already on disk are reused. */
    fun retry(itemId: Long) {
        edit(itemId) { it.copy(status = DownloadStatus.Queued, error = null) }
        persist()
        wake.trySend(Unit)
        startService()
    }

    @Synchronized
    fun pause(itemId: Long) = stop(itemId, DownloadStatus.Paused)

    @Synchronized
    fun pauseAll() = _tasks.value.filter { it.active }.sortedBy { it.status == DownloadStatus.Running }
        .forEach { stop(it.itemId, DownloadStatus.Paused) }

    @Synchronized
    fun cancel(itemId: Long) = stop(itemId, DownloadStatus.Cancelled)

    @Synchronized
    fun resumeAll() {
        _tasks.update { list ->
            list.map { if (it.status == DownloadStatus.Paused) it.copy(status = DownloadStatus.Queued) else it }
        }
        persist()
        wake.trySend(Unit)
        startService()
    }

    /** Empties the queue without deleting files: entries with something on disk stay as cancelled. */
    @Synchronized
    fun clearQueue() {
        stopRunning(DownloadStatus.Cancelled)
        val current = running?.first
        _tasks.update { list ->
            list.mapNotNull {
                when {
                    it.status == DownloadStatus.Done || it.itemId == current -> it
                    directory(it).list().isNullOrEmpty() -> null
                    else -> it.copy(status = DownloadStatus.Cancelled)
                }
            }
        }
        persist()
    }

    private fun stop(itemId: Long, status: DownloadStatus) {
        if (running?.first == itemId) {
            stopRunning(status)
        } else {
            edit(itemId) {
                val stoppable = it.status == DownloadStatus.Queued || it.status == DownloadStatus.Paused
                if (stoppable) it.copy(status = status) else it
            }
            persist()
        }
    }

    @Synchronized
    private fun stopRunning(status: DownloadStatus) {
        val job = running?.second ?: return
        stopStatus = status
        job.cancel()
    }

    /** Removes the task and its files. */
    @Synchronized
    fun delete(itemId: Long) {
        val task = _tasks.value.find { it.itemId == itemId } ?: return
        if (task.status == DownloadStatus.Running) return
        _tasks.update { list -> list.filterNot { it.itemId == itemId } }
        persist()
        scope.launch {
            // The entry is gone either way, but files locked by another program would silently stay.
            if (!directory(task).deleteRecursively()) {
                session.log.add(t("部分文件未能删除，请关闭占用文件的程序后重试"))
            }
        }
    }

    /** Marks the first queued task as running; atomic with [cancel] and [delete]. */
    @Synchronized
    private fun claimNext(): Pair<DownloadTask, DownloadJob>? {
        val task = _tasks.value.firstOrNull { it.status == DownloadStatus.Queued } ?: return null
        val job = DownloadJob(
            task.appId, task.itemId, directory(task),
            onVerifying = { on -> edit(task.itemId) { it.copy(verifying = on, bytesPerSecond = 0) } },
            threads = settings.value.downloadThreads,
            cell = settings.value.downloadCell,
        ) { fraction, bytes, speed ->
            edit(task.itemId) { it.copy(progress = fraction, bytes = bytes, bytesPerSecond = speed) }
        }
        stopStatus = DownloadStatus.Cancelled
        running = task.itemId to job
        edit(task.itemId) { it.copy(status = DownloadStatus.Running, error = null) }
        return task to job
    }

    private fun runNext() {
        // This runs in the queue's only coroutine; an exception here would silently stop all downloads.
        val claimed = runCatching { claimNext() }.getOrElse {
            session.log.add("读取下载队列失败：$it")
            null
        } ?: return
        val (task, job) = claimed
        val id = task.itemId
        try {
            // A single item used to start into a full disk and fail with a raw ENOSPC.
            val free = platform.freeSpace()
            if (free != null && task.size > 0 && task.size > free) {
                session.log.add("空间不足 $id：需要 ${task.size} 字节，剩余 $free 字节")
                edit(id) {
                    it.copy(
                        status = DownloadStatus.Failed,
                        error = t("存储空间不足，请清理后重试"),
                        bytesPerSecond = 0,
                    )
                }
                return
            }
            val client = session.client ?: error(t("尚未连接到 Steam"))
            val licenses = session.licenses ?: error(t("许可证尚未就绪"))
            session.log.add("开始下载 ${task.appId}/$id")
            val size = job.run(client, licenses)
            edit(id) { it.copy(status = DownloadStatus.Done, progress = 1f, size = size, bytesPerSecond = 0) }
            // The download is already Done; a failing diagnostic must not turn it back into Failed.
            runCatching {
                val check = job.verifiedFiles?.let { "清单校验通过：$it 个文件" } ?: "该物品没有清单，未做校验"
                // A cheap summary: hashing every file here blocked the queue and flooded the log.
                session.log.add("下载完成 $id，共 ${job.fileCount} 个文件，$size 字节，$check")
            }.onFailure { session.log.add("下载完成后的检查失败 $id：$it") }
        } catch (t: Throwable) {
            val cause = t.cause ?: t
            val message = cause.message ?: cause.javaClass.simpleName
            val otherFolder = if (task.folder == null && isAccessError(t)) folders.alternativeName(task) else null
            if (job.cancelled) {
                edit(id) { it.copy(status = stopStatus, bytesPerSecond = 0) }
            } else if (!session.state.value.online || !network.value.connected) {
                // Losing the connection is not the item's fault; carry on once it is back.
                session.log.add("下载中断 $id：$message，等待重新连接")
                edit(id) { it.copy(status = DownloadStatus.Queued, bytesPerSecond = 0) }
            } else if (otherFolder != null) {
                session.log.add("无法覆盖旧文件（$message），改存到 $otherFolder")
                edit(id) { it.copy(status = DownloadStatus.Queued, folder = otherFolder, bytesPerSecond = 0) }
            } else {
                // The task row gets a short, actionable sentence; the raw exception and stack stay in the log.
                val errorText = failureText(t)
                session.log.add("下载失败 $id：$message\n" + t.stackTraceToString())
                edit(id) { it.copy(status = DownloadStatus.Failed, error = errorText, bytesPerSecond = 0) }
            }
        } finally {
            running = null
            persist()
        }
    }

    private fun edit(itemId: Long, change: (DownloadTask) -> DownloadTask) {
        _tasks.update { list -> list.map { if (it.itemId == itemId) change(it) else it } }
    }

    @Synchronized
    private fun persist() = store.save(_tasks.value)
}
