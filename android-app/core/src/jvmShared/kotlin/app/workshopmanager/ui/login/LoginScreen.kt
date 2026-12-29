package app.workshopmanager.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.messageText
import app.workshopmanager.ui.LocalPlatformUi

@Composable
fun LoginScreen(store: AppStore, onClose: () -> Unit, addingAccount: Boolean = false) {
    val session by store.session.state.collectAsStateWithLifecycle()
    val settings by store.settings.collectAsStateWithLifecycle()
    var started by rememberSaveable { mutableStateOf(false) }
    val showAttempt = !addingAccount || started
    LaunchedEffect(showAttempt, session.online) { if (showAttempt && session.online) onClose() }

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .background(Brush.verticalGradient(0f to Color(0x667C5CFF), 0.55f to Color.Transparent))
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().navigationBarsPadding().imePadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            Column(Modifier.widthIn(max = 420.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Workshop\nManager", Modifier.fillMaxWidth(), style = MaterialTheme.typography.displaySmall)
                Text(
                    t("在{0}上浏览、订阅和下载 Steam 创意工坊", LocalPlatformUi.current.deviceName),
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(28.dp))
                if (showAttempt && session.active) {
                    val url = session.qrUrl
                    if (url != null) QrCard(url) else CircularProgressIndicator(Modifier.padding(32.dp).size(48.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(session.messageText, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(store.session::cancelLogin) { Text(t("取消")) }
                } else {
                    if (showAttempt && session.messageText.isNotEmpty()) {
                        Text(session.messageText, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CredentialForm(
                            onQr = {
                                started = true
                                store.changeSteamSession { store.session.loginWithQr(settings.proxy) }
                            },
                            onPassword = { user, password ->
                                started = true
                                store.changeSteamSession {
                                    store.session.loginWithCredentials(settings.proxy, user, password)
                                }
                            },
                        )
                        OutlinedTextField(
                            settings.proxy,
                            { value -> store.updateSettings { it.copy(proxy = value) } },
                            Modifier.fillMaxWidth(),
                            label = { Text(t("HTTP 代理（可选）")) },
                            singleLine = true,
                        )
                    }
                }
            }
        }
        IconButton(onClose, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)) {
            Icon(Icons.Rounded.Close, t("关闭"))
        }
    }
}
