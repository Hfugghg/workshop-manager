package app.workshopmanager.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.nav.LocalBarPadding

@Composable
fun MeScreen(
    store: AppStore,
    onSettings: () -> Unit,
    onSteamSettings: () -> Unit,
    onLogs: () -> Unit,
    onLogin: () -> Unit,
    onNotice: () -> Unit,
) {
    val session by store.session.state.collectAsStateWithLifecycle()
    val settings by store.settings.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = LocalBarPadding.current + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(t("我的"), style = MaterialTheme.typography.headlineLarge)
        ProfileCard(session, settings.dataSaver, onLogin = onLogin, onLogout = store.session::logout)
        SettingsGroup {
            LinkRow(Icons.Rounded.ManageAccounts, t("Steam 账号设置"), t("偏好、语言、通知、隐私和安全"), onSteamSettings)
        }
        SettingsGroup {
            LinkRow(Icons.Rounded.Settings, t("设置"), t("本应用的外观、下载、浏览和网络"), onSettings)
            LinkRow(Icons.Rounded.Terminal, t("运行日志"), t("连接与下载的诊断信息"), onLogs)
            LinkRow(Icons.Rounded.Gavel, t("使用须知与免责声明"), t("版权、账号与安全说明"), onNotice)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            t("非官方客户端，与 Valve 无关。仅可下载账号拥有的应用内容。"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
