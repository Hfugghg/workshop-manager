package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** Actions for the selected subscriptions, in the place of the tab bar. */
@Composable
internal fun SelectionBar(
    selected: List<Subscription>,
    onInvert: () -> Unit,
    onDownload: () -> Unit,
    onRepair: () -> Unit,
    onPause: () -> Unit,
    onCopyLinks: () -> Unit,
    onUnsubscribe: () -> Unit,
    onDeleteLocal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var more by remember { mutableStateOf(false) }
    val downloadable = selected.count { it.missing || (it.outdated && it.item.available) }
    val repairable = selected.count { it.repairable }
    val active = selected.count { it.active }
    val local = selected.count { it.task != null && !it.active }

    NavigationBar(modifier, containerColor = Color.Transparent) {
        NavigationBarItem(
            selected = false,
            enabled = downloadable > 0,
            onClick = onDownload,
            icon = { Icon(Icons.Rounded.Download, null) },
            label = { Text("下载 $downloadable") },
        )
        NavigationBarItem(
            selected = false,
            enabled = active > 0,
            onClick = onPause,
            icon = { Icon(Icons.Rounded.Pause, null) },
            label = { Text("暂停 $active") },
        )
        NavigationBarItem(
            selected = false,
            enabled = selected.isNotEmpty(),
            onClick = onUnsubscribe,
            icon = { Icon(Icons.Rounded.RemoveCircleOutline, null) },
            label = { Text("取消订阅") },
        )
        NavigationBarItem(
            selected = false,
            onClick = { more = true },
            icon = {
                Box {
                    Icon(Icons.Rounded.MoreHoriz, null)
                    DropdownMenu(more, { more = false }) {
                        @Composable
                        fun entry(label: String, enabled: Boolean, onClick: () -> Unit) {
                            DropdownMenuItem(
                                text = { Text(label) },
                                enabled = enabled,
                                onClick = {
                                    more = false
                                    onClick()
                                },
                            )
                        }
                        entry("校验修复 $repairable", repairable > 0, onRepair)
                        entry("复制链接", selected.isNotEmpty(), onCopyLinks)
                        entry("删除本地文件 $local", local > 0, onDeleteLocal)
                        entry("反选", true, onInvert)
                    }
                }
            },
            label = { Text("更多") },
        )
    }
}
