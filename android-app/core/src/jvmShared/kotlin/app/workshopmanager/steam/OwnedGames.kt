package app.workshopmanager.steam

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.handlers.steamapps.PICSRequest
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import `in`.dragonbra.javasteam.types.KeyValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeout

/**
 * Resolves the account's owned games/applications from its license packages:
 * licenses -> PICS package info (appids) -> PICS app info (common.name / common.type / workshop flag).
 */
object OwnedGames {
    private const val PKG_BATCH = 100
    private const val APP_BATCH = 200
    private const val FIRST_APP_BATCH = 48
    private const val PARALLEL_REQUESTS = 3

    /** A stuck CM must not leave the library "loading" forever. */
    private const val PICS_TIMEOUT_MS = 30_000L
    private val KINDS = setOf("game", "application")
    private val ORDER = compareBy<OwnedGame>({ !it.hasWorkshop }, { it.name.lowercase() })

    suspend fun fetch(
        apps: SteamApps,
        licenses: List<License>,
        progress: (String) -> Unit,
        onBatch: (List<OwnedGame>) -> Unit,
    ): List<OwnedGame> = resolve(licenses.map { it.packageID }.distinct(), progress, onBatch) { ids, packages ->
        pics(apps, ids, packages)
    }

    internal suspend fun resolve(
        pkgIds: List<Int>,
        progress: (String) -> Unit,
        onBatch: (List<OwnedGame>) -> Unit,
        request: suspend (ids: List<Int>, packages: Boolean) -> Map<Int, KeyValue>,
    ): List<OwnedGame> {
        val appIds = LinkedHashSet<Int>()
        val games = HashMap<Int, OwnedGame>()
        fun add(apps: Map<Int, KeyValue>) {
            for ((id, kv) in apps) {
                val common = kv["common"]
                val name = common["name"].value ?: continue
                val type = common["type"].value.orEmpty().lowercase()
                if (type in KINDS) games[id] = OwnedGame(id, name, type, hasWorkshop(kv))
            }
        }

        var resolvedPackages = false
        var packagesDone = 0
        var first = emptyList<Int>()
        progress(t("读取许可证包 {0}/{1}", packagesDone, pkgIds.size))
        for (group in pkgIds.chunked(PKG_BATCH).chunked(PARALLEL_REQUESTS)) {
            val packages = requestGroup(group) { request(it, true) }
            for (batch in packages) {
                resolvedPackages = resolvedPackages || batch.isNotEmpty()
                for (kv in batch.values) {
                    for (child in kv["appids"].children) {
                        child.value?.trim()?.toIntOrNull()?.let(appIds::add)
                    }
                }
            }
            packagesDone += group.sumOf { it.size }
            if (first.isEmpty() && appIds.isNotEmpty()) {
                // Resolve a short first page before waiting on the rest of the license packages.
                first = appIds.take(FIRST_APP_BATCH)
                progress(t("正在读取游戏库…"))
                add(request(first, false))
                onBatch(games.values.sortedWith(ORDER))
            }
            progress(t("读取许可证包 {0}/{1}", packagesDone, pkgIds.size))
        }
        check(pkgIds.isEmpty() || resolvedPackages) { t("Steam 未返回游戏库信息，请重试") }
        if (appIds.isEmpty()) return emptyList()

        // The ordered id set only appends, so the first page is still its prefix.
        var appsDone = first.size
        var snapshot = games.values.sortedWith(ORDER)
        progress(t("读取应用信息 {0}/{1}", appsDone, appIds.size))
        for (group in appIds.drop(appsDone).chunked(APP_BATCH).chunked(PARALLEL_REQUESTS)) {
            for (batch in requestGroup(group) { request(it, false) }) add(batch)
            snapshot = games.values.sortedWith(ORDER)
            onBatch(snapshot)
            appsDone += group.sumOf { it.size }
            progress(t("读取应用信息 {0}/{1}", appsDone, appIds.size))
        }
        return snapshot
    }

    private suspend fun requestGroup(
        chunks: List<List<Int>>,
        request: suspend (List<Int>) -> Map<Int, KeyValue>,
    ): List<Map<Int, KeyValue>> = coroutineScope {
        chunks.map { chunk -> async { request(chunk) } }.awaitAll()
    }

    /**
     * PICS responses carry no per-product EResult; a failed or unfinished job is the failure signal.
     * Bound the wait and allow session teardown to cancel outstanding requests.
     */
    private suspend fun pics(
        apps: SteamApps,
        ids: List<Int>,
        packages: Boolean,
    ): Map<Int, KeyValue> {
        val requests = ids.map { PICSRequest(id = it) }
        val result = try {
            withTimeout(PICS_TIMEOUT_MS) {
                val appReqs = if (packages) emptyList() else requests
                val pkgReqs = if (packages) requests else emptyList()
                apps.picsGetProductInfo(appReqs, pkgReqs, false).toFuture().await()
            }
        } catch (e: TimeoutCancellationException) {
            throw IllegalStateException(t("读取游戏库超时，请稍后重试"), e)
        } catch (e: CancellationException) {
            // JavaSteam also cancels its own future if a request times out without a response.
            currentCoroutineContext().ensureActive()
            throw IllegalStateException(t("读取游戏库超时，请稍后重试"), e)
        } catch (e: Exception) {
            throw IllegalStateException(t("读取游戏库失败，请稍后重试"), e)
        }
        check(result.complete && !result.failed) { t("Steam 未返回完整的游戏库信息，请重试") }
        return buildMap {
            for (callback in result.results) {
                val items = if (packages) callback.packages else callback.apps
                for ((id, info) in items) put(id, info.keyValues)
            }
        }
    }

    private fun hasWorkshop(kv: KeyValue): Boolean {
        for (c in kv.children) {
            if (c.name.equals("workshop_visible", true) && c.value == "1") return true
            if (hasWorkshop(c)) return true
        }
        return false
    }
}
