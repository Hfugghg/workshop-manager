package app.workshopmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** A cropped remote image with a text fallback underneath for missing artwork. */
@Composable
fun NetworkImage(url: String, modifier: Modifier = Modifier, fallback: String = "") {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
        if (fallback.isNotEmpty()) {
            Text(
                fallback,
                Modifier.padding(8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (url.isNotEmpty()) {
            AsyncImage(url, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
    }
}
