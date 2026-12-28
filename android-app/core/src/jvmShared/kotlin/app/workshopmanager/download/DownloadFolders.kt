package app.workshopmanager.download

import app.workshopmanager.content.safeName
import java.io.File

/**
 * Where downloaded items live: `<publicRoot>/<title> (<id>)/` where the system has a folder the user
 * can reach, otherwise `<privateRoot>/<appId>/<id>/`.
 */
class DownloadFolders(private val privateRoot: File, private val publicRoot: File?) {
    fun of(task: DownloadTask): File {
        val private = File(privateRoot, "${task.appId}/${task.itemId}")
        // Items downloaded by earlier versions stay where they are.
        if (publicRoot == null || private.exists()) return private
        task.folder?.let { return File(publicRoot, it) }
        val suffix = " (${task.itemId})"
        // Keep using the same folder if the item has since been renamed.
        return publicRoot.listFiles()?.firstOrNull { it.name.endsWith(suffix) }
            ?: File(publicRoot, safeName(task.title) + suffix)
    }

    /**
     * A new folder name for when the usual one holds files this install may not overwrite, which
     * happens after the app has been reinstalled.
     */
    fun alternativeName(task: DownloadTask): String? {
        if (publicRoot == null || !isPublic(of(task))) return null
        return generateSequence(2) { it + 1 }
            .map { "${safeName(task.title)} [$it] (${task.itemId})" }
            .first { !File(publicRoot, it).exists() }
    }

    /** Whether the user can already see [file] in the Download folder. */
    fun isPublic(file: File): Boolean = publicRoot != null && file.startsWith(publicRoot)

    /** Bytes free where new items go, or null when the system cannot tell. */
    fun freeSpace(): Long? = runCatching {
        val root = publicRoot ?: privateRoot
        generateSequence(root) { it.parentFile }.firstOrNull { it.exists() }?.usableSpace
    }.getOrNull()
}
