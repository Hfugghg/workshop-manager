package app.workshopmanager.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.content.ContentFile
import app.workshopmanager.content.ContentSource
import app.workshopmanager.content.contentErrorMessage
import app.workshopmanager.content.FileKind
import app.workshopmanager.content.LocalSource
import app.workshopmanager.content.listChildren
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.BackHandler
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.components.TopBar
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.preview.PreviewScreen
import app.workshopmanager.workshop.WorkshopItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The files of one item, folder by folder. */
@Composable
fun BrowseScreen(store: AppStore, item: WorkshopItem, onBack: () -> Unit) {
    val platform = LocalPlatformUi.current
    val scope = rememberCoroutineScope()
    val session by store.session.state.collectAsStateWithLifecycle()
    var source by remember { mutableStateOf<ContentSource?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var dir by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<ContentFile?>(null) }
    var saving by remember { mutableStateOf<String?>(null) }
    val local = store.content.hasLocalCopy(item.id)

    LaunchedEffect(item.id, session.online, attempt) {
        if (source != null || (!local && !session.online)) return@LaunchedEffect
        error = null
        try {
            source = store.content.open(item.id, item.timeUpdated)
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            store.session.log.add("${t("读取文件列表失败")} (${e.javaClass.simpleName})")
            error = e.contentErrorMessage()
        }
    }

    fun saveAll(from: ContentSource) {
        if (saving != null || !platform.canSaveToDownloads) return
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    from.files.forEachIndexed { index, file ->
                        ensureActive()
                        saving = t("正在保存 {0}/{1}", index + 1, from.files.size)
                        platform.saveToDownloads(from.fetch(file), item.title, file.path)
                    }
                }
                store.message(t("已保存到 下载/WorkshopManager"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                store.message(e.contentErrorMessage(t("保存失败")))
            } finally {
                saving = null
            }
        }
    }

    val current = source
    val shown = preview
    if (current != null && shown != null) {
        BackHandler { preview = null }
        PreviewScreen(store, item, current, shown) { preview = null }
        return
    }
    BackHandler(dir.isNotEmpty()) { dir = dir.substringBeforeLast('/', "") }

    Column(Modifier.fillMaxSize()) {
        TopBar(if (dir.isEmpty()) item.title else dir, {
            if (dir.isEmpty()) onBack() else dir = dir.substringBeforeLast('/', "")
        })
        when {
            current != null -> FileList(current, dir, saving, { dir = it }, { preview = it }, { saveAll(current) }) {
                val appId = item.appId.takeIf { it > 0 } ?: store.settings.value.appId
                val added = store.downloads.enqueue(item, appId)
                store.message(if (added) t("已加入下载队列") else t("已在下载队列中"))
            }
            error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(Icons.Rounded.CloudOff, t("读取文件列表失败"), detail = error.orEmpty())
                    TextButton({ attempt++ }) { Text(t("重试")) }
                }
            }
            !local && !session.online ->
                EmptyState(Icons.Rounded.CloudOff, t("未连接到 Steam"), detail = t("连接后才能浏览还没下载的物品"))
            else -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        }
    }
}

@Composable
private fun FileList(
    source: ContentSource,
    dir: String,
    saving: String?,
    onFolder: (String) -> Unit,
    onFile: (ContentFile) -> Unit,
    onSaveAll: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    val (folders, files) = remember(source, dir) { listChildren(source.files, dir) }

    LazyColumn(
        Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                val totalSize = formatBytes(source.files.sumOf { it.size })
                Text(
                    if (source.local) {
                        t("{0} 个文件 · {1} · 本地", source.files.size, totalSize)
                    } else {
                        t("{0} 个文件 · {1} · 云端，点按即可预览", source.files.size, totalSize)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!source.local) {
                    Button(onDownloadAll, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Icon(Icons.Rounded.Download, null)
                        Text("  " + t("下载整个物品"))
                    }
                } else if ((source as? LocalSource)?.public == true) {
                    Text(
                        t("已在{0}的 下载/WorkshopManager 里", LocalPlatformUi.current.deviceName),
                        Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (LocalPlatformUi.current.canSaveToDownloads) {
                    Button(onSaveAll, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = saving == null) {
                        Icon(Icons.Rounded.SaveAlt, null)
                        Text("  " + (saving ?: t("全部保存到下载目录")))
                    }
                }
            }
        }
        items(folders, key = { "d:${it.path}" }) { folder ->
            FolderRow(folder.name, t("{0} 个文件 · {1}", folder.fileCount, formatBytes(folder.size)), { onFolder(folder.path) })
        }
        items(files, key = { "f:${it.path}" }) { file ->
            val kind = FileKind.of(file.name)
            FileRow(
                kind,
                file.name,
                t("{0} · {1}", t(kind.label), formatBytes(file.size)),
                onDevice = source.cached(file),
                onClick = { onFile(file) },
            )
        }
        if (folders.isEmpty() && files.isEmpty()) {
            item { EmptyState(Icons.Rounded.FolderOff, t("没有文件"), detail = t("这个物品里什么都没有")) }
        }
    }
}
