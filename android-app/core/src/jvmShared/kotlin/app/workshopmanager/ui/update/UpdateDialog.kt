package app.workshopmanager.ui.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.update.AppUpdate
import app.workshopmanager.update.UpdateDownloadState

/** Asks whether to download a newer release and shows its Markdown notes. */
@Composable
fun UpdateDialog(
    update: AppUpdate,
    currentVersion: String,
    download: UpdateDownloadState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetry: () -> Unit,
    onInstall: () -> Unit,
) {
    val state = download.takeIf { it.version == update.version } ?: UpdateDownloadState.Idle
    AlertDialog(
        // Tapping outside must not throw away a download in progress; the Cancel button does.
        onDismissRequest = { if (state !is UpdateDownloadState.Downloading) onDismiss() },
        icon = { Icon(Icons.Rounded.SystemUpdateAlt, null) },
        title = { Text(t("发现新版本 {0}", "v${update.version}")) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            ) {
                if (currentVersion.isNotBlank()) {
                    Text(
                        t("当前版本 {0}", currentVersion),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when (state) {
                    is UpdateDownloadState.Downloading -> {
                        Spacer(Modifier.height(12.dp))
                        val fraction = if (state.total > 0) {
                            (state.received.toFloat() / state.total).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        LinearProgressIndicator({ fraction }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        val detail = if (state.total > 0) {
                            t("{0}% · {1}", (fraction * 100).toInt(), "${formatBytes(state.bytesPerSecond)}/s")
                        } else {
                            formatBytes(state.received)
                        }
                        Text(
                            detail,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is UpdateDownloadState.Ready -> if (state.needsPermission) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            t("更新已下载，请允许本应用安装未知应用后返回，再点击安装。"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is UpdateDownloadState.Failed -> {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            t("下载失败：{0}", state.message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    UpdateDownloadState.Idle -> Unit
                }
                if (update.notes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Markdown(update.notes)
                }
            }
        },
        confirmButton = {
            when (state) {
                UpdateDownloadState.Idle -> TextButton(onClick = onDownload) { Text(t("前往下载")) }
                is UpdateDownloadState.Downloading -> Unit
                is UpdateDownloadState.Ready -> TextButton(onClick = onInstall) { Text(t("安装")) }
                is UpdateDownloadState.Failed -> TextButton(onClick = onRetry) { Text(t("重试")) }
            }
        },
        dismissButton = {
            if (state is UpdateDownloadState.Downloading) {
                TextButton(onClick = onCancelDownload) { Text(t("取消下载")) }
            } else {
                TextButton(onClick = onDismiss) { Text(t("暂不更新")) }
            }
        },
    )
}
