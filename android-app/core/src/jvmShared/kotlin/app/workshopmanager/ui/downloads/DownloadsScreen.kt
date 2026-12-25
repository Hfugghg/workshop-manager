package app.workshopmanager.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.data.AppStore
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.nav.LocalBarPadding
import app.workshopmanager.workshop.WorkshopItem
import kotlinx.coroutines.launch

/** Running first, then the queue in the order it will be worked through. */
private val QUEUE_ORDER = listOf(
    DownloadStatus.Running, DownloadStatus.Queued, DownloadStatus.Paused,
    DownloadStatus.Failed, DownloadStatus.Cancelled,
)

/** The queue and the local library. */
@Composable
fun DownloadsScreen(store: AppStore, onOpen: (WorkshopItem) -> Unit, onBrowse: (WorkshopItem) -> Unit) {
    val tasks by store.downloads.tasks.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var updates by remember { mutableStateOf(emptyMap<Long, WorkshopItem>()) }
    var checking by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val queue = tasks.filter { it.status != DownloadStatus.Done }.sortedBy { QUEUE_ORDER.indexOf(it.status) }
    val library = tasks.filter { it.status == DownloadStatus.Done }.reversed()

    fun checkUpdates() {
        if (checking) return
        checking = true
        scope.launch {
            val result = runCatching {
                library.map { it.itemId }.chunked(50).flatMap { store.api.details(it) }
            }
            result.onSuccess { fresh ->
                updates = fresh.filter { item ->
                    library.any { it.itemId == item.id && item.timeUpdated > it.timeUpdated }
                }.associateBy { it.id }
                store.message(if (updates.isEmpty()) "全部都是最新的" else "${updates.size} 个物品有更新")
            }.onFailure { store.message(it.message ?: "检查更新失败") }
            checking = false
        }
    }

    if (clearing) {
        AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text("清空下载队列？") },
            text = { Text("队列中的任务会被取消，已经下载到${LocalPlatformUi.current.deviceName}上的文件不会删除。") },
            confirmButton = {
                TextButton({
                    clearing = false
                    store.downloads.clearQueue()
                }) { Text("清空") }
            },
            dismissButton = { TextButton({ clearing = false }) { Text("返回") } },
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = LocalBarPadding.current + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("下载", Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge)
                    if (tab == 1 && library.isNotEmpty()) {
                        IconButton(::checkUpdates, enabled = !checking) { Icon(Icons.Rounded.Refresh, "检查更新") }
                    }
                }
                Text(
                    "本地 ${library.size} 项 · ${formatBytes(library.sumOf { it.size })}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {                    listOf("队列 ${queue.size}", "本地库 ${library.size}").forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = tab == index,
                            onClick = { tab = index },
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                        ) { Text(label) }
                    }
                }
            }
        }
        val shown = if (tab == 0) queue else library
        if (tab == 0 && queue.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (queue.any { it.active }) TextButton(store.downloads::pauseAll) { Text("全部暂停") }
                    if (queue.any { it.status == DownloadStatus.Paused }) {
                        TextButton(store.downloads::resumeAll) { Text("全部继续") }
                    }
                    TextButton({ clearing = true }) { Text("清空队列") }
                }
            }
        }
        items(shown, key = { it.itemId }) { task ->
            val update = updates[task.itemId]
            TaskRow(
                task,
                hasUpdate = update != null && update.timeUpdated > task.timeUpdated,
                onOpen = { onOpen(WorkshopItem(task.itemId, task.appId, task.title, task.previewUrl)) },
                onCancel = { store.downloads.cancel(task.itemId) },
                onPause = { store.downloads.pause(task.itemId) },
                onRetry = { store.downloads.retry(task.itemId) },
                onUpdate = { update?.let { store.downloads.enqueue(it, task.appId) } },
                onDelete = { store.downloads.delete(task.itemId) },
                onBrowse = { onBrowse(WorkshopItem(task.itemId, task.appId, task.title, task.previewUrl)) },
                modifier = Modifier.animateItem(),
            )
        }
        if (shown.isEmpty()) {
            item {
                if (tab == 0) {
                    EmptyState(Icons.Rounded.CloudDownload, "队列是空的", detail = "在发现页长按卡片即可快速下载")
                } else {
                    EmptyState(Icons.Rounded.Inventory2, "还没有下载内容", detail = "下载完成的物品会出现在这里")
                }
            }
        }
    }
}
