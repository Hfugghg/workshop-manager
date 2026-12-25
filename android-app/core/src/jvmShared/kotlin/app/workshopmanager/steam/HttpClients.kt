package app.workshopmanager.steam

import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit

object HttpClients {
    /** @param proxySpec `host:port` or `http://host:port`; blank means the system's proxy settings. */
    fun create(proxySpec: String): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .apply { parseProxy(proxySpec)?.let { proxy(it) } }
        .build()

    private fun parseProxy(spec: String): Proxy? {
        val s = spec.trim()
        if (s.isEmpty()) return null
        return runCatching {
            val uri = URI(if (s.contains("://")) s else "http://$s")
            Proxy(Proxy.Type.HTTP, InetSocketAddress(uri.host!!, if (uri.port > 0) uri.port else 80))
        }.getOrNull()
    }
}
