package app.workshopmanager.ui.player

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Screen brightness (for this window only) and media volume, both as 0..1. */
internal class DeviceLevels(private val context: Context, private val window: Window?) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    var brightness: Float
        get() = window?.attributes?.screenBrightness?.takeIf { it >= 0 }
            ?: Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                .div(255f).coerceIn(0f, 1f)
        set(value) = setWindowBrightness(value.coerceIn(0.01f, 1f))

    var volume: Float
        get() = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume.toFloat()
        set(value) {
            val step = (value.coerceIn(0f, 1f) * maxVolume + 0.5f).toInt()
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        }

    fun setWindowBrightness(value: Float) {
        val target = window ?: return
        target.attributes = target.attributes.apply { screenBrightness = value }
    }
}

/** Brightness goes back to what it was when the player leaves. */
@Composable
internal fun rememberDeviceLevels(): DeviceLevels {
    val context = LocalContext.current
    val window = LocalActivity.current?.window
    val levels = remember(context, window) { DeviceLevels(context, window) }
    DisposableEffect(levels) {
        val original = window?.attributes?.screenBrightness ?: -1f
        onDispose { levels.setWindowBrightness(original) }
    }
    return levels
}
