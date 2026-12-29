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
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import app.workshopmanager.data.ThemeMode
import app.workshopmanager.i18n.AppLanguage
import app.workshopmanager.i18n.t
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
    var languagePick by rememberSaveable { mutableStateOf(false) }
    var regionPick by rememberSaveable { mutableStateOf(false) }

    if (regionPick) {
        DownloadRegionSheet(
            settings.downloadCell,
            onPick = { cell -> store.updateSettings { it.copy(downloadCell = cell) } },
            onDismiss = { regionPick = false },
        )
    }

    if (languagePick) {
        LanguageSheet(
            settings.language,
            onPick = { tag -> store.updateSettings { it.copy(language = tag) } },
            onDismiss = { languagePick = false },
        )
    }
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
        TopBar(t("设置"), onBack)
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                t("这里只影响本应用，不会修改你的 Steam 账号设置。"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionTitle(t("语言"))
            SettingsGroup {
                val current = AppLanguage.of(settings.language)
                val detail = if (current == AppLanguage.SYSTEM) {
                    t("跟随系统（{0}）", AppLanguage.system().nativeName)
                } else {
                    current.nativeName
                }
                LinkRow(Icons.Rounded.Language, t("界面语言"), detail) { languagePick = true }
            }
            SectionTitle(t("外观"))
            SettingsGroup {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = settings.themeMode == mode,
                            onClick = { store.updateSettings { it.copy(themeMode = mode) } },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        ) {
                            Text(when (mode) {
                                ThemeMode.System -> t("跟随系统")
                                ThemeMode.Light -> t("浅色")
                                ThemeMode.Dark -> t("深色")
                            })
                        }
                    }
                }
                if (platform.supportsDynamicColor) {
                    SwitchRow(t("跟随壁纸取色"), t("使用系统动态配色代替默认主题"), settings.dynamicColor) { on ->
                        store.updateSettings { it.copy(dynamicColor = on) }
                    }
                }
            }
            val notifications = platform.openNotificationSettings
            SectionTitle(t("下载"))
            SettingsGroup {
                SliderRow(
                    t("下载线程数"),
                    t("同时向 Steam 内容服务器请求的分块数，也用于预览和边下边看"),
                    1..32,
                    settings.downloadThreads,
                ) { n -> store.updateSettings { it.copy(downloadThreads = n) } }
                LinkRow(Icons.Rounded.Public, t("下载地区"), regionName(settings.downloadCell)) { regionPick = true }
                if (platform.hasMeteredNetworks) {
                    SwitchRow(t("仅 Wi-Fi 下载"), t("使用移动数据时下载任务暂停排队"), settings.wifiOnly) { on ->
                        store.updateSettings { it.copy(wifiOnly = on) }
                    }
                }
                if (notifications != null) {
                    LinkRow(Icons.Rounded.Notifications, t("下载通知"), t("在系统设置中管理进度和结果通知"), notifications)
                }
            }
            SectionTitle(t("浏览"))
            SettingsGroup {
                SwitchRow(t("隐藏成人内容"), t("在账号内容偏好之外，再过滤带性内容标记的物品"), settings.hideMature) { on ->
                    store.updateSettings { it.copy(hideMature = on) }
                }
                if (settings.appId != 0) {
                    val detail = if (blocked.isEmpty()) {
                        t("按 {0} 的标签过滤", settings.appName)
                    } else {
                        t("已屏蔽 {0} 个", blocked.size)
                    }
                    LinkRow(Icons.Rounded.Block, t("屏蔽标签"), detail) { picking = true }
                }
            }
            SectionTitle(t("网络"))
            SettingsGroup {
                SwitchRow(t("省流模式"), t("头像和头像框只显示静态图"), settings.dataSaver) { on ->
                    store.updateSettings { it.copy(dataSaver = on) }
                }
                OutlinedTextField(
                    settings.proxy,
                    { value -> store.updateSettings { it.copy(proxy = value) } },
                    Modifier.fillMaxWidth().padding(14.dp),
                    label = { Text(t("HTTP 代理")) },
                    placeholder = { Text(t("留空跟随系统，如 127.0.0.1:7890")) },
                    supportingText = { Text(t("对 Steam 连接的修改在下次登录时生效")) },
                    singleLine = true,
                )
            }
            SectionTitle(t("软件更新"))
            SettingsGroup {
                SwitchRow(
                    t("自动检查更新"),
                    t("后台检查 GitHub 上的新版本，发现时提示"),
                    settings.autoUpdateCheck,
                ) { on -> store.updateSettings { it.copy(autoUpdateCheck = on) } }
            }
        }
    }
}
