package app.workshopmanager.desktop

import androidx.compose.runtime.mutableIntStateOf
import app.workshopmanager.i18n.t
import coil3.Image
import coil3.ImageLoader
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Codec
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.Data
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import okio.ByteString.Companion.encodeUtf8
import org.jetbrains.skia.Image as SkiaImage

/** Coil has no animated decoder for the desktop; this plays GIFs frame by frame with Skia. */
internal class GifDecoderFactory : Decoder.Factory {
    override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? {
        if (!result.source.source().rangeEquals(0, "GIF8".encodeUtf8())) return null
        return Decoder {
            val bytes = result.source.source().readByteArray()
            DecodeResult(AnimatedGif(Codec.makeFromData(Data.makeFromBytes(bytes)), bytes.size), false)
        }
    }
}

private class AnimatedGif(private val codec: Codec, private val encodedSize: Int) : Image {
    private val bitmap = Bitmap().apply {
        check(allocPixels(codec.imageInfo.withColorAlphaType(ColorAlphaType.PREMUL))) { t("无法分配图片内存") }
        // Freshly allocated pixels are arbitrary, and a frame need not cover all of them.
        erase(0)
    }
    private val frames = codec.framesInfo
    private var index = 0
    private var shown: SkiaImage
    private var due = 0L
    private val redraw = mutableIntStateOf(0)

    init {
        codec.readPixels(bitmap, 0)
        shown = SkiaImage.makeFromBitmap(bitmap)
    }

    override val width = codec.imageInfo.width
    override val height = codec.imageInfo.height
    override val size = width * height * 8L + encodedSize
    override val shareable = true

    override fun draw(canvas: Canvas) {
        val animated = frames.size > 1
        if (animated) {
            redraw.intValue
            advance()
        }
        val bounds = Rect.makeWH(width.toFloat(), height.toFloat())
        canvas.drawImageRect(shown, bounds, bounds, SamplingMode.LINEAR, null, true)
        // Changing state that was just read schedules the next draw.
        if (animated) redraw.intValue++
    }

    /** At most one frame per draw, so that each one builds on the pixels already there. */
    private fun advance() {
        val now = System.nanoTime()
        if (due == 0L) due = now + duration(index)
        if (now < due) return
        val next = (index + 1) % frames.size
        if (next == 0) bitmap.erase(0)
        if (next != 0 && frames[next].requiredFrame == index) {
            codec.readPixels(bitmap, next, index)
        } else {
            codec.readPixels(bitmap, next)
        }
        index = next
        shown.close()
        shown = SkiaImage.makeFromBitmap(bitmap)
        due = maxOf(due + duration(next), now)
    }

    /** Browsers treat implausibly short frame times as 100 ms, and GIFs rely on that. */
    private fun duration(frame: Int): Long {
        val millis = frames[frame].duration
        return (if (millis <= 10) 100 else millis) * 1_000_000L
    }
}
