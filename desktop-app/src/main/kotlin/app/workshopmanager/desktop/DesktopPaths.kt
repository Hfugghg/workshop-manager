package app.workshopmanager.desktop

import com.sun.jna.platform.win32.KnownFolders
import com.sun.jna.platform.win32.Shell32Util
import java.io.File

/** The systems the desktop app runs on. Anything that differs between them branches on this. */
enum class DesktopOs {
    Windows, Linux;

    companion object {
        val current = if (System.getProperty("os.name").startsWith("Windows")) Windows else Linux
    }
}

/** Where each system expects an application to keep its files. */
class DesktopPaths(os: DesktopOs = DesktopOs.current) {
    private val home = File(System.getProperty("user.home"))

    val data: File
    val cache: File

    /** The folder inside the user's Downloads that holds downloaded items. */
    val downloads: File

    init {
        val userDownloads = when (os) {
            DesktopOs.Windows -> {
                val local = File(System.getenv("LOCALAPPDATA") ?: File(home, "AppData/Local").path, "WorkshopManager")
                data = File(local, "data")
                cache = File(local, "cache")
                // The user may have moved the folder to another drive.
                runCatching { File(Shell32Util.getKnownFolderPath(KnownFolders.FOLDERID_Downloads)) }
                    .getOrDefault(File(home, "Downloads"))
            }
            DesktopOs.Linux -> {
                data = File(xdg("XDG_DATA_HOME", ".local/share"), "workshop-manager")
                cache = File(xdg("XDG_CACHE_HOME", ".cache"), "workshop-manager")
                xdg("XDG_DOWNLOAD_DIR", "Downloads")
            }
        }
        downloads = File(userDownloads, "WorkshopManager")
    }

    private fun xdg(variable: String, fallback: String) =
        System.getenv(variable)?.takeIf { it.isNotEmpty() }?.let(::File) ?: File(home, fallback)
}
