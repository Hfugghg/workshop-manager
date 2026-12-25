package app.workshopmanager.steam

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.ServerSocket
import java.net.SocketAddress
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertTrue

class HttpClientsTest {
    @Test
    fun socketsIgnoreTheJvmWideProxy() {
        val previous = ProxySelector.getDefault()
        ServerSocket(0).use { server ->
            // Nothing listens on port 1, so a socket that honoured this selector could not connect.
            ProxySelector.setDefault(object : ProxySelector() {
                override fun select(uri: URI) =
                    listOf(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", 1)))

                override fun connectFailed(uri: URI, address: SocketAddress, e: IOException) = Unit
            })
            try {
                HttpClients.create("").socketFactory.createSocket().use {
                    it.connect(InetSocketAddress("127.0.0.1", server.localPort), 5000)
                    assertTrue(it.isConnected)
                }
            } finally {
                ProxySelector.setDefault(previous)
            }
        }
    }
}
