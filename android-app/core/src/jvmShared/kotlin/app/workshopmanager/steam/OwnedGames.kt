package app.workshopmanager.steam

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.handlers.steamapps.PICSRequest
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import `in`.dragonbra.javasteam.steam.handlers.steamapps.callback.PICSProductInfoCallback
import `in`.dragonbra.javasteam.types.KeyValue
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Resolves the account's owned games/applications from its license packages:
 * licenses -> PICS package info (appids) -> PICS app info (common.name / common.type / workshop flag).
 */
object OwnedGames {
    private const val PKG_BATCH = 100
    private const val APP_BATCH = 200

    /** A stuck CM must not leave the library "loading" forever. */
    private const val PICS_TIMEOUT_MS = 30_000L
    private val KINDS = setOf("game", "application")

    fun fetch(apps: SteamApps, licenses: List<License>, progress: (String) -> Unit): List<OwnedGame> {
        val pkgIds = licenses.map { it.packageID }.distinct()
        val pkgs = HashMap<Int, KeyValue>()
        var done = 0
        for (chunk in pkgIds.chunked(PKG_BATCH)) {
            progress(t("读取许可证包 {0}/{1}", minOf(done + chunk.size, pkgIds.size), pkgIds.size))
            val reqs = chunk.map { PICSRequest(id = it) }
            for (cb in pics(apps, emptyList(), reqs)) {
                for ((id, info) in cb.packages) pkgs[id] = info.keyValues
            }
            done += chunk.size
        }
        // A complete response that resolved none of the licences is a failure, not an empty library.
        check(pkgIds.isEmpty() || pkgs.isNotEmpty()) { t("Steam 未返回游戏库信息，请重试") }

        val appIds = LinkedHashSet<Int>()
        for (kv in pkgs.values) {
            for (child in kv["appids"].children) {
                child.value?.trim()?.toIntOrNull()?.let { appIds.add(it) }
            }
        }
        pkgs.clear()

        val out = ArrayList<OwnedGame>()
        var fetched = 0
        for (chunk in appIds.chunked(APP_BATCH)) {
            progress(t("读取应用信息 {0}/{1}", minOf(fetched + chunk.size, appIds.size), appIds.size))
            val reqs = chunk.map { PICSRequest(id = it) }
            for (cb in pics(apps, reqs, emptyList())) {
                for ((id, info) in cb.apps) {
                    val kv = info.keyValues
                    val common = kv["common"]
                    val name = common["name"].value ?: continue
                    val type = (common["type"].value ?: "").lowercase()
                    if (type !in KINDS) continue
                    out.add(OwnedGame(id, name, type, hasWorkshop(kv)))
                }
            }
            fetched += chunk.size
        }
        out.sortWith(compareBy({ !it.hasWorkshop }, { it.name.lowercase() }))
        return out
    }

    /**
     * PICS responses carry no per-product EResult; a failed or unfinished job is the failure signal.
     * The blocking wait is bounded so a stuck CM returns control instead of hanging the library.
     */
    private fun pics(
        apps: SteamApps,
        appReqs: List<PICSRequest>,
        pkgReqs: List<PICSRequest>,
    ): List<PICSProductInfoCallback> {
        val result = try {
            apps.picsGetProductInfo(appReqs, pkgReqs, false).toFuture().get(PICS_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            throw IllegalStateException(t("读取游戏库超时，请稍后重试"), e)
        } catch (e: ExecutionException) {
            throw IllegalStateException(t("读取游戏库失败，请稍后重试"), e.cause ?: e)
        }
        check(result.complete && !result.failed) { t("Steam 未返回完整的游戏库信息，请重试") }
        return result.results
    }

    private fun hasWorkshop(kv: KeyValue): Boolean {
        for (c in kv.children) {
            if (c.name.equals("workshop_visible", true) && c.value == "1") return true
            if (hasWorkshop(c)) return true
        }
        return false
    }
}
