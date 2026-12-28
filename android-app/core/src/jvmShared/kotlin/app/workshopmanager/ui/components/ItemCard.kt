package app.workshopmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.workshop.WorkshopItem

@Composable
fun ItemCard(
    item: WorkshopItem,
    downloaded: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspect: Float = 1f,
    subscribed: Boolean = false,
) {
    Box(
        modifier
            .fillMaxWidth()
            .sharedPreview("preview-${item.id}", 22.dp)
            .bounceClick(onLongClick, onClick = onClick)
            .clip(RoundedCornerShape(22.dp))
    ) {
        NetworkImage(thumbnailUrl(item.previewUrl, THUMB_CARD), Modifier.fillMaxWidth().aspectRatio(aspect))
        Box(
            Modifier.matchParentSize()
                .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f)))
        )
        if (subscribed) {
            Icon(
                Icons.Rounded.Bookmark,
                t("已订阅"),
                Modifier.align(Alignment.TopStart).padding(10.dp).size(22.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                tint = Color(0xFFFFC857),
            )
        }
        if (downloaded) {
            Icon(
                Icons.Rounded.CheckCircle,
                t("已下载"),
                Modifier.align(Alignment.TopEnd).padding(10.dp).size(22.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                tint = Color(0xFF52E0CF),
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardStat(Icons.Rounded.People, formatCount(item.subscriptions))
                if (item.score > 0f) {
                    Spacer(Modifier.width(10.dp))
                    CardStat(Icons.Rounded.Star, "%.1f".format(item.score * 5))
                }
            }
        }
    }
}

@Composable
private fun CardStat(icon: ImageVector, text: String) {
    val color = Color.White.copy(alpha = 0.75f)
    Icon(icon, null, Modifier.size(13.dp), tint = color)
    Spacer(Modifier.width(3.dp))
    Text(text, style = MaterialTheme.typography.labelSmall, color = color)
}
