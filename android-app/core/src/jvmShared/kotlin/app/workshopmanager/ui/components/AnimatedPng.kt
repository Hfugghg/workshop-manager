package app.workshopmanager.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.decodeToImageBitmap
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal class Animation(val frames: List<ImageBitmap>, val delays: List<Long>)

/** Frames are kept whole in memory, so this is only for small pictures. */
private const val MAX_PIXELS = 16_000_000L

/** Plays the animated PNG at [url], showing [placeholder] until it is ready or if it cannot be played. */
@Composable
internal fun AnimatedPng(url: String, modifier: Modifier, placeholder: @Composable () -> Unit) {
    val context = LocalPlatformContext.current
    val animation by produceState<Animation?>(null, url) {
        value = null
        value = withContext(Dispatchers.Default) { runCatching { load(context, url) }.getOrNull() }
    }
    val loaded = animation ?: return placeholder()
    var index by remember(loaded) { mutableIntStateOf(0) }
    LaunchedEffect(loaded) {
        while (loaded.frames.size > 1) {
            delay(loaded.delays[index])
            index = (index + 1) % loaded.frames.size
        }
    }
    Image(loaded.frames[index.coerceIn(loaded.frames.indices)], null, modifier)
}

/** Downloads through the image loader, which follows the proxy setting and caches on disk. */
private suspend fun load(context: PlatformContext, url: String): Animation? {
    val loader = SingletonImageLoader.get(context)
    loader.execute(ImageRequest.Builder(context).data(url).build())
    val cache = loader.diskCache ?: return null
    val bytes = cache.openSnapshot(url)?.use { cache.fileSystem.read(it.data) { readByteArray() } } ?: return null
    val apng = Apng.parse(bytes) ?: return null
    if (apng.width.toLong() * apng.height * apng.frames.size > MAX_PIXELS) return null
    return compose(apng)
}

internal fun compose(apng: Apng): Animation {
    val everything = Rect(0f, 0f, apng.width.toFloat(), apng.height.toFloat())
    val current = ImageBitmap(apng.width, apng.height)
    val canvas = Canvas(current)
    val replace = Paint().apply { blendMode = BlendMode.Src }
    val clear = Paint().apply { blendMode = BlendMode.Clear }
    val frames = apng.frames.map { frame ->
        val previous = if (frame.dispose == Apng.DISPOSE_PREVIOUS) copy(current) else null
        val at = Offset(frame.x.toFloat(), frame.y.toFloat())
        canvas.drawImage(frame.png.decodeToImageBitmap(), at, if (frame.over) Paint() else replace)
        val shown = copy(current)
        if (frame.dispose == Apng.DISPOSE_BACKGROUND) {
            canvas.drawRect(Rect(at.x, at.y, at.x + frame.width, at.y + frame.height), clear)
        } else if (previous != null) {
            canvas.drawRect(everything, clear)
            canvas.drawImage(previous, Offset.Zero, replace)
        }
        shown
    }
    return Animation(frames, apng.frames.map { it.delayMillis })
}

private fun copy(source: ImageBitmap) =
    ImageBitmap(source.width, source.height).also { Canvas(it).drawImage(source, Offset.Zero, Paint()) }
