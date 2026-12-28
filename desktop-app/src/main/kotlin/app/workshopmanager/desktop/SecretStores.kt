package app.workshopmanager.desktop

import app.workshopmanager.platform.SecretStore
import app.workshopmanager.platform.Preferences
import com.sun.jna.platform.win32.Crypt32Util
import java.util.Base64

/**
 * Encrypts the refresh token with Windows DPAPI, so that only the same Windows user can read it.
 */
class DpapiSecretStore(private val prefs: Preferences) : SecretStore {
    override fun save(account: String, token: String): Boolean {
        val encrypted = Crypt32Util.cryptProtectData(token.toByteArray(Charsets.UTF_8))
        prefs.put(mapOf(ACCOUNT to account, TOKEN to Base64.getEncoder().encodeToString(encrypted)))
        return true
    }

    override fun load(): Pair<String, String>? = runCatching {
        val account = prefs.getString(ACCOUNT)?.takeIf { it.isNotEmpty() } ?: return null
        val encrypted = Base64.getDecoder().decode(prefs.getString(TOKEN) ?: return null)
        account to Crypt32Util.cryptUnprotectData(encrypted).toString(Charsets.UTF_8)
    }.getOrNull()

    override fun clear() = prefs.put(mapOf(ACCOUNT to "", TOKEN to ""))

    private companion object {
        const val ACCOUNT = "account"
        const val TOKEN = "token"
    }
}

/**
 * Keeps the token for this run only. Used where there is no system key store integration yet (Linux,
 * which needs a Secret Service implementation), because writing it to disk unprotected is not an option.
 */
class MemorySecretStore : SecretStore {
    @Volatile private var saved: Pair<String, String>? = null

    override fun save(account: String, token: String): Boolean {
        saved = account to token
        // This run only: the next launch has to log in again, so report it as not persisted.
        return false
    }

    override fun load() = saved

    override fun clear() {
        saved = null
    }
}
