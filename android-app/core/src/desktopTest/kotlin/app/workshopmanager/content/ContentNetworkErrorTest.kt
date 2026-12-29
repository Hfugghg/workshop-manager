package app.workshopmanager.content

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.steam.cdn.Server
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl

class ContentNetworkErrorTest {
    @Test
    fun downloaderRetriesOnlyDepotRequestsOverHttp() {
        val base = OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .dns(object : okhttp3.Dns {
                override fun lookup(hostname: String) = listOf(java.net.InetAddress.getLoopbackAddress())
            })
            .proxy(java.net.Proxy.NO_PROXY)
            .build()
        val client = SteamDownloadHttp(base)
        fun fetch(path: String) {
            client.newCall(Request.Builder().url("http://edge.example:1/$path").build()).execute().close()
        }
        assertFailsWith<java.net.ConnectException> { fetch("depot/220200/manifest/123/5/456") }
        assertFailsWith<java.net.ConnectException> { fetch("depot/220200/chunk/" + "ab".repeat(20)) }
        assertFailsWith<UnknownServiceException> { fetch("login") }
    }

    @Test
    fun networkFailuresSuggestCheckingTheProxy() {
        val expected = t("无法连接到 Steam 文件服务器，请检查网络、系统代理或应用内的 HTTP 代理设置后重试")
        assertEquals(expected, IOException("Request failed", UnknownHostException()).contentErrorMessage())
        assertEquals(expected, SocketTimeoutException().contentErrorMessage())
        assertEquals("Steam 拒绝访问", IOException("Steam 拒绝访问").contentErrorMessage())
    }

    @Test
    fun androidPrefersHttpsAndReservesARetryForHttp() {
        val http = Server.fromHostAndPort("dl.steam.clngaa.com", 80)
        val https = List(5) { Server.fromHostAndPort("https-$it.example", 443) }
        val candidates = listOf(http) + https

        assertEquals(https.take(4) + http, depotServers(candidates, true))
        assertEquals(listOf(http), depotServers(listOf(http), true))
        assertEquals(https, depotServers(https, true))
        assertEquals(candidates.take(5), depotServers(candidates, false))
    }

    @Test
    fun redirectOutsideSteamDirectoryRequiresHttps() {
        val endpoints = setOf("steam-edge.example" to 80)
        val listed = "http://steam-edge.example/depot/1".toHttpUrl()
        val other = "http://other.example/depot/1".toHttpUrl()

        assertEquals(listed, cdnRedirect(listed, endpoints))
        assertEquals("https://other.example/depot/1", cdnRedirect(other, endpoints).toString())
        assertEquals("https://steam-edge.example:81/depot/1",
            cdnRedirect("http://steam-edge.example:81/depot/1".toHttpUrl(), endpoints).toString())
    }

    @Test
    fun cleartextPolicyFailureHasAnActionableMessage() {
        val original = UnknownServiceException(
            "CLEARTEXT communication to dl.steam.clngaa.com not permitted by network security policy",
        )
        val expected = t("Steam 暂未提供可用的 HTTPS 文件服务器，请检查系统代理或应用内的 HTTP 代理设置后重试")

        assertEquals(expected, IOException("Request failed", original).contentErrorMessage())
        assertEquals(expected, CleartextContentUnavailable().contentErrorMessage())
        assertEquals("Connection reset", IOException("Connection reset").contentErrorMessage())
    }
}
