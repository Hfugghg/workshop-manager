package app.workshopmanager.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import app.workshopmanager.ui.components.Apng
import app.workshopmanager.ui.components.compose
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ApngTest {
    private fun png(width: Int, color: Int): ByteArray {
        val image = BufferedImage(width, width, BufferedImage.TYPE_INT_ARGB)
        for (x in 0 until width) for (y in 0 until width) image.setRGB(x, y, color)
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    private fun chunks(png: ByteArray): List<Pair<String, ByteArray>> {
        val input = ByteBuffer.wrap(png, 8, png.size - 8)
        return buildList {
            while (input.hasRemaining()) {
                val body = ByteArray(input.getInt())
                val type = String(ByteArray(4).also { input.get(it) })
                input.get(body)
                input.getInt()
                add(type to body)
            }
        }
    }

    private fun bytes(vararg parts: Pair<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()
        val out = DataOutputStream(bytes)
        out.write(png(1, 0).copyOf(8))
        for ((type, body) in parts) {
            out.writeInt(body.size)
            out.writeBytes(type)
            out.write(body)
            out.writeInt(CRC32().apply { update(type.toByteArray()); update(body) }.value.toInt())
        }
        return bytes.toByteArray()
    }

    private fun control(size: Int, offset: Int) = ByteBuffer.allocate(26)
        .putInt(0).putInt(size).putInt(size).putInt(offset).putInt(offset)
        .putShort(1).putShort(4).put(0).put(1).array()

    @Test
    fun splitsFramesIntoStandalonePictures() {
        // Compose registers its graphics backend when the first scene is created, as a window does.
        ImageComposeScene(1, 1).close()
        val first = chunks(png(4, 0xffff0000.toInt()))
        val second = chunks(png(2, 0xff0000ff.toInt()))
        val data = ByteArray(4) + second.first { it.first == "IDAT" }.second
        val apng = Apng.parse(
            bytes(
                first[0], "acTL" to ByteArray(8),
                "fcTL" to control(4, 0), first.first { it.first == "IDAT" },
                "fcTL" to control(2, 1), "fdAT" to data,
                "IEND" to ByteArray(0),
            )
        )!!

        assertEquals(4, apng.width)
        assertEquals(listOf(250L, 250L), apng.frames.map { it.delayMillis })
        val frame = apng.frames[1]
        assertEquals(1, frame.x)
        val pixels = frame.png.decodeToImageBitmap().toPixelMap()
        assertEquals(2, pixels.width)
        assertEquals(1f, pixels[0, 0].blue)

        val shown = compose(apng).frames[1].toPixelMap()
        assertEquals(1f, shown[0, 0].red)
        assertEquals(1f, shown[1, 1].blue)
    }

    @Test
    fun ignoresAStillPicture() {
        assertNull(Apng.parse(png(2, 0)))
    }
}
