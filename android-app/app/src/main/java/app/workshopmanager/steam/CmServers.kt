package app.workshopmanager.steam

import android.content.Context
import androidx.core.content.edit
import `in`.dragonbra.javasteam.steam.discovery.ServerRecord
import `in`.dragonbra.javasteam.steam.steamclient.SteamClient
import `in`.dragonbra.javasteam.steam.webapi.SteamDirectory

private const val HTTPS_PORT = 443
private const val PREFS = "cm"
private const val LAST_SERVER = "last"

/**
 * Tries the server that worked last time before anything else, which skips the directory request.
 * Returns false if none is remembered.
 */
internal fun useLastServer(context: Context, client: SteamClient): Boolean {
    val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(LAST_SERVER, null) ?: return false
    client.servers.replaceList(listOf(ServerRecord.createWebSocketServer(last)), writeProvider = false)
    return true
}

internal fun rememberServer(context: Context, client: SteamClient) {
    val endpoint = client.currentEndpoint ?: return
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
        putString(LAST_SERVER, "${endpoint.hostString}:${endpoint.port}")
    }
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
