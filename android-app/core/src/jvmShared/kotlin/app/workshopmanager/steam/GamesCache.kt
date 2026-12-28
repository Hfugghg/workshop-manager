package app.workshopmanager.steam

import app.workshopmanager.i18n.t
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Caches the resolved owned-games list in the app's private files directory (non-sensitive). */
object GamesCache {
    private const val FILE = "games.json"

    fun clear(directory: File) {
        File(directory, FILE).delete()
    }

    /** @param log receives one line when the cache cannot be read; callers pass a SessionLog. */
    fun load(directory: File, account: String, log: ((String) -> Unit)? = null): List<OwnedGame>? {
        val f = File(directory, FILE)
        if (!f.isFile) return null
        return try {
            val root = JSONObject(f.readText())
            if (root.optString("account") != account) return null
            val arr = root.optJSONArray("items") ?: return null
            val out = ArrayList<OwnedGame>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    OwnedGame(
                        appId = o.getInt("appId"),
                        name = o.getString("name"),
                        type = o.optString("type"),
                        hasWorkshop = o.optBoolean("hasWorkshop"),
                    )
                )
            }
            out.takeIf { it.isNotEmpty() }
        } catch (e: Throwable) {
            log?.invoke(t("游戏库缓存读取失败：{0}", e.message ?: e.javaClass.simpleName))
            null
        }
    }

    /** @param log receives one line when the cache cannot be written; callers pass a SessionLog. */
    fun save(directory: File, account: String, list: List<OwnedGame>, log: ((String) -> Unit)? = null) {
        try {
            val arr = JSONArray()
            for (g in list) {
                arr.put(
                    JSONObject()
                        .put("appId", g.appId)
                        .put("name", g.name)
                        .put("type", g.type)
                        .put("hasWorkshop", g.hasWorkshop)
                )
            }
            val root = JSONObject()
                .put("account", account)
                .put("savedAt", System.currentTimeMillis())
                .put("items", arr)
            File(directory, FILE).writeText(root.toString())
        } catch (e: Throwable) {
            log?.invoke(t("游戏库缓存写入失败：{0}", e.message ?: e.javaClass.simpleName))
        }
    }
}
