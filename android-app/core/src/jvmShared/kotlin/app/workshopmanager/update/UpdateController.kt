package app.workshopmanager.update

import app.workshopmanager.data.Settings
import app.workshopmanager.i18n.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** What the download button is doing for the release currently on screen. */
sealed interface UpdateDownloadState {
    val version: String?

    data object Idle : UpdateDownloadState {
        override val version: String? = null
    }

    data class Downloading(
        override val version: String,
        val received: Long,
        val total: Long,
        val bytesPerSecond: Long,
    ) : UpdateDownloadState

    /** Downloaded; the app is waiting for the user to allow or retry the install. */
    data class Ready(override val version: String, val file: File, val needsPermission: Boolean = false) :
        UpdateDownloadState

    data class Failed(override val version: String, val message: String) : UpdateDownloadState
}

/**
 * Checks GitHub Releases while the app runs, when the user left automatic checks on.
 * A version the user put off is not offered again; the next release asks once more.
 */
class UpdateController(
    private val scope: CoroutineScope,
    private val settings: StateFlow<Settings>,
    private val check: () -> AppUpdate?,
    private val ignoredVersion: () -> String,
    private val ignoreVersion: (String) -> Unit,
    private val startDelayMillis: Long = START_DELAY_MILLIS,
    private val intervalMillis: Long = CHECK_INTERVAL_MILLIS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val downloadFile: suspend (
        update: AppUpdate,
        threads: Int,
        onProgress: (received: Long, total: Long, bytesPerSecond: Long) -> Unit,
    ) -> File = { _, _, _ -> error("update download is not configured") },
    private val install: (File) -> UpdateInstallResult = { UpdateInstallResult.Unsupported },
    private val threads: () -> Int = { 8 },
) {
    private val _update = MutableStateFlow<AppUpdate?>(null)

    /** The release waiting for the user's answer, if any. */
    val update: StateFlow<AppUpdate?> = _update.asStateFlow()

    private val _download = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)

    /** Progress of downloading and installing [update]. */
    val download: StateFlow<UpdateDownloadState> = _download.asStateFlow()

    private var downloadJob: Job? = null
    private var downloadGeneration = 0

    fun start() {
        scope.launch {
            settings.map { it.autoUpdateCheck }.distinctUntilChanged().collectLatest { enabled ->
                if (!enabled) return@collectLatest
                delay(startDelayMillis)
                while (true) {
                    checkNow()
                    delay(intervalMillis)
                }
            }
        }
    }

    private suspend fun checkNow() {
        val found = withContext(ioDispatcher) { runCatching(check).getOrNull() } ?: return
        if (found.version == ignoredVersion()) return
        // Keep the release already on screen; it is replaced after the user answers this one.
        if (_update.value == null) {
            _download.value = UpdateDownloadState.Idle
            _update.value = found
        }
    }

    /** Downloads the offered release on the user's thread setting, then asks the system to install it. */
    fun startDownload() {
        val update = _update.value ?: return
        if (_download.value is UpdateDownloadState.Downloading) return
        val previous = downloadJob
        previous?.cancel()
        val generation = ++downloadGeneration
        _download.value = UpdateDownloadState.Downloading(update.version, 0, 0, 0)
        val job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                // Even if this retry is cancelled, keep waiting for the preceding download to clean up.
                withContext(NonCancellable) { previous?.join() }
                ensureActive()
                val file = downloadFile(update, threads()) { received, total, speed ->
                    // Progress from a cancelled download must not overwrite the current state.
                    scope.launch {
                        if (generation == downloadGeneration && _download.value is UpdateDownloadState.Downloading) {
                            _download.value = UpdateDownloadState.Downloading(update.version, received, total, speed)
                        }
                    }
                }
                if (generation != downloadGeneration) return@launch
                _download.value = UpdateDownloadState.Ready(update.version, file)
                requestInstall(update, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (!isActive) throw CancellationException()
                if (generation == downloadGeneration) {
                    _download.value = UpdateDownloadState.Failed(
                        update.version,
                        e.message ?: e.javaClass.simpleName,
                    )
                }
            }
        }
        downloadJob = job
    }

    /** Downloads again after a failure. */
    fun retryDownload() = startDownload()

    /** Stops the download and returns to the prompt so the user can decide again. */
    fun cancelDownload() {
        downloadGeneration++
        downloadJob?.cancel()
        _download.value = UpdateDownloadState.Idle
    }

    /** Asks the system again after the user granted the Android install permission. */
    fun installReady() {
        val state = _download.value as? UpdateDownloadState.Ready ?: return
        val update = _update.value ?: return
        if (update.version != state.version) return
        requestInstall(update, state.file)
    }

    private fun requestInstall(update: AppUpdate, file: File) {
        val result = runCatching { install(file) }.getOrElse { error ->
            _download.value = UpdateDownloadState.Failed(
                update.version,
                error.message ?: error.javaClass.simpleName,
            )
            return
        }
        when (result) {
            UpdateInstallResult.Started -> _download.value = UpdateDownloadState.Ready(update.version, file)
            // Stay ready: the dialog offers "安装" again once the permission screen is done.
            UpdateInstallResult.NeedsPermission ->
                _download.value = UpdateDownloadState.Ready(update.version, file, needsPermission = true)
            UpdateInstallResult.Unsupported ->
                _download.value = UpdateDownloadState.Failed(
                    update.version,
                    t("下载失败：{0}", "installer is not supported on this platform"),
                )
        }
    }

    /** The user chose "not now": hide the prompt and stop offering this version. */
    fun dismiss() {
        downloadGeneration++
        downloadJob?.cancel()
        _download.value = UpdateDownloadState.Idle
        _update.value?.let { ignoreVersion(it.version) }
        _update.value = null
    }

    companion object {
        const val START_DELAY_MILLIS = 3_000L
        const val CHECK_INTERVAL_MILLIS = 6 * 60 * 60 * 1000L
    }
}
