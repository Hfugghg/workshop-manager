package app.workshopmanager.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.download.DownloadTask
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.bounceClick

/** Floating bar with the subscription toggle and the download button. */
@Composable
internal fun DetailActionBar(
    subscription: SubscriptionState,
    task: DownloadTask?,
    latest: Long,
    accent: Color,
    onSubscriptionClick: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier.navigationBarsPadding().padding(16.dp).fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        shadowElevation = 16.dp,
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubscribeButton(subscription, accent, onSubscriptionClick)
                Spacer(Modifier.width(8.dp))
                DownloadButton(task, latest, accent, Modifier.weight(1f), onDownload)
            }
            // "失败 · 重试" alone hides the cause until the user opens the download page.
            val failure = task?.takeIf { it.status == DownloadStatus.Failed }
                ?.error?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
            if (failure != null) {
                Text(
                    failure,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The button doubles as the progress bar while its item downloads. */
@Composable
private fun DownloadButton(task: DownloadTask?, latest: Long, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val outdated = task?.status == DownloadStatus.Done && latest > task.timeUpdated
    val running = task?.status == DownloadStatus.Running
    val progress by animateFloatAsState(if (task != null && running) task.progress else 1f, label = "progress")
    val (icon, label) = when {
        task != null && running -> Icons.Rounded.Close to t("下载中 {0}% · 点按取消", (task.progress * 100).toInt())
        task?.status == DownloadStatus.Queued -> Icons.Rounded.Close to t("排队中 · 点按取消")
        outdated -> Icons.Rounded.Refresh to t("有新版本 · 更新")
        task?.status == DownloadStatus.Done -> Icons.Rounded.Check to t("已下载 · 重新下载")
        task?.status == DownloadStatus.Failed -> Icons.Rounded.Refresh to t("失败 · 重试")
        task?.status == DownloadStatus.Paused -> Icons.Rounded.Download to t("已暂停 · 继续")
        else -> Icons.Rounded.Download to t("下载")
    }
    Box(
        modifier.height(56.dp).bounceClick(onClick = onClick).clip(CircleShape).background(accent.copy(alpha = 0.28f)),
        Alignment.Center,
    ) {
        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(progress).fillMaxHeight().background(accent))
        val content = if (running && progress < 0.5f) MaterialTheme.colorScheme.onSurface else Color(0xFF11101A)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = content)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, color = content)
        }
    }
}
