package app.workshopmanager.platform

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.core.content.edit
import app.workshopmanager.download.DownloadFolders
import app.workshopmanager.i18n.t
import app.workshopmanager.download.DownloadService
import app.workshopmanager.download.NetworkMonitor
import app.workshopmanager.steam.TokenVault
import java.io.File

class AndroidPlatform(context: Context) : AppPlatform {
    private val context = context.applicationContext

    override val dataDir: File = this.context.filesDir
    override val cacheDir: File = this.context.cacheDir

    /**
     * Download/WorkshopManager/ on Android 11+, which lets an app write its own files there without any
     * permission; app storage on older versions.
     */
    override val downloadFolders = DownloadFolders(
        privateRoot = File(this.context.getExternalFilesDir(null) ?: this.context.filesDir, "workshop"),
        publicRoot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "WorkshopManager")
        } else {
            null
        },
    )

    override val secrets = TokenVault(this.context)
    override val network = NetworkMonitor(this.context).state

    override val deviceName = "Workshop Manager Android"

    override fun preferences(name: String): Preferences = SharedPrefs(context, name)

    override fun keepDownloadsAlive() {
        runCatching { context.startForegroundService(Intent(context, DownloadService::class.java)) }
            .onFailure {
                Log.w("AndroidPlatform", "cannot start the download service", it)
                // Foreground start refusals are otherwise invisible; downloads still run in-app.
                Toast.makeText(context, t("后台下载受限，请保持应用在前台"), Toast.LENGTH_LONG).show()
            }
    }
}

private class SharedPrefs(context: Context, name: String) : Preferences {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun getBoolean(key: String, default: Boolean) = prefs.getBoolean(key, default)

    override fun getStringSet(key: String): Set<String> = prefs.getStringSet(key, null).orEmpty()

    override fun put(values: Map<String, Any>) = prefs.edit {
        values.forEach { (key, value) ->
            when (value) {
                is String -> putString(key, value)
                is Boolean -> putBoolean(key, value)
                is Set<*> -> putStringSet(key, value.map { it.toString() }.toSet())
                else -> error("unsupported preference type for $key")
            }
        }
    }
}
