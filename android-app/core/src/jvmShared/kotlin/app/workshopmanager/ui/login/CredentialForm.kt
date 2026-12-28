package app.workshopmanager.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun CredentialForm(onQr: () -> Unit, onPassword: (user: String, password: String) -> Unit) {
    var user by rememberSaveable { mutableStateOf("") }
    // Deliberately not saveable: the password must only ever live in memory.
    val password = remember { TextFieldState() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onQr, Modifier.fillMaxWidth().height(56.dp)) { Text(t("用 Steam App 扫码登录")) }
        OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth(), label = { Text(t("账号名")) }, singleLine = true)
        OutlinedSecureTextField(
            password,
            Modifier.fillMaxWidth(),
            label = { Text(t("密码（不保存）")) },
            textObfuscationMode = TextObfuscationMode.Hidden,
        )
        FilledTonalButton(
            {
                onPassword(user, password.text.toString())
                password.edit { replace(0, length, "") }
            },
            Modifier.fillMaxWidth().height(52.dp),
            enabled = user.isNotBlank() && password.text.isNotEmpty(),
        ) { Text(t("账号密码登录")) }
    }
}
