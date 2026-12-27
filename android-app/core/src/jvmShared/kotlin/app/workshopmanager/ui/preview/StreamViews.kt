package app.workshopmanager.ui.preview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.workshopmanager.content.Block
import app.workshopmanager.content.StreamStats
import app.workshopmanager.ui.components.formatBytes

/** The spinner over the picture; a stream also says how much has arrived and how fast. */
@Composable
fun BufferingIndicator(stats: StreamStats?, total: Long, modifier: Modifier = Modifier) {
    Column(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(64.dp), color = Color.White)
            if (stats != null) {
                Text(
                    "${stats.loadedBytes * 100 / total.coerceAtLeast(1)}%",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        if (stats != null) {
            Text(
                "${formatBytes(stats.bytesPerSecond)}/s",
                Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/** The read-ahead magnified, one cell per piece: arrived, on its way, or still waiting. */
@Composable
fun BlockStrip(window: List<Block>, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val arrived = MaterialTheme.colorScheme.onSurfaceVariant
    val waiting = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val cell = size.width / window.size.coerceAtLeast(1)
        val gap = minOf(1.dp.toPx(), cell / 4)
        window.forEachIndexed { index, block ->
            val color = when (block) {
                Block.Loaded -> arrived
                Block.Loading -> accent
                Block.Waiting -> waiting
            }
            drawRect(color, Offset(cell * index, 0f), Size(cell - gap, size.height))
        }
    }
}

/** A progress track that also marks which parts of the file have arrived. */
@Composable
fun StreamTrack(stats: StreamStats, played: Float, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        fun bar(from: Float, to: Float, color: Color) = drawRect(
            color,
            Offset(size.width * from, 0f),
            Size(size.width * (to - from).coerceAtLeast(0f), size.height),
        )
        bar(0f, 1f, Color.White.copy(alpha = 0.2f))
        stats.ranges.forEach { bar(it.start, it.endInclusive, Color.White.copy(alpha = 0.65f)) }
        bar(0f, played.coerceIn(0f, 1f), accent)
    }
}
