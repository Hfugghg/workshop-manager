package app.workshopmanager.desktop

import app.workshopmanager.download.DownloadFolders
import app.workshopmanager.download.NetworkState
import app.workshopmanager.platform.AppPlatform
import app.workshopmanager.platform.Preferences
import app.workshopmanager.platform.SecretStore
import app.workshopmanager.update.UpdateInstallResult
import app.workshopmanager.update.UpdateTarget
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DesktopPlatform(val paths: DesktopPaths = DesktopPaths(), os: DesktopOs = DesktopOs.current) : AppPlatform {
    private val preferences = ConcurrentHashMap<String, FilePreferences>()

    override val dataDir: File = paths.data.apply { mkdirs() }
    override val cacheDir: File = paths.cache.apply { mkdirs() }
    override val downloadFolders = DownloadFolders(File(dataDir, "workshop"), paths.downloads)

    // Written by the build from wm.versionName; absent only when the resource is missing.
    override val appVersion: String = runCatching {
        DesktopPlatform::class.java.getResourceAsStream("/wm-version.txt")?.bufferedReader()?.use { it.readText().trim() }
    }.getOrNull().orEmpty().ifBlank { "0.0.0" }
    override val updateTarget: UpdateTarget =
        if (os == DesktopOs.Windows) UpdateTarget.WINDOWS else UpdateTarget.LINUX

    override val secrets: SecretStore = when (os) {
        DesktopOs.Windows -> DpapiSecretStore(preferences("session"))
        DesktopOs.Linux -> MemorySecretStore()
    }

    // Desktop connections are not metered, and a lost one surfaces as the Steam session going offline.
    override val network = MutableStateFlow(NetworkState(connected = true, wifi = true))

    override val deviceName = "Workshop Manager $os"
    override val defaultDownloadThreads = 16

    override fun preferences(name: String): Preferences =
        preferences.getOrPut(name) { FilePreferences(File(paths.data, "$name.json")) }

    // A desktop process is not suspended while its window is open.
    override fun keepDownloadsAlive() = Unit

    override fun installUpdate(file: File): UpdateInstallResult {
        if (updateTarget != UpdateTarget.WINDOWS || !file.extension.equals("exe", ignoreCase = true)) {
            return UpdateInstallResult.Unsupported
        }
        ProcessBuilder(file.absolutePath).start()
        return UpdateInstallResult.Started
    }
}
