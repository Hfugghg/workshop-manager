package app.workshopmanager.desktop

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.IntSize
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MpvPlayerTest {
    // The build always sets the resources directory, so check the library itself: Windows bundles
    // libmpv-2.dll there, while Linux expects the system's libmpv package.
    private val available = if (System.getProperty("os.name").startsWith("Windows")) {
        val dir = System.getProperty("compose.application.resources.dir")
        dir != null && File(dir, "libmpv-2.dll").isFile
    } else {
        true
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "timed out" }
            Thread.sleep(20)
        }
    }

    @Test
    fun `draws the picture of a video`() {
        assumeTrue(available)
        // Uncompressed 64x36 frames of plain white, in a file with a non-ASCII name.
        val file = File.createTempFile("视频 ", ".y4m")
        file.outputStream().use { out ->
            out.write("YUV4MPEG2 W64 H36 F25:1 Ip A1:1 C420jpeg\n".toByteArray())
            repeat(50) {
                out.write("FRAME\n".toByteArray())
                out.write(ByteArray(64 * 36) { 235.toByte() })
                out.write(ByteArray(64 * 36 / 2) { 128.toByte() })
            }
        }
        try {
            MpvPlayer(file.absolutePath, video = true).use { player ->
                player.resize(IntSize(160, 90))
                await { player.frame?.let { it.toPixelMap()[80, 45].red > 0.9f } == true }
                assertEquals(160, player.frame?.width)
                await { player.duration > 1.9 }
                assertNull(player.error)
            }
        } finally {
            file.delete()
        }
    }

    // Without an output device mpv never advances the playback clock (CI runners have none).
    private val hasAudioOutput = runCatching {
        AudioSystem.getMixerInfo().any { info ->
            AudioSystem.getMixer(info).sourceLineInfo.any { AudioSystem.isLineSupported(it) }
        }
    }.getOrDefault(false)

    @Test
    fun `plays audio once unpaused`() {
        assumeTrue(available && hasAudioOutput)
        val file = File.createTempFile("tone", ".wav")
        val samples = 44_100 * 3
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(36 + samples * 2).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(44_100).putInt(88_200).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(samples * 2)
        file.writeBytes(header.array() + ByteArray(samples * 2))
        try {
            MpvPlayer(file.absolutePath, video = false).use { player ->
                await { player.duration > 2.9 }
                assertTrue(player.paused)
                player.togglePause()
                await { player.position > 0.5 }
                assertNull(player.error)
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun `reports a file that cannot be played`() {
        assumeTrue(available)
        val file = File.createTempFile("broken", ".mp4").apply { writeText("not a video") }
        try {
            MpvPlayer(file.absolutePath, video = true).use { player -> await { player.error != null } }
        } finally {
            file.delete()
        }
    }
}
