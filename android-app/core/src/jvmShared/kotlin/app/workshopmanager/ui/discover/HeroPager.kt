package app.workshopmanager.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.THUMB_BANNER
import app.workshopmanager.ui.components.thumbnailUrl
import app.workshopmanager.ui.components.bounceClick
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.components.formatCount
import app.workshopmanager.ui.components.sharedPreview
import app.workshopmanager.ui.theme.AccentBrush
import app.workshopmanager.workshop.WorkshopItem
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue

private const val LOOPS = 1000

/** Auto-advancing, endlessly looping carousel of the top results. */
@Composable
internal fun HeroPager(label: String, items: List<WorkshopItem>, onOpen: (WorkshopItem) -> Unit) {
    // Pages repeat the items; starting in the middle leaves room to swipe either way.
    val pager = rememberPagerState(initialPage = items.size * (LOOPS / 2)) { items.size * LOOPS }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pager.settledPage, dragged, items.size) {
        if (dragged) return@LaunchedEffect
        delay(5000)
        pager.animateScrollToPage(pager.currentPage + 1)
    }
    BoxWithConstraints {
        // A wide window shows several pages side by side rather than one enormous picture.
        val pageSize = if (maxWidth > 700.dp) PageSize.Fixed(440.dp) else PageSize.Fill
        HorizontalPager(
            pager, pageSize = pageSize, contentPadding = PaddingValues(end = 36.dp), pageSpacing = 10.dp,
        ) { page ->
            val index = page % items.size
            val item = items[index]
            HeroPage(
                label, index, item,
                Modifier
                    .graphicsLayer {
                        val distance = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue
                        val scale = 1f - 0.07f * distance.coerceAtMost(1f)
                        scaleX = scale
                        scaleY = scale
                    }
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .sharedPreview("preview-${item.id}", 30.dp)
                    .bounceClick { onOpen(item) }
                    .clip(RoundedCornerShape(30.dp)),
            )
        }
    }
}

@Composable
private fun HeroPage(label: String, index: Int, item: WorkshopItem, modifier: Modifier) {
    Box(modifier) {
        NetworkImage(thumbnailUrl(item.previewUrl, THUMB_BANNER), Modifier.fillMaxSize())
        Box(
            Modifier.matchParentSize()
                .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f)))
        )
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text(
                t("{0} · {1}", label, index + 1),
                Modifier.clip(CircleShape).background(AccentBrush).padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                item.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                t("{0} 订阅 · {1}", formatCount(item.subscriptions), formatBytes(item.fileSize)),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.75f),
            )
        }
    }
}
