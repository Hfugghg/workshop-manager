package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.THUMB_ROW
import app.workshopmanager.ui.components.thumbnailUrl
import app.workshopmanager.ui.components.formatBytes

/** What the menu of a subscription with nothing to download can do. */
internal data class RowMenu(
    val onCopyLink: () -> Unit,
    val onRepair: () -> Unit,
    val onDeleteLocal: () -> Unit,
    val onUnsubscribe: () -> Unit,
)

/** A fixed-height row: picture, title, type and size, state, and one button. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SubscriptionRow(
    subscription: Subscription,
    type: String,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    menu: RowMenu,
    modifier: Modifier = Modifier,
) {
    val item = subscription.item
    Row(
        modifier.fillMaxWidth().height(92.dp)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = Edge, end = ButtonEdge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetworkImage(thumbnailUrl(item.previewUrl, THUMB_ROW), Modifier.size(68.dp).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(type.ifEmpty { null }, formatBytes(item.fileSize).takeIf { item.available })
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                state(subscription),
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    !item.available || subscription.task?.status == DownloadStatus.Failed ->
                        MaterialTheme.colorScheme.error
                    subscription.outdated || subscription.active -> MaterialTheme.colorScheme.primary
                    subscription.downloaded -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.size(48.dp), Alignment.Center) {
            when {
                selecting -> Checkbox(selected, onCheckedChange = { onClick() })
                subscription.active -> IconButton(onPause) { Icon(Icons.Rounded.Pause, t("暂停")) }
                subscription.outdated && item.available ->
                    IconButton(onDownload) { Icon(Icons.Rounded.SystemUpdateAlt, t("更新")) }
                subscription.missing -> IconButton(onDownload) { Icon(Icons.Rounded.Download, t("下载")) }
                else -> MoreButton(subscription, menu)
            }
        }
    }
}

@Composable
private fun MoreButton(subscription: Subscription, menu: RowMenu) {
    var open by remember { mutableStateOf(false) }
    IconButton({ open = true }) { Icon(Icons.Rounded.MoreVert, t("更多")) }
    DropdownMenu(open, { open = false }) {
        @Composable
        fun entry(label: String, onClick: () -> Unit) {
            DropdownMenuItem(
                text = { Text(label) },
                onClick = {
                    open = false
                    onClick()
                },
            )
        }
        entry(t("复制链接"), menu.onCopyLink)
        if (subscription.repairable) entry(t("校验修复"), menu.onRepair)
        if (subscription.task != null) entry(t("删除本地文件"), menu.onDeleteLocal)
        entry(t("取消订阅"), menu.onUnsubscribe)
    }
}

private fun state(subscription: Subscription): String {
    if (!subscription.item.available) {
        return if (subscription.downloaded) t("已失效 · 本地有副本") else t("已失效")
    }
    val task = subscription.task
    return when (task?.status) {
        null, DownloadStatus.Cancelled -> t("未下载")
        DownloadStatus.Queued -> t("排队中")
        DownloadStatus.Running -> t("下载中 {0}%", (task.progress * 100).toInt())
        DownloadStatus.Paused -> t("已暂停")
        DownloadStatus.Failed -> t("下载失败")
        DownloadStatus.Done -> if (subscription.outdated) t("有更新") else t("✓ 已下载")
    }
}
