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
                Text(if (request.previousWrong) "验证码不正确，请重新输入。\n${request.message}" else request.message)
                OutlinedTextField(code, { code = it }, singleLine = true, label = { Text("验证码") })
            }
        },
        confirmButton = { TextButton({ onAnswer(code) }, enabled = code.isNotBlank()) { Text("确定") } },
        dismissButton = { TextButton({ onAnswer(null) }) { Text("取消") } },
    )
}
