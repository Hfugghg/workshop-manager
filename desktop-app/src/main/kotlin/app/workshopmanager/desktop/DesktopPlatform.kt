package app.workshopmanager.desktop

import app.workshopmanager.download.DownloadFolders
import app.workshopmanager.download.NetworkState
import app.workshopmanager.platform.AppPlatform
import app.workshopmanager.platform.Preferences
import app.workshopmanager.platform.SecretStore
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DesktopPlatform(val paths: DesktopPaths = DesktopPaths(), os: DesktopOs = DesktopOs.current) : AppPlatform {
    private val preferences = ConcurrentHashMap<String, FilePreferences>()

    override val dataDir: File = paths.data.apply { mkdirs() }
    override val cacheDir: File = paths.cache.apply { mkdirs() }
    override val downloadFolders = DownloadFolders(File(dataDir, "workshop"), paths.downloads)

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
}
