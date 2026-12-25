package app.workshopmanager.steam

import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.handlers.steamapps.PICSRequest
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import `in`.dragonbra.javasteam.types.KeyValue

/**
 * Resolves the account's owned games/applications from its license packages:
 * licenses -> PICS package info (appids) -> PICS app info (common.name / common.type / workshop flag).
 */
object OwnedGames {
    private const val PKG_BATCH = 100
    private const val APP_BATCH = 200
    private val KINDS = setOf("game", "application")

    fun fetch(apps: SteamApps, licenses: List<License>, progress: (String) -> Unit): List<OwnedGame> {
        val pkgIds = licenses.map { it.packageID }.distinct()
        val pkgs = HashMap<Int, KeyValue>()
        var done = 0
        for (chunk in pkgIds.chunked(PKG_BATCH)) {
            progress("读取许可证包 ${minOf(done + chunk.size, pkgIds.size)}/${pkgIds.size}")
            val reqs = chunk.map { PICSRequest(id = it) }
            val result = apps.picsGetProductInfo(emptyList(), reqs, false).runBlock()
            for (cb in result.results) {
                for ((id, info) in cb.packages) pkgs[id] = info.keyValues
            }
            done += chunk.size
        }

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
            progress("读取应用信息 ${minOf(fetched + chunk.size, appIds.size)}/${appIds.size}")
            val reqs = chunk.map { PICSRequest(id = it) }
            val result = apps.picsGetProductInfo(reqs, emptyList(), false).runBlock()
            for (cb in result.results) {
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

    private fun hasWorkshop(kv: KeyValue): Boolean {
        for (c in kv.children) {
            if (c.name.equals("workshop_visible", true) && c.value == "1") return true
            if (hasWorkshop(c)) return true
        }
        return false
    }
}
