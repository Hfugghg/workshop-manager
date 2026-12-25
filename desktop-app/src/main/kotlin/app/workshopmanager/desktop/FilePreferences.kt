package app.workshopmanager.desktop

import app.workshopmanager.platform.Preferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** [Preferences] in a small JSON file. */
class FilePreferences(private val file: File) : Preferences {
    private val values = runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())

    @Synchronized
    override fun getString(key: String): String? = values.opt(key) as? String

    @Synchronized
    override fun getBoolean(key: String, default: Boolean) = values.optBoolean(key, default)

    @Synchronized
    override fun getStringSet(key: String): Set<String> {
        val array = values.optJSONArray(key) ?: return emptySet()
        return (0 until array.length()).map(array::getString).toSet()
    }

    @Synchronized
    override fun put(values: Map<String, Any>) {
        values.forEach { (key, value) ->
            this.values.put(key, if (value is Set<*>) JSONArray(value) else value)
        }
        file.parentFile.mkdirs()
        val temp = File(file.path + ".tmp")
        temp.writeText(this.values.toString())
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}
