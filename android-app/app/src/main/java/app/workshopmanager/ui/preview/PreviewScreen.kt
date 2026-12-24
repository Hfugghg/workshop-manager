package app.workshopmanager.ui.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.workshopmanager.content.ContentFile
import app.workshopmanager.content.ContentSource
import app.workshopmanager.content.Exporter
import app.workshopmanager.content.FileKind
import app.workshopmanager.content.LocalSource
import app.workshopmanager.content.StreamingFile
import app.workshopmanager.data.AppStore
import app.workshopmanager.ui.browse.icon
import app.workshopmanager.ui.components.TopBar
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.workshop.WorkshopItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Larger files wait for a tap before being downloaded for preview; video and audio stream instead. */
private const val AUTO_FETCH_LIMIT = 10L shl 20

@Composable
internal fun PreviewScreen(
    store: AppStore,
    item: WorkshopItem,
    source: ContentSource,
    file: ContentFile,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val named = FileKind.of(file.name)
    val playable = named == FileKind.Video || named == FileKind.Audio
    val stream = remember(file.path) {
        if (playable && source.cached(file) == null) source.stream(file) else null
    }
    var local by remember(file.path) { mutableStateOf(source.cached(file)) }
    var wanted by remember(file.path) { mutableStateOf(file.size <= AUTO_FETCH_LIMIT) }
    var progress by remember(file.path) { mutableFloatStateOf(0f) }
    var error by remember(file.path) { mutableStateOf<String?>(null) }
    var completing by remember(file.path) { mutableStateOf(false) }
    var fullscreen by remember(file.path) { mutableStateOf(false) }
    var landscape by remember(file.path) { mutableStateOf(true) }

    if (stream != null) {
        DisposableEffect(stream) { onDispose { stream.close() } }
        LaunchedEffect(stream) { stream.complete.collect { if (it != null) local = it } }
    } else {
        LaunchedEffect(file.path, wanted) {
            if (!wanted || local != null) return@LaunchedEffect
            error = null
            try {
                local = source.fetch(file) { progress = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
                wanted = false
            }
        }
    }

    fun export(action: () -> Unit) {
        try {
            action()
        } catch (e: Exception) {
            store.message(e.message ?: "无法打开")
        }
    }

    fun complete(streaming: StreamingFile) {
        completing = true
        scope.launch {
            try {
                streaming.loadAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                store.message(e.message ?: "加载失败")
            } finally {
                completing = false
            }
        }
    }

    if (fullscreen) Fullscreen(landscape) { fullscreen = false }

    Column(Modifier.fillMaxSize()) {
        if (!fullscreen) TopBar(file.name, onBack)
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            val ready = local
            val onFullscreen = { enter: Boolean, wide: Boolean ->
                landscape = wide
                fullscreen = enter
            }
            when {
                // A stream keeps playing from where it is even after the whole file has arrived.
                stream != null -> MediaPreview(
                    file.name, remember(stream) { Media.Streaming(stream) }, named == FileKind.Video,
                    fullscreen, onFullscreen.takeIf { named == FileKind.Video },
                )
                ready != null -> FilePreview(source, file, ready, fullscreen, onFullscreen)
                wanted -> Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Text("正在加载预览 ${(progress * 100).toInt()}% · ${formatBytes(file.size)}")
                }
                else -> Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    // Say so before the user spends data; loading is still the way to save or share it.
                    val unsupported = named == FileKind.Other
                    if (unsupported) {
                        UnsupportedPreview(file.name)
                    } else {
                        Icon(named.icon, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button({ wanted = true }) {
                        Icon(Icons.Rounded.Download, null)
                        val action = if (unsupported) "加载文件以便打开" else "加载预览"
                        Text("  $action（${formatBytes(file.size)}）")
                    }
                }
            }
        }
        if (fullscreen) return@Column
        val ready = local
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp), Arrangement.SpaceEvenly) {
            if (ready != null) {
                val inDownloads = (source as? LocalSource)?.public == true
                if (Exporter.canSaveToDownloads && !inDownloads) {
                    Action(Icons.Rounded.SaveAlt, "保存") {
                        scope.launch {
                            val result = runCatching {
                                withContext(Dispatchers.IO) {
                                    Exporter.saveToDownloads(context, ready, item.title, file.path)
                                }
                            }
                            store.message(
                                result.fold({ "已保存到 下载/WorkshopManager" }, { it.message ?: "保存失败" }),
                            )
                        }
                    }
                }
                Action(Icons.Rounded.Share, "分享") { export { Exporter.share(context, ready) } }
                Action(Icons.AutoMirrored.Rounded.OpenInNew, "其他应用打开") { export { Exporter.openWith(context, ready) } }
            } else if (stream != null) {
                TextButton({ complete(stream) }, enabled = !completing) {
                    val label = if (completing) "正在加载完整文件…" else "加载完整文件后可保存、分享"
                    Text("$label（${formatBytes(file.size)}）")
                }
            }
        }
    }
}

@Composable
private fun FilePreview(
    source: ContentSource,
    file: ContentFile,
    onDisk: File,
    fullscreen: Boolean,
    onFullscreen: (Boolean, Boolean) -> Unit,
) {
    val kind = remember(onDisk) { FileKind.detect(onDisk) }
    when (kind) {
        FileKind.Image -> ImagePreview(onDisk)
        FileKind.Video -> MediaPreview(
            file.name, remember(onDisk) { Media.OnDisk(onDisk) }, true, fullscreen, onFullscreen,
        )
        FileKind.Audio -> MediaPreview(file.name, remember(onDisk) { Media.OnDisk(onDisk) }, false)
        FileKind.Text -> TextPreview(onDisk)
        FileKind.Web -> WebPreview(source, file)
        FileKind.Archive -> ArchivePreview(onDisk)
        FileKind.Other -> UnsupportedPreview(file.name)
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, onClick: () -> Unit) {
    TextButton(onClick) {
        Icon(icon, null)
        Text("  $label")
    }
}
