package app.workshopmanager.ui.components

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32

/** One frame of an animated PNG as a standalone PNG, with where and how it goes onto the canvas. */
internal class ApngFrame(
    val png: ByteArray,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val delayMillis: Long,
    val dispose: Int,
    /** Draw over what is there instead of replacing it. */
    val over: Boolean,
)

internal class Apng(val width: Int, val height: Int, val frames: List<ApngFrame>) {
    companion object {
        const val DISPOSE_BACKGROUND = 1
        const val DISPOSE_PREVIOUS = 2

        private val SIGNATURE = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)

        /** Null when [bytes] is not an animated PNG. Android and Skia only decode its first picture. */
        fun parse(bytes: ByteArray): Apng? = runCatching { read(bytes) }.getOrNull()

        private fun read(bytes: ByteArray): Apng? {
            if (bytes.size < 8 || !bytes.copyOf(8).contentEquals(SIGNATURE)) return null
            val input = ByteBuffer.wrap(bytes, 8, bytes.size - 8)
            var header = ByteArray(0)
            // Palette and the like, which every frame needs.
            val shared = ByteArrayOutputStream()
            var animated = false
            var control: ByteBuffer? = null
            val data = ByteArrayOutputStream()
            val frames = mutableListOf<ApngFrame>()

            fun finishFrame() {
                val c = control ?: return
                val width = c.getInt(4)
                val height = c.getInt(8)
                val numerator = c.getShort(20).toInt() and 0xffff
                val denominator = (c.getShort(22).toInt() and 0xffff).takeIf { it != 0 } ?: 100
                val size = header.copyOf().also { ByteBuffer.wrap(it).putInt(0, width).putInt(4, height) }
                val png = ByteArrayOutputStream()
                png.write(SIGNATURE)
                png.chunk("IHDR", size)
                png.write(shared.toByteArray())
                png.chunk("IDAT", data.toByteArray())
                png.chunk("IEND", ByteArray(0))
                frames += ApngFrame(
                    png.toByteArray(), c.getInt(12), c.getInt(16), width, height,
                    // Browsers treat implausibly short frame times as 100 ms.
                    (numerator * 1000L / denominator).let { if (it <= 10) 100 else it },
                    c.get(24).toInt(), c.get(25).toInt() == 1,
                )
                data.reset()
                control = null
            }

            while (input.remaining() >= 12) {
                val length = input.getInt()
                val type = String(ByteArray(4).also { input.get(it) }, Charsets.US_ASCII)
                val body = ByteArray(length).also { input.get(it) }
                input.getInt()
                when (type) {
                    "IHDR" -> header = body
                    "acTL" -> animated = true
                    "fcTL" -> {
                        finishFrame()
                        control = ByteBuffer.wrap(body)
                    }
                    // Without a preceding fcTL the default picture is not part of the animation.
                    "IDAT" -> if (control != null) data.write(body)
                    "fdAT" -> data.write(body, 4, body.size - 4)
                    "IEND" -> break
                    else -> shared.chunk(type, body)
                }
            }
            finishFrame()
            if (!animated || frames.isEmpty()) return null
            val size = ByteBuffer.wrap(header)
            return Apng(size.getInt(0), size.getInt(4), frames)
        }

        private fun ByteArrayOutputStream.chunk(type: String, body: ByteArray) {
            val name = type.toByteArray(Charsets.US_ASCII)
            val out = DataOutputStream(this)
            out.writeInt(body.size)
            out.write(name)
            out.write(body)
            out.writeInt(CRC32().apply { update(name); update(body) }.value.toInt())
        }
    }
}
