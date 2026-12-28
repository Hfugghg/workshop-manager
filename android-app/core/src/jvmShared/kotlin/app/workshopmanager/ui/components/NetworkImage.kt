package app.workshopmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest

/**
 * A remote image with a text fallback underneath for missing artwork.
 * [placeholder] names an already loaded image to show meanwhile.
 */
@Composable
fun NetworkImage(
    url: String,
    modifier: Modifier = Modifier,
    fallback: String = "",
    placeholder: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalPlatformContext.current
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
            val model = if (placeholder == null) {
                url
            } else {
                remember(url, placeholder) {
                    ImageRequest.Builder(context).data(url).placeholderMemoryCacheKey(placeholder).build()
                }
            }
            AsyncImage(model, null, Modifier.matchParentSize(), contentScale = contentScale)
        }
    }
}
