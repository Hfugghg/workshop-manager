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

    /** How the device is listed in Steam's authorised devices. */
    val deviceName: String

    /** Chunks fetched at once until the user picks another number. */
    val defaultDownloadThreads: Int get() = 8

    fun preferences(name: String): Preferences

    /** Called when there is queued work, for systems that would otherwise suspend the app. */
    fun keepDownloadsAlive()

    /** Bytes free where downloads go, or null when the system cannot tell. */
    fun freeSpace(): Long? = downloadFolders.freeSpace()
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
    /** @return true when the token was persisted for the next launch. */
    fun save(account: String, token: String): Boolean

    /** The saved account name and refresh token. */
    fun load(): Pair<String, String>?
    fun clear()
}
