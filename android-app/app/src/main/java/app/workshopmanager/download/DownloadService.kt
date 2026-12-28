package app.workshopmanager.download

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import app.workshopmanager.App
import app.workshopmanager.MainActivity
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.formatBytes
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/** Keeps the process alive and shows progress while the download queue has work. */
class DownloadService : Service() {
    private val downloads get() = (application as App).store.downloads
    private val manager by lazy { getSystemService(NotificationManager::class.java) }
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "workshopmanager:download")
    }
    private val scope = MainScope()
    private var watcher: Job? = null

    /** Items seen in the queue since the service started, for the summary at the end. */
    private val handled = mutableSetOf<Long>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        manager.createNotificationChannel(
            NotificationChannel(PROGRESS_CHANNEL, t("下载进度"), NotificationManager.IMPORTANCE_LOW)
        )
        manager.createNotificationChannel(
            NotificationChannel(RESULT_CHANNEL, t("下载结果"), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = progressNotification(downloads.tasks.value, downloads.waitingForWifi.value)
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(PROGRESS_ID, notification)
            }
        } catch (e: Exception) {
            // The system may refuse when it restarts the service in the background. Downloads now
            // stop silently unless the user is told why.
            val text = t("后台下载受限，请保持应用在前台")
            (application as App).store.session.log.add(text)
            notifyResult(t("下载结果"), text)
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_PAUSE) downloads.pauseAll()
        watcher?.cancel()
        watcher = scope.launch { watch() }
        return START_STICKY
    }

    private suspend fun watch() {
        combine(downloads.tasks, downloads.waitingForWifi, ::Pair).conflate().collect { (tasks, waiting) ->
            handled += tasks.filter { it.active }.map { it.itemId }
            keepAwake(tasks.any { it.status == DownloadStatus.Running })
            if (tasks.none { it.active }) {
                finish(tasks)
            } else {
                manager.notify(PROGRESS_ID, progressNotification(tasks, waiting))
                // The system drops notification updates that come too fast.
                delay(500)
            }
        }
    }

    private fun finish(tasks: List<DownloadTask>) {
        val mine = tasks.filter { it.itemId in handled }
        val done = mine.count { it.status == DownloadStatus.Done }
        val failed = mine.count { it.status == DownloadStatus.Failed }
        if (done + failed > 0) {
            val title = when {
                done > 0 && failed > 0 -> t("{0} 项下载完成，{1} 项失败", done, failed)
                done > 0 -> t("{0} 项下载完成", done)
                else -> t("{0} 项失败", failed)
            }
            val names = mine.filter { it.status == DownloadStatus.Done || it.status == DownloadStatus.Failed }
                .joinToString(t(", ")) { it.title }
            // A count alone hides why something failed; show the first reason under the titles.
            val reason = mine.firstOrNull { it.status == DownloadStatus.Failed }
                ?.error?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
            val text = if (reason == null) names else t("{0} · {1}", names, reason)
            notifyResult(title, text)
        }
        handled.clear()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun progressNotification(tasks: List<DownloadTask>, waitingForWifi: Boolean): Notification {
        val running = tasks.firstOrNull { it.status == DownloadStatus.Running }
        val queued = tasks.count { it.status == DownloadStatus.Queued }
        val text = when {
            running?.verifying == true -> t("校验中")
            running != null -> {
                val percent = (running.progress * 100).toInt()
                val speed = "${formatBytes(running.bytesPerSecond)}/s"
                if (queued > 0) {
                    t("{0}% · {1} · 还有 {2} 项", percent, speed, queued)
                } else {
                    t("{0}% · {1}", percent, speed)
                }
            }
            waitingForWifi -> t("等待 Wi-Fi · {0} 项", queued)
            else -> t("等待连接 · {0} 项", queued)
        }
        val pause = PendingIntent.getService(
            this, 0, Intent(this, DownloadService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return builder(PROGRESS_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(running?.title ?: t("下载队列"))
            .setContentText(text)
            .setProgress(100, ((running?.progress ?: 0f) * 100).toInt(), running == null || running.verifying)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, t("全部暂停"), pause).build())
            .build()
    }

    private fun builder(channel: String) = Notification.Builder(this, channel).setContentIntent(
        PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).putExtra(EXTRA_OPEN_DOWNLOADS, true),
            PendingIntent.FLAG_IMMUTABLE,
        )
    )

    private fun notifyResult(title: String, text: String) {
        manager.notify(
            RESULT_ID,
            builder(RESULT_CHANNEL).setContentTitle(title).setContentText(text)
                .setSmallIcon(android.R.drawable.stat_sys_download_done).setAutoCancel(true).build(),
        )
    }

    // Held only while a task is running and released in onDestroy; the release is paired across
    // watch() and onDestroy(), which the lint heuristic cannot see.
    @SuppressLint("WakelockTimeout", "Wakelock")
    private fun keepAwake(on: Boolean) {
        if (on && !wakeLock.isHeld) wakeLock.acquire()
        if (!on && wakeLock.isHeld) wakeLock.release()
    }

    /** Android 15+ limits how long a data sync service may run in the background. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        downloads.pauseAll()
        // Pausing every task without a word looks like the download just vanished.
        val text = t("后台下载受限，请保持应用在前台")
        (application as App).store.session.log.add(text)
        notifyResult(t("下载结果"), text)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        keepAwake(false)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_OPEN_DOWNLOADS = "app.workshopmanager.OPEN_DOWNLOADS"
        private const val PROGRESS_CHANNEL = "download-progress"
        private const val RESULT_CHANNEL = "download-result"
        private const val PROGRESS_ID = 1
        private const val RESULT_ID = 2
        private const val ACTION_PAUSE = "app.workshopmanager.PAUSE_DOWNLOADS"
    }
}
