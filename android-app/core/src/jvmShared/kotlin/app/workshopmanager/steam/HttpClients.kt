package app.workshopmanager.steam

import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

object HttpClients {
    /** The most download threads the settings offer. */
    private const val MAX_THREADS = 32

    /**
     * @param proxySpec `host:port` or `http://host:port`; blank means the system's proxy settings.
     * @param onInvalidProxy called once when the spec cannot be parsed; the client then connects directly.
     */
    fun create(
        proxySpec: String,
        httpsOnly: Boolean = false,
        onInvalidProxy: (() -> Unit)? = null,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .socketFactory(PlainSockets)
        // Downloads ask one content server for many chunks at once. OkHttp allows five per host unless
        // told otherwise, and over HTTP/2 they would all share a single connection.
        .dispatcher(Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = MAX_THREADS })
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(MAX_THREADS, 1, TimeUnit.MINUTES))
        .apply {
            if (httpsOnly) {
                connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
                followSslRedirects(false)
            }
        }
        .apply { parseProxy(proxySpec, onInvalidProxy)?.let { proxy(it) } }
        .build()

    /**
     * OkHttp does its own proxying and expects a plain socket to reach the proxy. A default Java socket
     * consults the system's proxy settings as well once `java.net.useSystemProxies` is on, which broke
     * TLS through a local HTTP proxy for some hosts (notably the Workshop's image server).
     */
    private object PlainSockets : SocketFactory() {
        override fun createSocket() = Socket(Proxy.NO_PROXY)

        override fun createSocket(host: String, port: Int) =
            createSocket().apply { connect(InetSocketAddress(host, port)) }

        override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int) =
            createSocket().apply {
                bind(InetSocketAddress(localHost, localPort))
                connect(InetSocketAddress(host, port))
            }

        override fun createSocket(host: InetAddress, port: Int) =
            createSocket().apply { connect(InetSocketAddress(host, port)) }

        override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int) =
            createSocket().apply {
                bind(InetSocketAddress(localAddress, localPort))
                connect(InetSocketAddress(address, port))
            }
    }

    private fun parseProxy(spec: String, onInvalid: (() -> Unit)?): Proxy? {
        val s = spec.trim()
        if (s.isEmpty()) return null
        val uri = try {
            URI(if (s.contains("://")) s else "http://$s")
        } catch (e: Exception) {
            onInvalid?.invoke()
            return null
        }
        val host = uri.host?.takeIf { it.isNotBlank() }
        val port = if (uri.port > 0) uri.port else 80
        if (host == null || port !in 1..65535) {
            // An invalid proxy is a direct connection, but the user must know the setting was ignored.
            onInvalid?.invoke()
            return null
        }
        return Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port))
    }
}
