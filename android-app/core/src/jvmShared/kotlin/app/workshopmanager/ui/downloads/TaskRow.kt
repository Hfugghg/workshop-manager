package app.workshopmanager.ui.downloads

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.download.DownloadTask
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.THUMB_ROW
import app.workshopmanager.ui.components.thumbnailUrl
import app.workshopmanager.ui.components.bounceClick
import app.workshopmanager.ui.components.formatBytes

@Composable
internal fun TaskRow(
    task: DownloadTask,
    hasUpdate: Boolean,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    onPause: () -> Unit,
    onRetry: () -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
    onBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var showFileActions by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(task.progress, label = "task")
    val active = task.active
    val paused = task.status == DownloadStatus.Paused
    val downloaded = task.status == DownloadStatus.Done

    Row(
        modifier.fillMaxWidth().bounceClick(onClick = onOpen).clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetworkImage(
            thumbnailUrl(task.previewUrl, THUMB_ROW),
            Modifier.size(if (downloaded) 52.dp else 64.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(task.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                statusLine(task, hasUpdate),
                style = MaterialTheme.typography.bodySmall,
                color = if (task.status == DownloadStatus.Failed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (task.status == DownloadStatus.Running || paused) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
            }
        }
        if (downloaded) {
            if (hasUpdate) {
                OutlinedButton(onUpdate) { Text(t("更新"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            Box {
                IconButton({ showFileActions = true }) { Icon(Icons.Rounded.MoreVert, t("更多")) }
                DropdownMenu(showFileActions, { showFileActions = false }) {
                    DropdownMenuItem(
                        text = { Text(t("浏览文件")) },
                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                        onClick = {
                            showFileActions = false
                            onBrowse()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(t("删除")) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                        onClick = {
                            showFileActions = false
                            confirmDelete = true
                        },
                    )
                }
            }
        } else if (active) {
            IconButton(onPause) { Icon(Icons.Rounded.Pause, t("暂停")) }
            IconButton(onCancel) { Icon(Icons.Rounded.Close, t("取消")) }
        } else {
            if (paused) {
                IconButton(onRetry) { Icon(Icons.Rounded.PlayArrow, t("继续")) }
            } else {
                IconButton(onRetry) { Icon(Icons.Rounded.Refresh, t("重试")) }
            }
            IconButton({ confirmDelete = true }) { Icon(Icons.Rounded.Delete, t("删除")) }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(t("删除下载内容？")) },
            text = { Text(t("“{0}”的本地文件会被删除，Steam 订阅不受影响。", task.title)) },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    onDelete()
                }) { Text(t("删除")) }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(t("取消")) } },
        )
    }
}

private fun statusLine(task: DownloadTask, hasUpdate: Boolean): String = when (task.status) {
    DownloadStatus.Queued -> t("排队中 · {0}", formatBytes(task.size))
    DownloadStatus.Running -> if (task.verifying) {
        t("校验中 · {0}", formatBytes(task.size))
    } else {
        "${(task.progress * 100).toInt()}% · ${formatBytes(task.bytes)} · ${formatBytes(task.bytesPerSecond)}/s"
    }
    DownloadStatus.Paused -> t("已暂停 · {0}%", (task.progress * 100).toInt())
    DownloadStatus.Done -> if (hasUpdate) {
        t("{0} · 有新版本", formatBytes(task.size))
    } else {
        formatBytes(task.size)
    }
    DownloadStatus.Failed -> task.error?.takeIf { it.isNotBlank() }?.let { t("失败：{0}", it) } ?: t("下载失败")
    DownloadStatus.Cancelled -> t("已取消")
}
