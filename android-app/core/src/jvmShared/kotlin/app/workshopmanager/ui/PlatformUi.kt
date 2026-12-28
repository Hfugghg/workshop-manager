package app.workshopmanager.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.workshopmanager.content.ContentFile
import app.workshopmanager.content.ContentSource
import app.workshopmanager.ui.preview.Media
import coil3.Image
import java.io.File

/** Something the system can do with a previewed file. */
class FileAction(val label: String, val icon: ImageVector, val run: (File) -> Unit)

/** The parts of the interface that only the host system can provide. */
interface PlatformUi {
    /** How the device is called in user-facing text. */
    val deviceName: String

    /** Whether downloads can be held back on metered networks. */
    val hasMeteredNetworks: Boolean

    /** Whether lists can be refreshed by pulling them down; without it a button is shown. */
    val canPullToRefresh: Boolean

    /** Null when the system has no per-app notification settings. */
    val openNotificationSettings: (() -> Unit)?

    val supportsDynamicColor: Boolean

    /** Adjusts text for how the host renders fonts. */
    fun typography(base: Typography): Typography = base

    @Composable
    fun dynamicColorScheme(dark: Boolean): ColorScheme?

    /** An accent colour sampled from [image], if the platform can tell. */
    fun accentColor(image: Image): Color?

    fun copyText(label: String, text: String)

    /** Passes a link on; returns a message to show if nothing visibly happened otherwise. */
    fun shareLink(url: String, title: String): String?

    /** Bytes available at the download folder, or null when the system cannot tell. */
    fun freeSpace(): Long?

    val canSaveToDownloads: Boolean

    /** Copies into Download/WorkshopManager/[folder]/, keeping the item's sub-directories. */
    fun saveToDownloads(source: File, folder: String, path: String)

    val fileActions: List<FileAction>

    /** A zoomable picture; [onError] is called if it cannot be decoded. */
    @Composable
    fun ZoomableImage(model: Any, description: String, onError: () -> Unit)

    @Composable
    fun BackHandler(enabled: Boolean, onBack: () -> Unit)

    /** While composed: shows the content as large as possible and makes Back leave. */
    @Composable
    fun Fullscreen(landscape: Boolean, onExit: () -> Unit)

    /**
     * Video or audio playback.
     *
     * @param onFullscreen null hides the fullscreen button.
     */
    @Composable
    fun MediaPreview(
        name: String,
        media: Media,
        video: Boolean,
        fullscreen: Boolean,
        onFullscreen: ((enter: Boolean, landscape: Boolean) -> Unit)?,
    )

    @Composable
    fun WebPreview(source: ContentSource, page: ContentFile)
}

val LocalPlatformUi = staticCompositionLocalOf<PlatformUi> { error("PlatformUi is not provided") }

@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) = LocalPlatformUi.current.BackHandler(enabled, onBack)
