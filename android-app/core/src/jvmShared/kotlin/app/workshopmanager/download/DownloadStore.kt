package app.workshopmanager.download

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** JSON persistence for the download queue and local library. */
class DownloadStore(private val file: File) {
    fun save(tasks: List<DownloadTask>) {
        val array = JSONArray()
        for (t in tasks) {
            array.put(
                JSONObject()
                    .put("itemId", t.itemId).put("appId", t.appId).put("title", t.title)
                    .put("preview", t.previewUrl).put("size", t.size).put("updated", t.timeUpdated)
                    .put("status", t.status.name).put("error", t.error ?: "")
                    .put("progress", t.progress.toDouble()).put("bytes", t.bytes).put("folder", t.folder ?: "")
            )
        }
        runCatching {
            val temp = File(file.path + ".tmp")
            temp.writeText(array.toString())
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    fun load(): List<DownloadTask> = runCatching {
        val array = JSONArray(file.readText())
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            var status = DownloadStatus.valueOf(o.getString("status"))
            // A task left running by a killed process goes back to the queue.
            if (status == DownloadStatus.Running) status = DownloadStatus.Queued
            DownloadTask(
                itemId = o.getLong("itemId"),
                appId = o.getInt("appId"),
                title = o.getString("title"),
                previewUrl = o.optString("preview"),
                size = o.optLong("size"),
                timeUpdated = o.optLong("updated"),
                status = status,
                progress = if (status == DownloadStatus.Done) 1f else o.optDouble("progress", 0.0).toFloat(),
                bytes = o.optLong("bytes"),
                error = o.optString("error").ifEmpty { null },
                folder = o.optString("folder").ifEmpty { null },
            )
        }
    }.getOrDefault(emptyList())
}
