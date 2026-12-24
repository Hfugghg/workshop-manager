package app.workshopmanager.steam

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Caches the resolved owned-games list in the app's private files directory (non-sensitive). */
object GamesCache {
    private const val FILE = "games.json"

    fun clear(context: Context) {
        File(context.filesDir, FILE).delete()
    }

    fun load(context: Context, account: String): List<OwnedGame>? {
        val f = File(context.filesDir, FILE)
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
        } catch (_: Throwable) {
            null
        }
    }

    fun save(context: Context, account: String, list: List<OwnedGame>) {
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
            File(context.filesDir, FILE).writeText(root.toString())
        } catch (_: Throwable) {
        }
    }
}
