package app.workshopmanager.ui.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.workshopmanager.ui.LocalPlatformUi
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An accent colour sampled from the preview image, animated in once it is known. */
@Composable
internal fun rememberAccentColor(imageUrl: String): Color {
    val context = LocalPlatformContext.current
    val platform = LocalPlatformUi.current
    // Saved, so that coming back to a page does not fade in from the theme colour again.
    var sampled by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(imageUrl) {
        if (imageUrl.isEmpty()) return@LaunchedEffect
        val request = ImageRequest.Builder(context).data(imageUrl).size(160).build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
        val image = result?.image ?: return@LaunchedEffect
        sampled = withContext(Dispatchers.Default) { platform.accentColor(image) }?.toArgb()
    }
    val target = sampled?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val accent by animateColorAsState(target, tween(600), label = "accent")
    return accent
}
