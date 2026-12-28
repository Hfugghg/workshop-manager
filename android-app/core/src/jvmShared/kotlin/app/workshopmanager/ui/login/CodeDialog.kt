package app.workshopmanager.ui.login

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.GuardAuthenticator

/** Steam Guard code prompt. */
@Composable
fun CodeDialog(request: GuardAuthenticator.CodeRequest, onAnswer: (String?) -> Unit) {
    var code by remember(request) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(request.title) },
        text = {
            Column {
                if (request.previousWrong) Text(t("验证码不正确，请重新输入。"))
                Text(request.message)
                OutlinedTextField(code, { code = it }, singleLine = true, label = { Text(t("验证码")) })
            }
        },
        confirmButton = { TextButton({ onAnswer(code) }, enabled = code.isNotBlank()) { Text(t("确定")) } },
        dismissButton = { TextButton({ onAnswer(null) }) { Text(t("取消")) } },
    )
}
