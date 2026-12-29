package app.workshopmanager.steam

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import app.workshopmanager.platform.SecretStore
import app.workshopmanager.platform.StoredSteamAccounts
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores the Steam refresh token encrypted with an AndroidKeyStore AES-GCM key. */
class TokenVault(private val context: Context) : SecretStore {
    override fun save(accounts: StoredSteamAccounts): Boolean {
        return try {
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(accounts.encode().toByteArray(Charsets.UTF_8))
            val blob = cipher.iv + encrypted
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_ACCOUNT)
                .putString(KEY_TOKEN, Base64.encodeToString(blob, Base64.NO_WRAP))
                .commit()
        } catch (t: Throwable) {
            Log.e(TAG, "save failed", t)
            false
        }
    }

    override fun load(): StoredSteamAccounts {
        return try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val account = prefs.getString(KEY_ACCOUNT, null)
            val blob = prefs.getString(KEY_TOKEN, null) ?: return StoredSteamAccounts()
            val bytes = Base64.decode(blob, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, 12)
            val data = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val payload = String(cipher.doFinal(data), Charsets.UTF_8)
            StoredSteamAccounts.decode(payload, account)
        } catch (t: Throwable) {
            Log.e(TAG, "load failed", t)
            StoredSteamAccounts()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val TAG = "TokenVault"
        const val PREFS = "session"
        const val ALIAS = "wm_refresh_token_key"
        const val KEY_ACCOUNT = "account"
        const val KEY_TOKEN = "token"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
