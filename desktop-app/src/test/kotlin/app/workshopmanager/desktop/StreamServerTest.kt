package app.workshopmanager.desktop

import app.workshopmanager.content.Piece
import app.workshopmanager.content.StreamingFile
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StreamServerTest {
    @Test
    fun servesARangeByFetchingOnlyThePiecesAroundIt() {
        val content = ByteArray(2000) { (it % 251).toByte() }
        val fetched = CopyOnWriteArrayList<Int>()
        val pieces = (0 until 20).map { index ->
            Piece(index * 100L, 100) {
                fetched += index
                content.copyOfRange(index * 100, index * 100 + 100)
            }
        }
        val directory = Files.createTempDirectory("stream").toFile()
        try {
            StreamingFile(pieces, 2000, directory.resolve("video.mp4")).use { file ->
                StreamServer(file, "mp4").use { server ->
                    val connection = URI(server.url).toURL().openConnection(Proxy.NO_PROXY) as HttpURLConnection
                    connection.setRequestProperty("Range", "bytes=1550-1649")
                    assertEquals(206, connection.responseCode)
                    assertEquals("bytes 1550-1649/2000", connection.getHeaderField("Content-Range"))
                    assertContentEquals(content.copyOfRange(1550, 1650), connection.inputStream.readBytes())
                }
            }
            assertTrue(fetched.all { it >= 15 }, "fetched $fetched")
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun readsTheFormsOfRangeHeader() {
        assertEquals(0L..999L, parseRange("bytes=0-", 1000))
        assertEquals(900L..999L, parseRange("bytes=-100", 1000))
        assertEquals(500L..999L, parseRange("bytes=500-5000", 1000))
        assertEquals(null, parseRange("bytes=0-1,5-6", 1000))
    }
}
