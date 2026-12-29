package app.workshopmanager.steam

import `in`.dragonbra.javasteam.networking.steam3.Connection
import `in`.dragonbra.javasteam.networking.steam3.IConnectionFactory
import `in`.dragonbra.javasteam.networking.steam3.NetMsgEventArgs
import `in`.dragonbra.javasteam.networking.steam3.ProtocolTypes
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * JavaSteam's own WebSocket ignores proxies and its TLS engine does not pass the hostname to
 * Android's trust manager. OkHttp supports both proxies and Android's per-domain policies.
 */
internal fun steamConnections(useOkHttpForDirect: Boolean): IConnectionFactory = IConnectionFactory { configuration, protocol ->
    val client = configuration.httpClient
    if (ProtocolTypes.WEB_SOCKET in protocol && (useOkHttpForDirect || client.usesProxy())) {
        OkHttpConnection(client)
    } else null
}.thenResolve(IConnectionFactory.DEFAULT)

private fun OkHttpClient.usesProxy(): Boolean {
    proxy?.let { return it.type() != Proxy.Type.DIRECT }
    return proxySelector.select(URI("https://steamcommunity.com")).any { it.type() != Proxy.Type.DIRECT }
}

private class OkHttpConnection(client: OkHttpClient) : Connection() {
    private val client = client.newBuilder().pingInterval(20, TimeUnit.SECONDS).build()
    private val closed = AtomicBoolean()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var endPoint: InetSocketAddress? = null

    override fun connect(endPoint: InetSocketAddress, timeout: Int) {
        this.endPoint = endPoint
        val request = Request.Builder().url("https://${endPoint.hostString}:${endPoint.port}/cmsocket/").build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) = onConnected()

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) =
                onNetMsgReceived(NetMsgEventArgs(bytes.toByteArray(), endPoint))

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) = disconnect(false)

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = disconnect(false)
        })
    }

    override fun disconnect(userInitiated: Boolean) {
        // Listeners must hear about the end of a connection exactly once.
        if (!closed.compareAndSet(false, true)) return
        if (userInitiated) socket?.close(1000, null) else socket?.cancel()
        onDisconnected(userInitiated)
    }

    override fun send(data: ByteArray) {
        socket?.send(data.toByteString())
    }

    override fun getLocalIP(): InetAddress = InetAddress.getLocalHost()

    override fun getCurrentEndPoint(): InetSocketAddress? = endPoint

    override fun getProtocolTypes() = ProtocolTypes.WEB_SOCKET
}
