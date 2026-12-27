package app.workshopmanager.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.THUMB_CARD
import app.workshopmanager.ui.components.thumbnailUrl
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.components.formatDate
import app.workshopmanager.ui.subscriptions.Subscription
import java.io.File

private val ButtonShape = RoundedCornerShape(10.dp)

@Composable
internal fun SubscriptionPanel(
    subscription: Subscription,
    directory: File?,
    onClose: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onOpen: () -> Unit,
    onBrowse: () -> Unit,
    onReveal: (File) -> Unit,
    onCopyLink: () -> Unit,
    onDeleteLocal: () -> Unit,
    onUnsubscribe: () -> Unit,
) {
    val item = subscription.item
    Column(
        Modifier.width(300.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val status = subscription.status()
            Text(status.first, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = status.second)
            IconButton(onClose) { Icon(Icons.Rounded.Close, "关闭") }
        }
        NetworkImage(
            thumbnailUrl(item.previewUrl, THUMB_CARD),
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
        )
        Text(item.title, style = MaterialTheme.typography.titleMedium)

        when {
            subscription.active -> Button(onPause, Modifier.fillMaxWidth(), shape = ButtonShape) { Text("暂停下载") }
            subscription.outdated && item.available ->
                Button(onDownload, Modifier.fillMaxWidth(), shape = ButtonShape) { Text("更新") }
            subscription.missing ->
                Button(onDownload, Modifier.fillMaxWidth(), shape = ButtonShape) { Text("下载") }
        }
        if (item.available) {
            OutlinedButton(onOpen, Modifier.fillMaxWidth(), shape = ButtonShape) { Text("查看详情") }
            OutlinedButton(onBrowse, Modifier.fillMaxWidth(), shape = ButtonShape) { Text("浏览文件") }
        }
        if (directory != null) {
            OutlinedButton({ onReveal(directory) }, Modifier.fillMaxWidth(), shape = ButtonShape) {
                Text("打开所在文件夹")
            }
        }

        Text(
            listOfNotNull(
                if (item.available) "大小 ${formatBytes(item.fileSize)}" else "作者删除或隐藏了它",
                item.timeSubscribed.takeIf { it > 0 }?.let { "订阅于 ${formatDate(it)}" },
                item.timeUpdated.takeIf { it > 0 }?.let { "更新于 ${formatDate(it)}" },
                item.score.takeIf { it > 0f }?.let { "评分 ${"%.1f".format(it * 5)}" },
            ).joinToString("\n"),
            Modifier.padding(vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        TextButton(onCopyLink) { Text("复制链接") }
        if (subscription.task != null && !subscription.active) {
            TextButton(onDeleteLocal) { Text("删除本地文件") }
        }
        TextButton(onUnsubscribe) { Text("取消订阅", color = MaterialTheme.colorScheme.error) }
    }
}
