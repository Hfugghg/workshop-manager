package app.workshopmanager.content

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class StreamingFileTest {
    @get:Rule val folder = TemporaryFolder()

    private val content = ByteArray(100) { it.toByte() }
    private val loads = AtomicInteger()

    private fun pieces(load: (Int) -> ByteArray = { content.copyOfRange(it, it + 10) }) =
        (0 until 10).map { index ->
            Piece(index * 10L, 10) {
                loads.incrementAndGet()
                load(index * 10)
            }
        }

    @Test
    fun readsFromAnyPositionAndStopsAtThePieceBoundary() {
        StreamingFile(pieces(), 100, File(folder.root, "out")).use { file ->
            val buffer = ByteArray(32)

            val count = file.read(55, buffer, 0, buffer.size)

            assertEquals(5, count)
            assertArrayEquals(content.copyOfRange(55, 60), buffer.copyOf(count))
            assertEquals(-1, file.read(100, buffer, 0, 1))
        }
    }

    @Test
    fun loadsEveryPieceOnce() {
        StreamingFile(pieces(), 100, File(folder.root, "out")).use { file ->
            assertNull(file.complete.value)
            val buffer = ByteArray(10)

            runBlocking { file.loadAll() }
            file.read(40, buffer, 0, 10)

            assertArrayEquals(content.copyOfRange(40, 50), buffer)
            assertEquals(10, loads.get())
        }
    }

    @Test
    fun becomesTheTargetOnceEveryPieceHasArrived() {
        // The file is renamed while still open, which Android allows and Windows does not.
        assumeFalse(System.getProperty("os.name").orEmpty().startsWith("Windows"))
        val target = File(folder.root, "out")
        StreamingFile(pieces(), 100, target).use { file ->
            runBlocking { file.loadAll() }

            assertEquals(target, file.complete.value)
            assertArrayEquals(content, target.readBytes())
        }
    }

    @Test
    fun aFailedPieceIsRequestedAgain() {
        val failOnce = AtomicInteger()
        val failing = pieces { offset ->
            if (offset == 90 && failOnce.getAndIncrement() == 0) throw IOException("lost")
            content.copyOfRange(offset, offset + 10)
        }
        StreamingFile(failing, 100, File(folder.root, "out")).use { file ->
            val buffer = ByteArray(10)

            val first = runCatching { file.read(90, buffer, 0, 10) }
            val second = file.read(90, buffer, 0, 10)

            assertEquals(true, first.isFailure)
            assertEquals(10, second)
            assertArrayEquals(content.copyOfRange(90, 100), buffer)
        }
    }
}
