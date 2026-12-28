package app.workshopmanager.download

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** JSON persistence for the download queue and local library. */
class DownloadStore(private val file: File, private val log: (String) -> Unit = {}) {
    fun save(tasks: List<DownloadTask>): Boolean {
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
        return runCatching {
            val temp = File(file.path + ".tmp")
            temp.writeText(array.toString())
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            true
        }.getOrElse {
            log("保存下载记录失败：$it")
            false
        }
    }

    /**
     * Reads the queue back. A corrupt file is kept as `*.corrupt-<time>` instead of being treated
     * as an empty library, and individual bad entries are skipped rather than dropping all of them.
     */
    fun load(): List<DownloadTask> {
        if (!file.exists()) return emptyList()
        val text = runCatching { file.readText() }.getOrElse {
            log("读取下载记录失败：$it")
            return emptyList()
        }
        val array = runCatching { JSONArray(text) }.getOrElse {
            backupCorrupt()
            return emptyList()
        }
        return (0 until array.length()).mapNotNull { i ->
            runCatching { parse(array.getJSONObject(i)) }.getOrElse {
                log("跳过损坏的下载记录：$it")
                null
            }
        }
    }

    private fun parse(o: JSONObject): DownloadTask {
        var status = DownloadStatus.valueOf(o.getString("status"))
        // A task left running by a killed process goes back to the queue.
        if (status == DownloadStatus.Running) status = DownloadStatus.Queued
        return DownloadTask(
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

    private fun backupCorrupt() {
        val target = File(file.path + ".corrupt-" + System.currentTimeMillis())
        val copied = runCatching { file.copyTo(target, overwrite = true) }.isSuccess
        log("下载记录损坏，已${if (copied) "备份为 ${target.name}" else "无法备份"}")
    }
}
