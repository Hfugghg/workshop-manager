package app.workshopmanager.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.unit.IntSize
import app.workshopmanager.i18n.t
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.io.Closeable
import java.io.File
import kotlin.concurrent.thread

/** The part of mpv's client and render APIs used here; see `mpv/client.h` and `mpv/render.h`. */
@Suppress("FunctionName")
private interface LibMpv : Library {
    fun mpv_create(): Pointer?
    fun mpv_set_option_string(handle: Pointer, name: String, value: String): Int
    fun mpv_initialize(handle: Pointer): Int
    fun mpv_command(handle: Pointer, args: Array<String>): Int
    fun mpv_set_property_string(handle: Pointer, name: String, value: String): Int
    fun mpv_get_property_string(handle: Pointer, name: String): Pointer?
    fun mpv_free(data: Pointer)
    fun mpv_wait_event(handle: Pointer, timeout: Double): Pointer
    fun mpv_error_string(error: Int): String
    fun mpv_terminate_destroy(handle: Pointer)
    fun mpv_render_context_create(context: PointerByReference, handle: Pointer, params: Pointer): Int
    fun mpv_render_context_update(context: Pointer): Long
    fun mpv_render_context_render(context: Pointer, params: Pointer): Int
    fun mpv_render_context_free(context: Pointer)
}

private interface LibC : Library {
    fun setlocale(category: Int, locale: String): String?
}

