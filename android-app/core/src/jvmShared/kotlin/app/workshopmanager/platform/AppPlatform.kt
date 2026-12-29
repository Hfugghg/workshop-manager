package app.workshopmanager.platform

import app.workshopmanager.download.DownloadFolders
import app.workshopmanager.download.NetworkState
import app.workshopmanager.update.UpdateInstallResult
import app.workshopmanager.update.UpdateTarget
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

/** What the shared services need from the system they run on. */
interface AppPlatform {
    /** Private storage that survives restarts. */
    val dataDir: File

    /** Storage whose content may be thrown away at any time. */
    val cacheDir: File

    /** The version of this build, compared against release tags such as `v0.2.0`. */
    val appVersion: String

    /** Which published release asset suits this system. */
    val updateTarget: UpdateTarget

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

    /** Hands a downloaded update package to the system installer. */
    fun installUpdate(file: File): UpdateInstallResult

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
    /** @return true when the account state was persisted for the next launch. */
    fun save(accounts: StoredSteamAccounts): Boolean
    fun load(): StoredSteamAccounts
}

class StoredSteamAccounts(
    val selected: String? = null,
    val tokens: Map<String, String> = emptyMap(),
) {
    fun encode(): String = Json.encodeToString(tokens + ("" to selected.orEmpty()))

    companion object {
        fun decode(payload: String, legacyAccount: String?): StoredSteamAccounts {
            if (!legacyAccount.isNullOrEmpty()) {
                return StoredSteamAccounts(legacyAccount, mapOf(legacyAccount to payload))
            }
            val fields = Json.decodeFromString<Map<String, String>>(payload)
            val tokens = fields - ""
            return StoredSteamAccounts(fields[""]?.takeIf(tokens::containsKey), tokens)
        }
    }
}
