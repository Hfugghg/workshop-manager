package app.workshopmanager.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.nav.LocalBarPadding
import app.workshopmanager.update.UpdateChecker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeScreen(
    store: AppStore,
    onSettings: () -> Unit,
    onSteamSettings: () -> Unit,
    onLogs: () -> Unit,
    onLogin: () -> Unit,
    onNotice: () -> Unit,
    onAddAccount: () -> Unit,
    wideDesktop: Boolean = false,
) {
    val session by store.session.state.collectAsStateWithLifecycle()
    val settings by store.settings.collectAsStateWithLifecycle()
    val accounts by store.session.accounts.collectAsStateWithLifecycle()
    var showAccounts by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSwitch by rememberSaveable { mutableStateOf<String?>(null) }
    val browser = LocalUriHandler.current
    val projectUrl = "https://github.com/${UpdateChecker.REPOSITORY}"
    val openLinkError = t("无法打开")

    @Composable
    fun Account() {
        ProfileCard(session, settings.dataSaver, onManageAccounts = { showAccounts = true })
        SettingsGroup {
            LinkRow(Icons.Rounded.ManageAccounts, t("Steam 账号设置"), t("偏好、语言、通知、隐私和安全"), onSteamSettings)
        }
    }

    @Composable
    fun AppLinks() {
        SettingsGroup {
            LinkRow(Icons.Rounded.Settings, t("设置"), t("本应用的外观、下载、浏览和网络"), onSettings)
            LinkRow(Icons.Rounded.Terminal, t("运行日志"), t("连接与下载的诊断信息"), onLogs)
            LinkRow(Icons.Rounded.Gavel, t("使用须知与免责声明"), t("版权、账号与安全说明"), onNotice)
        }
        SettingsGroup {
            LinkRow(Icons.Rounded.Gavel, t("开源许可：MIT"), "© 2026 Hfugghg") {
                runCatching { browser.openUri("$projectUrl/blob/main/LICENSE") }
                    .onFailure { store.message(openLinkError) }
            }
            LinkRow(Icons.Rounded.Language, t("GitHub 项目"), UpdateChecker.REPOSITORY) {
                runCatching { browser.openUri(projectUrl) }
                    .onFailure { store.message(openLinkError) }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            t("非官方客户端，与 Valve 无关。仅可下载账号拥有的应用内容。"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val spacing = Arrangement.spacedBy(14.dp)
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = LocalBarPadding.current + 24.dp),
        verticalArrangement = spacing,
    ) {
        Text(t("我的"), style = MaterialTheme.typography.headlineLarge)
        if (wideDesktop) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = spacing) { Account() }
                Column(Modifier.weight(1f), verticalArrangement = spacing) { AppLinks() }
            }
        } else {
            Account()
            AppLinks()
        }
    }
    if (showAccounts) {
        ModalBottomSheet(onDismissRequest = { showAccounts = false }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(t("Steam 账号管理"), style = MaterialTheme.typography.headlineSmall)
                SettingsGroup {
                    accounts.forEach { account ->
                        val current = account == session.account && session.active
                        ListItem(
                            supportingContent = if (current) {
                                { Text(t("当前账号")) }
                            } else null,
                            trailingContent = {
                                Row {
                                    if (!current) {
                                        TextButton(onClick = {
                                            if (store.session.state.value.active && store.downloads.tasks.value.any { it.active }) {
                                                pendingSwitch = account
                                            } else {
                                                showAccounts = false
                                                store.changeSteamSession { store.session.switchAccount(settings.proxy, account) }
                                            }
                                        }) { Text(t("切换")) }
                                    }
                                    IconButton(onClick = { removing = account }) {
                                        Icon(Icons.Rounded.Delete, t("移除"))
                                    }
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        ) { Text(account) }
                    }
                    val firstLogin = accounts.isEmpty() && !session.active
                    val accountAction = when {
                        firstLogin && session.replaced -> t("重新连接")
                        firstLogin -> t("登录")
                        else -> t("添加 Steam 账号")
                    }
                    LinkRow(Icons.Rounded.ManageAccounts, accountAction) {
                        showAccounts = false
                        if (firstLogin) onLogin() else onAddAccount()
                    }
                }
                if (session.active && !session.online) {
                    TextButton(onClick = { store.session.cancelLogin() }) { Text(t("取消")) }
                }
            }
        }
    }
    pendingSwitch?.let { account ->
        AlertDialog(
            onDismissRequest = { pendingSwitch = null },
            title = { Text(t("还有未完成的下载")) },
            text = { Text(t("切换账号会暂停正在下载和排队的任务，已下载的内容会保留。")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingSwitch = null
                    showAccounts = false
                    store.changeSteamSession { store.session.switchAccount(settings.proxy, account) }
                }) { Text(t("切换")) }
            },
            dismissButton = { TextButton(onClick = { pendingSwitch = null }) { Text(t("取消")) } },
        )
    }
    removing?.let { account ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(t("移除 Steam 账号？")) },
            text = { Text(account) },
            confirmButton = {
                TextButton(onClick = {
                    if (session.active && session.account == account) {
                        store.changeSteamSession { store.session.removeAccount(account) }
                    } else {
                        store.session.removeAccount(account)
                    }
                    removing = null
                }) { Text(t("移除")) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(t("取消")) } },
        )
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(start = 8.dp, top = 6.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
internal fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
    ) { content() }
}
