package app.workshopmanager.download

import android.content.Context
import android.content.Intent
import android.util.Log
import app.workshopmanager.data.Settings
import app.workshopmanager.steam.SteamSession
import app.workshopmanager.workshop.WorkshopItem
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

/** Android refuses to overwrite files that a previous install of the app created. */
internal fun isAccessError(error: Throwable): Boolean {
    val text = generateSequence(error) { it.cause }.take(8).joinToString { it.toString() }
    if ("ENOSPC" in text) return false
    return listOf("EACCES", "EPERM", "EEXIST", "Permission denied", "Operation not permitted").any { it in text }
}

/** A persisted, serial download queue; finished tasks double as the local library. */
class DownloadManager(context: Context, private val session: SteamSession, settings: StateFlow<Settings>) {
    private val appContext = context.applicationContext
    private val store = DownloadStore(File(appContext.filesDir, "downloads.json"))
    val folders = DownloadFolders(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val network = NetworkMonitor(appContext)

    private val _tasks = MutableStateFlow(store.load())
    val tasks = _tasks.asStateFlow()

    /** True while the "Wi-Fi only" preference is holding the queue back. */
    val waitingForWifi = combine(settings, network.state) { s, n -> s.wifiOnly && !n.wifi }
        .stateIn(scope, SharingStarted.Eagerly, settings.value.wifiOnly && !network.state.value.wifi)

    @Volatile private var running: Pair<Long, DownloadJob>? = null

    /** What the running task becomes when its job is stopped. */
    @Volatile private var stopStatus = DownloadStatus.Cancelled

    init {
        scope.launch {
            while (true) {
                if (_tasks.value.none { it.status == DownloadStatus.Queued }) {
                    wake.receive()
                } else {
                    combine(session.state, network.state, waitingForWifi) { s, n, waiting ->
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

    /** Brings up the foreground service; must be called while the app is visible. */
    fun startService() {
        if (_tasks.value.none { it.active }) return
        runCatching { appContext.startForegroundService(Intent(appContext, DownloadService::class.java)) }
            .onFailure { session.log.add("无法启动下载服务：${it.message}") }
    }

    fun directory(task: DownloadTask): File = folders.of(task)

    @Synchronized
    fun enqueue(item: WorkshopItem, appId: Int) {
        val existing = _tasks.value.find { it.itemId == item.id }
        if (existing?.active == true) return
        val task = DownloadTask(
            item.id, appId, item.title, item.previewUrl, item.fileSize, item.timeUpdated, DownloadStatus.Queued,
            folder = existing?.folder,
        )
        _tasks.update { list -> list.filterNot { it.itemId == item.id } + task }
        persist()
        wake.trySend(Unit)
        startService()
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
        scope.launch { directory(task).deleteRecursively() }
    }

    /** Marks the first queued task as running; atomic with [cancel] and [delete]. */
    @Synchronized
    private fun claimNext(): Pair<DownloadTask, DownloadJob>? {
        val task = _tasks.value.firstOrNull { it.status == DownloadStatus.Queued } ?: return null
        val job = DownloadJob(
            task.appId, task.itemId, directory(task),
            onVerifying = { on -> edit(task.itemId) { it.copy(verifying = on, bytesPerSecond = 0) } },
        ) { fraction, bytes, speed ->
            edit(task.itemId) { it.copy(progress = fraction, bytes = bytes, bytesPerSecond = speed) }
        }
        stopStatus = DownloadStatus.Cancelled
        running = task.itemId to job
        edit(task.itemId) { it.copy(status = DownloadStatus.Running, error = null) }
        return task to job
    }

    private fun runNext() {
        val (task, job) = claimNext() ?: return
        val id = task.itemId
        try {
            val client = session.client ?: error("尚未连接到 Steam")
            val licenses = session.licenses ?: error("许可证尚未就绪")
            session.log.add("开始下载 ${task.appId}/$id")
            val size = job.run(client, licenses)
            edit(id) { it.copy(status = DownloadStatus.Done, progress = 1f, size = size, bytesPerSecond = 0) }
            val check = job.verifiedFiles?.let { "清单校验通过：$it 个文件" } ?: "该物品没有清单，未做校验"
            session.log.add("下载完成 $id，$check\n" + FileHasher.report(directory(task)))
        } catch (t: Throwable) {
            val cause = t.cause ?: t
            val message = cause.message ?: cause.javaClass.simpleName
            val otherFolder = if (task.folder == null && isAccessError(t)) folders.alternativeName(task) else null
            if (job.cancelled) {
                edit(id) { it.copy(status = stopStatus, bytesPerSecond = 0) }
            } else if (!session.state.value.online || !network.state.value.connected) {
                // Losing the connection is not the item's fault; carry on once it is back.
                session.log.add("下载中断 $id：$message，等待重新连接")
                edit(id) { it.copy(status = DownloadStatus.Queued, bytesPerSecond = 0) }
            } else if (otherFolder != null) {
                session.log.add("无法覆盖旧文件（$message），改存到 $otherFolder")
                edit(id) { it.copy(status = DownloadStatus.Queued, folder = otherFolder, bytesPerSecond = 0) }
            } else {
                Log.e("DownloadManager", "download failed", t)
                edit(id) { it.copy(status = DownloadStatus.Failed, error = message, bytesPerSecond = 0) }
                session.log.add("下载失败 $id：$message")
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
