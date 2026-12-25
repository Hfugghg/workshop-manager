package app.workshopmanager.download

enum class DownloadStatus { Queued, Running, Paused, Done, Failed, Cancelled }

data class DownloadTask(
    val itemId: Long,
    val appId: Int,
    val title: String,
    val previewUrl: String,
    val size: Long,
    /** `time_updated` of the revision that was requested; used to detect newer versions. */
    val timeUpdated: Long,
    val status: DownloadStatus,
    val progress: Float = 0f,
    val bytes: Long = 0,
    val bytesPerSecond: Long = 0,
    val error: String? = null,
    val verifying: Boolean = false,
    /** Folder name under the public root, set when the default one could not be written. */
    val folder: String? = null,
) {
    val active get() = status == DownloadStatus.Queued || status == DownloadStatus.Running
}