private val mpv: LibMpv by lazy {
    // Windows ships the library with the application; Linux uses the distribution's libmpv.
    val bundled = System.getProperty("compose.application.resources.dir")?.let { File(it, "libmpv-2.dll") }
    val name = if (bundled?.isFile == true) {
        bundled.absolutePath
    } else if (DesktopOs.current == DesktopOs.Windows) {
        "libmpv-2"
    } else {
        // mpv refuses to start unless numbers are formatted the C way (LC_NUMERIC is 1 in glibc).
        Native.load("c", LibC::class.java).setlocale(1, "C")
        "mpv"
    }
    Native.load(name, LibMpv::class.java, mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"))
}

private const val EVENT_END_FILE = 7
private const val END_FILE_ERROR = 4
private const val PARAM_API_TYPE = 1
private const val PARAM_SW_SIZE = 17
private const val PARAM_SW_FORMAT = 18
private const val PARAM_SW_STRIDE = 19
private const val PARAM_SW_POINTER = 20
private const val MAX_SIDE = 3840

/** A null-terminated `mpv_render_param` array: pairs of an int type and a data pointer. */
private fun renderParams(vararg params: Pair<Int, Pointer>): Memory {
    val memory = Memory((params.size + 1) * 16L).apply { clear() }
    params.forEachIndexed { index, (type, data) ->
        memory.setInt(index * 16L, type)
        memory.setPointer(index * 16L + 8, data)
    }
    return memory
}

private fun cString(value: String) = Memory(value.length + 1L).apply { setString(0, value) }

/**
 * One file played by mpv. The properties are Compose state, updated from mpv's own threads;
 * [frame] is drawn by the caller after telling [resize] how large it is shown.
 */
internal class MpvPlayer(source: String, private val video: Boolean) : Closeable {
    var frame by mutableStateOf<ImageBitmap?>(null)
        private set
    var position by mutableStateOf(0.0)
        private set
    var duration by mutableStateOf(0.0)
        private set
    var paused by mutableStateOf(!video)
        private set
    var loading by mutableStateOf(true)
        private set
    var aspectRatio by mutableStateOf(16f / 9f)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    @Volatile private var running = true
    @Volatile private var size = IntSize.Zero
    private val handle: Pointer = checkNotNull(mpv.mpv_create()) { t("无法启动播放器") }
    private var renderContext: Pointer? = null
    private val threads = mutableListOf<Thread>()

    init {
        // Workshop files come from strangers: nothing besides the file itself may be read or run.
        val options = mapOf(
            "config" to "no",
            "load-scripts" to "no",
            "ytdl" to "no",
            "access-references" to "no",
            "audio-file-auto" to "no",
            "sub-auto" to "no",
            "cover-art-auto" to "no",
            "terminal" to "no",
            "idle" to "yes",
            "loop-file" to "inf",
            "hwdec" to "auto-copy-safe",
            "vo" to "libmpv",
            "audio-client-name" to "Workshop Manager",
            "pause" to if (video) "no" else "yes",
            "vid" to if (video) "auto" else "no",
        )
        options.forEach { (name, value) -> mpv.mpv_set_option_string(handle, name, value) }
        check(mpv.mpv_initialize(handle) >= 0) { t("无法启动播放器") }
        if (video) {
            val context = PointerByReference()
            val api = cString("sw")
            val result = mpv.mpv_render_context_create(context, handle, renderParams(PARAM_API_TYPE to api))
            check(result >= 0) { mpv.mpv_error_string(result) }
            renderContext = context.value
            threads += thread(name = "mpv-render", isDaemon = true) { render(context.value) }
        }
        threads += thread(name = "mpv-events", isDaemon = true) { watch() }
        mpv.mpv_command(handle, arrayOf("loadfile", source))
    }

    fun togglePause() {
        paused = !paused
        mpv.mpv_set_property_string(handle, "pause", if (paused) "yes" else "no")
    }

    fun seekTo(seconds: Double) {
        position = seconds
        mpv.mpv_command(handle, arrayOf("seek", seconds.toString(), "absolute"))
    }

    fun setSpeed(speed: Float) {
        mpv.mpv_set_property_string(handle, "speed", speed.toString())
    }

    /** @param volume from 0 to 1 */
    fun setVolume(volume: Float) {
        mpv.mpv_set_property_string(handle, "volume", (volume * 100).toString())
    }

    fun resize(shown: IntSize) {
        size = shown
    }

    private fun property(name: String): String? {
        val value = mpv.mpv_get_property_string(handle, name) ?: return null
        return value.getString(0, "UTF-8").also { mpv.mpv_free(value) }
    }

    private fun watch() {
        while (running) {
            // struct mpv_event { int event_id; int error; uint64 userdata; void *data; }
            val event = mpv.mpv_wait_event(handle, 0.1)
            if (event.getInt(0) == EVENT_END_FILE) {
                // struct mpv_event_end_file { int reason; int error; ... }
                val data = event.getPointer(16)
                if (data.getInt(0) == END_FILE_ERROR) {
                    error = t("播放器错误：{0}", mpv.mpv_error_string(data.getInt(4)))
                }
            }
            position = property("time-pos")?.toDoubleOrNull() ?: position
            duration = property("duration")?.toDoubleOrNull() ?: duration
            aspectRatio = property("video-params/aspect")?.toFloatOrNull() ?: aspectRatio
            loading = property("core-idle") == "yes" && property("pause") == "no" || property("duration") == null
        }
    }

    private fun render(context: Pointer) {
        val format = cString("bgr0")
        val dimensions = Memory(8)
        val strideValue = Memory(8)
        // Reused in turn, so the one on screen is not overwritten and memory stays bounded.
        val bitmaps = List(3) { Bitmap() }
        var next = 0
        var buffer: Memory? = null
        // The parameter array is rebuilt only when the frame size changes; at 60 fps a fresh
        // native allocation per frame was pure GC churn.
        var paramArray: Memory? = null
        var bytes = ByteArray(0)
        var rendered = IntSize.Zero
        while (running) {
          try {
            val shown = size
            val fresh = mpv.mpv_render_context_update(context) and 1L != 0L
            if (shown.width <= 0 || shown.height <= 0 || !fresh && shown == rendered) {
                Thread.sleep(4)
                continue
            }
            rendered = shown
            val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(shown.width, shown.height))
            val width = (shown.width * scale).toInt().coerceAtLeast(1)
            val height = (shown.height * scale).toInt().coerceAtLeast(1)
            val stride = (width * 4 + 63) / 64 * 64
            if (bytes.size != stride * height) {
                bytes = ByteArray(stride * height)
                buffer = Memory(bytes.size.toLong())
            }
            val pixels = checkNotNull(buffer)
            dimensions.setInt(0, width)
            dimensions.setInt(4, height)
            strideValue.setLong(0, stride.toLong())
            val params = paramArray ?: renderParams(
                PARAM_SW_SIZE to dimensions,
                PARAM_SW_FORMAT to format,
                PARAM_SW_STRIDE to strideValue,
                PARAM_SW_POINTER to pixels,
            ).also { paramArray = it }
            // The pixel buffer moves when the frame size changes; the other pointers are stable.
            params.setPointer(3 * 16L + 8, pixels)
            if (mpv.mpv_render_context_render(context, params) < 0) continue
            pixels.read(0, bytes, 0, bytes.size)
            val bitmap = bitmaps[next]
            next = (next + 1) % bitmaps.size
            val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
            if (bitmap.installPixels(info, bytes, stride)) frame = bitmap.asComposeImageBitmap()
          } catch (e: Throwable) {
            // A failed frame must show an error instead of a silent black window.
            error = t("播放器错误：{0}", e.message ?: e.javaClass.simpleName)
            break
          }
        }
    }

    /** Stops playback before returning, so whatever feeds the player may be closed afterwards. */
    override fun close() {
        if (!running) return
        running = false
        threads.forEach { it.join() }
        renderContext?.let(mpv::mpv_render_context_free)
        mpv.mpv_terminate_destroy(handle)
    }
}
