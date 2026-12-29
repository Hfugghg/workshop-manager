package app.workshopmanager.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t

/** Cell IDs whose server lists were checked to hold that region's servers. */
private val REGIONS = listOf(32, 6, 10, 2, 4, 5, 28, 25)

private fun presetName(cell: Int): String? = when (cell) {
    0 -> t("自动")
    32 -> t("东京")
    6 -> t("西雅图")
    10 -> t("洛杉矶")
    2 -> t("美国东部")
    4 -> t("伦敦")
    5 -> t("法兰克福")
    28 -> t("悉尼")
    25 -> t("圣保罗")
    else -> null
}

internal fun regionName(cell: Int): String = presetName(cell) ?: t("自定义（{0}）", cell)

/** Picks whose content servers files are downloaded from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadRegionSheet(
    current: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var custom by rememberSaveable {
        mutableStateOf(if (presetName(current) == null) current.toString() else "")
    }
    val pick = { cell: Int ->
        onPick(cell)
        onDismiss()
    }
    ModalBottomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(20.dp)) {
            Text(t("下载地区"), style = MaterialTheme.typography.headlineSmall)
            Text(
                t("自动时由 Steam 按网络位置分配。换地区不一定更快，跨境直连通常更慢；下次打开文件列表或开始下载时生效。"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            (listOf(0) + REGIONS).forEach { cell ->
                Row(
                    Modifier.fillMaxWidth().clickable { pick(cell) }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(regionName(cell), Modifier.weight(1f))
                    if (cell == current) Icon(Icons.Rounded.Check, t("已选择"))
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    custom,
                    { value -> custom = value.filter { it in '0'..'9' }.take(4) },
                    Modifier.weight(1f),
                    label = { Text(t("自定义 cell ID")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                TextButton(onClick = { pick(custom.toInt()) }, enabled = (custom.toIntOrNull() ?: 0) > 0) {
                    Text(t("使用"))
                }
            }
        }
    }
}
