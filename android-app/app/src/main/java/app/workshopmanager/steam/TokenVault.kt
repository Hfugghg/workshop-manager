package app.workshopmanager.steam

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores the Steam refresh token encrypted with an AndroidKeyStore AES-GCM key. */
object TokenVault {
    private const val TAG = "TokenVault"
    private const val PREFS = "session"
    private const val ALIAS = "wm_refresh_token_key"
    private const val KEY_ACCOUNT = "account"
    private const val KEY_TOKEN = "token"
    private const val TRANSFORM = "AES/GCM/NoPadding"

    fun save(context: Context, account: String, token: String) {
        try {
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
            val blob = cipher.iv + encrypted
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
                putString(KEY_ACCOUNT, account)
                putString(KEY_TOKEN, Base64.encodeToString(blob, Base64.NO_WRAP))
            }
            Log.i(TAG, "refresh token saved (encrypted)")
        } catch (t: Throwable) {
            Log.e(TAG, "save failed", t)
        }
    }

    fun load(context: Context): Pair<String, String>? {
        return try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val account = prefs.getString(KEY_ACCOUNT, null) ?: return null
            val blob = prefs.getString(KEY_TOKEN, null) ?: return null
            val bytes = Base64.decode(blob, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, 12)
            val data = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val token = String(cipher.doFinal(data), Charsets.UTF_8)
            account to token
        } catch (t: Throwable) {
            Log.e(TAG, "load failed", t)
            null
        }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { clear() }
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
}
