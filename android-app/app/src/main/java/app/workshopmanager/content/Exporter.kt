package app.workshopmanager.content

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import java.io.File

/** Hands files from the app's private storage to the rest of the phone. */
object Exporter {
    val canSaveToDownloads = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Copies into Download/WorkshopManager/[folder]/, keeping the item's sub-directories. */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun saveToDownloads(context: Context, source: File, folder: String, path: String) {
        val subDirs = path.split('/').dropLast(1).joinToString("") { "${safeName(it)}/" }
        val name = path.substringAfterLast('/')
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, FileKind.mimeType(name))
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/WorkshopManager/${safeName(folder)}/$subDirs",
            )
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("无法创建文件")
        try {
            resolver.openOutputStream(uri)!!.use { output -> source.inputStream().use { it.copyTo(output) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    fun openWith(context: Context, file: File) = start(context, file, Intent.ACTION_VIEW)

    fun share(context: Context, file: File) = start(context, file, Intent.ACTION_SEND)

    private fun start(context: Context, file: File, action: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val type = FileKind.mimeType(file.name)
        val intent = Intent(action).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (action == Intent.ACTION_SEND) {
            intent.setType(type).putExtra(Intent.EXTRA_STREAM, uri)
        } else {
            intent.setDataAndType(uri, type)
        }
        context.startActivity(Intent.createChooser(intent, file.name))
    }

    fun safeName(name: String) =
        name.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_").trim().trim('.').take(60).ifEmpty { "item" }
}
