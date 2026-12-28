package app.workshopmanager.platform

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import app.workshopmanager.content.ContentFile
import app.workshopmanager.content.ContentSource
import app.workshopmanager.content.Exporter
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.FileAction
import app.workshopmanager.ui.PlatformUi
import app.workshopmanager.ui.preview.AndroidFullscreen
import app.workshopmanager.ui.preview.AndroidMediaPreview
import app.workshopmanager.ui.preview.AndroidWebPreview
import app.workshopmanager.ui.preview.AndroidZoomableImage
import app.workshopmanager.ui.preview.Media
import coil3.BitmapImage
import coil3.Image
import java.io.File

/** [activity] starts choosers and settings screens. */
class AndroidPlatformUi(private val activity: Activity) : PlatformUi {
    override val deviceName get() = t("手机")
    override val hasMeteredNetworks = true
    override val canPullToRefresh = true

    override val openNotificationSettings: () -> Unit = {
        activity.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
        )
    }

    override val supportsDynamicColor = Build.VERSION.SDK_INT >= 31

    @Composable
    override fun dynamicColorScheme(dark: Boolean): ColorScheme? = when {
        Build.VERSION.SDK_INT < 31 -> null
        dark -> dynamicDarkColorScheme(activity)
        else -> dynamicLightColorScheme(activity)
    }

    override fun accentColor(image: Image): Color? {
        var bitmap = (image as? BitmapImage)?.bitmap ?: return null
        // Palette reads pixels, which hardware bitmaps do not allow.
        if (bitmap.config == Bitmap.Config.HARDWARE) bitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val palette = Palette.from(bitmap).generate()
        return (palette.lightVibrantSwatch ?: palette.vibrantSwatch ?: palette.lightMutedSwatch)?.let { Color(it.rgb) }
    }

    override fun copyText(label: String, text: String) {
        activity.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
    }

    override fun shareLink(url: String, title: String): String? {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
        activity.startActivity(Intent.createChooser(send, title))
        return null
    }

    // getAllocatableBytes includes cache the system can clear, unlike usableSpace.
    override fun freeSpace(): Long? = runCatching {
        val storage = activity.getSystemService(Context.STORAGE_SERVICE) as StorageManager
        storage.getAllocatableBytes(storage.getUuidForPath(Environment.getExternalStorageDirectory()))
    }.getOrNull()

    override val canSaveToDownloads = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    override fun saveToDownloads(source: File, folder: String, path: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Exporter.saveToDownloads(activity.applicationContext, source, folder, path)
        } else {
            error(t("系统版本不支持"))
        }
    }

    override val fileActions get() = listOf(
        FileAction(t("分享"), Icons.Rounded.Share) { Exporter.share(activity, it) },
        FileAction(t("其他应用打开"), Icons.AutoMirrored.Rounded.OpenInNew) { Exporter.openWith(activity, it) },
    )

    @Composable
    override fun ZoomableImage(model: Any, description: String, onError: () -> Unit) =
        AndroidZoomableImage(model, description, onError)

    @Composable
    override fun BackHandler(enabled: Boolean, onBack: () -> Unit) =
        androidx.activity.compose.BackHandler(enabled, onBack)

    @Composable
    override fun Fullscreen(landscape: Boolean, onExit: () -> Unit) {
        AndroidFullscreen(LocalActivity.current ?: return, landscape, onExit)
    }

    @Composable
    override fun MediaPreview(
        name: String,
        media: Media,
        video: Boolean,
        fullscreen: Boolean,
        onFullscreen: ((enter: Boolean, landscape: Boolean) -> Unit)?,
    ) = AndroidMediaPreview(name, media, video, fullscreen, onFullscreen)

    @Composable
    override fun WebPreview(source: ContentSource, page: ContentFile) = AndroidWebPreview(source, page)
}
