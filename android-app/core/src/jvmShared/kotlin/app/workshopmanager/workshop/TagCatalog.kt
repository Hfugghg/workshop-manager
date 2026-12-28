package app.workshopmanager.workshop

import app.workshopmanager.i18n.I18n
import app.workshopmanager.steam.SteamSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** Each game's tag sections, fetched once and kept on disk. */
class TagCatalog(cacheDir: File, private val session: SteamSession) : WorkshopTagCatalog {
    private val directory = File(cacheDir, "tags")

    override suspend fun load(appId: Int): List<TagGroup> = withContext(Dispatchers.IO) {
        // The page carries localized tag display names, so cache it per language.
        val cache = File(directory, "$appId-${I18n.resolved.tag}.html")
        val fresh = cache.exists() && System.currentTimeMillis() - cache.lastModified() < MAX_AGE_MS
        if (fresh) return@withContext TagPageParser.parse(cache.readText())
        try {
            val html = download(appId)
            val groups = TagPageParser.parse(html)
            directory.mkdirs()
            cache.writeText(html)
            groups
        } catch (e: Exception) {
            session.log.add("读取分组标签失败：$e")
            if (cache.exists()) TagPageParser.parse(cache.readText()) else throw e
        }
    }

    /**
     * Declared tags that no item carries; developers can leave placeholders behind. The answer is
     * only cached if every tag could be counted.
     */
    override suspend fun unused(appId: Int, tags: List<String>, count: suspend (String) -> Int): Set<String> =
        withContext(Dispatchers.IO) {
            val cache = File(directory, "$appId.unused")
            if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < MAX_AGE_MS) {
                return@withContext cache.readLines().toSet()
            }
            val permits = Semaphore(PARALLEL_COUNTS)
            val unused = coroutineScope {
                tags.map { tag -> async { tag.takeIf { permits.withPermit { count(tag) } == 0 } } }
                    .awaitAll().filterNotNull().toSet()
            }
            directory.mkdirs()
            cache.writeText(unused.joinToString("\n"))
            unused
        }

    private fun download(appId: Int): String {
        val request = Request.Builder()
            .url("https://steamcommunity.com/workshop/browse/?appid=$appId&l=${I18n.steamCode}")
            .header("User-Agent", "Mozilla/5.0")
            .build()
        val client = session.httpClient.newBuilder().callTimeout(30, TimeUnit.SECONDS).build()
        return client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code}" }
            response.body.string()
        }
    }

    private companion object {
        const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
        const val PARALLEL_COUNTS = 4
    }
}
