package app.workshopmanager.download

import android.content.Context
import android.os.Build
import android.os.Environment
import app.workshopmanager.content.Exporter
import java.io.File

/**
 * Where downloaded items live: Download/WorkshopManager/<title> (<id>)/ on Android 11+, which lets
 * an app write its own files there without any permission; app storage on older versions.
 */
class DownloadFolders(context: Context) {
    private val privateRoot = File(context.getExternalFilesDir(null) ?: context.filesDir, "workshop")
    private val publicRoot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "WorkshopManager")
    } else {
        null
    }

    fun of(task: DownloadTask): File {
        val private = File(privateRoot, "${task.appId}/${task.itemId}")
        // Items downloaded by earlier versions stay where they are.
        if (publicRoot == null || private.exists()) return private
        task.folder?.let { return File(publicRoot, it) }
        val suffix = " (${task.itemId})"
        // Keep using the same folder if the item has since been renamed.
        return publicRoot.listFiles()?.firstOrNull { it.name.endsWith(suffix) }
            ?: File(publicRoot, Exporter.safeName(task.title) + suffix)
    }

    /**
     * A new folder name for when the usual one holds files this install may not overwrite, which
     * happens after the app has been reinstalled.
     */
    fun alternativeName(task: DownloadTask): String? {
        if (publicRoot == null || !isPublic(of(task))) return null
        return generateSequence(2) { it + 1 }
            .map { "${Exporter.safeName(task.title)} [$it] (${task.itemId})" }
            .first { !File(publicRoot, it).exists() }
    }

    /** Whether the user can already see [file] in the phone's Download folder. */
    fun isPublic(file: File): Boolean = publicRoot != null && file.startsWith(publicRoot)
}
