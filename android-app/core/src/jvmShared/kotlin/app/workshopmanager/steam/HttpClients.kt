package app.workshopmanager.steam

import okhttp3.ConnectionPool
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

    /** @param proxySpec `host:port` or `http://host:port`; blank means the system's proxy settings. */
    fun create(proxySpec: String): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .socketFactory(PlainSockets)
        // Downloads ask one content server for many chunks at once. OkHttp allows five per host unless
        // told otherwise, and over HTTP/2 they would all share a single connection.
        .dispatcher(Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = MAX_THREADS })
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(MAX_THREADS, 1, TimeUnit.MINUTES))
        .apply { parseProxy(proxySpec)?.let { proxy(it) } }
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

    private fun parseProxy(spec: String): Proxy? {
        val s = spec.trim()
        if (s.isEmpty()) return null
        return runCatching {
            val uri = URI(if (s.contains("://")) s else "http://$s")
            Proxy(Proxy.Type.HTTP, InetSocketAddress(uri.host!!, if (uri.port > 0) uri.port else 80))
        }.getOrNull()
    }
}
