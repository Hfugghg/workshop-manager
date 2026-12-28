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
import app.workshopmanager.i18n.t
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
        // A task that is already waiting or running is skipped; saying "added N" for it was a lie.
        val added = subscriptions.count { store.downloads.enqueue(it.item, appId) }
        val skipped = subscriptions.size - added
        store.message(
            if (skipped == 0) {
                t("已加入队列：{0} 项", added)
            } else {
                t("已加入 {0} 项，{1} 项已在队列", added, skipped)
            },
        )
    }

    fun pause(subscriptions: List<Subscription>) {
        // Waiting items first, so that stopping the running one does not start the next.
        subscriptions.filter { it.active }.sortedBy { it.task?.status == DownloadStatus.Running }
            .forEach { store.downloads.pause(it.item.id) }
    }

    fun copyLinks(subscriptions: List<Subscription>) {
        val links = subscriptions.joinToString("\n") { WorkshopLinks.url(it.item.id) }
        platform.copyText(t("工坊链接"), links)
        store.message(t("已复制 {0} 个链接", subscriptions.size))
    }

    fun unsubscribe(subscriptions: List<Subscription>, alsoDelete: Boolean) {
        store.subscriptions.unsubscribe(subscriptions.map { it.item }) { removed, failed ->
            if (alsoDelete) removed.forEach { store.downloads.delete(it.id) }
            store.message(
                if (failed > 0) {
                    t("已取消订阅 {0} 项，{1} 项失败", removed.size, failed)
                } else {
                    t("已取消订阅 {0} 项", removed.size)
                },
            )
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
        title = { Text(t("下载 {0} 项？", wanted.size)) },
        text = {
            Text(
                when {
                    free == null -> t("共 {0}，{1}剩余空间未知。", formatBytes(size), platform.deviceName)
                    size > free -> t(
                        "共 {0}，{1}剩余 {2}。空间不够放下全部内容。",
                        formatBytes(size), platform.deviceName, formatBytes(free),
                    )
                    else -> t("共 {0}，{1}剩余 {2}。", formatBytes(size), platform.deviceName, formatBytes(free))
                },
            )
        },
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm()
            }) { Text(t("下载")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(t("返回")) } },
    )
}

@Composable
internal fun UnsubscribeDialog(count: Int, onDismiss: () -> Unit, onConfirm: (alsoDelete: Boolean) -> Unit) {
    var alsoDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("取消订阅 {0} 项？", count)) },
        text = {
            Column {
                Text(t("会从你的 Steam 账号中移除订阅。"))
                Row(
                    Modifier.fillMaxWidth().clickable { alsoDelete = !alsoDelete },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(alsoDelete, { alsoDelete = it })
                    Text(t("同时删除本地文件"))
                }
            }
        },
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm(alsoDelete)
            }) { Text(t("取消订阅")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(t("返回")) } },
    )
}

@Composable
internal fun DeleteLocalDialog(count: Int, deviceName: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("删除 {0} 项本地文件？", count)) },
        text = { Text(t("只删除{0}上的文件，Steam 订阅不受影响。", deviceName)) },
        confirmButton = {
            TextButton({
                onDismiss()
                onConfirm()
            }) { Text(t("删除")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(t("返回")) } },
    )
}
