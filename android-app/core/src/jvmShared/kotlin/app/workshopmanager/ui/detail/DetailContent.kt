package app.workshopmanager.ui.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import app.workshopmanager.ui.components.sideScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.THUMB_CARD
import app.workshopmanager.ui.components.thumbnailUrl
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.components.formatCount
import app.workshopmanager.ui.components.formatDate
import app.workshopmanager.workshop.WorkshopItem

/** Everything below the hero image: stats, tags, screenshots, description and voting. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailContent(
    item: WorkshopItem,
    accent: Color,
    onBrowse: () -> Unit,
    onVote: (up: Boolean) -> Unit,
    onScreenshot: (index: Int) -> Unit,
    author: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent, 0.02f to accent.copy(alpha = 0.16f), 0.5f to Color.Transparent,
                )
            )
            .padding(horizontal = 20.dp)
    ) {
        Text(item.title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        author()
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(t("订阅"), formatCount(item.subscriptions), accent, Modifier.weight(1f))
            Stat(t("收藏"), formatCount(item.favorited), accent, Modifier.weight(1f))
            Stat(t("评分"), if (item.score > 0f) "%.1f".format(item.score * 5) else "-", accent, Modifier.weight(1f))
            Stat(t("大小"), formatBytes(item.fileSize), accent, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            t(
                "更新于 {0} · {1} 次浏览 · ID {2}",
                formatDate(item.timeUpdated), formatCount(item.views), item.id,
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item.tags.forEach { tag ->
                Text(
                    tag,
                    Modifier.clip(CircleShape).background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onBrowse, Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp), tint = accent)
            Spacer(Modifier.width(8.dp))
            Text(t("浏览文件"))
        }
        if (item.screenshots.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Row(Modifier.sideScroll(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item.screenshots.forEachIndexed { index, url ->
                    NetworkImage(
                        thumbnailUrl(url, THUMB_CARD),
                        Modifier.width(240.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp))
                            .clickable { onScreenshot(index) },
                    )
                }
            }
        }
        if (item.description.isNotBlank()) Description(item.description.trim(), accent)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VoteButton(Icons.Rounded.ThumbUp, t("赞")) { onVote(true) }
            VoteButton(Icons.Rounded.ThumbDown, t("踩")) { onVote(false) }
        }
        // Room for the floating action bar.
        Spacer(Modifier.height(130.dp))
    }
}

@Composable
private fun Description(text: String, accent: Color) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Spacer(Modifier.height(20.dp))
    Text(t("简介"), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(6.dp))
    Column(Modifier.fillMaxWidth().animateContentSize().clickable { expanded = !expanded }) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 6,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (expanded) t("收起") else t("展开全部"),
            Modifier.padding(vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = accent,
        )
    }
}

@Composable
private fun Stat(label: String, value: String, accent: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = accent, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VoteButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
