package app.workshopmanager.workshop

import app.workshopmanager.i18n.I18n
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.SteamSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** A store game whose Workshop has items the account can see. */
data class StoreGame(val appId: Int, val name: String, val image: String, val items: Int = 0)

/** Finds games beyond the library through the store's public search. */
class GameSearch(private val session: SteamSession, private val api: WorkshopApi) {
    suspend fun search(term: String, hideMature: Boolean): List<StoreGame> = coroutineScope {
        val appId = term.trim().toIntOrNull()?.takeIf { it > 0 }
        val candidates = if (appId != null) listOfNotNull(byId(appId)) else byName(term.trim())
        val permits = Semaphore(PARALLEL_COUNTS)
        candidates
            .map { game -> async { game.copy(items = permits.withPermit { api.itemCount(game.appId, hideMature) }) } }
            .awaitAll()
            .filter { it.items > 0 }
    }

    private suspend fun byName(term: String): List<StoreGame> {
        val url = "$STORE/storesearch/".toHttpUrl().newBuilder()
            .addQueryParameter("term", term)
            .addQueryParameter("l", "schinese")
            // Without a country the store returns nothing.
            .addQueryParameter("cc", session.country?.takeIf { it.isNotBlank() } ?: "us")
            .build()
        val items = JSONObject(get(url.toString())).getJSONArray("items")
        return (0 until items.length()).map { items.getJSONObject(it) }
            .filter { it.optString("type") == "app" }
            .map { StoreGame(it.getInt("id"), it.getString("name"), it.optString("tiny_image")) }
    }

    private suspend fun byId(appId: Int): StoreGame? {
        val body = JSONObject(get("$STORE/appdetails?appids=$appId&filters=basic&l=${I18n.steamCode}"))
        val entry = body.getJSONObject(appId.toString())
        if (!entry.optBoolean("success")) return null
        val data = entry.getJSONObject("data")
        return StoreGame(appId, data.getString("name"), data.optString("header_image"))
    }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        val client = session.httpClient.newBuilder().callTimeout(30, TimeUnit.SECONDS).build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { t("商店搜索失败：HTTP {0}", response.code) }
            response.body.string()
        }
    }

    private companion object {
        const val STORE = "https://store.steampowered.com/api"
        const val PARALLEL_COUNTS = 4
    }
}
