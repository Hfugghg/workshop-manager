package app.workshopmanager.content

import app.workshopmanager.ui.preview.StallMonitor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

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
        val target = File(folder.root, "out")
        StreamingFile(pieces(), 100, target).use { file ->
            runBlocking { file.loadAll() }

            assertEquals(target, file.complete.value)
            assertArrayEquals(content, target.readBytes())
            // Playback carries on from the renamed file.
            val buffer = ByteArray(10)
            assertEquals(10, file.read(90, buffer, 0, 10))
        }
    }

    @Test
    fun aJumpIsServedWhileEarlierPiecesAreStillLoading() {
        val release = CountDownLatch(1)
        val slow = pieces { offset ->
            if (offset == 0) release.await(5, TimeUnit.SECONDS)
            content.copyOfRange(offset, offset + 10)
        }
        StreamingFile(slow, 100, File(folder.root, "out"), parallel = 1).use { file ->
            val start = thread { runCatching { file.read(0, ByteArray(10), 0, 10) } }
            while (loads.get() == 0) Thread.sleep(5)

            val count = file.read(50, ByteArray(10), 0, 10)

            assertEquals(10, count)
            assertEquals(true, start.isAlive)
            release.countDown()
            start.join()
        }
    }

    @Test
    fun onlyRepeatedOrLongStallsCountAsASlowNetwork() {
        val monitor = StallMonitor()
        var now = 0L
        fun sample(buffering: Boolean, position: Long) = monitor.sample(buffering, position, now.also { now += 1000 })

        // Start-up buffering and seeks are expected.
        sample(true, 0)
        for (seek in 1..4) {
            sample(false, seek * 10_000L)
            sample(true, seek * 10_000L + 5_000)
        }
        assertEquals(false, monitor.slow)

        repeat(3) {
            sample(false, 90_000)
            sample(true, 90_100)
        }
        assertEquals(true, monitor.slow)

        val stuck = StallMonitor()
        stuck.sample(true, 0, 0)
        stuck.sample(true, 0, 12_000)
        assertEquals(true, stuck.slow)
    }

    @Test
    fun statsJoinNeighbouringPiecesAndLeaveGaps() {
        val broken = pieces { offset ->
            if (offset == 30) throw IOException("lost")
            content.copyOfRange(offset, offset + 10)
        }
        StreamingFile(broken, 100, File(folder.root, "out")).use { file ->
            file.read(0, ByteArray(10), 0, 10)
            while (file.stats().loadedBytes < 90) Thread.sleep(5)

            assertEquals(listOf(0f..0.3f, 0.4f..1f), file.stats().ranges)
        }
    }

    @Test
    fun theWindowShowsEachPieceFromTheReadingPosition() {
        val release = CountDownLatch(1)
        val slow = pieces { offset ->
            if (offset >= 60) release.await(5, TimeUnit.SECONDS)
            content.copyOfRange(offset, offset + 10)
        }
        StreamingFile(slow, 100, File(folder.root, "out"), parallel = 2).use { file ->
            file.read(40, ByteArray(10), 0, 10)
            while (file.stats().loadedBytes < 20 || file.stats().connections < 2) Thread.sleep(5)

            assertEquals(
                listOf(Block.Loading, Block.Loading, Block.Waiting, Block.Waiting),
                file.stats().window,
            )
            release.countDown()
        }
    }

    @Test
    fun aPausedPlayerStopsBufferingOnceAFifthIsReady() {
        StreamingFile(pieces(), 100, File(folder.root, "out"), parallel = 1).use { file ->
            file.playback(paused = true, played = 0f)
            file.read(0, ByteArray(10), 0, 10)
            while (file.stats().loadedBytes < 20 || file.stats().connections > 0) Thread.sleep(5)

            assertEquals(20, file.stats().loadedBytes)
            file.playback(paused = false, played = 0f)
            while (file.stats().loadedBytes < 100) Thread.sleep(5)
        }
    }

    @Test
    fun aPieceHoldingThingsUpIsAskedForAgain() {
        val release = CountDownLatch(1)
        val first = AtomicInteger()
        val stuck = pieces { offset ->
            if (offset == 0 && first.getAndIncrement() == 0) release.await(5, TimeUnit.SECONDS)
            content.copyOfRange(offset, offset + 10)
        }
        StreamingFile(stuck, 100, File(folder.root, "out"), patience = 100).use { file ->
            val buffer = ByteArray(10)

            file.read(0, buffer, 0, 10)

            assertEquals(1L, release.count)
            assertEquals(2, first.get())
            assertArrayEquals(content.copyOfRange(0, 10), buffer)
            release.countDown()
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
