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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.nav.BarItem
import app.workshopmanager.ui.nav.CompactBar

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

    CompactBar(modifier) {
        BarItem(t("下载 {0}", downloadable), onDownload, enabled = downloadable > 0, showLabel = true) {
            Icon(Icons.Rounded.Download, null)
        }
        BarItem(t("暂停 {0}", active), onPause, enabled = active > 0, showLabel = true) {
            Icon(Icons.Rounded.Pause, null)
        }
        BarItem(t("取消订阅"), onUnsubscribe, enabled = selected.isNotEmpty(), showLabel = true) {
            Icon(Icons.Rounded.RemoveCircleOutline, null)
        }
        BarItem(t("更多"), { more = true }, showLabel = true) {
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
                    entry(t("校验修复 {0}", repairable), repairable > 0, onRepair)
                    entry(t("复制链接"), selected.isNotEmpty(), onCopyLinks)
                    entry(t("删除本地文件 {0}", local), local > 0, onDeleteLocal)
                    entry(t("反选"), true, onInvert)
                }
            }
        }
    }
}
