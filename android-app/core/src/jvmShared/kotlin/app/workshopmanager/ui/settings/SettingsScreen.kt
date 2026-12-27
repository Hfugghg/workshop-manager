package app.workshopmanager.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.components.TopBar
import app.workshopmanager.ui.discover.tagGroups
import app.workshopmanager.ui.me.LinkRow
import app.workshopmanager.ui.me.SectionTitle
import app.workshopmanager.ui.me.SettingsGroup
import app.workshopmanager.ui.me.SliderRow
import app.workshopmanager.ui.me.SwitchRow

/** Preferences of this app only; nothing here changes the Steam account. */
@Composable
fun SettingsScreen(store: AppStore, onBack: () -> Unit) {
    val settings by store.settings.collectAsStateWithLifecycle()
    val platform = LocalPlatformUi.current
    val feed by store.discover.feed.collectAsStateWithLifecycle()
    val blocked = settings.blockedTags[settings.appId].orEmpty()
    var picking by rememberSaveable { mutableStateOf(false) }

    if (picking) {
        BlockedTagsSheet(
            tagGroups(feed.sections, (blocked + feed.commonTags).distinct()),
            blocked,
            onChange = { tags ->
                store.updateSettings { it.copy(blockedTags = it.blockedTags + (it.appId to tags)) }
            },
            onDismiss = { picking = false },
        )
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        TopBar("设置", onBack)
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "这里只影响本应用，不会修改你的 Steam 账号设置。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (platform.supportsDynamicColor) {
                SectionTitle("外观")
                SettingsGroup {
                    SwitchRow("跟随壁纸取色", "使用系统动态配色代替默认主题", settings.dynamicColor) { on ->
                        store.updateSettings { it.copy(dynamicColor = on) }
                    }
                }
            }
            val notifications = platform.openNotificationSettings
            SectionTitle("下载")
            SettingsGroup {
                SliderRow(
                    "下载线程数",
                    "同时向 Steam 内容服务器请求的分块数，也用于预览和边下边看",
                    1..32,
                    settings.downloadThreads,
                ) { n -> store.updateSettings { it.copy(downloadThreads = n) } }
                if (platform.hasMeteredNetworks) {
                    SwitchRow("仅 Wi-Fi 下载", "使用移动数据时下载任务暂停排队", settings.wifiOnly) { on ->
                        store.updateSettings { it.copy(wifiOnly = on) }
                    }
                }
                if (notifications != null) {
                    LinkRow(Icons.Rounded.Notifications, "下载通知", "在系统设置中管理进度和结果通知", notifications)
                }
            }
            SectionTitle("浏览")
            SettingsGroup {
                SwitchRow("隐藏成人内容", "在账号内容偏好之外，再过滤带性内容标记的物品", settings.hideMature) { on ->
                    store.updateSettings { it.copy(hideMature = on) }
                }
                if (settings.appId != 0) {
                    val detail = if (blocked.isEmpty()) "按 ${settings.appName} 的标签过滤" else "已屏蔽 ${blocked.size} 个"
                    LinkRow(Icons.Rounded.Block, "屏蔽标签", detail) { picking = true }
                }
            }
            SectionTitle("网络")
            SettingsGroup {
                SwitchRow("省流模式", "头像和头像框只显示静态图", settings.dataSaver) { on ->
                    store.updateSettings { it.copy(dataSaver = on) }
                }
                OutlinedTextField(
                    settings.proxy,
                    { value -> store.updateSettings { it.copy(proxy = value) } },
                    Modifier.fillMaxWidth().padding(14.dp),
                    label = { Text("HTTP 代理") },
                    placeholder = { Text("留空跟随系统，如 127.0.0.1:7890") },
                    supportingText = { Text("对 Steam 连接的修改在下次登录时生效") },
                    singleLine = true,
                )
            }
        }
    }
}
