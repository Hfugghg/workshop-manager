package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Actions for the selected subscriptions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectionBar(
    selected: List<Subscription>,
    onSelectAll: () -> Unit,
    onInvert: () -> Unit,
    onClear: () -> Unit,
    onDownload: () -> Unit,
    onRepair: () -> Unit,
    onPause: () -> Unit,
    onCopyLinks: () -> Unit,
    onUnsubscribe: () -> Unit,
    onDeleteLocal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val downloadable = selected.count { it.missing || (it.outdated && it.item.available) }
    val repairable = selected.count { it.repairable }
    val active = selected.count { it.active }
    val local = selected.count { it.task != null && !it.active }
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClear) { Icon(Icons.Rounded.Close, "退出多选") }
                Text("已选 ${selected.size} 项", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton(onSelectAll) { Text("全选") }
                TextButton(onInvert) { Text("反选") }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onDownload, enabled = downloadable > 0) { Text("下载/更新 $downloadable") }
                TextButton(onRepair, enabled = repairable > 0) { Text("校验修复 $repairable") }
                TextButton(onPause, enabled = active > 0) { Text("暂停 $active") }
                TextButton(onCopyLinks, enabled = selected.isNotEmpty()) { Text("复制链接") }
                TextButton(onDeleteLocal, enabled = local > 0) { Text("删除本地 $local") }
                TextButton(onUnsubscribe, enabled = selected.isNotEmpty()) { Text("取消订阅") }
            }
        }
    }
}
