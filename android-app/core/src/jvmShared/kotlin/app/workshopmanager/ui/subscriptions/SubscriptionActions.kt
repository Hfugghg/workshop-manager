package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.workshopmanager.data.AppStore
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.ui.PlatformUi
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.workshop.WorkshopLinks

/** What can be done with subscriptions, shared by the phone and desktop pages. */
internal class SubscriptionActions(
    private val store: AppStore,
    private val platform: PlatformUi,
    private val appId: Int,
) {
    /** Those of [subscriptions] that a download would change. */
    fun downloadable(subscriptions: List<Subscription>) =
        subscriptions.filter { it.missing || (it.outdated && it.item.available) }

    fun enqueue(subscriptions: List<Subscription>) {
        subscriptions.forEach { store.downloads.enqueue(it.item, appId) }
        store.message("已加入队列：${subscriptions.size} 项")
    }

    fun pause(subscriptions: List<Subscription>) {
        // Waiting items first, so that stopping the running one does not start the next.
        subscriptions.filter { it.active }.sortedBy { it.task?.status == DownloadStatus.Running }
            .forEach { store.downloads.pause(it.item.id) }
    }

    fun copyLinks(subscriptions: List<Subscription>) {
        val links = subscriptions.joinToString("\n") { WorkshopLinks.url(it.item.id) }
        platform.copyText("工坊链接", links)
        store.message("已复制 ${subscriptions.size} 个链接")
    }

    fun unsubscribe(subscriptions: List<Subscription>, alsoDelete: Boolean) {
        store.subscriptions.unsubscribe(subscriptions.map { it.item }) { removed, failed ->
            if (alsoDelete) removed.forEach { store.downloads.delete(it.id) }
            store.message("已取消订阅 ${removed.size} 项" + if (failed > 0) "，$failed 项失败" else "")
        }
    }

    fun deleteLocal(subscriptions: List<Subscription>) = subscriptions.forEach { store.downloads.delete(it.item.id) }
}

/** Several items can easily be gigabytes, so says how much before starting. */
@Composable
internal fun BulkDownloadDialog(
    wanted: List<Subscription>,
    platform: PlatformUi,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val size = wanted.sumOf { it.item.fileSize }
    val free = remember { platform.freeSpace() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("下载 ${wanted.size} 项？") },
        text = {
            Text(
                "共 ${formatBytes(size)}，${platform.deviceName}剩余 ${formatBytes(free)}。" +
                    if (size > free) "空间不够放下全部内容。" else ""
            )
        },
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm()
            }) { Text("下载") }
        },
        dismissButton = { TextButton(onDismiss) { Text("返回") } },
    )
}

@Composable
internal fun UnsubscribeDialog(count: Int, onDismiss: () -> Unit, onConfirm: (alsoDelete: Boolean) -> Unit) {
    var alsoDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("取消订阅 $count 项？") },
        text = {
            Column {
                Text("会从你的 Steam 账号中移除订阅。")
                Row(
                    Modifier.fillMaxWidth().clickable { alsoDelete = !alsoDelete },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(alsoDelete, { alsoDelete = it })
                    Text("同时删除本地文件")
                }
            }
        },
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm(alsoDelete)
            }) { Text("取消订阅") }
        },
        dismissButton = { TextButton(onDismiss) { Text("返回") } },
    )
}

@Composable
internal fun DeleteLocalDialog(count: Int, deviceName: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("删除 $count 项本地文件？") },
        text = { Text("只删除${deviceName}上的文件，Steam 订阅不受影响。") },
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm()
            }) { Text("删除") }
        },
        dismissButton = { TextButton(onDismiss) { Text("返回") } },
    )
}
