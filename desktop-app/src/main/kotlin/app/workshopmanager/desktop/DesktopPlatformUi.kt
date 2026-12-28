package app.workshopmanager.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import app.workshopmanager.content.ContentFile
import app.workshopmanager.content.ContentSource
import app.workshopmanager.content.safeFileName
import app.workshopmanager.content.safeName
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.FileAction
import app.workshopmanager.ui.PlatformUi
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.preview.Media
import coil3.Image
import coil3.compose.AsyncImage
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.swing.JOptionPane

class DesktopPlatformUi(private val paths: DesktopPaths, private val window: WindowState) : PlatformUi {
    private class Back(var enabled: Boolean, var action: () -> Unit)

    private val backHandlers = mutableStateListOf<Back>()

    /** The application's window, once it exists. */
    var frame: java.awt.Window? = null

    /** Runs the most recently composed enabled back handler, as Android's back button would. */
    fun back(): Boolean {
        val handler = backHandlers.lastOrNull { it.enabled } ?: return false
        handler.action()
        return true
    }

    override val deviceName get() = t("电脑")
    override val hasMeteredNetworks = false
    override val canPullToRefresh = false
    override val openNotificationSettings: (() -> Unit)? = null
    override val supportsDynamicColor = false

    override fun typography(base: Typography) = desktopTypography(base)

    @Composable
    override fun dynamicColorScheme(dark: Boolean): ColorScheme? = null

    override fun accentColor(image: Image): Color? {
        val bitmap = image.toBitmap()
        val hsb = FloatArray(3)
        var best: Int? = null
        var bestScore = 0.2f
        for (y in 0 until bitmap.height step 4) {
            for (x in 0 until bitmap.width step 4) {
                val argb = bitmap.getColor(x, y)
                java.awt.Color.RGBtoHSB(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF, hsb)
                // The most vivid light colour reads well on both themes.
                val score = hsb[1] * hsb[2]
                if (hsb[2] > 0.55f && score > bestScore) {
                    bestScore = score
                    best = argb
                }
            }
        }
        return best?.let { Color(it) }
    }

    override fun copyText(label: String, text: String) {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    }

    override fun shareLink(url: String, title: String): String {
        copyText(title, url)
        return t("链接已复制")
    }

    override fun freeSpace(): Long? = runCatching {
        // The download folder may not exist yet.
        generateSequence(paths.downloads) { it.parentFile }.firstOrNull { it.exists() }?.usableSpace
    }.getOrNull()

    override val canSaveToDownloads = true

    override fun saveToDownloads(source: File, folder: String, path: String) {
        val parts = path.split('/').map(::safeFileName)
        val target = uniqueTarget(parts.fold(File(paths.downloads, safeName(folder)), ::File))
        target.parentFile.mkdirs()
        source.copyTo(target, overwrite = false)
    }

    /** Android never replaces a file in Downloads; the desktop side keeps the same rule. */
    private fun uniqueTarget(file: File): File {
        if (!file.exists()) return file
        val stem = file.name.substringBeforeLast('.', file.name)
        val ext = file.extension.takeIf { it.isNotEmpty() }?.let { ".$it" }.orEmpty()
        return generateSequence(1) { it + 1 }
            .map { File(file.parentFile, "$stem ($it)$ext") }
            .first { !it.exists() }
    }

    override val fileActions get() = listOf(
        FileAction(t("打开"), Icons.AutoMirrored.Rounded.OpenInNew) { file ->
            runCatching { open(file) }.onFailure { showFailure("无法打开文件：{0}", it) }
        },
        FileAction(t("在文件夹中显示"), Icons.Rounded.FolderOpen) { file ->
            runCatching { reveal(file) }.onFailure { showFailure("无法在文件夹中显示：{0}", it) }
        },
    )

    private fun showFailure(source: String, error: Throwable) {
        JOptionPane.showMessageDialog(
            null,
            t(source, error.message ?: error.javaClass.simpleName),
            t("操作失败"),
            JOptionPane.WARNING_MESSAGE,
        )
    }

    @Composable
    override fun ZoomableImage(model: Any, description: String, onError: () -> Unit) {
        AsyncImage(
            model = model,
            contentDescription = description,
            modifier = Modifier.fillMaxSize().zoomable(rememberZoomableState()),
            onError = { onError() },
        )
    }

    @Composable
    override fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
        val current by rememberUpdatedState(onBack)
        val handler = remember { Back(enabled) { current() } }
        handler.enabled = enabled
        DisposableEffect(handler) {
            backHandlers.add(handler)
            onDispose { backHandlers.remove(handler) }
        }
    }

    @Composable
    override fun Fullscreen(landscape: Boolean, onExit: () -> Unit) {
        BackHandler(true, onExit)
        DisposableEffect(Unit) {
            val frame = frame
            val restore = if (frame != null && DesktopOs.current == DesktopOs.Windows) {
                coverScreen(frame)
            } else {
                val previous = window.placement
                window.placement = WindowPlacement.Fullscreen
                val undo = { window.placement = previous }
                undo
            }
            onDispose { restore() }
        }
    }

    @Composable
    override fun MediaPreview(
        name: String,
        media: Media,
        video: Boolean,
        fullscreen: Boolean,
        onFullscreen: ((enter: Boolean, landscape: Boolean) -> Unit)?,
    ) = DesktopPlayer(name, media, video, fullscreen, onFullscreen) { ExternalPlayback(name, media, video, it) }

    /** For what the system's decoders cannot play: another program may still manage. */
    @Composable
    private fun ExternalPlayback(name: String, media: Media, video: Boolean, reason: String) {
        val scope = rememberCoroutineScope()
        var loading by remember(media) { mutableStateOf(false) }
        var error by remember(media) { mutableStateOf<String?>(null) }
        val icon = if (video) Icons.Rounded.Movie else Icons.Rounded.MusicNote

        fun play() {
            error = null
            scope.launch {
                try {
                    val file = when (media) {
                        is Media.OnDisk -> media.file
                        is Media.Streaming -> {
                            loading = true
                            media.file.loadAll()
                            checkNotNull(media.file.complete.value) { t("文件未能写入缓存") }
                        }
                    }
                    open(file)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: t("无法播放")
                } finally {
                    loading = false
                }
            }
        }

        if (loading) {
            CircularProgressIndicator()
        } else {
            val detail = error ?: t("内置播放器无法播放：{0}", reason)
            EmptyState(icon, name, detail = detail, action = t("用系统播放器打开"), onAction = ::play)
        }
    }

    /** Pages from the item are untrusted and there is no sandboxed web view yet, so none is run. */
    @Composable
    override fun WebPreview(source: ContentSource, page: ContentFile) {
        EmptyState(Icons.Rounded.Language, t("桌面版暂不支持网页预览"), detail = page.path)
    }
}
