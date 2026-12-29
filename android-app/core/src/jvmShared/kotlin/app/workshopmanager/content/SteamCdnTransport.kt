package app.workshopmanager.content

import `in`.dragonbra.javasteam.steam.cdn.Client
import `in`.dragonbra.javasteam.steam.cdn.Server
import `in`.dragonbra.javasteam.steam.steamclient.SteamClient
import `in`.dragonbra.javasteam.steam.steamclient.configuration.SteamConfiguration
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocketListener
import okhttp3.Response
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.util.concurrent.TimeUnit

// DepotDownloader builds its own CDN pool and calls configuration.httpClient directly.
internal class SteamDownloadHttp(private val base: OkHttpClient) : OkHttpClient() {
    private val depotPath = Regex("/depot/[0-9]+/(manifest/[0-9]+/[0-9]+(/[0-9]+)?|chunk/[a-fA-F0-9]{40})")
    private val downloads = base.cdnBuilder().addInterceptor { chain ->
        SteamCdnRedirects(setOf(cdnEndpoint(chain.request().url))).intercept(chain)
    }.build()

    override fun newCall(request: Request) =
        if (!request.url.isHttps && request.method == "GET" && depotPath.matches(request.url.encodedPath)) {
            downloads.newCall(request)
        } else {
            base.newCall(request)
        }

    override fun newWebSocket(request: Request, listener: WebSocketListener) = base.newWebSocket(request, listener)
    override fun newBuilder() = base.newBuilder()
}

private fun OkHttpClient.cdnBuilder() = newBuilder()
    .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS, ConnectionSpec.CLEARTEXT))
    .connectTimeout(4, TimeUnit.SECONDS)
    .followRedirects(false)

internal fun restrictedCdnClient(steam: SteamClient, servers: List<Server>): Client {
    val httpEndpoints = servers.filter { it.protocol == Server.ConnectionProtocol.HTTP }
        .mapNotNullTo(mutableSetOf()) { server ->
            val host = server.vHost ?: server.host
            "http://$host:${server.port}/".toHttpUrlOrNull()?.let(::cdnEndpoint)
        }
    val http = steam.configuration.httpClient.cdnBuilder()
        .addInterceptor(SteamCdnRedirects(httpEndpoints))
        .build()
    // JavaSteam's CDN client uses the SteamClient argument only to obtain its HTTP client.
    return Client(SteamClient(SteamConfiguration.create { it.withHttpClient(http) }))
}

private fun cdnEndpoint(url: HttpUrl) = url.host to url.port

internal fun secureCdnUrl(url: HttpUrl): HttpUrl =
    if (url.isHttps) url else url.newBuilder().scheme("https")
        .port(if (url.port == 80) 443 else url.port).build()

// China CDN nodes are HTTP-only and redirect to other HTTP-only hosts, so upgrading those hops to HTTPS
// breaks them. Only a request that is already HTTPS must not be downgraded.
internal fun cdnRedirect(from: HttpUrl, to: HttpUrl, httpEndpoints: Set<Pair<String, Int>>): HttpUrl =
    if (to.isHttps || !from.isHttps || cdnEndpoint(to) in httpEndpoints) to else secureCdnUrl(to)

private class SteamCdnRedirects(private val httpEndpoints: Set<Pair<String, Int>>) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        if (!request.url.isHttps && cdnEndpoint(request.url) !in httpEndpoints) {
            throw CleartextContentUnavailable()
        }
        // Never try HTTPS first: Steam lists a server as HTTP when it may not serve TLS, and a failed
        // handshake on every chunk cripples multi-threaded downloads.
        var response = chain.proceed(request)
        repeat(5) {
            if (response.code !in REDIRECT_CODES) return response
            val target = response.header("Location")?.let(response.request.url::resolve) ?: return response
            response.close()
            val next = cdnRedirect(response.request.url, target, httpEndpoints)
            request = response.request.newBuilder().url(next).apply {
                if (cdnEndpoint(next) != cdnEndpoint(response.request.url)) {
                    removeHeader("Authorization")
                    removeHeader("Cookie")
                }
            }.build()
            response = chain.proceed(request)
        }
        if (response.code !in REDIRECT_CODES) return response
        response.close()
        throw IOException("Too many Steam CDN redirects")
    }

    private companion object {
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
