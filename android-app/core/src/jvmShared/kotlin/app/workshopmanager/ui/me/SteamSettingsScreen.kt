package app.workshopmanager.ui.me

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.TopBar

private class SteamPage(val icon: ImageVector, val title: String, val detail: String, val url: String)

private const val STORE = "https://store.steampowered.com"
private const val COMMUNITY = "https://steamcommunity.com"

private val sections = listOf(
    "账户" to listOf(
        SteamPage(Icons.Rounded.ManageAccounts, "账户明细", "邮箱、密码、手机号和钱包", "$STORE/account/"),
        SteamPage(Icons.Rounded.Tune, "商店偏好", "商店与社区的内容偏好", "$STORE/account/preferences/"),
        SteamPage(Icons.Rounded.Language, "语言", "Steam 显示和内容的语言", "$STORE/account/languagepreferences/"),
        SteamPage(Icons.Rounded.Notifications, "通知与邮件", "Steam 发送哪些提醒和邮件", "$STORE/account/notificationsettings"),
    ),
    "社区" to listOf(
        SteamPage(Icons.Rounded.Badge, "个人资料", "昵称、头像和简介", "$COMMUNITY/my/edit/info"),
        SteamPage(Icons.Rounded.VisibilityOff, "隐私设置", "资料、游戏详情和库存的可见范围", "$COMMUNITY/my/edit/settings"),
    ),
    "安全与家庭" to listOf(
        SteamPage(Icons.Rounded.Security, "Steam 令牌", "管理账户的两步验证", "$STORE/twofactor/manage"),
        SteamPage(Icons.Rounded.Devices, "已登录设备", "查看和移除授权过的设备", "$STORE/account/authorizeddevices"),
        SteamPage(Icons.Rounded.FamilyRestroom, "家庭管理", "Steam 家庭与成员", "$STORE/account/familymanagement"),
    ),
)

/** Shortcuts to the account's own settings on Steam's website. */
@Composable
fun SteamSettingsScreen(onBack: () -> Unit) {
    val browser = LocalUriHandler.current

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        TopBar(t("Steam 账号设置"), onBack)
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                t("在浏览器打开 Steam 网页修改，请在网页上登录同一账号。"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            sections.forEach { (title, pages) ->
                SectionTitle(t(title))
                SettingsGroup {
                    pages.forEach { page ->
                        LinkRow(page.icon, t(page.title), t(page.detail)) { browser.openUri(page.url) }
                    }
                }
            }
        }
    }
}
