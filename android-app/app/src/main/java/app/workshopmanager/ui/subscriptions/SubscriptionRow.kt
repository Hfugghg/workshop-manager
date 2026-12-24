package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.formatBytes

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SubscriptionRow(
    subscription: Subscription,
    tags: String,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = subscription.item
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetworkImage(item.previewUrl, Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (tags.isNotEmpty()) {
                Text(
                    tags,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                status(subscription),
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    !item.available || subscription.task?.status == DownloadStatus.Failed ->
                        MaterialTheme.colorScheme.error
                    subscription.outdated -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selecting) {
            Checkbox(selected, onCheckedChange = { onClick() })
        } else if (subscription.outdated && item.available) {
            IconButton(onDownload) { Icon(Icons.Rounded.SystemUpdateAlt, "更新") }
        } else if (subscription.missing) {
            IconButton(onDownload) { Icon(Icons.Rounded.Download, "下载") }
        }
    }
}

private fun status(subscription: Subscription): String {
    val item = subscription.item
    val task = subscription.task
    if (!item.available) return "已失效：作者删除或隐藏了它" + if (subscription.downloaded) " · 本地有副本" else ""
    val state = when (task?.status) {
        null, DownloadStatus.Cancelled -> "未下载"
        DownloadStatus.Queued -> "排队中"
        DownloadStatus.Running -> "下载中 ${(task.progress * 100).toInt()}%"
        DownloadStatus.Paused -> "已暂停"
        DownloadStatus.Failed -> "下载失败"
        DownloadStatus.Done -> if (subscription.outdated) "有更新" else "已下载"
    }
    return "$state · ${formatBytes(item.fileSize)}"
}
