package app.workshopmanager.steam

import app.workshopmanager.platform.Preferences
import `in`.dragonbra.javasteam.steam.discovery.ServerRecord
import `in`.dragonbra.javasteam.steam.steamclient.SteamClient
import `in`.dragonbra.javasteam.steam.webapi.SteamDirectory
import kotlin.random.Random

private const val HTTPS_PORT = 443
private const val LAST_SERVER = "last"
private const val LOGIN_ID = "loginId"

/**
 * Steam treats logons from one network with the same id as one session and drops the older one,
 * so every installation needs its own.
 */
internal fun installLoginId(prefs: Preferences): Int =
    prefs.getString(LOGIN_ID)?.toIntOrNull()
        ?: Random.nextInt(1, Int.MAX_VALUE).also { prefs.put(mapOf(LOGIN_ID to it.toString())) }

/**
 * Tries the server that worked last time before anything else, which skips the directory request.
 * Returns false if none is remembered.
 */
internal fun useLastServer(prefs: Preferences, client: SteamClient): Boolean {
    val last = prefs.getString(LAST_SERVER) ?: return false
    client.servers.replaceList(listOf(ServerRecord.createWebSocketServer(last)), writeProvider = false)
    return true
}

internal fun rememberServer(prefs: Preferences, client: SteamClient) {
    val endpoint = client.currentEndpoint ?: return
    prefs.put(mapOf(LAST_SERVER to "${endpoint.hostString}:${endpoint.port}"))
}

/**
 * Restricts the client to CM servers on port 443: many proxies and networks break the WebSocket
 * handshake on Steam's 270xx ports, costing several seconds per failed server.
 * If the directory can't be read, JavaSteam's own server selection stays in place.
 */
internal fun preferHttpsServers(client: SteamClient, log: SessionLog) {
    try {
        val servers = SteamDirectory.load(client.configuration).filter { it.port == HTTPS_PORT }
        if (servers.isNotEmpty()) client.servers.replaceList(servers, writeProvider = false)
    } catch (e: Exception) {
        log.add("读取服务器列表失败：$e")
    }
}
