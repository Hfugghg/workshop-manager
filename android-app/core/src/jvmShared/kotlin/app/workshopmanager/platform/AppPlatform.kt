package app.workshopmanager.platform

import app.workshopmanager.download.DownloadFolders
import app.workshopmanager.download.NetworkState
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** What the shared services need from the system they run on. */
interface AppPlatform {
    /** Private storage that survives restarts. */
    val dataDir: File

    /** Storage whose content may be thrown away at any time. */
    val cacheDir: File

    val downloadFolders: DownloadFolders
    val secrets: SecretStore
    val network: StateFlow<NetworkState>

    /** Distinguishes this app's Steam session from the account's other devices on the same network. */
    val loginId: Int

    /** How the device is listed in Steam's authorised devices. */
    val deviceName: String

    fun preferences(name: String): Preferences

    /** Called when there is queued work, for systems that would otherwise suspend the app. */
    fun keepDownloadsAlive()
}

/** Small non-sensitive key-value storage. */
interface Preferences {
    fun getString(key: String): String?
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getStringSet(key: String): Set<String>

    /** Writes String, Boolean and Set<String> values. */
    fun put(values: Map<String, Any>)
}

/** Keeps the Steam refresh token encrypted by the system. */
interface SecretStore {
    fun save(account: String, token: String)

    /** The saved account name and refresh token. */
    fun load(): Pair<String, String>?
    fun clear()
}
